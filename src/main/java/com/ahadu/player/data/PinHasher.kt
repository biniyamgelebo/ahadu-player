package com.ahadu.player.data

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Salted, slow hashing so the local-only PIN is not stored as plain text. */
object PinHasher {
    private const val PREFIX = "v2"
    private const val ITERATIONS = 120_000

    fun hash(pin: String): String {
        require(pin.isNotEmpty()) { "PIN must not be empty" }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return "$PREFIX:${salt.hex()}:${derive(pin, salt).hex()}"
    }

    fun isLegacy(stored: String): Boolean = !stored.startsWith("$PREFIX:")

    fun verify(pin: String, stored: String): Boolean {
        if (pin.isEmpty() || stored.isEmpty()) return false
        return try {
            if (isLegacy(stored)) {
                val old = MessageDigest.getInstance("SHA-256")
                    .digest("ahadu-player::$pin".toByteArray())
                MessageDigest.isEqual(old, stored.hexBytes() ?: return false)
            } else {
                val parts = stored.split(':')
                if (parts.size != 3 || parts[0] != PREFIX) return false
                val salt = parts[1].hexBytes() ?: return false
                val expected = parts[2].hexBytes() ?: return false
                if (salt.size != 16 || expected.size != 32) return false
                MessageDigest.isEqual(derive(pin, salt), expected)
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256))
            .encoded

    private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexBytes(): ByteArray? {
        if (length == 0 || length % 2 != 0 || any { it.digitToIntOrNull(16) == null }) return null
        return chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }
}
