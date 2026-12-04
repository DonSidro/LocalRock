package com.kodraliu.localrock.shared.vacuum.camera

/** Optional platform-backed biometric/Keystore storage for a robot's camera PIN/pattern. */
expect object CameraPinVault {
    val isSupported: Boolean
    fun hasSavedPin(duid: String): Boolean
    suspend fun savePin(duid: String, pin: String): Boolean
    suspend fun unlockPin(duid: String): String?
    fun clearPin(duid: String)
}
