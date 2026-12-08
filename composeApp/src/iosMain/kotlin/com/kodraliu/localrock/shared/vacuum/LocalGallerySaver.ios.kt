package com.kodraliu.localrock.shared.vacuum

actual object LocalGallerySaver {
    actual val isSupported: Boolean = false
    actual suspend fun savePhoto(prefix: String, bytes: ByteArray): String =
        error("Saving photos is unavailable on this platform")
}
