package com.example.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic helpers backed by Android Keystore (AES-256-GCM) for local store encryption
 * and salted PBKDF2 hashing with constant-time verification for the app lock PIN.
 */
object SecurityManager {
    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val STORE_KEY_ALIAS = "smartadmin_store_aes_key_v1"
    private const val ENC_PREFIX = "ENCv1:"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private const val PIN_PREFIX_SHA256 = "pbkdf2_sha256"
    private const val PIN_PREFIX_SHA1 = "pbkdf2_sha1"
    private const val PIN_ITERATIONS = 120_000
    private const val PIN_SALT_BYTES = 16
    private const val PIN_KEY_BITS = 256

    data class DecryptedPayload(
        val content: String,
        val wasLegacyPlaintext: Boolean
    )

    private fun getOrCreateStoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(STORE_KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            STORE_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    /**
     * Encrypts UTF-8 plaintext with a hardware-backed (when supported) AES-256-GCM key.
     * Falls back to throwing if Keystore is unavailable so callers can handle errors explicitly.
     */
    fun encryptForStorage(plaintext: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateStoreKey())
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(ciphertext, 0, combined, iv.size, ciphertext.size)
        return ENC_PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    /**
     * Decrypts AES-256-GCM encrypted content, or returns legacy plaintext JSON marked for migration.
     */
    fun decryptFromStorage(raw: String): DecryptedPayload {
        if (!raw.startsWith(ENC_PREFIX)) {
            return DecryptedPayload(content = raw, wasLegacyPlaintext = true)
        }
        val combined = Base64.decode(raw.removePrefix(ENC_PREFIX), Base64.NO_WRAP)
        require(combined.size > GCM_IV_BYTES) { "Encrypted payload is truncated" }
        val iv = combined.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = combined.copyOfRange(GCM_IV_BYTES, combined.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val spec = GCMParameterSpec(GCM_TAG_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateStoreKey(), spec)
        val plaintextBytes = cipher.doFinal(ciphertext)
        return DecryptedPayload(
            content = String(plaintextBytes, Charsets.UTF_8),
            wasLegacyPlaintext = false
        )
    }

    fun isHashedPin(stored: String): Boolean =
        stored.startsWith("$PIN_PREFIX_SHA256$") || stored.startsWith("$PIN_PREFIX_SHA1$")

    fun isValidStoredPin(stored: String): Boolean =
        isHashedPin(stored) || stored.length >= 4

    fun hashPin(pin: String): String {
        val salt = ByteArray(PIN_SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val useSha256 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        val algo = if (useSha256) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
        val prefix = if (useSha256) PIN_PREFIX_SHA256 else PIN_PREFIX_SHA1
        val derived = derivePinKey(pin, salt, PIN_ITERATIONS, algo)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
        return "$prefix$$PIN_ITERATIONS$$saltB64$$hashB64"
    }

    fun verifyPin(pin: String, stored: String): Boolean {
        if (stored.isBlank() || pin.isBlank()) return false
        if (!isHashedPin(stored)) {
            return MessageDigest.isEqual(
                pin.toByteArray(Charsets.UTF_8),
                stored.toByteArray(Charsets.UTF_8)
            )
        }
        return runCatching {
            val parts = stored.split("$")
            if (parts.size != 4) return@runCatching false
            val prefix = parts[0]
            val iterations = parts[1].toIntOrNull()?.takeIf { it in 10_000..1_000_000 } ?: return@runCatching false
            val salt = Base64.decode(parts[2], Base64.NO_WRAP)
            val expectedHash = Base64.decode(parts[3], Base64.NO_WRAP)
            val algo = when (prefix) {
                PIN_PREFIX_SHA256 -> "PBKDF2WithHmacSHA256"
                PIN_PREFIX_SHA1 -> "PBKDF2WithHmacSHA1"
                else -> return@runCatching false
            }
            val actualHash = derivePinKey(pin, salt, iterations, algo)
            MessageDigest.isEqual(actualHash, expectedHash)
        }.getOrDefault(false)
    }

    private fun derivePinKey(pin: String, salt: ByteArray, iterations: Int, algorithm: String): ByteArray {
        val chars = pin.toCharArray()
        return try {
            val spec = PBEKeySpec(chars, salt, iterations, PIN_KEY_BITS)
            val factory = SecretKeyFactory.getInstance(algorithm)
            factory.generateSecret(spec).encoded
        } finally {
            chars.fill('\u0000')
        }
    }
}
