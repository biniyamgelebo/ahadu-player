package com.ahadu.player.data

import java.net.URI

/** Recognises addresses on the local network, which Android 17 guards with a permission. */
object LocalNetwork {
    const val PERMISSION = "android.permission.ACCESS_LOCAL_NETWORK"

    fun isLocal(url: String): Boolean {
        val uri = runCatching { URI(url.trim()) }.getOrNull() ?: return false
        if (uri.scheme?.lowercase() !in setOf("http", "https")) return false
        val host = uri.host?.lowercase()?.removeSurrounding("[", "]") ?: return false
        if (':' in host) return host.startsWith("fe80:") || host.startsWith("fc") || host.startsWith("fd")
        if (host.endsWith(".local")) return true
        val parts = host.split('.').map { it.toIntOrNull() }
        if (parts.size != 4 || parts.any { it == null }) return false
        val (a, b) = parts.filterNotNull()
        return a == 10 || (a == 192 && b == 168) || (a == 172 && b in 16..31) || (a == 169 && b == 254)
    }
}
