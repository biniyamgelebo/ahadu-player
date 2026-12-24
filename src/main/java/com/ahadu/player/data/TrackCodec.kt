package com.ahadu.player.data

import android.net.Uri
import android.os.Bundle
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import java.util.UUID

/**
 * Serializes [MediaTrack] to JSON and converts it to/from a Media3 [MediaItem].
 *
 * The JSON form is used for queue persistence and resume positions. The
 * [MediaItem] form carries the same JSON inside [MediaMetadata.extras], so the
 * queue can be rebuilt from the player even after the process was killed.
 */
object TrackCodec {

    const val EXTRA_TRACK = "com.ahadu.player.extra.TRACK"

    private val json = Json { ignoreUnknownKeys = true }

    // ---- MediaTrack <-> JSON ----

    fun encode(track: MediaTrack): String = toJson(track).toString()

    fun decode(value: String): MediaTrack? = runCatching {
        fromJson(json.parseToJsonElement(value).jsonObject)
    }.getOrNull()

    fun toJson(track: MediaTrack): JsonObject = buildJsonObject {
        put("id", track.id)
        put("uri", track.uri)
        put("title", track.title)
        track.artist?.let { put("artist", it) }
        track.album?.let { put("album", it) }
        track.artworkUri?.let { put("artworkUri", it) }
        track.mimeType?.let { put("mimeType", it) }
        track.kind?.let { put("kind", it.name) }
        put("isLive", track.isLive)
        track.durationMs?.let { put("durationMs", it) }
        track.folder?.let { put("folder", it) }
        track.dateAddedMs?.let { put("dateAddedMs", it) }
        track.restoreDisplayName?.let { put("restoreDisplayName", it) }
        track.restoreRelativePath?.let { put("restoreRelativePath", it) }
        if (track.subtitles.isNotEmpty()) {
            put("subtitles", buildJsonArray { track.subtitles.forEach { add(subtitleToJson(it)) } })
        }
        track.drm?.let { put("drm", drmToJson(it)) }
        if (track.chapters.isNotEmpty()) {
            put("chapters", buildJsonArray {
                track.chapters.forEach { chapter ->
                    add(buildJsonObject {
                        put("startMs", chapter.startMs)
                        put("title", chapter.title)
                    })
                }
            })
        }
    }

    fun fromJson(obj: JsonObject): MediaTrack = MediaTrack(
        id = obj.string("id") ?: error("Track is missing an id"),
        uri = obj.string("uri") ?: error("Track is missing a uri"),
        title = obj.string("title") ?: "Untitled",
        artist = obj.string("artist"),
        album = obj.string("album"),
        artworkUri = obj.string("artworkUri"),
        mimeType = obj.string("mimeType"),
        kind = obj.string("kind")?.let { name -> MediaKind.entries.firstOrNull { it.name == name } },
        isLive = obj["isLive"]?.jsonPrimitive?.contentOrNull?.toBoolean() ?: false,
        durationMs = obj["durationMs"]?.jsonPrimitive?.long,
        folder = obj.string("folder"),
        dateAddedMs = obj["dateAddedMs"]?.jsonPrimitive?.long,
        restoreDisplayName = obj.string("restoreDisplayName"),
        restoreRelativePath = obj.string("restoreRelativePath"),
        subtitles = obj.array("subtitles").map { subtitleFromJson(it.jsonObject) },
        drm = obj["drm"]?.takeIf { it !is JsonNull }?.jsonObject?.let(::drmFromJson),
        chapters = obj.array("chapters").map { element ->
            val chapter = element.jsonObject
            Chapter(
                startMs = chapter["startMs"]?.jsonPrimitive?.long ?: 0L,
                title = chapter.string("title") ?: "",
            )
        },
    )

    private fun subtitleToJson(subtitle: SubtitleSpec): JsonObject = buildJsonObject {
        put("uri", subtitle.uri)
        put("mimeType", subtitle.mimeType)
        subtitle.language?.let { put("language", it) }
        subtitle.label?.let { put("label", it) }
        put("isForced", subtitle.isForced)
    }

    private fun subtitleFromJson(obj: JsonObject): SubtitleSpec = SubtitleSpec(
        uri = obj.string("uri") ?: error("Subtitle is missing a uri"),
        mimeType = obj.string("mimeType") ?: MimeTypes.TEXT_VTT,
        language = obj.string("language"),
        label = obj.string("label"),
        isForced = obj["isForced"]?.jsonPrimitive?.contentOrNull?.toBoolean() ?: false,
    )

    private fun drmToJson(drm: DrmSpec): JsonObject = buildJsonObject {
        put("uuid", drm.uuid)
        put("licenseUri", drm.licenseUri)
        put("multiSession", drm.multiSession)
        if (drm.licenseHeaders.isNotEmpty()) {
            put("licenseHeaders", buildJsonObject {
                drm.licenseHeaders.forEach { (key, value) -> put(key, value) }
            })
        }
    }

    private fun drmFromJson(obj: JsonObject): DrmSpec = DrmSpec(
        licenseUri = obj.string("licenseUri") ?: "",
        uuid = obj.string("uuid") ?: DrmSpec.WIDEVINE_UUID,
        multiSession = obj["multiSession"]?.jsonPrimitive?.contentOrNull?.toBoolean() ?: false,
        licenseHeaders = obj["licenseHeaders"]?.takeIf { it is JsonObject }?.jsonObject
            ?.mapValues { (_, value) -> value.jsonPrimitive.content }
            ?: emptyMap(),
    )

    // ---- Saved queue ----

    fun encodeQueue(queue: SavedQueue): String = buildJsonObject {
        put("index", queue.index)
        put("positionMs", queue.positionMs)
        put("items", buildJsonArray { queue.items.forEach { add(toJson(it)) } })
    }.toString()

    fun decodeQueue(value: String): SavedQueue? = runCatching {
        val obj = json.parseToJsonElement(value).jsonObject
        SavedQueue(
            items = (obj["items"] as? JsonArray)?.map { fromJson(it.jsonObject) }.orEmpty(),
            index = obj["index"]?.jsonPrimitive?.int ?: 0,
            positionMs = obj["positionMs"]?.jsonPrimitive?.long ?: 0L,
        )
    }.getOrNull()

    // ---- MediaItem conversion ----

    fun MediaTrack.toMediaItem(): MediaItem {
        val metadata = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setAlbumTitle(album)
            .setArtworkUri(artworkUri?.let(Uri::parse))
            .setExtras(Bundle().apply { putString(EXTRA_TRACK, encode(this@toMediaItem)) })
            .build()

        val subtitleConfigurations = subtitles.map { subtitle ->
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(subtitle.uri))
                .setMimeType(subtitle.mimeType)
                .setLanguage(subtitle.language)
                .setLabel(subtitle.label)
                .setSelectionFlags(
                    if (subtitle.isForced) C.SELECTION_FLAG_FORCED else C.SELECTION_FLAG_DEFAULT
                )
                .build()
        }

        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uri)
            .setMediaMetadata(metadata)
            .setSubtitleConfigurations(subtitleConfigurations)
            .apply {
                mimeType?.let { setMimeType(it) }
                drm?.let { spec ->
                    setDrmConfiguration(
                        MediaItem.DrmConfiguration.Builder(UUID.fromString(spec.uuid))
                            .setLicenseUri(spec.licenseUri)
                            .setMultiSession(spec.multiSession)
                            .setLicenseRequestHeaders(spec.licenseHeaders)
                            .build()
                    )
                }
            }
            .build()
    }

    fun MediaItem.toTrackOrNull(): MediaTrack? =
        mediaMetadata.extras?.getString(EXTRA_TRACK)?.let(::decode)

    /** Maps subtitle file extensions to the Media3 mime types. */
    fun subtitleMimeType(fileName: String): String? {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return when (extension) {
            "vtt", "webvtt" -> MimeTypes.TEXT_VTT
            "srt" -> MimeTypes.APPLICATION_SUBRIP
            "ttml", "dfxp" -> MimeTypes.APPLICATION_TTML
            "ssa", "ass" -> MimeTypes.TEXT_SSA
            else -> null
        }
    }

    // ---- helpers ----

    private fun JsonObject.string(key: String): String? =
        this[key]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull

    private fun JsonObject.array(key: String): List<JsonElement> =
        (this[key] as? JsonArray) ?: emptyList()
}
