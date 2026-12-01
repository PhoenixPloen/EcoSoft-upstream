package com.ecosoft.app.core.crypto

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * AES-GCM blob helpers for the refresh token at rest (ADR-08).
 *
 * The ciphertext layout is `iv(12) || ciphertext+tag`, base64 (NO_WRAP) encoded.
 * Keys come from a [KeyProvider] so the crypto is testable on the JVM and the
 * real provider uses AndroidKeyStore.
 */
object TokenCipher {
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val IV_BYTES = 12
    private const val TAG_BITS = 128

    fun encrypt(plainText: ByteArray, key: SecretKey, random: SecureRandom = SecureRandom()): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        val encrypted = cipher.doFinal(plainText)
        val blob = iv + encrypted
        return android.util.Base64.encodeToString(blob, android.util.Base64.NO_WRAP)
    }

    fun decrypt(blob: String, key: SecretKey): ByteArray {
        val decoded = android.util.Base64.decode(blob, android.util.Base64.NO_WRAP)
        require(decoded.size > IV_BYTES) { "Encrypted blob is too short" }
        val iv = decoded.copyOfRange(0, IV_BYTES)
        val encrypted = decoded.copyOfRange(IV_BYTES, decoded.size)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(encrypted)
    }
}

/** Supplies the symmetric key used to protect the refresh token. */
fun interface KeyProvider {
    fun key(): SecretKey
}
