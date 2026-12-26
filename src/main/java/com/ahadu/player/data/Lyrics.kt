package com.ahadu.player.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import java.io.File

data class LyricLine(
    val timeMs: Long,
    val text: String,
)

data class Lyrics(
    val lines: List<LyricLine>,
    val synced: Boolean,
    val source: String = "",
)

/** Parses offline LRC (synced) and plain text lyrics. Supports `[offset:±ms]`. */
object LrcParser {
    private val timeTag = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")
    private val offsetTag = Regex("""^\[offset:\s*([+-]?\d+)\s*]$""", RegexOption.IGNORE_CASE)

    fun parse(raw: String, source: String = ""): Lyrics? {
        val text = raw.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        if (text.isBlank()) return null
        var offsetMs = 0L
        val synced = mutableListOf<LyricLine>()
        val plain = mutableListOf<LyricLine>()
        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val offsetMatch = offsetTag.matchEntire(line)
            if (offsetMatch != null) {
                offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
                continue
            }
            val matches = timeTag.findAll(line).toList()
            if (matches.isEmpty()) {
                // Skip metadata tags such as [ar:...], [ti:...], [al:...]
                if (line.startsWith("[") && line.contains(':') && line.endsWith("]")) continue
                plain += LyricLine(-1L, line)
                continue
            }
            val lyric = timeTag.replace(line, "").trim()
            if (lyric.isEmpty()) continue
            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fractionRaw = match.groupValues[3]
                val fraction = when (fractionRaw.length) {
                    0 -> 0L
                    1 -> (fractionRaw.toLongOrNull() ?: 0L) * 100
                    2 -> (fractionRaw.toLongOrNull() ?: 0L) * 10
                    else -> fractionRaw.take(3).toLongOrNull() ?: 0L
                }
                val rawMs = minutes * 60_000L + seconds * 1_000L + fraction
                // Per LRC spec, positive offset shifts timestamps earlier.
                synced += LyricLine((rawMs - offsetMs).coerceAtLeast(0L), lyric)
            }
        }
        if (synced.isNotEmpty()) {
            return Lyrics(synced.sortedBy { it.timeMs }, synced = true, source = source)
        }
        if (plain.isNotEmpty()) return Lyrics(plain, synced = false, source = source)
        return null
    }

    /** Index of the line active at [positionMs], or -1 before the first line. */
    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || lines.none { it.timeMs >= 0L }) return -1
        var active = -1
        for (index in lines.indices) {
            val time = lines[index].timeMs
            if (time in 0L..positionMs) {
                active = index
            } else if (time > positionMs) {
                break
            }
        }
        return active
    }
}

/** Finds local `.lrc` files stored alongside an audio file without using the internet. */
object LocalLyricsFinder {
    private const val MAX_LRC_BYTES = 1024 * 1024

    fun readUri(context: Context, uri: Uri, label: String = "Local file"): Lyrics? = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.readBytesLimited(MAX_LRC_BYTES)
        } ?: return null
        LrcParser.parse(bytes.toString(Charsets.UTF_8), source = label)
    }.getOrNull()

    fun findCompanion(context: Context, track: MediaTrack): Lyrics? {
        val trackUri = runCatching { Uri.parse(track.uri) }.getOrNull() ?: return null
        if (trackUri.scheme == "file") {
            val file = trackUri.path?.let(::File) ?: return null
            val candidate = File(file.parentFile ?: return null, "${file.nameWithoutExtension}.lrc")
            if (candidate.isFile && candidate.canRead()) {
                val raw = runCatching { candidate.readText(Charsets.UTF_8) }.getOrNull() ?: return null
                return LrcParser.parse(raw, source = candidate.name)
            }
        }
        if (trackUri.scheme == "content") {
            val match = findInMediaStore(context, trackUri, track.title)
            if (match != null) return match
        }
        return null
    }

    private fun findInMediaStore(context: Context, audioUri: Uri, fallbackTitle: String): Lyrics? {
        return runCatching {
            val resolver = context.contentResolver
            val projection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.RELATIVE_PATH)
            } else {
                arrayOf(MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.DATA)
            }
            var baseName: String? = null
            var relativePath: String? = null
            var dataPath: String? = null
            resolver.query(audioUri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    baseName = cursor.getString(0)?.substringBeforeLast('.')
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        relativePath = cursor.getString(1)
                    } else {
                        dataPath = cursor.getString(1)
                    }
                }
            }
            // Pre-Android 10 direct sibling file check
            dataPath?.takeIf { it.isNotBlank() }?.let { legacyPath ->
                val file = File(legacyPath)
                val lrc = File(file.parentFile ?: return@runCatching null, "${file.nameWithoutExtension}.lrc")
                if (lrc.isFile && lrc.canRead()) {
                    return@runCatching LrcParser.parse(lrc.readText(Charsets.UTF_8), source = lrc.name)
                }
            }
            val targetName = "${baseName?.takeIf { it.isNotBlank() } ?: fallbackTitle}.lrc"
            val filesUri = MediaStore.Files.getContentUri("external")
            val safeRelativePath = relativePath?.takeIf { it.isNotBlank() }
            val includeRelativePath = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && safeRelativePath != null
            val selection = if (includeRelativePath) {
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
            } else {
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ?"
            }
            val args = safeRelativePath?.takeIf { includeRelativePath }
                ?.let { arrayOf(targetName, it) }
                ?: arrayOf(targetName)
            resolver.query(
                filesUri,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
                selection,
                args,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val id = cursor.getLong(0)
                    val displayName = cursor.getString(1) ?: targetName
                    val uri = ContentUris.withAppendedId(filesUri, id)
                    return@runCatching readUri(context, uri, label = displayName)
                }
            }
            null
        }.getOrNull()
    }

    private fun java.io.InputStream.readBytesLimited(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        while (true) {
            val n = read(buf)
            if (n < 0) break
            if (out.size() + n > limit) error("Lyrics file is too large.")
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }
}
