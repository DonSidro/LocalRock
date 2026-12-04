package com.kodraliu.localrock.shared.webrtc

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.Rect
import android.graphics.YuvImage
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.webrtc.VideoFrame
import org.webrtc.VideoSink
import org.webrtc.VideoTrack
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

internal object AndroidSnapshotCapture {
    suspend fun capture(ctx: Context, track: VideoTrack): String {
        val frameDeferred = CompletableDeferred<ByteArray>()
        val captured = AtomicBoolean(false)
        val sink = object : VideoSink {
            override fun onFrame(frame: VideoFrame) {
                if (!captured.compareAndSet(false, true)) return
                try {
                    val jpeg = videoFrameToJpeg(frame)
                    frameDeferred.complete(jpeg)
                } catch (t: Throwable) {
                    frameDeferred.completeExceptionally(t)
                }
            }
        }
        track.addSink(sink)
        val jpegBytes = try {
            withTimeout(5_000L) { frameDeferred.await() }
        } finally {
            runCatching { track.removeSink(sink) }
        }
        return withContext(Dispatchers.IO) {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val name = "LocalRock_$stamp.jpg"
            saveImageToGallery(ctx, name, jpegBytes)
            "Saved snapshot to Pictures/LocalRock"
        }
    }

    private fun videoFrameToJpeg(frame: VideoFrame): ByteArray {
        val i420 = frame.buffer.toI420()
            ?: throw RuntimeException("Could not convert video frame to I420")
        try {
            val w = i420.width
            val h = i420.height
            val nv21 = i420ToNv21(i420, w, h)
            val rawOut = ByteArrayOutputStream()
            YuvImage(nv21, ImageFormat.NV21, w, h, null)
                .compressToJpeg(Rect(0, 0, w, h), 92, rawOut)
            val rawBytes = rawOut.toByteArray()
            val rot = frame.rotation
            if (rot == 0) return rawBytes
            val bmp = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return rawBytes
            val matrix = Matrix().apply { postRotate(rot.toFloat()) }
            val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
            bmp.recycle()
            val out = ByteArrayOutputStream()
            rotated.compress(Bitmap.CompressFormat.JPEG, 92, out)
            rotated.recycle()
            return out.toByteArray()
        } finally {
            i420.release()
        }
    }

    private fun i420ToNv21(i420: VideoFrame.I420Buffer, w: Int, h: Int): ByteArray {
        val out = ByteArray(w * h * 3 / 2)
        val yBuf = i420.dataY
        val uBuf = i420.dataU
        val vBuf = i420.dataV
        val yStride = i420.strideY
        val uStride = i420.strideU
        val vStride = i420.strideV

        var dst = 0
        for (row in 0 until h) {
            val rowStart = row * yStride
            for (col in 0 until w) {
                out[dst++] = yBuf.get(rowStart + col)
            }
        }
        val chromaH = h / 2
        val chromaW = w / 2
        for (row in 0 until chromaH) {
            val uRow = row * uStride
            val vRow = row * vStride
            for (col in 0 until chromaW) {
                out[dst++] = vBuf.get(vRow + col)
                out[dst++] = uBuf.get(uRow + col)
            }
        }
        return out
    }

    private fun saveImageToGallery(ctx: Context, fileName: String, bytes: ByteArray) {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LocalRock")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw RuntimeException("Could not create MediaStore image entry")
        try {
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: throw RuntimeException("Could not open image output stream")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }
}

internal class AndroidVideoRecorder(
    private val ctx: Context,
    private val track: VideoTrack,
) : VideoSink {
    private val executor = Executors.newSingleThreadExecutor()
    private val stopped = AtomicBoolean(false)
    private var codec: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var videoTrackIndex: Int = -1
    private var muxerStarted: Boolean = false
    private var startNs: Long = 0L
    private var frameCount: Int = 0
    private var width: Int = 0
    private var height: Int = 0
    private var useSemiPlanar: Boolean = true
    private val tempFile: File = File(ctx.cacheDir, "localrock_rec_${System.currentTimeMillis()}.mp4")
    private val bufferInfo = MediaCodec.BufferInfo()

    fun start() {
        track.addSink(this)
    }

    override fun onFrame(frame: VideoFrame) {
        if (stopped.get()) return
        frame.retain()
        executor.execute {
            try {
                if (stopped.get()) return@execute
                encodeFrame(frame)
            } catch (_: Throwable) {
                // Keep live video uninterrupted if an individual frame fails to encode.
            } finally {
                frame.release()
            }
        }
    }

    private fun encodeFrame(frame: VideoFrame) {
        val i420 = frame.buffer.toI420() ?: return
        try {
            val w = i420.width and 0xFFFE
            val h = i420.height and 0xFFFE
            if (w <= 0 || h <= 0) return
            if (codec == null) {
                initEncoder(w, h, frame.rotation)
            }
            val enc = codec ?: return
            if (w != width || h != height) return

            val inIndex = enc.dequeueInputBuffer(10_000L)
            if (inIndex >= 0) {
                val inBuf = enc.getInputBuffer(inIndex)
                if (inBuf != null) {
                    inBuf.clear()
                    val size = writeI420ToEncoderBuffer(i420, w, h, inBuf, useSemiPlanar)
                    val nowNs = System.nanoTime()
                    if (startNs == 0L) startNs = nowNs
                    val ptsUs = (nowNs - startNs) / 1_000L
                    enc.queueInputBuffer(inIndex, 0, size, ptsUs, 0)
                    frameCount++
                }
            }
            drainEncoder(enc, endOfStream = false)
        } finally {
            i420.release()
        }
    }

    private fun initEncoder(w: Int, h: Int, rotation: Int) {
        width = w
        height = h
        val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, w, h).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar)
            setInteger(MediaFormat.KEY_BIT_RATE, (w * h * 4).coerceIn(1_500_000, 6_000_000))
            setInteger(MediaFormat.KEY_FRAME_RATE, 20)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
        }
        val enc = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        try {
            enc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            useSemiPlanar = true
        } catch (_: Throwable) {
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar)
            enc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            useSemiPlanar = false
        }
        enc.start()
        val m = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        if (rotation != 0) m.setOrientationHint(((rotation % 360) + 360) % 360)
        codec = enc
        muxer = m
    }

    private fun writeI420ToEncoderBuffer(
        i420: VideoFrame.I420Buffer,
        w: Int,
        h: Int,
        dst: ByteBuffer,
        semiPlanar: Boolean,
    ): Int {
        val yBuf = i420.dataY
        val uBuf = i420.dataU
        val vBuf = i420.dataV
        val yStride = i420.strideY
        val uStride = i420.strideU
        val vStride = i420.strideV

        val rowBytes = ByteArray(w)
        for (row in 0 until h) {
            yBuf.position(row * yStride)
            yBuf.get(rowBytes, 0, w)
            dst.put(rowBytes)
        }
        val chromaH = h / 2
        val chromaW = w / 2
        if (semiPlanar) {
            // NV12: interleaved U, V
            for (row in 0 until chromaH) {
                val uRow = row * uStride
                val vRow = row * vStride
                for (col in 0 until chromaW) {
                    dst.put(uBuf.get(uRow + col))
                    dst.put(vBuf.get(vRow + col))
                }
            }
        } else {
            val cRow = ByteArray(chromaW)
            for (row in 0 until chromaH) {
                uBuf.position(row * uStride)
                uBuf.get(cRow, 0, chromaW)
                dst.put(cRow)
            }
            for (row in 0 until chromaH) {
                vBuf.position(row * vStride)
                vBuf.get(cRow, 0, chromaW)
                dst.put(cRow)
            }
        }
        return w * h * 3 / 2
    }

    private fun drainEncoder(enc: MediaCodec, endOfStream: Boolean) {
        if (endOfStream) {
            val inIndex = enc.dequeueInputBuffer(10_000L)
            if (inIndex >= 0) {
                enc.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
        }
        val timeoutUs = if (endOfStream) 10_000L else 0L
        while (true) {
            val outIndex = enc.dequeueOutputBuffer(bufferInfo, timeoutUs)
            when {
                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> break
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val m = muxer
                    if (m != null && !muxerStarted) {
                        videoTrackIndex = m.addTrack(enc.outputFormat)
                        m.start()
                        muxerStarted = true
                    }
                }
                outIndex >= 0 -> {
                    val outBuf = enc.getOutputBuffer(outIndex)
                    if (outBuf != null && bufferInfo.size > 0 &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 &&
                        muxerStarted
                    ) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        muxer?.writeSampleData(videoTrackIndex, outBuf, bufferInfo)
                    }
                    enc.releaseOutputBuffer(outIndex, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
                }
            }
        }
    }

    suspend fun stopAndSave(): String? {
        if (!stopped.compareAndSet(false, true)) return null
        runCatching { track.removeSink(this) }
        return withContext(Dispatchers.IO) {
            val done = CompletableDeferred<Boolean>()
            executor.execute {
                try {
                    codec?.let { enc ->
                        runCatching { drainEncoder(enc, endOfStream = true) }
                        runCatching { enc.stop() }
                        runCatching { enc.release() }
                    }
                    codec = null
                    muxer?.let { m ->
                        if (muxerStarted) runCatching { m.stop() }
                        runCatching { m.release() }
                    }
                    muxer = null
                    done.complete(muxerStarted && frameCount > 0 && tempFile.exists() && tempFile.length() > 0L)
                } catch (_: Throwable) {
                    done.complete(false)
                }
            }
            val ok = done.await()
            executor.shutdown()
            if (!ok) {
                runCatching { tempFile.delete() }
                return@withContext null
            }
            try {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val name = "LocalRock_$stamp.mp4"
                saveVideoToGallery(ctx, name, tempFile)
                "Saved recording to Movies/LocalRock"
            } finally {
                runCatching { tempFile.delete() }
            }
        }
    }

    fun abort() {
        if (!stopped.compareAndSet(false, true)) return
        runCatching { track.removeSink(this) }
        executor.execute {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            codec = null
            runCatching { if (muxerStarted) muxer?.stop() }
            runCatching { muxer?.release() }
            muxer = null
            runCatching { tempFile.delete() }
        }
        executor.shutdown()
    }

    private fun saveVideoToGallery(ctx: Context, fileName: String, source: File) {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/LocalRock")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw RuntimeException("Could not create MediaStore video entry")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(source).use { inp -> inp.copyTo(out) }
            } ?: throw RuntimeException("Could not open video output stream")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val done = ContentValues().apply { put(MediaStore.Video.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            }
        } catch (t: Throwable) {
            runCatching { resolver.delete(uri, null, null) }
            throw t
        }
    }
}
