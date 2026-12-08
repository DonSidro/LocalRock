package com.kodraliu.localrock.shared.vacuum

import android.content.ContentValues
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.kodraliu.localrock.shared.protocol.appContextOrNull
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

actual object LocalGallerySaver {
    // Scoped MediaStore writes without WRITE_EXTERNAL_STORAGE require Android 10 (API 29) or newer.
    actual val isSupported: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    @RequiresApi(Build.VERSION_CODES.Q)
    actual suspend fun savePhoto(prefix: String, bytes: ByteArray): String {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { "Saving photos requires Android 10 or newer" }
        val ctx = appContextOrNull() ?: throw RuntimeException("Android context not initialized")
        return withContext(Dispatchers.IO) {
            val isPng = bytes.size >= 4 &&
                bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
                bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
            val ext = if (isPng) "png" else "jpg"
            val mime = if (isPng) "image/png" else "image/jpeg"
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val safePrefix = prefix.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { "photo" }
            val fileName = "LocalRock_${safePrefix}_$stamp.$ext"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/LocalRock")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val resolver = ctx.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw RuntimeException("Could not create MediaStore image entry")
            try {
                resolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: throw RuntimeException("Could not open image output stream")
                val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                resolver.update(uri, done, null, null)
            } catch (t: Throwable) {
                runCatching { resolver.delete(uri, null, null) }
                throw t
            }
            "Saved to Pictures/LocalRock"
        }
    }
}
