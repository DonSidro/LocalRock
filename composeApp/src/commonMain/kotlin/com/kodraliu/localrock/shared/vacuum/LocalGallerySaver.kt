package com.kodraliu.localrock.shared.vacuum

/** Saves raw JPEG/PNG photo bytes from the robot (patrol/pet or obstacle photos) to the device gallery. */
expect object LocalGallerySaver {
    val isSupported: Boolean
    suspend fun savePhoto(prefix: String, bytes: ByteArray): String
}
