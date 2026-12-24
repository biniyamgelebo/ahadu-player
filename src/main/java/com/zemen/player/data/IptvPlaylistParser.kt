package com.zemen.player.data

import java.net.URI
import java.security.MessageDigest

object IptvPlaylistParser {
    const val MAX_CHANNELS = 1_000
    private const val HLS_MIME_TYPE = "application/vnd.apple.mpegurl"

    fun parse(
        contents: String,
        source: String,
        playlistName: String,
    ): List<MediaTrack> {
        require(contents.isNotBlank()) { "The playlist is empty." }
        require(contents.length <= MAX_PLAYLIST_CHARS) { "The playlist is too large to import." }

        val lines = contents.removePrefix("\uFEFF").lineSequence().map(String::trim)
        require(lines.firstOrNull()?.equals("#EXTM3U", ignoreCase = true) == true) {
            "This file is not an M3U playlist."
        }

        val base = runCatching { URI(source) }
            .getOrNull()
            ?.takeIf { it.scheme.equals("http", true) || it.scheme.equals("https", true) }
        val sourceId = shortHash(source)
        val fallbackPlaylistName = playlistName.substringBeforeLast('.').ifBlank { "IPTV" }
        val channels = mutableListOf<MediaTrack>()
        var pending: ChannelInfo? = null
        val seen = mutableMapOf<String, Int>()

        for (line in lines.drop(1)) {
            when {
                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    val info = line.substringAfter(':')
                    val comma = findUnquotedComma(info)
                    val attributes = if (comma >= 0) info.substring(0, comma) else info
                    val title = if (comma >= 0) info.substring(comma + 1).trim() else ""
                    pending = ChannelInfo(
                        name = attribute(attributes, "tvg-name") ?: title,
                        logo = attribute(attributes, "tvg-logo"),
                        group = attribute(attributes, "group-title"),
                    )
                }
                line.isNotEmpty() && !line.startsWith("#") && pending != null -> {
                    val stream = resolveHttpUri(line, base) ?: continue
                    val channel = pending
                    val name = channel.name.ifBlank {
                        runCatching { URI(stream).path?.substringAfterLast('/') }.getOrNull()
                            ?.substringBefore('?')
                            ?.substringBeforeLast('.')
                            ?.ifBlank { "Live channel" }
                            ?: "Live channel"
                    }
                    val group = channel.group?.takeIf(String::isNotBlank) ?: fallbackPlaylistName
                    // Id follows the stream address, so reordering keeps favorites correct.
                    val key = shortHash(stream)
                    val repeat = seen.merge(key, 1, Int::plus) ?: 1
                    channels += MediaTrack(
                        id = "iptv-$sourceId-$key" + if (repeat > 1) "_$repeat" else "",
                        uri = stream,
                        title = name,
                        artist = group,
                        album = group,
                        artworkUri = channel.logo?.let { resolveHttpUri(it, base) },
                        mimeType = if (URI(stream).rawPath.orEmpty().endsWith(".m3u8", true)) {
                            HLS_MIME_TYPE
                        } else {
                            null
                        },
                        kind = MediaKind.Video,
                        isLive = true,
                        folder = "IPTV · $group",
                    )
                    pending = null
                    if (channels.size == MAX_CHANNELS) break
                }
            }
        }
        require(channels.isNotEmpty()) { "No playable HTTP or HTTPS channels were found." }
        return channels
    }

    private fun shortHash(value: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .take(12)
            .joinToString("") { "%02x".format(it) }

    private fun resolveHttpUri(value: String, base: URI?): String? = runCatching {
        val candidate = URI(value.trim())
        val resolved = if (candidate.isAbsolute) candidate else base?.resolve(candidate) ?: return null
        resolved.takeIf {
            (it.scheme.equals("http", true) || it.scheme.equals("https", true)) &&
                !it.host.isNullOrBlank()
        }?.toString()
    }.getOrNull()

    private fun attribute(attributes: String, name: String): String? =
        Regex("""(?:^|\s)${Regex.escape(name)}=["']([^"']*)["']""", RegexOption.IGNORE_CASE)
            .find(attributes)
            ?.groupValues
            ?.getOrNull(1)
            ?.trim()

    private fun findUnquotedComma(value: String): Int {
        var quote: Char? = null
        value.forEachIndexed { index, char ->
            if (quote == char) quote = null
            else if (quote == null && (char == '"' || char == '\'')) quote = char
            else if (quote == null && char == ',') return index
        }
        return -1
    }

    private data class ChannelInfo(
        val name: String,
        val logo: String?,
        val group: String?,
    )

    private const val MAX_PLAYLIST_CHARS = 8 * 1024 * 1024
}
