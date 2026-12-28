package com.kodraliu.localrock.shared.vacuum.camera

import com.kodraliu.localrock.shared.protocol.V1Response
import com.kodraliu.localrock.shared.vacuum.VacuumSession
import com.kodraliu.localrock.shared.webrtc.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.serialization.json.*
import org.kotlincrypto.hash.md.MD5
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.random.Random

private const val TURN_ATTEMPTS = 5
private const val TURN_RETRY_MS = 500L
internal const val DEFAULT_DISCONNECT_GRACE_MS = 7_000L

/**
 * Tracks preview `client_id` tokens created by this app's [VacuumSession] so an orphaned preview
 * (for example after a Wi-Fi stall outlasts [CameraLiveSession]'s cleanup timeout, even across
 * leaving and re-entering the camera screen) can be explicitly stopped and reclaimed on retry
 * without ever stopping a foreign viewer (another WebRTC client or the official app).
 */
internal class OwnedPreviewIds(private val maxTracked: Int = 8) {
    private val ids = MutableStateFlow<List<String>>(emptyList())

    val lastOwnedClientId: String?
        get() = ids.value.lastOrNull()

    fun remember(clientId: String) {
        if (clientId.isBlank()) return
        ids.update { current ->
            val updated = current.filterNot { it == clientId } + clientId
            if (updated.size > maxTracked) updated.takeLast(maxTracked) else updated
        }
    }

    fun forget(clientId: String) {
        ids.update { current -> current.filterNot { it == clientId } }
    }

    fun clear() {
        ids.value = emptyList()
    }

    fun owns(clientId: String): Boolean = clientId in ids.value
}

internal fun interface CameraRpc {
    suspend fun call(method: String, params: JsonElement): V1Response
}

internal class CameraFailure(message: String) : RuntimeException(message)

/** UI methods run on the main thread. One attempt owns its peer and a unique preview client id. */
@OptIn(ExperimentalEncodingApi::class)
class CameraLiveSession internal constructor(
    private val rpc: CameraRpc,
    private val createPeer: (List<RtcIceServer>) -> RtcPeer,
    private val scope: CoroutineScope,
    private val clientId: () -> String = {
        Random.nextBytes(4).joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }
    },
    private val connectTimeoutMs: Long = 60_000,
    private val cleanupTimeoutMs: Long = 12_000,
    private val disconnectGraceMs: Long = DEFAULT_DISCONNECT_GRACE_MS,
    private val ownedClientIds: OwnedPreviewIds = OwnedPreviewIds(),
    private val accessAllowed: () -> Boolean = { true },
    private val initialCallVolume: () -> Int? = { null },
) {
    constructor(
        session: VacuumSession,
        accessAllowed: () -> Boolean = { true },
        initialCallVolume: () -> Int? = { null },
    ) : this(
        CameraRpc { method, params -> session.sendCommandRaw(method, params) },
        ::createRtcPeer, CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
        ownedClientIds = session.ownedPreviewIds,
        accessAllowed = accessAllowed,
        initialCallVolume = initialCallVolume,
    )

    sealed interface State {
        data object Idle : State
        data class Connecting(val stage: String) : State
        data object Streaming : State
        data object Stopping : State
        data class Failed(val message: String) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state
    private val _peer = MutableStateFlow<RtcPeer?>(null)
    val peer: StateFlow<RtcPeer?> = _peer
    private val _diagnostics = MutableStateFlow(RtcDiagnostics())
    val diagnostics: StateFlow<RtcDiagnostics> = _diagnostics
    private val _cleanupWarning = MutableStateFlow<String?>(null)
    val cleanupWarning: StateFlow<String?> = _cleanupWarning
    private val _quality = MutableStateFlow(CameraVideoQuality.SD)
    val quality: StateFlow<CameraVideoQuality> = _quality
    private val _qualityBusy = MutableStateFlow(false)
    val qualityBusy: StateFlow<Boolean> = _qualityBusy
    private val _qualityError = MutableStateFlow<String?>(null)
    val qualityError: StateFlow<String?> = _qualityError
    private var qualityJob: Job? = null
    private var activeAttempt: Attempt? = null
    private var attemptJob: Job? = null
    private var disposed = false
    val voice = CameraVoiceCall(
        rpc = rpc,
        scope = scope,
        currentPeer = { activeAttempt?.peer },
        currentClientId = { activeAttempt?.id },
        streaming = { accessAllowed() && !disposed && _state.value == State.Streaming },
        initialSpeakerVolume = initialCallVolume,
    )

    private class Attempt(val id: String, val test: CameraVideoTest, val quality: CameraVideoQuality) {
        var previewRequested = false
        var startAcknowledged = false
        var ownershipLost = false
        var peer: RtcPeer? = null
        var stage = "Preparing"
    }

    fun start(pin: String, test: CameraVideoTest = CameraVideoTest.OEM_MATCH, quality: CameraVideoQuality = CameraVideoQuality.SD) {
        if (disposed || attemptJob != null || !accessAllowed()) return
        if (pin.isBlank()) {
            _state.value = State.Failed("Enter your existing camera PIN or pattern.")
            return
        }
        val attempt = Attempt(clientId(), test, quality)
        activeAttempt = attempt
        _quality.value = quality
        _qualityError.value = null
        _diagnostics.value = RtcDiagnostics()
        _cleanupWarning.value = null
        _state.value = State.Connecting("Preparing…")
        // Assign before starting, including when a fake RPC completes synchronously in tests.
        attemptJob = scope.launch(start = CoroutineStart.LAZY) {
            var failure: String? = null
            try {
                connect(attempt, pin)
            } catch (e: TimeoutCancellationException) {
                failure = "${attempt.stage} timed out. Check the robot and local server, then retry."
            } catch (e: CancellationException) {
                throw e
            } catch (e: CameraFailure) {
                failure = e.message
            } catch (e: Exception) { // exception-policy: worker-boundary
                // Native/protocol exceptions may contain SDP, ICE or credentials.
                failure = "${attempt.stage} failed. Check the robot and local server, then retry."
            } finally {
                _state.value = State.Stopping
                qualityJob?.cancel()
                withContext(NonCancellable) { voice.release() }
                activeAttempt = null
                _peer.value = null
                try {
                    attempt.peer?.close()
                } finally {
                    withContext(NonCancellable) { releaseOwnedPreview(attempt) }
                    _state.value = failure?.let { State.Failed(it) } ?: State.Idle
                    attemptJob = null
                    if (disposed) scope.cancel()
                }
            }
        }
        val job = requireNotNull(attemptJob)
        job.invokeOnCompletion {
            // A cancellation before dispatch never enters the coroutine's finally block.
            if (attemptJob === job) {
                attemptJob = null
                if (_state.value is State.Stopping) _state.value = State.Idle
                if (disposed) scope.cancel()
            }
        }
        job.start()
    }

    /** Update the encoder without replacing the peer, renderer, SDP or ICE session. */
    fun changeQuality(requested: CameraVideoQuality) {
        val attempt = activeAttempt ?: return
        if (disposed || _state.value != State.Streaming || qualityJob != null || _quality.value == requested) return
        _qualityError.value = null
        _qualityBusy.value = true
        val next = scope.launch(start = CoroutineStart.LAZY) {
            val running = currentCoroutineContext()[Job]
            try {
                withTimeout(5_000) {
                    if (owner(command("get_homesec_connect_status").result) != attempt.id) {
                        attempt.ownershipLost = true
                        ownedClientIds.clear()
                        throw CameraFailure("This viewer no longer owns the camera.")
                    }
                    requireAck(command("switch_video_quality", obj("quality", requested.name)).result, "Video quality")
                    if (activeAttempt === attempt && _state.value == State.Streaming) _quality.value = requested
                }
            } catch (e: TimeoutCancellationException) {
                _qualityError.value = "The quality change was not confirmed. Check the picture before retrying."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) { // exception-policy: worker-boundary
                _qualityError.value = "The robot did not confirm the quality change. The last confirmed setting is still shown."
            } finally {
                if (qualityJob === running) {qualityJob=null;_qualityBusy.value=false}
            }
        }
        qualityJob = next
        next.invokeOnCompletion { if (qualityJob === next) {qualityJob=null;_qualityBusy.value=false} }
        next.start()
    }

    fun stop() {
        voice.stop()
        qualityJob?.cancel()
        if (attemptJob != null) {
            _state.value = State.Stopping
            attemptJob?.cancel()
        } else {
            _state.value = State.Idle
        }
    }

    fun dispose() {
        disposed = true
        stop()
        if (attemptJob == null) scope.cancel()
    }

    /** Entry validation never allocates a peer, opens a preview or changes robot activation. */
    internal suspend fun checkCredential(pin: String) {
        check(!disposed)
        withTimeout(10_000) { checkedPinHash(pin) }
    }

    private suspend fun checkedPinHash(pin: String): String {
        if (!accessAllowed()) throw CameraFailure("Enable video and audio testing for this robot before connecting.")
        if (pin.isBlank()) throw CameraFailure("Enter your existing camera PIN or pattern.")
        val hash = md5Hex(pin)
        val result = command("check_homesec_password", obj("password", hash)).result
        if (!cameraPinAccepted(result)) {
            throw CameraFailure(if (cameraPinRejected(result))
                "The robot rejected this camera PIN or pattern. Enter the existing credential again."
            else "The robot returned an unrecognized PIN-check response. Camera access was not started.")
        }
        if (!accessAllowed()) throw CameraFailure("Video and audio testing is no longer enabled for this robot.")
        return hash
    }

    private suspend fun connect(attempt: Attempt, pin: String) = coroutineScope {
        fun stage(value: String) {
            attempt.stage = value
            _state.value = State.Connecting("$value…")
        }
        val signalingScope = this
        var localIce: Job? = null
        var remoteIce: Job? = null
        val pc = withTimeout(connectTimeoutMs) {
            stage("Checking PIN")
            val hash = checkedPinHash(pin)
            stage("Checking camera availability")
            val initialOwner = owner(command("get_homesec_connect_status").result)
            if (initialOwner != "none") {
                if (!ownedClientIds.owns(initialOwner)) {
                    ownedClientIds.clear()
                    throw CameraFailure("Camera in use. Close live view in the other app, then retry.")
                }
                stage("Reclaiming previous camera session")
                requireAck(command("stop_camera_preview", obj("client_id", initialOwner)).result, "Camera stop")
                val afterReclaimOwner = owner(command("get_homesec_connect_status").result)
                if (afterReclaimOwner == initialOwner) {
                    throw CameraFailure("Previous camera session is still releasing. Retry in a moment.")
                }
                ownedClientIds.forget(initialOwner)
                if (afterReclaimOwner != "none" && !ownedClientIds.owns(afterReclaimOwner)) {
                    ownedClientIds.clear()
                    throw CameraFailure("Camera in use. Close live view in the other app, then retry.")
                }
            } else {
                ownedClientIds.clear()
            }
            stage("Starting camera")
            // Await the start acknowledgement even if the screen closes, then clean up in finally.
            // A timed-out request still gets an ownership check; an acknowledged start stops directly.
            withContext(NonCancellable) {
                withTimeout(10_000) {
                    attempt.previewRequested = true
                    ownedClientIds.remember(attempt.id)
                    val response = try {
                        startPreview(buildJsonObject {
                            put("client_id", attempt.id); put("quality", attempt.quality.name); put("password", hash)
                        })
                    } catch (e: CameraFailure) {
                        // An explicit robot refusal differs from a lost/late acknowledgement.
                        attempt.previewRequested = false
                        ownedClientIds.forget(attempt.id)
                        throw e
                    }
                    requireAck(response.result, "Camera start")
                    attempt.startAcknowledged = true
                }
            }
            ensureActive()
            if (owner(command("get_homesec_connect_status").result) != attempt.id) {
                attempt.ownershipLost = true
                ownedClientIds.forget(attempt.id)
                throw CameraFailure("Camera ownership could not be confirmed. Close other viewers and retry.")
            }
            stage("Obtaining TURN configuration")
            val turn = awaitTurnConfiguration()
            val url = (turn["url"] as? JsonPrimitive)?.contentOrNull
                ?.takeIf { it.startsWith("turn:") || it.startsWith("turns:") }
                ?: throw CameraFailure("The robot returned an unsupported TURN configuration.")
            val user = (turn["user"] as? JsonPrimitive)?.contentOrNull
            val password = (turn["pwd"] as? JsonPrimitive)?.contentOrNull
            if (user.isNullOrBlank() || password.isNullOrBlank()) {
                throw CameraFailure("The robot returned incomplete TURN configuration.")
            }
            stage("Creating video connection")
            val peer = createPeer(listOf(RtcIceServer(url, user, password)))
            attempt.peer = peer
            _peer.value = peer
            val offerSent = CompletableDeferred<Unit>()
            localIce = signalingScope.launch {
                offerSent.await()
                peer.localCandidates.collect { candidate ->
                    command("send_ice_to_robot", obj("app_ice", encode(buildJsonObject {
                        put("candidate", candidate.candidate)
                        put("sdpMLineIndex", candidate.sdpMLineIndex)
                        put("sdpMid", candidate.sdpMid ?: "0")
                    })))
                }
            }
            stage("Sending video offer")
            val offer = peer.createOffer(attempt.test.offerOptions)
            command("send_sdp_to_robot", obj("app_sdp", encodeCameraOffer(offer, attempt.test.literalSdpLineBreaks)))
            offerSent.complete(Unit)
            // Ask for robot ICE while its SDP is pending, as the OEM does. Native WebRTC must
            // still receive the answer first. Bound and deduplicate candidates until that point.
            val answerApplied = CompletableDeferred<Unit>()
            val candidates = Channel<RtcIceCandidate>(64)
            fun pollRemoteIce(): Job = signalingScope.launch {
                val seen = mutableSetOf<String>()
                try {
                    while (isActive) {
                        val entries = objectResult(command("get_device_ice").result)?.get("dev_ice")
                        when {
                            entries == JsonPrimitive("retry") -> Unit
                            entries is JsonArray -> entries.forEach { entry ->
                                val raw = (entry as? JsonPrimitive)?.contentOrNull
                                    ?: throw CameraFailure("The robot returned invalid video candidates.")
                                if (seen.add(raw)) {
                                    if (seen.size > 256) throw CameraFailure("The robot returned too many video candidates.")
                                    val obj = decodeObject(raw, "video candidate")
                                    val candidate = (obj["candidate"] as? JsonPrimitive)?.contentOrNull
                                        ?: throw CameraFailure("The robot returned an invalid video candidate.")
                                    candidates.send(RtcIceCandidate(
                                        (obj["sdpMid"] as? JsonPrimitive)?.contentOrNull,
                                        (obj["sdpMLineIndex"] as? JsonPrimitive)?.intOrNull ?: 0,
                                        candidate,
                                    ))
                                }
                            }
                            else -> throw CameraFailure("The robot returned invalid video candidates.")
                        }
                        delay(1_000)
                    }
                } finally { candidates.close() }
            }
            signalingScope.launch {
                answerApplied.await()
                for (candidate in candidates) peer.addRemoteCandidate(candidate)
            }
            if (attempt.test.earlyRemoteIce) remoteIce = pollRemoteIce()
            stage("Waiting for robot answer")
            var answer: String? = null
            while (answer == null) {
                val raw = objectResult(command("get_device_sdp").result)?.get("dev_sdp") as? JsonPrimitive
                    ?: throw CameraFailure("The robot returned an invalid video answer.")
                if (raw.content == "retry") { delay(1_000); continue }
                answer = decodeCameraAnswer(raw.content)
            }
            stage("Applying robot answer")
            peer.setRemoteAnswer(answer)
            answerApplied.complete(Unit)
            if (!attempt.test.earlyRemoteIce) remoteIce = pollRemoteIce()
            stage("Connecting video")
            while (peer.connectionState.value != RtcConnectionState.CONNECTED) {
                val state = peer.connectionState.first { connection ->
                    connection == RtcConnectionState.CONNECTED ||
                        connection == RtcConnectionState.DISCONNECTED ||
                        connection == RtcConnectionState.FAILED ||
                        connection == RtcConnectionState.CLOSED
                }
                if (state == RtcConnectionState.CONNECTED) break
                if (state == RtcConnectionState.FAILED || state == RtcConnectionState.CLOSED || disconnectGraceMs <= 0L) {
                    throw CameraFailure("Video connection failed. Check connectivity and retry.")
                }
                val recovered = withTimeoutOrNull(disconnectGraceMs) {
                    peer.connectionState.first { next ->
                        next == RtcConnectionState.CONNECTED ||
                            next == RtcConnectionState.FAILED ||
                            next == RtcConnectionState.CLOSED
                    }
                }
                if (recovered != RtcConnectionState.CONNECTED) {
                    throw CameraFailure("Video connection failed. Check connectivity and retry.")
                }
            }
            stage("Waiting for video frames")
            do {
                if (peer.connectionState.value != RtcConnectionState.CONNECTED) {
                    val recovered = peer.connectionState.value == RtcConnectionState.DISCONNECTED &&
                        disconnectGraceMs > 0L &&
                        withTimeoutOrNull(disconnectGraceMs) {
                            peer.connectionState.first {
                                it == RtcConnectionState.CONNECTED ||
                                    it == RtcConnectionState.FAILED ||
                                    it == RtcConnectionState.CLOSED
                            }
                        } == RtcConnectionState.CONNECTED
                    if (!recovered) throw CameraFailure("Video connection lost before receiving frames.")
                }
                _diagnostics.value = withTimeoutOrNull(2_000) { peer.diagnostics() } ?: RtcDiagnostics()
                if (!_diagnostics.value.videoReceived) delay(1_000)
            } while (!_diagnostics.value.videoReceived)
            peer
        }
        _state.value = State.Streaming
        // Keep trickle ICE alive until the session ends; allow transient DISCONNECTED to recover.
        launch { awaitConnectionLoss(pc) }
        try {
            while (isActive) {
                _diagnostics.value = withTimeoutOrNull(2_000) { pc.diagnostics() } ?: RtcDiagnostics()
                delay(2_000)
            }
        } finally {
            localIce?.cancel()
            remoteIce?.cancel()
        }
    }

    private suspend fun awaitConnectionLoss(pc: RtcPeer) {
        while (true) {
            val state = pc.connectionState.first { it != RtcConnectionState.CONNECTED }
            if (state == RtcConnectionState.FAILED || state == RtcConnectionState.CLOSED || disconnectGraceMs <= 0L) {
                throw CameraFailure("Video connection lost. Retry to start a new viewing session.")
            }
            val recovered = withTimeoutOrNull(disconnectGraceMs) {
                pc.connectionState.first { next ->
                    next == RtcConnectionState.CONNECTED ||
                        next == RtcConnectionState.FAILED ||
                        next == RtcConnectionState.CLOSED
                }
            }
            if (recovered != RtcConnectionState.CONNECTED) {
                throw CameraFailure("Video connection lost. Retry to start a new viewing session.")
            }
        }
    }

    private suspend fun releaseOwnedPreview(attempt: Attempt) {
        if (!attempt.previewRequested || attempt.ownershipLost) return
        val warning = "The local video connection is closed, but robot preview release could not be confirmed. " +
            "Retry will reclaim this app's camera session once the robot responds."
        try {
            withTimeout(cleanupTimeoutMs) {
                if (attempt.startAcknowledged) {
                    // Send stop_camera_preview immediately using the full cleanup budget instead of
                    // burning an extra RTT on get_homesec_connect_status over a congested link.
                    requireAck(command("stop_camera_preview", obj("client_id", attempt.id)).result, "Camera stop")
                    ownedClientIds.forget(attempt.id)
                } else {
                    // Unacknowledged start: verify ownership before stopping so we never report a
                    // confirmed release while a late start could still be in flight.
                    val currentOwner = owner(command("get_homesec_connect_status").result)
                    if (currentOwner == attempt.id) {
                        requireAck(command("stop_camera_preview", obj("client_id", attempt.id)).result, "Camera stop")
                        ownedClientIds.forget(attempt.id)
                    } else if (currentOwner == "none") {
                        throw CameraFailure("Preview start was not acknowledged")
                    } else {
                        ownedClientIds.clear()
                    }
                }
            }
        } catch (e: TimeoutCancellationException) {
            _cleanupWarning.value = warning
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) { // exception-policy: worker-boundary
            _cleanupWarning.value = warning
        }
    }

    /** The robot answers "retry" until its relay is ready; the official app asks up to 5 times, 500 ms apart. */
    private suspend fun awaitTurnConfiguration(): JsonObject {
        repeat(TURN_ATTEMPTS) { n ->
            val turn = objectResult(command("get_turn_server").result)
            val url = (turn?.get("url") as? JsonPrimitive)?.contentOrNull
            if (turn != null && url != null && url != "retry") return turn
            if (n < TURN_ATTEMPTS - 1) delay(TURN_RETRY_MS)
        }
        throw CameraFailure("The robot returned no TURN configuration. Check the server's camera support.")
    }

    /** Refusals are shown with the official app's error code and fix text; transient ones are retried first. */
    private suspend fun startPreview(params: JsonElement): V1Response {
        var accepted: V1Response? = null
        val error = CameraStartRetry.run {
            val response = rpc.call("start_camera_preview", params)
            val code = (response.error?.get("code") as? JsonPrimitive)?.intOrNull
            // These keep their own explanations and are never retried.
            if (code == -1007 || code == -10012 || code == -10014) throw CameraFailure(codeHint("start_camera_preview", code))
            if (response.error == null) { accepted = response; CameraStartRetry.Attempt.Ok }
            else CameraStartRetry.Attempt.Refused(code)
        }
        if (error != null) throw CameraFailure(error.display())
        return requireNotNull(accepted)
    }

    private suspend fun command(method: String, params: JsonElement = JsonArray(emptyList())): V1Response {
        val response = rpc.call(method, params)
        response.error?.let { error ->
            val code = (error["code"] as? JsonPrimitive)?.intOrNull
            val hint = when {
                method == "check_homesec_password" && (code == -10009 || code == -10010) ->
                    CameraStartErrors.fromRobotCode(code).display()
                else -> codeHint(method, code)
            }
            throw CameraFailure(hint)
        }
        return response
    }

    private fun codeHint(method: String, code: Int?): String = when (code) {
        -1007 -> "This robot reports its camera PIN feature is disabled. Check its existing remote-view settings."
        -10012 -> "This robot denied camera preview. Check its existing camera activation and permissions."
        -10014 -> "The robot could not obtain TURN configuration. Keep TURN enabled and check the server's camera support."
        else -> "$method was refused by the robot (code ${code ?: "unavailable"})."
    }

    private fun owner(result: JsonElement?): String =
        (objectResult(result)?.get("client_id") as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: throw CameraFailure("Camera availability could not be verified. No preview was taken over.")

    private fun requireAck(result: JsonElement?, operation: String) {
        val value = if (result is JsonArray) result.singleOrNull() else result
        if (value != JsonPrimitive("ok")) throw CameraFailure("$operation was not acknowledged by the robot.")
    }

    private fun encode(value: JsonElement): String = Base64.encode(value.toString().encodeToByteArray())
    private fun decodeObject(value: String, what: String): JsonObject = try {
        Json.parseToJsonElement(Base64.decode(value).decodeToString()) as? JsonObject
            ?: throw CameraFailure("The robot returned an invalid $what.")
    } catch (e: CameraFailure) {
        throw e
    } catch (e: Exception) {
        throw CameraFailure("The robot returned an invalid $what.")
    }
}

internal fun cameraPinAccepted(result: JsonElement?): Boolean {
    val value = (if (result is JsonArray) result.singleOrNull() else result) as? JsonPrimitive ?: return false
    // S7 MaxV acknowledges a valid credential with exactly ["ok"]. Keep other
    // strings and ambiguous/multi-value replies fail-closed.
    if (result is JsonArray && value == JsonPrimitive("ok")) return true
    return !value.isString && (value.booleanOrNull == true || value.intOrNull == 1)
}

internal fun cameraPinRejected(result: JsonElement?): Boolean {
    val value = (if (result is JsonArray) result.singleOrNull() else result) as? JsonPrimitive ?: return false
    return !value.isString && (value.booleanOrNull == false || value.intOrNull == 0)
}

private fun objectResult(result: JsonElement?): JsonObject? = when (result) {
    is JsonObject -> result
    is JsonArray -> result.singleOrNull() as? JsonObject
    else -> null
}

private fun obj(key: String, value: String): JsonObject = buildJsonObject { put(key, value) }
private fun md5Hex(input: String): String = MD5().digest(input.encodeToByteArray())
    .joinToString("") { (it.toInt() and 255).toString(16).padStart(2, '0') }


