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
        runCatching { json.decodeFromString<ThemeCatalog>(fetchFirst(CATALOG_URLS)).themes }
    }

    suspend fun fetchLatestRelease(): Result<AppRelease> = withContext(Dispatchers.IO) {
        runCatching { json.decodeFromString<AppRelease>(fetchFirst(RELEASE_URLS)) }
    }

    /** Tries each mirror in order: GitHub raw first, then the jsDelivr CDN. */
    private fun fetchFirst(urls: List<String>): String {
        var lastError: Throwable? = null
        for (url in urls) {
            try {
                return fetch(url)
            } catch (error: Throwable) {
                lastError = error
            }
        }
        throw lastError ?: IllegalStateException("No theme catalog URL configured")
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
        private const val REPO = "biniyamgelebo/ahadu-player"
        val CATALOG_URLS = listOf(
            "https://raw.githubusercontent.com/$REPO/main/themes/themes.json",
            "https://cdn.jsdelivr.net/gh/$REPO@main/themes/themes.json",
        )
        val RELEASE_URLS = listOf(
            "https://raw.githubusercontent.com/$REPO/main/version.json",
            "https://cdn.jsdelivr.net/gh/$REPO@main/version.json",
        )
        private const val TIMEOUT_MS = 15_000
    }
}
