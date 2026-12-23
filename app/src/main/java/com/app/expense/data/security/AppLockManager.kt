package com.app.expense.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.biometric.BiometricManager
import dagger.hilt.android.qualifiers.ApplicationContext
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pure Kotlin salted SHA-256 PIN hasher with constant-time verification (SPEC.md Section 2).
 */
object PinHasher {
    private val secureRandom = SecureRandom()

    fun generateSalt(lengthBytes: Int = 16): ByteArray =
        ByteArray(lengthBytes).also { secureRandom.nextBytes(it) }

    fun hashPin(pin: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(pin.toByteArray(StandardCharsets.UTF_8))
        return digest.digest()
    }

    fun verifyPin(pin: String, salt: ByteArray, expectedHash: ByteArray): Boolean {
        val actual = hashPin(pin, salt)
        return MessageDigest.isEqual(actual, expectedHash)
    }
}

/**
 * Hardware-backed Android Keystore (AES-256-GCM) PIN storage & Biometric capability checker.
 */
@Singleton
class AppLockManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun hasPinConfigured(): Boolean =
        prefs.contains(KEY_ENCRYPTED_PAYLOAD) && prefs.contains(KEY_IV)

    fun savePin(pin: String) {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hashPin(pin, salt)
        val combined = salt + hash // 16 bytes salt + 32 bytes SHA-256 hash = 48 bytes

        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(combined)

        prefs.edit()
            .putString(KEY_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
            .putString(KEY_ENCRYPTED_PAYLOAD, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val ivStr = prefs.getString(KEY_IV, null) ?: return false
        val encStr = prefs.getString(KEY_ENCRYPTED_PAYLOAD, null) ?: return false

        return try {
            val iv = Base64.decode(ivStr, Base64.NO_WRAP)
            val encrypted = Base64.decode(encStr, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            val combined = cipher.doFinal(encrypted)
            if (combined.size != 48) return false
            val salt = combined.copyOfRange(0, 16)
            val expectedHash = combined.copyOfRange(16, 48)
            PinHasher.verifyPin(pin, salt, expectedHash)
        } catch (_: Exception) {
            false
        }
    }

    fun clearPin() {
        prefs.edit()
            .remove(KEY_IV)
            .remove(KEY_ENCRYPTED_PAYLOAD)
            .apply()
    }

    fun canUseBiometrics(): Boolean {
        val manager = BiometricManager.from(context)
        val status = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK,
        )
        return status == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "cost_manager_pin_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val PREFS_NAME = "cost_manager_secure_lock"
        private const val KEY_IV = "pin_iv"
        private const val KEY_ENCRYPTED_PAYLOAD = "pin_payload"
    }
}
