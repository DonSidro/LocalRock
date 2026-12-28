package com.kodraliu.localrock.shared.notify

import com.kodraliu.localrock.shared.model.Device
import com.kodraliu.localrock.shared.mqtt.MqttClient
import com.kodraliu.localrock.shared.mqtt.MqttCreds
import com.kodraliu.localrock.shared.mqtt.MqttNativeConnection
import com.kodraliu.localrock.shared.mqtt.MqttNativeTransport
import com.kodraliu.localrock.shared.mqtt.MqttTopics
import com.kodraliu.localrock.shared.protocol.RoborockCodec
import com.kodraliu.localrock.shared.protocol.RoborockMessage
import com.kodraliu.localrock.shared.protocol.RoborockProtocol
import com.kodraliu.localrock.shared.vacuum.ConsumableStatus
import com.kodraliu.localrock.shared.vacuum.VacuumSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertEquals

/** When the watcher reads the part counters, against a fake robot behind the real session, so on real clocks. */
class RobotMonitorTest {

    private val device = Device(duid = "d1", name = "S8", localKey = "0123456789abcdef")
    private val topics = MqttTopics(publishTopic = "rr/m/i/u/hash/d1", subscribeTopic = "rr/m/o/u/hash/d1")

    private val status = "get_status"
    private val counters = "get_consumable"
    private val docked = """[{"state":8,"error_code":0,"in_cleaning":0}]"""
    private val cleaning = """[{"state":5,"error_code":0,"in_cleaning":1}]"""

    /** Replies with the result [answer] gives for a method, or stays silent when that is null. */
    private inner class FakeRobot(private val answer: (method: String) -> String?) : MqttNativeTransport {
        val client = MqttClient(this, initialBackoffMs = 150L)
        val asked = Channel<String>(Channel.UNLIMITED)
        private val codec = RoborockCodec(device.localKey!!, prefixed = false)
        private val replies = CoroutineScope(Dispatchers.Default)

        @Volatile
        var dropConnection: () -> Unit = {}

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
        ): MqttNativeConnection {
            val connection = object : MqttNativeConnection {
                @Volatile
                override var isConnected = true
                override fun subscribe(topic: String, qos: Int) {}
                override fun unsubscribe(topic: String) {}
                override fun close() { isConnected = false }
                override fun publish(topic: String, payload: ByteArray, qos: Int, retain: Boolean) {
                    val dps = Json.parseToJsonElement(codec.decode(payload).single().payload.decodeToString()).jsonObject["dps"]
                    val request = Json.parseToJsonElement(dps!!.jsonObject["101"]!!.jsonPrimitive.content).jsonObject
                    val method = request["method"]!!.jsonPrimitive.content
                    val result = answer(method)
                    asked.trySend(method)
                    if (result == null) return
                    replies.launch {
                        // The session starts to listen in the background; a reply before that would be lost.
                        (client.messages as MutableSharedFlow).subscriptionCount.first { it > 0 }
                        onMessage(topics.subscribeTopic, reply("""{"id":${request["id"]},"result":$result}"""))
                    }
                }
            }
            dropConnection = {
                connection.isConnected = false
                onDisconnected()
            }
            onConnected()
            return connection
        }

        private fun reply(inner: String) = codec.encode(
            RoborockMessage(
                protocol = RoborockProtocol.RPC_RESPONSE,
                payload = """{"t":1700000000,"dps":{"102":${JsonPrimitive(inner)}}}""".encodeToByteArray(),
                seq = 1,
                random = 1,
                timestamp = 1_700_000_000,
            ),
        )

        suspend fun nextRequests(count: Int): List<String> = List(count) { asked.receive() }
    }

    /** Runs [block] while [robot] is watched. It gets the counters the watcher reports. */
    private fun watching(
        robot: FakeRobot,
        wantsCounters: () -> Boolean = { true },
        block: suspend (reported: Channel<ConsumableStatus>) -> Unit,
    ) = runTest {
        withContext(Dispatchers.Default) {
            val reported = Channel<ConsumableStatus>(Channel.UNLIMITED)
            val monitor = RobotMonitor(
                sessionFor = { VacuumSession(it.localKey!!, robot.client, { topics }, nowEpochSeconds = { 1_700_000_000 }) },
                ensureConnected = { robot.client.connected.first { it } },
                onEvent = { _, _ -> },
                onProgress = { _, _ -> },
                onProblem = { _, _ -> },
                wantsCounters = wantsCounters,
                onCounters = { _, status -> reported.trySend(status) },
                wantsRoom = { false },
                rriotKey = { "" },
                homeRoomName = { null },
                idlePollMs = 1L,
                activePollMs = 1L,
            )
            try {
                robot.client.start(MqttCreds("localhost", 8883, tls = true, username = "u", password = "p"), clientId = "test")
                monitor.watch(listOf(device))
                withTimeout(5_000L) { block(reported) }
            } finally {
                monitor.watch(emptyList())
                robot.client.disconnect()
            }
        }
    }

    @Test
    fun counters_are_read_at_the_start_and_after_a_clean_but_not_during_one() {
        val statuses = ArrayDeque(listOf(docked, docked, cleaning, cleaning, docked, docked))
        val robot = FakeRobot { if (it == status) statuses.removeFirstOrNull() else """[{"filter_work_time":5}]""" }
        watching(robot) { reported ->
            assertEquals(
                listOf(status, counters, status, status, status, status, counters, status),
                robot.nextRequests(8),
            )
            assertEquals(ConsumableStatus(filterWorkTime = 5), reported.receive())
        }
    }

    @Test
    fun counters_are_not_read_until_someone_wants_them() {
        val statuses = ArrayDeque(listOf(docked, docked, docked, docked))
        val robot = FakeRobot { if (it == status) statuses.removeFirstOrNull() else """[{"filter_work_time":5}]""" }
        watching(robot, wantsCounters = { statuses.size < 2 }) {
            assertEquals(listOf(status, status, status, counters, status), robot.nextRequests(5))
        }
    }

    @Test
    fun counters_are_asked_for_again_when_the_robot_did_not_answer() {
        var silent = true
        val robot = FakeRobot { if (it == status) docked else if (silent) null else """[{"filter_work_time":5}]""" }
        watching(robot) { reported ->
            assertEquals(listOf(status, counters), robot.nextRequests(2))
            silent = false
            // Ends the wait for the answer at once; for a silent robot it takes ten seconds.
            robot.dropConnection()
            assertEquals(ConsumableStatus(filterWorkTime = 5), reported.receive())
        }
    }

    @Test
    fun a_robot_that_does_not_know_the_counters_is_not_asked_again() {
        val statuses = ArrayDeque(listOf(docked, docked, docked))
        val robot = FakeRobot { if (it == status) statuses.removeFirstOrNull() else "\"unknown_method\"" }
        watching(robot) {
            assertEquals(listOf(status, counters, status, status), robot.nextRequests(4))
        }
    }
}
