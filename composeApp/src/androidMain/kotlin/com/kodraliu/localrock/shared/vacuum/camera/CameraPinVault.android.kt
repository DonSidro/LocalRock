package com.kodraliu.localrock.shared.vacuum.camera

import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.kodraliu.localrock.shared.protocol.appContextOrNull
import kotlinx.coroutines.suspendCancellableCoroutine
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlin.coroutines.resume

actual object CameraPinVault {
    private const val PREFS_NAME = "localrock_camera_pin_vault"
    private const val KEY_ALIAS = "localrock_camera_pin_aes_key"
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private val mainHandler = Handler(Looper.getMainLooper())

    actual val isSupported: Boolean
        get() {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            val ctx = appContextOrNull() ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val bm = ctx.getSystemService(BiometricManager::class.java) ?: return false
                val allowed = BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
                return bm.canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS
            }
            return true
        }

    actual fun hasSavedPin(duid: String): Boolean {
        val ctx = appContextOrNull() ?: return false
        return ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .contains(prefKey(duid))
    }

    actual suspend fun savePin(duid: String, pin: String): Boolean {
        if (!isSupported || pin.isBlank()) return false
        val ctx = appContextOrNull() ?: return false
        return runCatching {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val encrypted = cipher.doFinal(pin.toByteArray(Charsets.UTF_8))
            val encoded = Base64.encodeToString(iv, Base64.NO_WRAP) + ":" +
                Base64.encodeToString(encrypted, Base64.NO_WRAP)
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(prefKey(duid), encoded)
                .apply()
            true
        }.getOrDefault(false)
    }

    actual suspend fun unlockPin(duid: String): String? {
        if (!isSupported) return null
        val ctx = appContextOrNull() ?: return null
        val stored = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(prefKey(duid), null) ?: return null
        val authed = promptBiometric(
            ctx = ctx,
            title = "Unlock camera PIN",
            subtitle = "Authenticate to open live camera view",
        )
        if (!authed) return null
        return runCatching {
            val parts = stored.split(":", limit = 2)
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val encrypted = Base64.decode(parts[1], Base64.NO_WRAP)
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrNull()
    }

    actual fun clearPin(duid: String) {
        val ctx = appContextOrNull() ?: return
        ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(prefKey(duid))
            .apply()
    }

    private fun prefKey(duid: String): String = "pin_$duid"

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (ks.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    private suspend fun promptBiometric(
        ctx: Context,
        title: String,
        subtitle: String,
    ): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return suspendCancellableCoroutine { cont ->
            val signal = CancellationSignal()
            cont.invokeOnCancellation { signal.cancel() }
            mainHandler.post {
                try {
                    val builder = BiometricPrompt.Builder(ctx)
                        .setTitle(title)
                        .setSubtitle(subtitle)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        builder.setAllowedAuthenticators(
                            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                BiometricManager.Authenticators.DEVICE_CREDENTIAL
                        )
                    } else {
                        builder.setNegativeButton("Cancel", ctx.mainExecutor) { _, _ ->
                            if (cont.isActive) cont.resume(false)
                        }
                    }
                    builder.build().authenticate(
                        signal,
                        ctx.mainExecutor,
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                if (cont.isActive) cont.resume(true)
                            }
                            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                                if (cont.isActive) cont.resume(false)
                            }
                        },
                    )
                } catch (_: Throwable) {
                    if (cont.isActive) cont.resume(false)
                }
            }
        }
    }
}
