package com.ahadu.player.data

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Optional password protection for backup files (AES-GCM, PBKDF2). */
object BackupCrypto {
    private const val PREFIX = "AHADU-ENC1:"

    fun isEncrypted(text: String): Boolean = text.startsWith(PREFIX)

    fun encrypt(plain: String, password: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val sealed = cipher(Cipher.ENCRYPT_MODE, password, salt, iv).doFinal(plain.toByteArray(Charsets.UTF_8))
        return PREFIX + Base64.getEncoder().encodeToString(salt + iv + sealed)
    }

    /** Null when the password is wrong or the file is damaged. */
    fun decrypt(text: String, password: String): String? = runCatching {
        val data = Base64.getDecoder().decode(text.removePrefix(PREFIX).trim())
        val salt = data.copyOfRange(0, 16)
        val iv = data.copyOfRange(16, 28)
        cipher(Cipher.DECRYPT_MODE, password, salt, iv)
            .doFinal(data.copyOfRange(28, data.size)).toString(Charsets.UTF_8)
    }.getOrNull()

    private fun cipher(mode: Int, password: String, salt: ByteArray, iv: ByteArray): Cipher {
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(password.toCharArray(), salt, 120_000, 256)).encoded
        return Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        }
    }
}
