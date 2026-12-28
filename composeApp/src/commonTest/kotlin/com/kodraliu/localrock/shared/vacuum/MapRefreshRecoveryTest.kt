package com.kodraliu.localrock.shared.vacuum

import com.kodraliu.localrock.shared.crypto.Aes128
import com.kodraliu.localrock.shared.mqtt.MqttClient
import com.kodraliu.localrock.shared.mqtt.MqttClientException
import com.kodraliu.localrock.shared.mqtt.MqttCreds
import com.kodraliu.localrock.shared.mqtt.MqttNativeConnection
import com.kodraliu.localrock.shared.mqtt.MqttNativeTransport
import com.kodraliu.localrock.shared.mqtt.MqttTopics
import com.kodraliu.localrock.shared.protocol.RoborockCodec
import com.kodraliu.localrock.shared.protocol.RoborockMessage
import com.kodraliu.localrock.shared.protocol.RoborockProtocol
import com.kodraliu.localrock.shared.testing.fromHex
import com.kodraliu.localrock.shared.testing.gzipForTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Verifies map refresh recovery across MQTT drops, stuck poll fetches, and foreground wakes.
 * Uses [Dispatchers.Default] because [MqttClient] and [VacuumRepository] run on real clocks.
 */
class MapRefreshRecoveryTest {

    private val localKey = "0123456789abcdef"
    private val rriotKey = "fedcba9876543210"
    private val creds = MqttCreds(host = "localhost", port = 8883, tls = true, username = "u", password = "p")
    private val topics = MqttTopics(
        publishTopic = "rr/m/i/u/hash/duid",
        subscribeTopic = "rr/m/o/u/hash/duid",
    )

    private data class CapturedRpc(
        val id: Int,
        val method: String,
        val endpoint: String?,
        val nonceHex: String?,
    )

    private inner class ControllableTransport(
        private val onPublish: (CapturedRpc, sendReply: (ByteArray) -> Unit) -> Unit = { _, _ -> },
    ) : MqttNativeTransport {
        @Volatile
        private var currentConn: FakeConn? = null

        val published = Channel<CapturedRpc>(Channel.UNLIMITED)

        inner class FakeConn(
            private val onMessage: (String, ByteArray) -> Unit,
            private val onDisconnected: () -> Unit,
        ) : MqttNativeConnection {
            @Volatile
            override var isConnected: Boolean = true
            override fun subscribe(topic: String, qos: Int) {}
            override fun unsubscribe(topic: String) {}
            override fun publish(topic: String, payload: ByteArray, qos: Int, retain: Boolean) {
                if (!isConnected) throw RuntimeException("not connected")
                val decoded = RoborockCodec(localKey, prefixed = false).decode(payload)
                for (msg in decoded) {
                    val outer = Json.parseToJsonElement(msg.payload.decodeToString()).jsonObject
                    val innerRaw = outer["dps"]?.jsonObject?.get("101")?.jsonPrimitive?.content ?: continue
                    val inner = Json.parseToJsonElement(innerRaw).jsonObject
                    val sec = inner["security"]?.jsonObject
                    val rpc = CapturedRpc(
                        id = inner["id"]!!.jsonPrimitive.int,
                        method = inner["method"]!!.jsonPrimitive.content,
                        endpoint = sec?.get("endpoint")?.jsonPrimitive?.content,
                        nonceHex = sec?.get("nonce")?.jsonPrimitive?.content,
                    )
                    published.trySend(rpc)
                    onPublish(rpc) { replyFrame -> onMessage(topics.subscribeTopic, replyFrame) }
                }
            }

            override fun close() {
                isConnected = false
            }

            fun drop() {
                isConnected = false
                onDisconnected()
            }
        }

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
            val conn = FakeConn(onMessage, onDisconnected)
            currentConn = conn
            onConnected()
            return conn
        }

        fun dropConnection() {
            currentConn?.drop()
        }
    }

    private fun encodeMapReply(rpc: CapturedRpc, bodyText: String): ByteArray {
        val endpoint = requireNotNull(rpc.endpoint)
        val nonce = requireNotNull(rpc.nonceHex).fromHex()
        val gzipped = gzipForTest(bodyText.encodeToByteArray())
        val encrypted = Aes128.encryptCbc(gzipped, nonce, ByteArray(16))
        val header = ByteArray(24)
        endpoint.encodeToByteArray().copyInto(header, 0, endIndex = minOf(8, endpoint.length))
        header[16] = (rpc.id and 0xff).toByte()
        header[17] = ((rpc.id ushr 8) and 0xff).toByte()
        return RoborockCodec(localKey, prefixed = false).encode(
            RoborockMessage(
                protocol = RoborockProtocol.MAP_RESPONSE,
                payload = header + encrypted,
                seq = 1,
                random = 1,
                timestamp = 1_700_000_000,
            ),
        )
    }

    private fun encodeStatusReply(rpc: CapturedRpc, state: Int): ByteArray {
        val inner = """{"id":${rpc.id},"result":[{"state":$state,"battery":100,"in_cleaning":0}]}"""
        val outer = """{"t":1700000000,"dps":{"102":${JsonPrimitive(inner)}}}"""
        return RoborockCodec(localKey, prefixed = false).encode(
            RoborockMessage(
                protocol = RoborockProtocol.RPC_RESPONSE,
                payload = outer.encodeToByteArray(),
                seq = 1,
                random = 1,
                timestamp = 1_700_000_000,
            ),
        )
    }

    private suspend fun Channel<CapturedRpc>.awaitMethod(method: String): CapturedRpc {
        while (true) {
            val rpc = receive()
            if (rpc.method == method) return rpc
        }
    }

    private suspend fun withAttachedRepo(
        initialBackoffMs: Long = 150L,
        pollIntervalMs: Long = 5_000L,
        onPublish: (CapturedRpc, sendReply: (ByteArray) -> Unit) -> Unit,
        block: suspend (ControllableTransport, MqttClient, VacuumRepository) -> Unit,
    ) = withContext(Dispatchers.Default) {
        val transport = ControllableTransport(onPublish)
        val client = MqttClient(transport, initialBackoffMs = initialBackoffMs)
        val repo = VacuumRepository(
            duid = "duid",
            localKey = localKey,
            rriotKeyProvider = { rriotKey },
            mqttClient = client,
            topicsProvider = { topics },
            nowEpochSeconds = { 1_700_000_000 },
            pollIntervalMs = pollIntervalMs,
        )
        try {
            client.start(creds, clientId = "test")
            client.connected.first { it }
            repo.attach()
            block(transport, client, repo)
        } finally {
            repo.detach()
            client.disconnect()
        }
    }

    private class Counter(@Volatile var value: Int = 0) {
        fun incrementAndGet(): Int = ++value
    }

    @Test
    fun mqttDisconnectFailsInFlightMapAndRpcImmediately() = runTest {
        withContext(Dispatchers.Default) {
            val transport = ControllableTransport()
            val client = MqttClient(transport, initialBackoffMs = 5_000L)
            val session = VacuumSession(
                localKey = localKey,
                mqtt = client,
                topicsProvider = { topics },
                nowEpochSeconds = { 1_700_000_000 },
            )
            try {
                client.start(creds, clientId = "test")
                client.connected.first { it }
                session.start()

                val mapDeferred = async {
                    assertFailsWith<MqttClientException> {
                        session.fetchMap(createSecurityData(rriotKey), timeoutMs = 60_000L)
                    }
                }
                val rpcDeferred = async {
                    assertFailsWith<MqttClientException> {
                        session.sendCommand("get_status", timeoutMs = 30_000L)
                    }
                }

                withTimeout(2_000L) {
                    val seen = mutableSetOf<String>()
                    while (seen.size < 2) seen += transport.published.receive().method
                }

                transport.dropConnection()

                withTimeout(2_000L) {
                    mapDeferred.await()
                    rpcDeferred.await()
                }
            } finally {
                session.close()
                client.disconnect()
            }
        }
    }

    @Test
    fun refreshMapNowCancelsStuckPollFetchAndReturnsFreshMap() = runTest {
        val mapRequests = Counter()
        withAttachedRepo(
            onPublish = { rpc, sendReply ->
                when (rpc.method) {
                    "get_status" -> sendReply(encodeStatusReply(rpc, state = VacuumStateCodes.CHARGING))
                    "get_map_v1" -> if (mapRequests.incrementAndGet() >= 2) {
                        sendReply(encodeMapReply(rpc, "fresh-map-2"))
                    }
                }
            },
        ) { transport, _, repo ->
            withTimeout(2_000L) { transport.published.awaitMethod("get_map_v1") }

            val response = withTimeout(3_000L) { repo.refreshMapNow(timeoutMs = 5_000L) }
            assertEquals("fresh-map-2", response.data.decodeToString())
            assertTrue(mapRequests.value >= 2)
        }
    }

    @Test
    fun requestImmediateRefreshWakesIdleMapPollOutOfSixtySecondWait() = runTest {
        val mapRequests = Counter()
        withAttachedRepo(
            onPublish = { rpc, sendReply ->
                when (rpc.method) {
                    "get_status" -> sendReply(encodeStatusReply(rpc, state = VacuumStateCodes.CHARGING))
                    "get_map_v1" -> sendReply(encodeMapReply(rpc, "map-${mapRequests.incrementAndGet()}"))
                }
            },
        ) { _, _, repo ->
            withTimeout(2_000L) { repo.mapBytes.first { it?.decodeToString() == "map-1" } }

            repo.requestImmediateRefresh()

            withTimeout(3_000L) { repo.mapBytes.first { it?.decodeToString() == "map-2" } }
        }
    }

    @Test
    fun mqttReconnectWakesIdleMapPollImmediately() = runTest {
        val mapRequests = Counter()
        withAttachedRepo(
            initialBackoffMs = 150L,
            onPublish = { rpc, sendReply ->
                when (rpc.method) {
                    "get_status" -> sendReply(encodeStatusReply(rpc, state = VacuumStateCodes.CHARGING))
                    "get_map_v1" -> sendReply(encodeMapReply(rpc, "map-${mapRequests.incrementAndGet()}"))
                }
            },
        ) { transport, client, repo ->
            withTimeout(2_000L) { repo.mapBytes.first { it?.decodeToString() == "map-1" } }

            transport.dropConnection()
            withTimeout(2_000L) { client.connected.first { !it } }
            withTimeout(2_000L) { client.connected.first { it } }

            withTimeout(3_000L) { repo.mapBytes.first { it?.decodeToString() == "map-2" } }
        }
    }

    @Test
    fun idleToActiveStateTransitionWakesIdleMapPollImmediately() = runTest {
        val mapRequests = Counter()
        val robotState = Counter(VacuumStateCodes.CHARGING)
        withAttachedRepo(
            pollIntervalMs = 200L,
            onPublish = { rpc, sendReply ->
                when (rpc.method) {
                    "get_status" -> sendReply(encodeStatusReply(rpc, state = robotState.value))
                    "get_map_v1" -> sendReply(encodeMapReply(rpc, "map-${mapRequests.incrementAndGet()}"))
                }
            },
        ) { _, _, repo ->
            withTimeout(2_000L) { repo.mapBytes.first { it?.decodeToString() == "map-1" } }
            withTimeout(2_000L) { repo.status.first { it.state == VacuumStateCodes.CHARGING } }

            robotState.value = VacuumStateCodes.CLEANING
            withTimeout(2_000L) { repo.status.first { it.state == VacuumStateCodes.CLEANING } }
            withTimeout(3_000L) { repo.mapBytes.first { it?.decodeToString() == "map-2" } }
        }
    }

    @Test
    fun timedOutFetchMapRecordsFailureStatus() = runTest {
        withAttachedRepo(
            onPublish = { rpc, sendReply ->
                if (rpc.method == "get_status") sendReply(encodeStatusReply(rpc, state = VacuumStateCodes.CHARGING))
            },
        ) { transport, _, repo ->
            withTimeout(2_000L) { transport.published.awaitMethod("get_map_v1") }
            assertFailsWith<TimeoutCancellationException> {
                repo.refreshMapNow(timeoutMs = 100L)
            }
            assertTrue(repo.mapStatus.value.startsWith("failed: TimeoutCancellationException"))
        }
    }
}
