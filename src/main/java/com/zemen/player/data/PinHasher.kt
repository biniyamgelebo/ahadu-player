package com.zemen.player.data

import java.security.MessageDigest

/** Hashes the local-only PIN so it is not stored as plain text. */
object PinHasher {
    fun hash(pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("zemen-player::$pin".toByteArray())
            .joinToString("") { "%02x".format(it) }
}
