package com.kodraliu.localrock.shared.webrtc

internal enum class Yuv420OutputFormat {
    /** Y plane followed by interleaved U, V (Android MediaCodec COLOR_FormatYUV420SemiPlanar). */
    NV12,
    /** Y plane followed by interleaved V, U (Android YuvImage ImageFormat.NV21). */
    NV21,
    /** Tightly packed Y plane, then U plane, then V plane (COLOR_FormatYUV420Planar). */
    I420_PLANAR,
}

/**
 * Converts a strided I420 frame ([width] and [height] must be positive and even) into a tightly packed
 * 4:2:0 buffer (`width * height * 3 / 2` bytes) in [format], writing into [out] and returning it.
 */
internal fun convertI420Planes(
    width: Int,
    height: Int,
    yStride: Int,
    uStride: Int,
    vStride: Int,
    yAt: (Int) -> Byte,
    uAt: (Int) -> Byte,
    vAt: (Int) -> Byte,
    format: Yuv420OutputFormat,
    out: ByteArray = ByteArray(width * height * 3 / 2),
): ByteArray {
    require(width > 0 && height > 0 && width % 2 == 0 && height % 2 == 0) {
        "I420 conversion requires positive even dimensions, got ${width}x$height"
    }
    val chromaW = width / 2
    val chromaH = height / 2
    require(yStride >= width && uStride >= chromaW && vStride >= chromaW) {
        "Invalid I420 strides ($yStride, $uStride, $vStride) for ${width}x$height"
    }
    val requiredSize = width * height + 2 * chromaW * chromaH
    require(out.size >= requiredSize) {
        "Output buffer too small: ${out.size} < $requiredSize"
    }

    var dst = 0
    for (row in 0 until height) {
        val rowStart = row * yStride
        for (col in 0 until width) {
            out[dst++] = yAt(rowStart + col)
        }
    }

    when (format) {
        Yuv420OutputFormat.NV12 -> {
            for (row in 0 until chromaH) {
                val uRow = row * uStride
                val vRow = row * vStride
                for (col in 0 until chromaW) {
                    out[dst++] = uAt(uRow + col)
                    out[dst++] = vAt(vRow + col)
                }
            }
        }
        Yuv420OutputFormat.NV21 -> {
            for (row in 0 until chromaH) {
                val uRow = row * uStride
                val vRow = row * vStride
                for (col in 0 until chromaW) {
                    out[dst++] = vAt(vRow + col)
                    out[dst++] = uAt(uRow + col)
                }
            }
        }
        Yuv420OutputFormat.I420_PLANAR -> {
            for (row in 0 until chromaH) {
                val uRow = row * uStride
                for (col in 0 until chromaW) {
                    out[dst++] = uAt(uRow + col)
                }
            }
            for (row in 0 until chromaH) {
                val vRow = row * vStride
                for (col in 0 until chromaW) {
                    out[dst++] = vAt(vRow + col)
                }
            }
        }
    }
    return out
}
