package com.ahadu.player.util

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.MediaTrack
import java.io.File
import java.net.URI
import java.net.URLDecoder

/**
 * Builds share intents without exposing file:// paths or IPTV credentials.
 *
 * - content:// media is shared with a read grant and ClipData.
 * - file:// paths are converted through FileProvider first.
 * - IPTV channels share only their channel name/group, never the stream URL
 *   (IPTV URLs commonly embed account usernames and passwords).
 * - Other HTTP(S) streams have userinfo and sensitive query parameters removed.
 */
object TrackSharing {
    private val SENSITIVE_QUERY_KEYS = setOf(
        "username", "user", "password", "pass", "passwd", "pwd", "token", "auth",
        "authorization", "key", "apikey", "api_key", "secret", "account", "login",
    )

    fun isIptv(track: MediaTrack): Boolean =
        track.folder?.startsWith("IPTV", ignoreCase = true) == true ||
            (track.isLive && track.id.startsWith("iptv-"))

    /** Removes embedded userinfo and sensitive query parameters from a stream URL. */
    fun sanitizeStreamUrl(raw: String): String? = runCatching {
        val uri = URI(raw)
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "http" && scheme != "https") return null
        val host = uri.host ?: return null
        val authority = buildString {
            if (host.contains(':') && !host.startsWith("[")) append('[').append(host).append(']') else append(host)
            if (uri.port != -1) append(':').append(uri.port)
        }
        val query = uri.rawQuery
            ?.split('&')
            ?.filter { part ->
                if (part.isEmpty()) return@filter false
                val rawKey = part.substringBefore('=')
                val key = runCatching { URLDecoder.decode(rawKey, "UTF-8") }
                    .getOrDefault(rawKey)
                    .lowercase()
                key !in SENSITIVE_QUERY_KEYS &&
                    !key.contains("pass") &&
                    !key.contains("token") &&
                    !key.contains("secret") &&
                    !key.contains("auth")
            }
            ?.joinToString("&")
            ?.takeIf { it.isNotEmpty() }
        buildString {
            append(scheme).append("://").append(authority)
            append(uri.rawPath.orEmpty())
            if (query != null) append('?').append(query)
            uri.rawFragment?.let { append('#').append(it) }
        }
    }.getOrNull()

    /** Text to share for a stream track, or null when the track isn't a stream. */
    fun safeLinkText(track: MediaTrack): String? {
        val scheme = Uri.parse(track.uri).scheme?.lowercase()
        return when {
            scheme != "http" && scheme != "https" -> null
            isIptv(track) -> {
                val group = track.artist?.trim().orEmpty()
                if (group.isEmpty()) {
                    "${track.title} (IPTV channel, shared from Ahadu Player)"
                } else {
                    "${track.title} · $group (IPTV channel, shared from Ahadu Player)"
                }
            }
            else -> sanitizeStreamUrl(track.uri)
        }
    }

    private fun shareableUri(context: Context, track: MediaTrack): Uri? {
        val uri = Uri.parse(track.uri)
        return when (uri.scheme?.lowercase()) {
            "content" -> uri
            "file" -> {
                val file = uri.path?.let(::File)?.takeIf { it.exists() } ?: return null
                runCatching {
                    FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                }.getOrNull()
            }
            else -> null
        }
    }

    private fun mimeFor(track: MediaTrack): String =
        track.mimeType?.takeIf { it.isNotBlank() }
            ?: if (track.kind == MediaKind.Audio) "audio/*" else "video/*"

    private fun clipDataFor(label: String, uris: List<Uri>): ClipData {
        val clip = ClipData.newRawUri(label, uris.first())
        uris.drop(1).forEach { clip.addItem(ClipData.Item(it)) }
        return clip
    }

    fun buildShareIntent(context: Context, tracks: List<MediaTrack>): Intent? {
        if (tracks.isEmpty()) return null
        val files = tracks.mapNotNull { track -> shareableUri(context, track)?.let { track to it } }
        val texts = tracks.mapNotNull(::safeLinkText).distinct()
        return when {
            files.isNotEmpty() -> {
                val uris = files.map { it.second }
                val single = files.size == 1 && texts.isEmpty()
                Intent(if (single) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
                    type = if (single) mimeFor(files.first().first) else "*/*"
                    if (single) {
                        putExtra(Intent.EXTRA_STREAM, uris.first())
                    } else {
                        putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
                    }
                    if (texts.isNotEmpty()) putExtra(Intent.EXTRA_TEXT, texts.joinToString("\n"))
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    clipData = clipDataFor("shared media", uris)
                }
            }
            texts.isNotEmpty() -> Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, texts.joinToString("\n"))
            }
            else -> null
        }
    }

    /** Opens the system share sheet. Returns false when there is nothing safe to share. */
    fun share(context: Context, tracks: List<MediaTrack>): Boolean {
        val intent = buildShareIntent(context, tracks) ?: return false
        val title = if (tracks.size == 1) "Share ${tracks.first().title}" else "Share ${tracks.size} items"
        return runCatching {
            context.startActivity(Intent.createChooser(intent, title))
        }.isSuccess
    }
}
