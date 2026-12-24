package com.zemen.player.data

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Salted, slow hashing so the local-only PIN is not stored as plain text. */
object PinHasher {
    private const val PREFIX = "v2"
    private const val ITERATIONS = 120_000

    fun hash(pin: String): String {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        return "$PREFIX:${salt.hex()}:${derive(pin, salt).hex()}"
    }

    fun isLegacy(stored: String): Boolean = !stored.startsWith("$PREFIX:")

    fun verify(pin: String, stored: String): Boolean {
        if (isLegacy(stored)) {
            val old = MessageDigest.getInstance("SHA-256").digest("zemen-player::$pin".toByteArray()).hex()
            return old == stored
        }
        val parts = stored.split(':')
        if (parts.size != 3) return false
        val salt = parts[1].chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return MessageDigest.isEqual(derive(pin, salt).hex().toByteArray(), parts[2].toByteArray())
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256))
            .encoded

    private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }
}
