package com.kodraliu.localrock

import androidx.compose.ui.window.ComposeUIViewController
import com.russhwolf.settings.NSUserDefaultsSettings
import com.kodraliu.localrock.shared.AppContainer
import com.kodraliu.localrock.shared.mqtt.MqttNativeTransport
import com.kodraliu.localrock.shared.onboarding.IosPairing
import com.kodraliu.localrock.shared.onboarding.VacuumPairingNativeFactory
import com.kodraliu.localrock.shared.webrtc.IosRtc
import com.kodraliu.localrock.shared.webrtc.RtcNativePeerFactory
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIViewController

/**
 * The app's one [AppContainer], built once by the Swift side (`LocalRock.container`) and shared by
 * the screens and the App Intents, so Siri and Shortcuts use the app's own MQTT connection.
 * [mqttTransport] is a CocoaMQTT-backed transport (see `MqttNativeTransport.ios.kt`).
 */
fun makeAppContainer(mqttTransport: MqttNativeTransport): AppContainer {
    val defaults = NSUserDefaults(suiteName = "vaclocal") ?: NSUserDefaults.standardUserDefaults
    return AppContainer(NSUserDefaultsSettings(defaults), mqttTransport)
}

/**
 * iOS entry point. The Swift app supplies platform pieces that have no in-Kotlin implementation:
 *  - [container]: the process's container, from [makeAppContainer].
 *  - [rtcPeerFactory]: a WebRTC.framework-backed peer factory (see `WebRtcPeer.swift`). Pass `null`
 *    to disable the camera live view; [com.kodraliu.localrock.shared.webrtc.liveViewSupported]
 *    reflects whether it was provided.
 *  - [pairingFactory]: a NetworkExtension/Network.framework pairing session factory (see
 *    `VacuumPairing.swift`). Pass `null` to hide the "add vacuum" flow;
 *    [com.kodraliu.localrock.shared.onboarding.vacuumPairingSupported] reflects whether it was
 *    provided. Requires the Hotspot Configuration entitlement on the app target.
 */
fun MainViewController(
    container: AppContainer,
    rtcPeerFactory: RtcNativePeerFactory?,
    pairingFactory: VacuumPairingNativeFactory?,
): UIViewController {
    IosRtc.factory = rtcPeerFactory
    IosPairing.factory = pairingFactory
    return ComposeUIViewController { App(container) }
}
