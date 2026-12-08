package com.kodraliu.localrock.shared.webrtc

import android.media.AudioDeviceInfo
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AndroidVoiceAudioPolicyTest {

    @Test
    fun prefers_bluetooth_wired_and_usb_headsets_before_builtin_speaker() {
        val phoneOnly = listOf(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
        assertEquals(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, preferredCommunicationDeviceType(phoneOnly))

        val withBleEarbuds = phoneOnly + AudioDeviceInfo.TYPE_BLE_HEADSET
        assertEquals(AudioDeviceInfo.TYPE_BLE_HEADSET, preferredCommunicationDeviceType(withBleEarbuds))

        val withScoHeadset = phoneOnly + AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        assertEquals(AudioDeviceInfo.TYPE_BLUETOOTH_SCO, preferredCommunicationDeviceType(withScoHeadset))

        val withWiredHeadset = phoneOnly + AudioDeviceInfo.TYPE_WIRED_HEADSET
        assertEquals(AudioDeviceInfo.TYPE_WIRED_HEADSET, preferredCommunicationDeviceType(withWiredHeadset))

        val withUsbHeadset = phoneOnly + AudioDeviceInfo.TYPE_USB_HEADSET
        assertEquals(AudioDeviceInfo.TYPE_USB_HEADSET, preferredCommunicationDeviceType(withUsbHeadset))

        assertNull(preferredCommunicationDeviceType(listOf(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)))
    }

    @Test
    fun legacy_headset_detection_preserves_connected_headphones_on_pre_android_12() {
        assertFalse(hasConnectedHeadsetOutput(listOf(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE, AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)))
        assertTrue(hasConnectedHeadsetOutput(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)))
        assertTrue(hasConnectedHeadsetOutput(listOf(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER, AudioDeviceInfo.TYPE_WIRED_HEADPHONES)))
    }

    @Test
    fun voice_audio_constraints_enable_aec_agc_ns_and_highpass_filter() {
        val constraints = voiceAudioConstraints()
        val pairs = constraints.mandatory.associate { it.key to it.value }
        assertEquals("true", pairs["googEchoCancellation"])
        assertEquals("true", pairs["googAutoGainControl"])
        assertEquals("true", pairs["googNoiseSuppression"])
        assertEquals("true", pairs["googHighpassFilter"])
    }

    @Test
    fun track_gate_prevents_unmute_when_idle_and_respects_active_call_and_mute_states() {
        val gate = VoiceCallTrackGate()
        assertFalse(gate.shouldEnableMic)
        assertFalse(gate.shouldEnableRemote)

        // Calling unmute while no call is active must never enable microphone or robot audio.
        assertFalse(gate.setMicMuted(false))
        assertFalse(gate.setRemoteAudioMuted(false))

        // Starting a call enables both tracks (including late-arriving onTrack/onAddTrack).
        assertTrue(gate.onCallStarted())
        assertFalse(gate.onCallStarted()) // idempotent
        assertTrue(gate.shouldEnableMic)
        assertTrue(gate.shouldEnableRemote)

        // Mid-call mute toggles only affect the targeted direction.
        assertFalse(gate.setRemoteAudioMuted(true))
        assertTrue(gate.shouldEnableMic)
        assertFalse(gate.shouldEnableRemote)
        assertTrue(gate.setRemoteAudioMuted(false))

        assertFalse(gate.setMicMuted(true))
        assertTrue(gate.shouldEnableRemote)

        // Hanging up disables both tracks and prevents post-hangup unmute.
        assertTrue(gate.onCallStopped())
        assertFalse(gate.shouldEnableMic)
        assertFalse(gate.shouldEnableRemote)
        assertFalse(gate.setRemoteAudioMuted(false))

        // Starting a second call in the same video session works cleanly until closed.
        assertTrue(gate.onCallStarted())
        assertTrue(gate.shouldEnableMic)
        gate.onPeerClosed()
        assertFalse(gate.shouldEnableMic)
        assertFalse(gate.shouldEnableRemote)
        assertFailsWith<IllegalStateException> { gate.onCallStarted() }
    }
}
