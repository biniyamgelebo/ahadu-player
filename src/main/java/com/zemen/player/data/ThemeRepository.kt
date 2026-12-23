package com.zemen.player.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** A downloadable accent theme from the online catalog. */
data class OnlineTheme(
    val id: String,
    val name: String,
    val author: String = "Ahadu",
    val primary: String,
    val secondary: String,
)

data class ThemeCatalog(val themes: List<OnlineTheme> = emptyList())

/** Latest published release, read from version.json in the repository. */
data class AppRelease(
    val versionName: String = "",
    val notes: String = "",
    val buildId: Int = 0,
    val apkUrl: String = "",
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

    suspend fun fetchCatalog(): Result<List<OnlineTheme>> = withContext(Dispatchers.IO) {
        runCatching { parseCatalog(fetchFirst(CATALOG_URLS)) }
    }

    suspend fun fetchLatestRelease(): Result<AppRelease> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "$RELEASE_METADATA_URL?cacheBust=${System.currentTimeMillis()}"
            parseRelease(fetch(url))
        }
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
        connection.useCaches = false
        connection.requestMethod = "GET"
        connection.setRequestProperty("Cache-Control", "no-cache, no-store")
        connection.setRequestProperty("Pragma", "no-cache")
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
        // This release asset is rewritten on each build; never fall back to
        // version.json on main, which can falsely report an old APK as latest.
        private const val RELEASE_METADATA_URL =
            "https://github.com/$REPO/releases/download/latest/version.json"
        private const val TIMEOUT_MS = 15_000

        /** Parses the theme catalog JSON. Unknown fields are ignored. */
        internal fun parseCatalog(raw: String): List<OnlineTheme> {
            val root = JSONObject(raw)
            val array = root.optJSONArray("themes") ?: JSONArray()
            val themes = mutableListOf<OnlineTheme>()
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index) ?: continue
                val id = item.optString("id").trim()
                val name = item.optString("name").trim()
                val primary = item.optString("primary").trim()
                val secondary = item.optString("secondary").trim()
                if (id.isEmpty() || name.isEmpty() || primary.isEmpty()) continue
                themes += OnlineTheme(
                    id = id,
                    name = name,
                    author = item.optString("author").trim().ifEmpty { "Ahadu" },
                    primary = primary,
                    secondary = secondary.ifEmpty { primary },
                )
            }
            return themes
        }

        /** Parses version.json. Missing fields fall back to safe defaults. */
        internal fun parseRelease(raw: String): AppRelease {
            val root = JSONObject(raw)
            return AppRelease(
                versionName = root.optString("versionName").trim(),
                notes = root.optString("notes").trim(),
                buildId = root.optInt("buildId"),
                apkUrl = root.optString("apkUrl").trim(),
                url = root.optString("url").trim().ifEmpty {
                    "https://github.com/biniyamgelebo/ahadu-player"
                },
            )
        }
    }
}
