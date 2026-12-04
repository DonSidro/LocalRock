package com.kodraliu.localrock.shared.vacuum.camera

actual object CameraPinVault {
    actual val isSupported: Boolean = false
    actual fun hasSavedPin(duid: String): Boolean = false
    actual suspend fun savePin(duid: String, pin: String): Boolean = false
    actual suspend fun unlockPin(duid: String): String? = null
    actual fun clearPin(duid: String) {}
}
