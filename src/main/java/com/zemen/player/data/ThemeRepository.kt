package com.zemen.player.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL

/** A downloadable accent theme from the online catalog. */
@Serializable
data class OnlineTheme(
    val id: String,
    val name: String,
    val author: String = "Ahadu",
    val primary: String,
    val secondary: String,
)

@Serializable
data class ThemeCatalog(val themes: List<OnlineTheme> = emptyList())

/** Latest published release, read from version.json in the repository. */
@Serializable
data class AppRelease(
    val versionName: String = "",
    val notes: String = "",
    val url: String = "https://github.com/biniyamgelebo/ahadu-player",
)

/** Compares dotted version names such as "1.5.0" and "1.10.2". */
object VersionCompare {
    fun isNewer(remote: String, current: String): Boolean {
        val remoteParts = remote.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        val currentParts = current.trim().removePrefix("v").split('.').map { it.toIntOrNull() ?: 0 }
        for (index in 0 until maxOf(remoteParts.size, currentParts.size)) {
            val a = remoteParts.getOrElse(index) { 0 }
            val b = currentParts.getOrElse(index) { 0 }
            if (a != b) return a > b
        }
        return false
    }
}

/** Fetches the theme catalog published with the project's GitHub repository. */
class ThemeRepository {

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchCatalog(): Result<List<OnlineTheme>> = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString<ThemeCatalog>(fetch(CATALOG_URL)).themes }
    }

    suspend fun fetchLatestRelease(): Result<AppRelease> = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString<AppRelease>(fetch(RELEASE_URL)) }
    }

    private fun fetch(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = TIMEOUT_MS
        connection.readTimeout = TIMEOUT_MS
        connection.requestMethod = "GET"
        try {
            if (connection.responseCode !in 200..299) {
                error("Server returned HTTP ${connection.responseCode}")
            }
            return connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    companion object {
        const val CATALOG_URL =
            "https://raw.githubusercontent.com/biniyamgelebo/ahadu-player/main/themes/themes.json"
        const val RELEASE_URL =
            "https://raw.githubusercontent.com/biniyamgelebo/ahadu-player/main/version.json"
        private const val TIMEOUT_MS = 10_000
    }
}
