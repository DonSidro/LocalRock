package com.kodraliu.localrock.shared.vacuum

import com.kodraliu.localrock.shared.mqtt.MqttClient
import com.kodraliu.localrock.shared.mqtt.MqttCreds
import com.kodraliu.localrock.shared.mqtt.MqttNativeConnection
import com.kodraliu.localrock.shared.mqtt.MqttNativeTransport
import com.kodraliu.localrock.shared.mqtt.MqttTopics
import com.kodraliu.localrock.shared.protocol.RoborockCodec
import com.kodraliu.localrock.shared.protocol.RoborockMessage
import com.kodraliu.localrock.shared.protocol.RoborockProtocol
import com.kodraliu.localrock.shared.protocol.RoborockProtocolException
import com.kodraliu.localrock.shared.protocol.V1Response
import com.kodraliu.localrock.shared.testing.gzipForTest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ObstaclePhotoTest {

    private val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 0xFF.toByte(), 0xD9.toByte())

    @Test
    fun a_photo_frame_gives_its_request_id_and_image() {
        val photoData = block(1, "meta".encodeToByteArray()) + block(3, jpeg)
        val blob = decodeBlobResponse(frame(requestId = 12345, gzipForTest(photoData)))!!
        assertEquals(12345, blob.requestId)
        assertContentEquals(photoData, blob.data)
        assertContentEquals(jpeg, imageFromPhotoData(blob.data))
    }

    @Test
    fun maps_and_rpc_replies_are_not_photo_frames() {
        // A map frame starts with the security endpoint, not "ROBOROCK".
        val map = RoborockMessage(RoborockProtocol.MAP_RESPONSE, "kG5Y4GcU".encodeToByteArray() + ByteArray(40), 1, 1, 1)
        assertNull(decodeBlobResponse(map))
        val rpc = frame(1, gzipForTest(block(3, jpeg))).copy(protocol = RoborockProtocol.RPC_RESPONSE)
        assertNull(decodeBlobResponse(rpc))
    }

    @Test
    fun a_cut_off_frame_or_payload_is_an_error() {
        val whole = frame(7, gzipForTest(block(3, jpeg)))
        assertFailsWith<RoborockProtocolException> { decodeBlobResponse(whole.copy(payload = whole.payload.copyOf(whole.payload.size - 3))) }
        assertFailsWith<RoborockProtocolException> { imageFromPhotoData(block(1, "meta".encodeToByteArray())) }
        assertFailsWith<RoborockProtocolException> { imageFromPhotoData(block(3, "not an image".encodeToByteArray())) }
        assertFailsWith<RoborockProtocolException> { imageFromPhotoData(block(3, jpeg).copyOf(10)) }
    }

    @Test
    fun get_photo_params_ask_for_the_full_frame_like_the_official_sheet() {
        val security = SecurityData(endpoint = "kG5Y4GcU", nonce = ByteArray(16) { it.toByte() })
        val key = JsonObject(mapOf("n" to JsonPrimitive("abc"), "e" to JsonPrimitive("010001")))
        assertEquals(
            Json.parseToJsonElement(
                """{"security":{"pub_key":{"n":"abc","e":"010001"},"cipher_suite":0},"endpoint":"kG5Y4GcU",""" +
                    """"nonce":"000102030405060708090a0b0c0d0e0f","data_filter":{"img_id":"002OP8DjMLKGBRnX","type":0}}""",
            ),
            getPhotoParams(key, security, "002OP8DjMLKGBRnX"),
        )
    }

    @Test
    fun the_box_block_gives_the_obstacle_rectangle() {
        val data = block(2, le16(310) + le16(260) + le16(420) + le16(390)) + block(3, jpeg)
        val photo = obstaclePhotoFromData(data)
        assertEquals(PhotoBox(310, 260, 420, 390), photo.box)
        assertContentEquals(jpeg, photo.image)
        assertNull(obstaclePhotoFromData(block(3, jpeg)).box)
    }

    @Test
    fun a_full_frame_starts_on_protocol_300_with_only_part_of_its_body() {
        // Measured on a Curv 2 Flow: 65176 of 82760 body bytes in the 300 frame, the rest in one headerless 301 frame.
        val body = ByteArray(100) { it.toByte() }
        val header = "ROBOROCK".encodeToByteArray() + le32(4242) + ByteArray(4) + le16(24) + ByteArray(2) + le32(body.size)
        val first = RoborockMessage(BLOB_FIRST_PART_PROTOCOL, header + body.copyOf(60), 1, 1, 1)
        val start = decodeBlobStart(first)!!
        assertEquals(4242, start.requestId)
        assertEquals(100, start.bodyLength)
        assertContentEquals(body.copyOf(60), start.body)
        assertNull(decodeBlobStart(RoborockMessage(RoborockProtocol.MAP_RESPONSE, body.copyOfRange(60, 100), 1, 1, 1)))
    }

    @Test
    fun require_blob_ack_rejects_get_data_failed_and_non_ok_answers() {
        val okArray = V1Response(id = 1, result = JsonArray(listOf(JsonPrimitive("ok"))), error = null)
        assertEquals(okArray, okArray.requireBlobAck("get_photo"))
        val okBare = V1Response(id = 2, result = JsonPrimitive("OK"), error = null)
        assertEquals(okBare, okBare.requireBlobAck("get_photo"))

        val evicted = V1Response(id = 3, result = JsonArray(listOf(JsonPrimitive("get data failed!!!"))), error = null)
        val unavailable = assertFailsWith<PhotoUnavailableException> { evicted.requireBlobAck("get_photo") }
        assertTrue(unavailable.message!!.contains("no longer stored"))

        val refused = V1Response(id = 4, result = JsonArray(listOf(JsonPrimitive("busy"))), error = null)
        assertFailsWith<PatrolPhotoException> { refused.requireBlobAck("get_photo") }

        val unknown = V1Response(id = 5, result = JsonArray(listOf(JsonPrimitive("unknown_method"))), error = null)
        assertFailsWith<RobotUnsupportedCommandException> { unknown.requireBlobAck("get_photo") }
    }

    @Test
    fun rethrow_if_scope_cancelled_lets_inner_timeout_surface_while_scope_is_active() = runTest {
        var surfaced: String? = null
        runCatching {
            withTimeout(5L) { delay(500L) }
        }.onFailure { err ->
            err.rethrowIfScopeCancelled()
            surfaced = patrolFailureMessage(err)
        }
        assertEquals("The robot didn't send the photo in time", surfaced)

        val entered = CompletableDeferred<Unit>()
        var swallowedOnCancel = false
        val job = launch {
            runCatching {
                entered.complete(Unit)
                delay(10_000L)
            }.onFailure { err ->
                err.rethrowIfScopeCancelled()
                swallowedOnCancel = true
            }
        }
        entered.await()
        job.cancel()
        job.join()
        assertEquals(false, swallowedOnCancel)
    }

    @Test
    fun fetch_photo_and_patrol_photo_fail_fast_when_robot_returns_get_data_failed() = runTest {
        val localKey = "0123456789abcdef"
        val codec = RoborockCodec(localKey, prefixed = false)
        val topics = MqttTopics(publishTopic = "rr/m/i/u/m/d", subscribeTopic = "rr/m/o/u/m/d")
        var deliver: ((String, ByteArray) -> Unit)? = null
        val transport = object : MqttNativeTransport {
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
                deliver = onMessage
                onConnected()
                return object : MqttNativeConnection {
                    override val isConnected: Boolean = true
                    override fun subscribe(topic: String, qos: Int) {}
                    override fun unsubscribe(topic: String) {}
                    override fun publish(topic: String, payload: ByteArray, qos: Int, retain: Boolean) {
                        val reqMsg = codec.decode(payload).single()
                        val outer = Json.parseToJsonElement(reqMsg.payload.decodeToString()).jsonObject
                        val innerStr = outer["dps"]!!.jsonObject["101"]!!.jsonPrimitive.content
                        val inner = Json.parseToJsonElement(innerStr).jsonObject
                        val id = inner["id"]!!.jsonPrimitive.int
                        val method = inner["method"]!!.jsonPrimitive.content
                        val replyInner = when (method) {
                            "get_random_pkey" -> """{"id":$id,"result":[{"pub_key":{"n":"abcd","e":"010001"}}]}"""
                            "get_photo", "get_patrol_photo" -> """{"id":$id,"result":["get data failed!!!"]}"""
                            else -> error("Unexpected method $method")
                        }
                        val escaped = replyInner.replace("\\", "\\\\").replace("\"", "\\\"")
                        val replyOuter = """{"t":1700000000,"dps":{"102":"$escaped"}}""".encodeToByteArray()
                        val frame = codec.encode(
                            RoborockMessage(
                                protocol = RoborockProtocol.RPC_RESPONSE,
                                payload = replyOuter,
                                seq = 1,
                                random = 1,
                                timestamp = 1700000000,
                            ),
                        )
                        deliver?.invoke(topics.subscribeTopic, frame)
                    }
                    override fun close() {}
                }
            }
        }
        val mqtt = MqttClient(transport)
        mqtt.start(MqttCreds("localhost", 8883, true, "u", "p"), clientId = "test")
        mqtt.connected.first { it }
        val session = VacuumSession(
            localKey = localKey,
            mqtt = mqtt,
            topicsProvider = { topics },
            nowEpochSeconds = { 1700000000 },
            scope = backgroundScope,
        )
        session.start()
        testScheduler.runCurrent()
        try {
            val security = SecurityData(endpoint = "TESTENDP", nonce = ByteArray(16) { 1 })
            assertFailsWith<PhotoUnavailableException> {
                session.fetchPhoto(security, "PHOTO_ID_0000001", timeoutMs = 15_000L)
            }
            assertFailsWith<PhotoUnavailableException> {
                session.fetchPatrolPhotoData(security, taskId = 1700000100L, x = 25000, y = 25000, timeoutMs = 20_000L)
            }
            // Virtual clock stays at 0 ms: neither call waited out the 15s / 20s blob timeout.
            assertEquals(0L, testScheduler.currentTime)
        } finally {
            session.close()
            mqtt.disconnect()
        }
    }

    private fun block(type: Int, payload: ByteArray): ByteArray =        le16(type) + le16(8) + le32(payload.size) + payload

    private fun frame(requestId: Int, gzipped: ByteArray): RoborockMessage {
        val header = "ROBOROCK".encodeToByteArray() + le32(requestId) + ByteArray(4) + le16(24) + ByteArray(2) + le32(gzipped.size)
        return RoborockMessage(RoborockProtocol.MAP_RESPONSE, header + gzipped, 1, 1, 1)
    }

    private fun le16(v: Int) = byteArrayOf(v.toByte(), (v shr 8).toByte())
    private fun le32(v: Int) = le16(v) + le16(v shr 16)
}
