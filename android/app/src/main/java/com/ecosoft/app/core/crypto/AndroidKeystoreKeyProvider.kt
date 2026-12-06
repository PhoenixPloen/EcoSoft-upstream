package com.ecosoft.app.core.crypto

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * AES-256 key backed by AndroidKeyStore. The key never leaves secure hardware;
 * StrongBox is attempted on API 28+ and silently skipped when unavailable.
 * User authentication is NOT required: refresh must also work right after a
 * cold start before the user unlocks anything sensitive.
 *
 * Important: the StrongBox attempt must use its own spec. Reusing a mutable
 * builder would leave `isStrongBoxBacked=true` for the fallback and fail on
 * devices without StrongBox (observed as KeyStore error -68).
 */
class AndroidKeystoreKeyProvider(
    private val alias: String = "ecosoft_session_key",
) : KeyProvider {

    override fun key(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                return generate(spec(strongBox = true))
            } catch (_: Exception) {
                // StrongBox unavailable on this device; use the regular TEE.
            }
        }
        return generate(spec(strongBox = false))
    }

    private fun generate(spec: KeyGenParameterSpec): SecretKey {
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(spec)
        return generator.generateKey()
    }

    private fun spec(strongBox: Boolean): KeyGenParameterSpec {
        val builder = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            builder.setUnlockedDeviceRequired(false)
            builder.setIsStrongBoxBacked(strongBox)
        }
        return builder.build()
    }

    private companion object {
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
    }
}
