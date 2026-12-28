package com.kodraliu.localrock.shared.webrtc

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFailsWith

class YuvConversionTest {

    @Test
    fun converts_strided_i420_to_nv12_with_uv_plane_order_and_ignores_stride_padding() {
        // 4x4 frame: Y is 4x4 with stride 7 (3 pad bytes/row), U is 2x2 with stride 5, V is 2x2 with stride 4.
        val width = 4
        val height = 4
        val yStride = 7
        val uStride = 5
        val vStride = 4

        val yPlane = ByteArray(height * yStride) { 0x7E }
        val uPlane = ByteArray((height / 2) * uStride) { 0x7D }
        val vPlane = ByteArray((height / 2) * vStride) { 0x7C }

        val expectedY = ByteArray(width * height)
        for (r in 0 until height) {
            for (c in 0 until width) {
                val v = (10 + r * width + c).toByte()
                yPlane[r * yStride + c] = v
                expectedY[r * width + c] = v
            }
        }
        // Distinct values for U (0x41..0x44) and V (0x61..0x64) so swapped planes or off-by-one strides fail immediately.
        val uVals = byteArrayOf(0x41, 0x42, 0x43, 0x44)
        val vVals = byteArrayOf(0x61, 0x62, 0x63, 0x64)
        for (r in 0 until 2) {
            for (c in 0 until 2) {
                uPlane[r * uStride + c] = uVals[r * 2 + c]
                vPlane[r * vStride + c] = vVals[r * 2 + c]
            }
        }

        val nv12 = convertI420Planes(
            width = width,
            height = height,
            yStride = yStride,
            uStride = uStride,
            vStride = vStride,
            yAt = { yPlane[it] },
            uAt = { uPlane[it] },
            vAt = { vPlane[it] },
            format = Yuv420OutputFormat.NV12,
        )
        assertContentEquals(
            expectedY + byteArrayOf(0x41, 0x61, 0x42, 0x62, 0x43, 0x63, 0x44, 0x64),
            nv12,
        )

        val nv21 = convertI420Planes(
            width = width,
            height = height,
            yStride = yStride,
            uStride = uStride,
            vStride = vStride,
            yAt = { yPlane[it] },
            uAt = { uPlane[it] },
            vAt = { vPlane[it] },
            format = Yuv420OutputFormat.NV21,
        )
        assertContentEquals(
            expectedY + byteArrayOf(0x61, 0x41, 0x62, 0x42, 0x63, 0x43, 0x64, 0x44),
            nv21,
        )

        val planar = convertI420Planes(
            width = width,
            height = height,
            yStride = yStride,
            uStride = uStride,
            vStride = vStride,
            yAt = { yPlane[it] },
            uAt = { uPlane[it] },
            vAt = { vPlane[it] },
            format = Yuv420OutputFormat.I420_PLANAR,
        )
        assertContentEquals(
            expectedY + uVals + vVals,
            planar,
        )
    }

    @Test
    fun rejects_odd_dimensions_or_too_small_strides() {
        val buf = ByteArray(64)
        assertFailsWith<IllegalArgumentException> {
            convertI420Planes(3, 4, 4, 2, 2, { buf[it] }, { buf[it] }, { buf[it] }, Yuv420OutputFormat.NV12)
        }
        assertFailsWith<IllegalArgumentException> {
            convertI420Planes(4, 3, 4, 2, 2, { buf[it] }, { buf[it] }, { buf[it] }, Yuv420OutputFormat.NV21)
        }
        assertFailsWith<IllegalArgumentException> {
            convertI420Planes(4, 4, 3, 2, 2, { buf[it] }, { buf[it] }, { buf[it] }, Yuv420OutputFormat.NV12)
        }
        assertFailsWith<IllegalArgumentException> {
            convertI420Planes(4, 4, 4, 1, 2, { buf[it] }, { buf[it] }, { buf[it] }, Yuv420OutputFormat.NV12)
        }
    }
}
