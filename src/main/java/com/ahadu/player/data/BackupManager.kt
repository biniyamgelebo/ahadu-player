package com.ahadu.player.data

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

/** Snapshot of user playlists and favorites suitable for offline backup/restore. */
data class BackupPayload(
    val version: Int = CURRENT_VERSION,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val playlists: Map<String, List<MediaTrack>> = emptyMap(),
    val favoriteIds: Set<String> = emptySet(),
    val favoriteTracks: List<MediaTrack> = emptyList(),
    val history: List<MediaTrack> = emptyList(),
    val positions: Map<String, Long> = emptyMap(),
    val settings: Map<String, String> = emptyMap(),
) {
    val playlistTrackCount: Int get() = playlists.values.sumOf { it.size }

    companion object {
        const val CURRENT_VERSION = 1
        const val FORMAT_ID = "ahadu-backup"
        const val MAX_BACKUP_BYTES = 12 * 1024 * 1024
    }
}

object BackupCodec {
    private val prettyJson = Json { prettyPrint = true; ignoreUnknownKeys = true }

    fun encode(payload: BackupPayload): String {
        val obj = buildJsonObject {
            put("format", BackupPayload.FORMAT_ID)
            put("version", payload.version)
            put("exportedAtMs", payload.exportedAtMs)
            put("favoriteIds", buildJsonArray {
                payload.favoriteIds.sorted().forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
            })
            put("favoriteTracks", buildJsonArray {
                payload.favoriteTracks.forEach { add(TrackCodec.toJson(it)) }
            })
            put("history", buildJsonArray { payload.history.forEach { add(TrackCodec.toJson(it)) } })
            put("positions", buildJsonObject { payload.positions.forEach { (id, ms) -> put(id, ms) } })
            put("settings", buildJsonObject { payload.settings.forEach { (name, value) -> put(name, value) } })
            put("playlists", buildJsonObject {
                payload.playlists.forEach { (name, tracks) ->
                    put(name, buildJsonArray {
                        tracks.forEach { add(TrackCodec.toJson(it)) }
                    })
                }
            })
        }
        return prettyJson.encodeToString(JsonObject.serializer(), obj)
    }

    fun decode(raw: String): Result<BackupPayload> = runCatching {
        require(raw.isNotBlank()) { "The backup file is empty." }
        val root = prettyJson.parseToJsonElement(raw).jsonObject
        val format = root["format"]?.jsonPrimitive?.contentOrNull
        if (format != BackupPayload.FORMAT_ID) {
            error("This file is not an Ahadu backup.")
        }
        val versionElement = root["version"]?.jsonPrimitive
        if (versionElement == null || versionElement.isString) {
            error("This backup file is missing its version.")
        }
        val version = versionElement.intOrNull
            ?: error("This backup file is missing its version.")
        if (version !in 1..BackupPayload.CURRENT_VERSION) {
            error(
                if (version > BackupPayload.CURRENT_VERSION) {
                    "This backup was made by a newer version of Ahadu."
                } else {
                    "This backup version is not supported."
                }
            )
        }
        val exportedAt = root["exportedAtMs"]?.jsonPrimitive?.longOrNull ?: 0L
        val favorites = (root["favoriteIds"] as? JsonArray)
            ?.mapNotNull { it.jsonPrimitive.contentOrNull?.takeIf(String::isNotBlank) }
            ?.toSet()
            .orEmpty()
        val playlistsObj = root["playlists"] as? JsonObject
        val playlists = linkedMapOf<String, List<MediaTrack>>()
        playlistsObj?.forEach { (name, value) ->
            val trimmed = name.trim()
            if (trimmed.isNotEmpty() && value is JsonArray) {
                val tracks = value.mapNotNull { element ->
                    (element as? JsonObject)?.let { runCatching { TrackCodec.fromJson(it) }.getOrNull() }
                }
                playlists[trimmed] = tracks
            }
        }
        BackupPayload(
            version = version,
            exportedAtMs = exportedAt,
            playlists = playlists,
            favoriteIds = favorites,
            history = (root["history"] as? JsonArray)
                ?.mapNotNull { element ->
                    (element as? JsonObject)?.let { runCatching { TrackCodec.fromJson(it) }.getOrNull() }
                }
                .orEmpty(),
            positions = (root["positions"] as? JsonObject)
                ?.mapNotNull { (id, value) ->
                    value.jsonPrimitive.longOrNull?.takeIf { it >= 0 }?.let { id to it }
                }
                ?.toMap().orEmpty(),
            settings = (root["settings"] as? JsonObject)
                ?.mapNotNull { (name, value) -> value.jsonPrimitive.contentOrNull?.let { name to it } }
                ?.toMap().orEmpty(),
            favoriteTracks = (root["favoriteTracks"] as? JsonArray)
                ?.mapNotNull { element ->
                    (element as? JsonObject)?.let { runCatching { TrackCodec.fromJson(it) }.getOrNull() }
                }
                .orEmpty(),
        )
    }
}
