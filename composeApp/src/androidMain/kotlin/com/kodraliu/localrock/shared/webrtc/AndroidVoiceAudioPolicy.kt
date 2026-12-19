package com.kodraliu.localrock.shared.webrtc

import android.annotation.SuppressLint
import android.media.AudioDeviceInfo
import org.webrtc.MediaConstraints

@SuppressLint("InlinedApi")
private val HEADSET_COMMUNICATION_TYPES = listOf(
    AudioDeviceInfo.TYPE_BLE_HEADSET,
    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
    AudioDeviceInfo.TYPE_WIRED_HEADSET,
    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
    AudioDeviceInfo.TYPE_USB_HEADSET,
    AudioDeviceInfo.TYPE_USB_DEVICE,
    AudioDeviceInfo.TYPE_HEARING_AID,
)

@SuppressLint("InlinedApi")
private val LEGACY_HEADSET_OUTPUT_TYPES =
    (HEADSET_COMMUNICATION_TYPES + AudioDeviceInfo.TYPE_BLUETOOTH_A2DP).toSet()

/**
 * Picks the communication device type for a two-way robot voice call on Android 12+:
 * keeps any connected Bluetooth, wired, USB, or hearing-aid headset active, and falls back
 * to the built-in loudspeaker (rather than the phone earpiece) only when no headset is connected.
 */
internal fun preferredCommunicationDeviceType(availableTypes: List<Int>): Int? {
    for (preferred in HEADSET_COMMUNICATION_TYPES) {
        if (preferred in availableTypes) return preferred
    }
    return AudioDeviceInfo.TYPE_BUILTIN_SPEAKER.takeIf { it in availableTypes }
}

/** True on Android < 12 when an external headset/earbud output is connected, so speakerphone isn't forced over it. */
internal fun hasConnectedHeadsetOutput(outputTypes: List<Int>): Boolean =
    outputTypes.any { it in LEGACY_HEADSET_OUTPUT_TYPES }

internal val VOICE_AUDIO_CONSTRAINT_PAIRS: List<Pair<String, String>> = listOf(
    "googEchoCancellation" to "true",
    "googAutoGainControl" to "true",
    "googNoiseSuppression" to "true",
    "googHighpassFilter" to "true",
)

internal fun voiceAudioConstraints(): MediaConstraints = MediaConstraints().apply {
    for ((key, value) in VOICE_AUDIO_CONSTRAINT_PAIRS) {
        mandatory.add(MediaConstraints.KeyValuePair(key, value))
    }
}

/**
 * Thread-safe state machine gating local microphone and incoming robot audio tracks across
 * [AndroidRtcPeer.startVoiceCall], [AndroidRtcPeer.stopVoiceCall], mute toggles, and late
 * WebRTC `onTrack` / `onAddTrack` callbacks.
 */
internal class VoiceCallTrackGate {
    var active: Boolean = false
        private set
    var micMuted: Boolean = false
        private set
    var remoteMuted: Boolean = true
        private set
    var closed: Boolean = false
        private set

    val shouldEnableMic: Boolean get() = active && !micMuted && !closed
    val shouldEnableRemote: Boolean get() = active && !remoteMuted && !closed

    /** Marks a call started (unmuting mic and robot audio unless already active); throws if closed. */
    fun onCallStarted(): Boolean {
        check(!closed) { "Video connection closed" }
        if (active) return false
        active = true
        micMuted = false
        remoteMuted = false
        return true
    }

    /** Marks a call ended, returning true if an active call was torn down. */
    fun onCallStopped(): Boolean {
        val wasActive = active
        active = false
        micMuted = false
        remoteMuted = true
        return wasActive
    }

    fun setMicMuted(muted: Boolean): Boolean {
        micMuted = muted
        return shouldEnableMic
    }

    fun setRemoteAudioMuted(muted: Boolean): Boolean {
        remoteMuted = muted
        return shouldEnableRemote
    }

    fun onPeerClosed() {
        closed = true
        active = false
        micMuted = false
        remoteMuted = true
    }
}
