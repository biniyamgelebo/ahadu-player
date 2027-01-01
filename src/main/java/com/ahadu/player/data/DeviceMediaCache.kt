package com.ahadu.player.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
private data class DeviceMediaSnapshot(
    val videos: List<MediaTrack> = emptyList(),
    val audio: List<MediaTrack> = emptyList(),
)

/** Small on-disk cache so the library can render instantly on app open. */
class DeviceMediaCache(context: Context) {
    private val file = File(context.filesDir, "device_media_cache.json")
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    }

    suspend fun read(): DeviceMedia? = withContext(Dispatchers.IO) {
        runCatching {
            if (!file.exists()) return@runCatching null
            val snap = json.decodeFromString<DeviceMediaSnapshot>(file.readText())
            DeviceMedia(videos = snap.videos, audio = snap.audio)
        }.getOrNull()
    }

    suspend fun write(media: DeviceMedia) = withContext(Dispatchers.IO) {
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.writeText(
                json.encodeToString(
                    DeviceMediaSnapshot(videos = media.videos, audio = media.audio)
                )
            )
            if (!tmp.renameTo(file)) {
                file.writeText(tmp.readText())
                tmp.delete()
            }
        }
    }
}
