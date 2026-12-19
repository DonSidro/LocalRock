package com.kodraliu.localrock.shared.vacuum

import com.kodraliu.localrock.shared.mqtt.MqttClient
import com.kodraliu.localrock.shared.mqtt.MqttNativeConnection
import com.kodraliu.localrock.shared.mqtt.MqttNativeTransport
import com.kodraliu.localrock.shared.mqtt.MqttTopics
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Demo mode never requests a map, so the robot page must not wait on one. */
class DemoMapPendingTest {

    private object NoTransport : MqttNativeTransport {
        override fun open(
            host: String,
            port: Int,
            tls: Boolean,
            username: String,
            password: String,
            clientId: String,
            keepAliveSeconds: Int,
            onConnected: () -> Unit,
            onFailed: (reason: String) -> Unit,
            onMessage: (topic: String, payload: ByteArray) -> Unit,
            onDisconnected: () -> Unit,
        ): MqttNativeConnection = error("demo mode must not connect")
    }

    @Test
    fun demo_attach_stops_waiting_for_the_first_map() = runTest {
        val repository = VacuumRepository(
            duid = "demo", localKey = "k", rriotKeyProvider = { "" }, mqttClient = MqttClient(NoTransport),
            topicsProvider = { MqttTopics("p", "s") }, nowEpochSeconds = { 0 }, demo = true,
        )
        assertTrue(repository.firstMapPending.value)
        repository.attach()
        assertFalse(repository.firstMapPending.value)
    }
}
