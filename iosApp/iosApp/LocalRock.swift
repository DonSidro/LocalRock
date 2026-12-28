import ComposeApp

/// The one Kotlin `AppContainer` of the process. The app's screens and the App Intents (Siri,
/// Shortcuts, Spotlight) share it, so an intent run while the app is open reuses its MQTT
/// connection. `static let` is initialised once, thread-safely, on first use; the Kotlin side
/// guards its own state, which Swift can't see, hence `nonisolated(unsafe)`.
enum LocalRock {
    nonisolated(unsafe) static let container: AppContainer =
        MainViewControllerKt.makeAppContainer(mqttTransport: CocoaMqttTransport())
}
