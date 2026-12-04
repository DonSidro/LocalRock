package com.kodraliu.localrock.shared.webrtc

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import com.kodraliu.localrock.shared.protocol.appContextOrNull
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.Logging
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.MediaStreamTrack
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpCapabilities
import org.webrtc.RtpSender
import org.webrtc.RtpTransceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.VideoTrack
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.UUID

actual val liveViewSupported: Boolean = true

actual fun createRtcPeer(iceServers: List<RtcIceServer>): RtcPeer = AndroidRtcPeer(iceServers)

/** Bridges runtime RECORD_AUDIO permission requests from AndroidRtcPeer to the active MainActivity. */
object AndroidMicPermission {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private var launcher: (() -> Unit)? = null
    private var pending: CompletableDeferred<Boolean>? = null

    fun attach(launchRequest: () -> Unit) {
        synchronized(lock) { launcher = launchRequest }
    }

    fun detach() {
        val prev = synchronized(lock) {
            launcher = null
            pending.also { pending = null }
        }
        prev?.complete(false)
    }

    fun onResult(granted: Boolean) {
        val prev = synchronized(lock) { pending.also { pending = null } }
        prev?.complete(granted)
    }

    fun isGranted(): Boolean {
        val ctx = appContextOrNull() ?: return false
        return ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    suspend fun request(): Boolean {
        if (isGranted()) return true
        val deferred = CompletableDeferred<Boolean>()
        val launch = synchronized(lock) {
            val l = launcher ?: return false
            pending?.complete(false)
            pending = deferred
            l
        }
        mainHandler.post {
            runCatching { launch() }.onFailure { onResult(false) }
        }
        return deferred.await()
    }
}

internal val rtcEglBase: EglBase by lazy { EglBase.create() }

private val peerConnectionFactory: PeerConnectionFactory by lazy {
    val ctx = requireNotNull(appContextOrNull()) { "Android context not initialized" }
    PeerConnectionFactory.initialize(
        PeerConnectionFactory.InitializationOptions.builder(ctx).createInitializationOptions()
    )
    // Native diagnostics can contain SDP/ICE. Use only the sanitized stats shown by the app.
    Logging.enableLogToDebugOutput(Logging.Severity.LS_NONE)
    PeerConnectionFactory.builder()
        .setVideoDecoderFactory(DefaultVideoDecoderFactory(rtcEglBase.eglBaseContext))
        .setVideoEncoderFactory(DefaultVideoEncoderFactory(rtcEglBase.eglBaseContext, true, true))
        .createPeerConnectionFactory()
}

internal class AndroidRtcPeer(iceServers: List<RtcIceServer>) : RtcPeer {

    private val _localCandidates = MutableSharedFlow<RtcIceCandidate>(replay = 32, extraBufferCapacity = 32)
    override val localCandidates: SharedFlow<RtcIceCandidate> = _localCandidates

    private val _connectionState = MutableStateFlow(RtcConnectionState.NEW)
    override val connectionState: StateFlow<RtcConnectionState> = _connectionState

    val videoTrack = MutableStateFlow<VideoTrack?>(null)

    private val voiceLock = Any()
    private var remoteAudioTrack: AudioTrack? = null
    private var microphoneSource: AudioSource? = null
    private var microphoneTrack: AudioTrack? = null
    private var microphoneSender: RtpSender? = null
    private var voiceActive: Boolean = false
    private var remoteAudioMuted: Boolean = true
    private var previousAudioMode: Int? = null
    private var previousSpeakerphone: Boolean? = null
    private var closed: Boolean = false

    private val pc: PeerConnection

    init {
        val servers = iceServers.map { s ->
            PeerConnection.IceServer.builder(s.url)
                .apply {
                    if (s.username.isNotEmpty()) setUsername(s.username)
                    if (s.password.isNotEmpty()) setPassword(s.password)
                }
                .createIceServer()
        }
        val config = PeerConnection.RTCConfiguration(servers).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
        }
        pc = requireNotNull(peerConnectionFactory.createPeerConnection(config, Observer())) {
            "createPeerConnection returned null"
        }
    }

    override suspend fun createOffer(options: RtcOfferOptions): String {
        val video = MediaStreamTrack.MediaType.MEDIA_TYPE_VIDEO
        val audio = MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO
        for (kind in listOf(audio, video)) {
            val streams = if (kind == audio) listOf(UUID.randomUUID().toString()) else emptyList()
            // Metadata only: never attach a microphone/camera capture source or local track.
            val transceiver = requireNotNull(pc.addTransceiver(kind, RtpTransceiver.RtpTransceiverInit(
                RtpTransceiver.RtpTransceiverDirection.SEND_RECV, streams)))
            val codecs = peerConnectionFactory.getRtpReceiverCapabilities(kind).codecs
                .mapNotNull { codec -> codecRank(codec, options.compactCodecs)?.let { it to codec } }
                .sortedBy { it.first }.map { it.second }
            check(codecs.any { if (kind == audio) it.name.equals("opus", true) else
                it.name.equals("h264", true) && it.parameters["profile-level-id"]?.lowercase()?.startsWith("42e0") == true }) {
                "Required video offer codecs unavailable"
            }
            transceiver.setCodecPreferences(codecs)
        }
        val offer = suspendCancellableCoroutine<SessionDescription> { cont ->
            pc.createOffer(object : SdpObserverAdapter() {
                override fun onCreateSuccess(desc: SessionDescription) { if (cont.isActive) cont.resume(desc) }
                override fun onCreateFailure(error: String?) {
                    if (cont.isActive) cont.resumeWithException(RuntimeException("Video offer creation failed"))
                }
            }, MediaConstraints())
        }
        suspendCancellableCoroutine<Unit> { cont ->
            pc.setLocalDescription(object : SdpObserverAdapter() {
                override fun onSetSuccess() { if (cont.isActive) cont.resume(Unit) }
                override fun onSetFailure(error: String?) {
                    if (cont.isActive) cont.resumeWithException(RuntimeException("Local video description rejected"))
                }
            }, offer)
        }
        return offer.description
    }

    override suspend fun setRemoteAnswer(sdp: String) {
        suspendCancellableCoroutine<Unit> { cont ->
            pc.setRemoteDescription(object : SdpObserverAdapter() {
                override fun onSetSuccess() { if (cont.isActive) cont.resume(Unit) }
                override fun onSetFailure(error: String?) {
                    if (cont.isActive) cont.resumeWithException(RuntimeException("Video answer rejected"))
                }
            }, SessionDescription(SessionDescription.Type.ANSWER, sdp))
        }
    }

    override suspend fun addRemoteCandidate(candidate: RtcIceCandidate) {
        check(pc.addIceCandidate(IceCandidate(candidate.sdpMid ?: "0", candidate.sdpMLineIndex, candidate.candidate))) {
            "Video candidate rejected"
        }
    }

    override suspend fun diagnostics(): RtcDiagnostics = suspendCancellableCoroutine { cont ->
        pc.getStats { report ->
            val stats = report.statsMap
            val video = stats.values.firstOrNull {
                it.type == "inbound-rtp" && (it.members["kind"] ?: it.members["mediaType"]) == "video"
            }
            val transport = (video?.members?.get("transportId") as? String)?.let { stats[it] }
            val pair = (transport?.members?.get("selectedCandidatePairId") as? String)?.let { stats[it] }
            val local = (pair?.members?.get("localCandidateId") as? String)?.let { stats[it] }
            val remote = (pair?.members?.get("remoteCandidateId") as? String)?.let { stats[it] }
            val frames = (video?.members?.get("framesDecoded") as? Number)?.toLong() ?: 0L
            val result = selectedPairDiagnostics(
                local?.members?.get("candidateType") as? String,
                remote?.members?.get("candidateType") as? String,
                local?.members?.get("protocol") as? String,
                frames > 0L,
                (video?.members?.get("frameWidth") as? Number)?.toInt() ?: 0,
                (video?.members?.get("frameHeight") as? Number)?.toInt() ?: 0,
            )
            if (cont.isActive) cont.resume(result)
        }
    }

    override val supportsVoiceCall: Boolean = true

    override suspend fun requestMicrophonePermission(): Boolean {
        if (synchronized(voiceLock) { closed }) return false
        return AndroidMicPermission.request()
    }

    override suspend fun startVoiceCall() {
        val ctx = appContextOrNull() ?: throw RuntimeException("Android context not initialized")
        check(AndroidMicPermission.isGranted()) { "Microphone permission required" }
        synchronized(voiceLock) {
            check(!closed) { "Video connection closed" }
            if (voiceActive) return
            val transceiver = pc.transceivers.firstOrNull {
                it.mediaType == MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO
            } ?: throw RuntimeException("No negotiated audio transceiver")

            val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            if (audioManager != null) {
                previousAudioMode = audioManager.mode
                @Suppress("DEPRECATION")
                previousSpeakerphone = audioManager.isSpeakerphoneOn
                runCatching {
                    audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val available = audioManager.availableCommunicationDevices
                        val preferred = available.firstOrNull {
                            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                                it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
                        } ?: available.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                        if (preferred != null) {
                            audioManager.setCommunicationDevice(preferred)
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        audioManager.isSpeakerphoneOn = true
                    }
                }
            }

            // Reuse the negotiated audio sender without replacing the peer, SDP, or video renderer.
            val constraints = MediaConstraints().apply {
                mandatory.add(MediaConstraints.KeyValuePair("googEchoCancellation", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googAutoGainControl", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googNoiseSuppression", "true"))
                mandatory.add(MediaConstraints.KeyValuePair("googHighpassFilter", "true"))
            }
            val source = peerConnectionFactory.createAudioSource(constraints)
            val track = peerConnectionFactory.createAudioTrack(UUID.randomUUID().toString(), source)
            track.setEnabled(false)
            val attached = transceiver.sender.setTrack(track, false)
            if (!attached) {
                runCatching { track.dispose() }
                runCatching { source.dispose() }
                restoreAudioManager(ctx)
                throw RuntimeException("Could not attach microphone track")
            }
            microphoneSource = source
            microphoneTrack = track
            microphoneSender = transceiver.sender
            voiceActive = true
            remoteAudioMuted = false
            remoteAudioTrack?.setEnabled(true)
            track.setEnabled(true)
        }
    }

    override fun setMicrophoneMuted(muted: Boolean) {
        synchronized(voiceLock) {
            microphoneTrack?.setEnabled(voiceActive && !muted)
        }
    }

    override fun setRemoteAudioMuted(muted: Boolean) {
        synchronized(voiceLock) {
            remoteAudioMuted = muted
            remoteAudioTrack?.setEnabled(voiceActive && !muted)
        }
    }

    override fun stopVoiceCall() {
        val ctx = appContextOrNull()
        synchronized(voiceLock) {
            runCatching { microphoneTrack?.setEnabled(false) }
            runCatching { remoteAudioTrack?.setEnabled(false) }
            runCatching { microphoneSender?.setTrack(null, false) }
            runCatching { microphoneTrack?.dispose() }
            runCatching { microphoneSource?.dispose() }
            microphoneSender = null
            microphoneTrack = null
            microphoneSource = null
            voiceActive = false
            remoteAudioMuted = true
            if (ctx != null) restoreAudioManager(ctx)
        }
    }

    private fun restoreAudioManager(ctx: Context) {
        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.clearCommunicationDevice()
            } else {
                previousSpeakerphone?.let {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = it
                }
            }
            previousAudioMode?.let { audioManager.mode = it }
        }
        previousAudioMode = null
        previousSpeakerphone = null
    }

    override fun close() {
        synchronized(voiceLock) { closed = true }
        stopVoiceCall()
        videoTrack.value = null
        _connectionState.value = RtcConnectionState.CLOSED
        runCatching { pc.close() }
        runCatching { pc.dispose() }
    }

    private inner class Observer : PeerConnection.Observer {
        override fun onIceCandidate(candidate: IceCandidate) {
            _localCandidates.tryEmit(
                RtcIceCandidate(candidate.sdpMid, candidate.sdpMLineIndex, candidate.sdp)
            )
        }

        override fun onTrack(transceiver: RtpTransceiver) {
            when (val track = transceiver.receiver.track()) {
                is VideoTrack -> videoTrack.value = track
                is AudioTrack -> synchronized(voiceLock) {
                    remoteAudioTrack = track
                    track.setEnabled(voiceActive && !remoteAudioMuted)
                }
            }
        }

        override fun onAddTrack(receiver: RtpReceiver, streams: Array<out MediaStream>) {
            when (val track = receiver.track()) {
                is VideoTrack -> videoTrack.value = track
                is AudioTrack -> synchronized(voiceLock) {
                    remoteAudioTrack = track
                    track.setEnabled(voiceActive && !remoteAudioMuted)
                }
            }
        }

        override fun onConnectionChange(newState: PeerConnection.PeerConnectionState) {
            // Don't clobber the terminal CLOSED state set by close().
            if (_connectionState.value == RtcConnectionState.CLOSED) return
            _connectionState.value = when (newState) {
                PeerConnection.PeerConnectionState.NEW -> RtcConnectionState.NEW
                PeerConnection.PeerConnectionState.CONNECTING -> RtcConnectionState.CONNECTING
                PeerConnection.PeerConnectionState.CONNECTED -> RtcConnectionState.CONNECTED
                PeerConnection.PeerConnectionState.DISCONNECTED -> RtcConnectionState.DISCONNECTED
                PeerConnection.PeerConnectionState.FAILED -> RtcConnectionState.FAILED
                PeerConnection.PeerConnectionState.CLOSED -> RtcConnectionState.CLOSED
            }
        }

        override fun onSignalingChange(state: PeerConnection.SignalingState) {}
        override fun onIceConnectionChange(state: PeerConnection.IceConnectionState) {}
        override fun onIceConnectionReceivingChange(receiving: Boolean) {}
        override fun onIceGatheringChange(state: PeerConnection.IceGatheringState) {}
        override fun onIceCandidatesRemoved(candidates: Array<out IceCandidate>) {}
        override fun onAddStream(stream: MediaStream) {}
        override fun onRemoveStream(stream: MediaStream) {}
        override fun onDataChannel(channel: DataChannel) {}
        override fun onRenegotiationNeeded() {}
    }
}

private fun codecRank(codec: RtpCapabilities.CodecCapability, compact: Boolean): Int? {
    val name = codec.name.lowercase()
    if (codec.kind == MediaStreamTrack.MediaType.MEDIA_TYPE_AUDIO) {
        if (codec.clockRate != 48000) return null
        return when (name) {
            "opus" -> if (codec.numChannels == 2) 0 else null
            "red" -> if (!compact && codec.numChannels == 2) 1 else null
            "telephone-event" -> if (!compact) 2 else null
            else -> null
        }
    }
    if (codec.clockRate != 90000) return null
    return when (name) {
        "h264" -> {
            if (codec.parameters["packetization-mode"] != "1") return null
            val profile = codec.parameters["profile-level-id"]?.lowercase().orEmpty()
            when {
                profile.startsWith("640c") && !compact -> 0
                profile.startsWith("42e0") -> 1
                else -> null
            }
        }
        "vp8" -> if (!compact) 2 else null
        "vp9" -> if (!compact && (codec.parameters["profile-id"] ?: "0") == "0") 3 else null
        "av1" -> if (!compact && (codec.parameters["profile"] ?: "0") == "0") 4 else null
        "red" -> if (!compact) 5 else null
        "ulpfec" -> if (!compact) 6 else null
        "rtx" -> 7
        else -> null
    }
}

private abstract class SdpObserverAdapter : SdpObserver {
    override fun onCreateSuccess(desc: SessionDescription) {}
    override fun onSetSuccess() {}
    override fun onCreateFailure(error: String?) {}
    override fun onSetFailure(error: String?) {}
}

