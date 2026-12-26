package com.ahadu.player.data

import android.os.Build
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * CryptoObject-backed biometric verification.
 *
 * The AES key lives in AndroidKeyStore and requires user authentication for every use,
 * so the authentication result cannot be forged by hooking BiometricPrompt callbacks.
 */
object BiometricCrypto {
    private const val KEYSTORE_TYPE = "AndroidKeyStore"
    private const val KEY_ALIAS = "ahadu_biometric_unlock"
    private const val TRANSFORMATION =
        "${KeyProperties.KEY_ALGORITHM_AES}/${KeyProperties.BLOCK_MODE_GCM}/${KeyProperties.ENCRYPTION_PADDING_NONE}"
    private const val GCM_TAG_BITS = 128
    private const val IV_BYTES = 12
    private const val MARKER = "ahadu-private-biometric-v1"

    /** Prepares an encryption cipher to be passed to BiometricPrompt as a CryptoObject. */
    fun encryptCipher(): Cipher = try {
        newCipher(Cipher.ENCRYPT_MODE, iv = null)
    } catch (_: KeyPermanentlyInvalidatedException) {
        deleteKey()
        newCipher(Cipher.ENCRYPT_MODE, iv = null)
    }

    /** Prepares a decryption cipher for a marker produced by [encrypt]. */
    fun decryptCipher(blob: ByteArray): Cipher {
        require(blob.size > IV_BYTES + GCM_TAG_BITS / 8) { "Invalid biometric marker" }
        return newCipher(Cipher.DECRYPT_MODE, blob.copyOfRange(0, IV_BYTES))
    }

    /** Encrypts the verification marker; must be called with the cipher from a successful auth. */
    fun encrypt(cipher: Cipher): ByteArray {
        val ciphertext = cipher.doFinal(MARKER.toByteArray(Charsets.UTF_8))
        return cipher.iv + ciphertext
    }

    /** Returns true only if auth-backed decryption recovers the marker. */
    fun decrypt(cipher: Cipher, blob: ByteArray): Boolean {
        val plaintext = cipher.doFinal(blob.copyOfRange(IV_BYTES, blob.size))
        return plaintext.contentEquals(MARKER.toByteArray(Charsets.UTF_8))
    }

    fun deleteKey() {
        KeyStore.getInstance(KEYSTORE_TYPE).apply {
            load(null)
            if (containsAlias(KEY_ALIAS)) deleteEntry(KEY_ALIAS)
        }
    }

    private fun newCipher(mode: Int, iv: ByteArray?): Cipher {
        val keyStore = KeyStore.getInstance(KEYSTORE_TYPE).apply { load(null) }
        val key = keyStore.getKey(KEY_ALIAS, null) as? SecretKey ?: generateKey(keyStore)
        return Cipher.getInstance(TRANSFORMATION).apply {
            if (mode == Cipher.ENCRYPT_MODE) {
                init(Cipher.ENCRYPT_MODE, key)
            } else {
                init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            }
        }
    }

    private fun generateKey(keyStore: KeyStore): SecretKey {
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setUserAuthenticationRequired(true)
            .setInvalidatedByBiometricEnrollment(true)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    // Per-operation auth bound to Class 3 (Strong) biometrics, matching
                    // BiometricPrompt's CryptoObject requirement.
                    setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                } else {
                    setUserAuthenticationRequired(true)
                    setInvalidatedByBiometricEnrollment(true)
                }
            }
            .build()
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_TYPE)
        generator.init(spec)
        return generator.generateKey()
    }
}
