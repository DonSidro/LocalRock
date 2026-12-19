package com.kodraliu.localrock.shared.vacuum

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import okio.use

class PatrolPhotoTest {
    private val key = JsonObject(mapOf("e" to JsonPrimitive("10001"), "n" to JsonPrimitive("abcd")))
    private val security = SecurityData(endpoint = "uRSrWara", nonce = ByteArray(16))

    private fun le(v: Int, n: Int) = ByteArray(n) { (v shr (8 * it)).toByte() }

    private fun record(x: Int, y: Int, w: Int, h: Int, angle: Int, png: ByteArray) =
        le(16, 2) + le(x, 2) + le(y, 2) + le(w, 2) + le(h, 2) + le(angle, 2) + le(png.size, 4) + png

    @Test
    fun thumbnailRequestCarriesTaskPointAndTypeOne() {
        val p = getPatrolPhotoParams(key, security, taskId = 1794607499, x = 29950, y = 25150)
        assertEquals(1794607499L, p["task_id"]!!.jsonPrimitive.content.toLong())
        assertEquals(29950, p["x"]!!.jsonPrimitive.int)
        assertEquals(25150, p["y"]!!.jsonPrimitive.int)
        assertEquals(1, p["type"]!!.jsonPrimitive.int)
        assertEquals("uRSrWara", p["endpoint"]!!.jsonPrimitive.content)
        assertEquals(0, p["security"]!!.jsonObject["cipher_suite"]!!.jsonPrimitive.int)
        assertFalse("photo_id" in p)
    }

    @Test
    fun photoIdIsPaddedWithNulsToThirtyTwoLikeTheOfficialApp() {
        val p = getPatrolPhotoParams(key, security, 1794607499, 29950, 25150, photoId = "P.1794607499.0.2", type = PATROL_TYPE_ORIGINAL)
        val id = p["photo_id"]!!.jsonPrimitive.content
        assertEquals(32, id.length)
        assertEquals("P.1794607499.0.2", id.trimEnd(Char(0)))
        assertEquals(0, p["type"]!!.jsonPrimitive.int)
    }

    @Test
    fun zeroCoordinatesAndTaskAreLeftOut() {
        val origin = getPatrolPhotoParams(key, security, taskId = 0, x = 0, y = 0)
        assertFalse("task_id" in origin)
        assertFalse("x" in origin)
        assertFalse("y" in origin)

        val xZeroOnly = getPatrolPhotoParams(key, security, taskId = 0, x = 0, y = 36050)
        assertFalse("task_id" in xZeroOnly)
        assertEquals(0, xZeroOnly["x"]!!.jsonPrimitive.int)
        assertEquals(36050, xZeroOnly["y"]!!.jsonPrimitive.int)
    }

    @Test
    fun thumbnailsAreReadFromRecordsAfterTheTwelveByteLead() {
        val a = byteArrayOf(1, 2, 3)
        val b = byteArrayOf(9, 8, 7, 6, 5)
        val data = ByteArray(12) + record(29950, 25150, 320, 240, 90, a) + record(29950, 25150, 640, 480, 270, b)
        val thumbs = parsePatrolThumbnails(data)
        assertEquals(2, thumbs.size)
        assertEquals(listOf(29950, 25150, 320, 240, 90), thumbs[0].let { listOf(it.x, it.y, it.width, it.height, it.angle) })
        assertTrue(thumbs[0].image.contentEquals(a))
        assertTrue(thumbs[1].image.contentEquals(b))
        assertEquals(270, thumbs[1].angle)
    }

    @Test
    fun emptyPayloadHasNoThumbnailsAndATruncatedRecordIsRejected() {
        assertEquals(emptyList(), parsePatrolThumbnails(ByteArray(12)).map { it.x })
        val data = ByteArray(12) + record(1, 2, 3, 4, 5, ByteArray(10))
        assertFailsWith<com.kodraliu.localrock.shared.protocol.RoborockProtocolException> {
            parsePatrolThumbnails(data.copyOfRange(0, data.size - 4))
        }
    }

    // A JPEG start and end marker around a few bytes, the shape the a328 sends (#159).
    private fun jpeg(vararg body: Int) =
        byteArrayOf(0xff.toByte(), 0xd8.toByte(), 0xff.toByte()) + body.map { it.toByte() }.toByteArray() +
            byteArrayOf(0xff.toByte(), 0xd9.toByte())

    @Test
    fun uncompressedJpegRecordsArePassedThroughAndRead() {
        // The a328 sends cipher_suite 0 thumbnails without gzip: four 192 x 144 JPEGs per cruise point.
        val images = listOf(jpeg(1), jpeg(2, 3), jpeg(4, 5, 6), jpeg(7))
        val data = ByteArray(12) + images.map { record(26000, 25600, 192, 144, 0, it) }.reduce { a, b -> a + b }
        val thumbs = parsePatrolThumbnails(unpackPlainPatrolPayload(data))
        assertEquals(4, thumbs.size)
        images.zip(thumbs).forEach { (expected, thumb) ->
            assertTrue(thumb.image.contentEquals(expected))
            assertEquals(192, thumb.width)
            assertEquals(144, thumb.height)
        }
    }

    @Test
    fun gzippedRecordsAreStillUnzipped() {
        val data = ByteArray(12) + record(1, 2, 320, 240, 90, byteArrayOf(1, 2, 3))
        val zipped = gzip(data)
        assertTrue(unpackPlainPatrolPayload(zipped).contentEquals(data))
    }

    @Test
    fun aBodyThatIsNeitherGzipNorRecordsIsRefused() {
        assertFailsWith<PatrolPhotoException> { unpackPlainPatrolPayload(ByteArray(40) { 0x55 }) }
        assertFailsWith<PatrolPhotoException> { unpackPlainPatrolPayload(ByteArray(12)) }
        val truncated = (ByteArray(12) + record(1, 2, 3, 4, 5, jpeg(1, 2, 3))).let { it.copyOfRange(0, it.size - 2) }
        assertFailsWith<PatrolPhotoException> { unpackPlainPatrolPayload(truncated) }
    }

    private fun gzip(data: ByteArray): ByteArray {
        val sink = okio.Buffer()
        okio.GzipSink(sink).use { it.write(okio.Buffer().write(data), data.size.toLong()) }
        return sink.readByteArray()
    }
}
