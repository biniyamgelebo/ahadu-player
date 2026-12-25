package com.ahadu.player.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put

private val Context.playerDataStore: DataStore<Preferences> by preferencesDataStore(name = "ahadu_player")

data class SavedQueue(
    val items: List<MediaTrack>,
    val index: Int,
    val positionMs: Long,
)

/** Drops hidden items, keeping the current item selected when it survives. */
fun SavedQueue.without(ids: Set<String>): SavedQueue {
    val kept = items.filterNot { it.id in ids }
    val current = items.getOrNull(index)
    val newIndex = kept.indexOfFirst { it.id == current?.id }
    return SavedQueue(kept, newIndex.coerceAtLeast(0), if (newIndex >= 0) positionMs else 0L)
}

enum class ThemeMode { System, Light, Dark }

enum class Accent(val label: String) {
    Violet("Violet"), Teal("Teal"), Amber("Amber"), Rose("Rose"),
    Ocean("Ocean"), Lime("Lime"), Sunset("Sunset"), Indigo("Indigo"),
}

enum class CaptionTextColor { White, Yellow, Cyan }

enum class CaptionBackground { None, Solid, Translucent }

/** An accent downloaded from the theme store, stored as "#RRGGBB" colors. */
data class CustomAccent(
    val name: String,
    val primary: String,
    val secondary: String,
) {
    fun encode(): String = "$name|$primary|$secondary"

    companion object {
        fun decode(raw: String?): CustomAccent? {
            val parts = raw?.split('|') ?: return null
            if (parts.size != 3 || parts[0].isBlank()) return null
            return CustomAccent(parts[0], parts[1], parts[2])
        }
    }
}

data class PlayerSettings(
    val themeMode: ThemeMode = ThemeMode.Dark,
    val accent: Accent = Accent.Amber,
    val customAccent: CustomAccent? = null,
    val resumeEnabled: Boolean = true,
    val autoplayNext: Boolean = true,
    val defaultSpeed: Float = 1f,
    val captionScale: Float = 1f,
    val captionTextColor: CaptionTextColor = CaptionTextColor.White,
    val captionBackground: CaptionBackground = CaptionBackground.Translucent,
    val eqEnabled: Boolean = false,
    val eqLevels: List<Float> = DEFAULT_EQ_LEVELS,
    val dynamicColor: Boolean = false,
    val videoSort: String = "date",
    val audioSort: String = "name",
) {
    companion object {
        val DEFAULT_EQ_LEVELS = listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f)
    }
}

/** Local persistence: settings, resume positions, the queue and recently opened files. */
class PlayerPrefs(context: Context) {

    @Volatile
    private var damageChecked = false

    /** Before the first write, keeps a copy of any saved JSON that can no longer be read. */
    private suspend fun safeEdit(transform: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) =
        dataStore.edit { prefs ->
            if (!damageChecked) {
                listOf(Keys.localTracks, Keys.iptvTracks, Keys.history, Keys.playlists, Keys.queue, Keys.subtitled)
                    .forEach { key ->
                        val raw = prefs[key] ?: return@forEach
                        val readable = runCatching {
                            kotlinx.serialization.json.Json.parseToJsonElement(raw)
                        }.isSuccess
                        if (!readable) prefs[stringPreferencesKey("damaged_" + key.name)] = raw
                    }
                damageChecked = true
            }
            transform(prefs)
        }

    private val dataStore = context.applicationContext.playerDataStore

    suspend fun getPinLockedUntil(): Long = dataStore.data.first()[Keys.pinLockedUntil] ?: 0L

    val settings: Flow<PlayerSettings> = dataStore.data.map { prefs ->
        PlayerSettings(
            themeMode = prefs[Keys.theme]?.let { name -> ThemeMode.entries.firstOrNull { it.name == name } } ?: ThemeMode.Dark,
            accent = prefs[Keys.accent]?.let { name -> Accent.entries.firstOrNull { it.name == name } } ?: Accent.Amber,
            customAccent = CustomAccent.decode(prefs[Keys.customAccent]),
            resumeEnabled = prefs[Keys.resume] ?: true,
            autoplayNext = prefs[Keys.autoplay] ?: true,
            defaultSpeed = prefs[Keys.speed] ?: 1f,
            captionScale = prefs[Keys.captionScale] ?: 1f,
            captionTextColor = prefs[Keys.captionTextColor]?.let { name -> CaptionTextColor.entries.firstOrNull { it.name == name } } ?: CaptionTextColor.White,
            captionBackground = prefs[Keys.captionBackground]?.let { name -> CaptionBackground.entries.firstOrNull { it.name == name } } ?: CaptionBackground.Translucent,
            dynamicColor = prefs[Keys.dynamicColor] ?: false,
            videoSort = prefs[Keys.videoSort] ?: "date",
            audioSort = prefs[Keys.audioSort] ?: "name",
            eqEnabled = prefs[Keys.eqEnabled] ?: false,
            eqLevels = prefs[Keys.eqLevels]
                ?.split(',')
                ?.mapNotNull { it.toFloatOrNull() }
                ?.takeIf { it.size == 5 }
                ?: PlayerSettings.DEFAULT_EQ_LEVELS,
        )
    }

    val localTracks: Flow<List<MediaTrack>> = dataStore.data.map { prefs ->
        decodeTracks(prefs[Keys.localTracks])
    }

    val iptvTracks: Flow<List<MediaTrack>> = dataStore.data.map { prefs ->
        decodeTracks(prefs[Keys.iptvTracks])
    }

    val history: Flow<List<MediaTrack>> = dataStore.data.map { prefs ->
        decodeTracks(prefs[Keys.history])
    }

    val privateIds: Flow<Set<String>> = dataStore.data.map { prefs ->
        decodeIdSet(prefs[Keys.privateIds])
    }

    val favoriteIds: Flow<Set<String>> = dataStore.data.map { prefs ->
        decodeIdSet(prefs[Keys.favoriteIds])
    }

    val pinHash: Flow<String?> = dataStore.data.map { prefs -> prefs[Keys.pinHash] }
    val biometricUnlockEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.biometricUnlockEnabled] ?: false
    }

    suspend fun setThemeMode(mode: ThemeMode) = safeEdit { it[Keys.theme] = mode.name }
    suspend fun setAccent(accent: Accent) = safeEdit {
        it[Keys.accent] = accent.name
        it.remove(Keys.customAccent)
    }
    suspend fun setCustomAccent(accent: CustomAccent) = safeEdit {
        it[Keys.customAccent] = accent.encode()
    }
    suspend fun clearCustomAccent() = safeEdit { it.remove(Keys.customAccent) }
    suspend fun setResumeEnabled(enabled: Boolean) = safeEdit { it[Keys.resume] = enabled }
    suspend fun setAutoplayNext(enabled: Boolean) = safeEdit { it[Keys.autoplay] = enabled }

    suspend fun setDynamicColor(enabled: Boolean) = safeEdit { it[Keys.dynamicColor] = enabled }

    suspend fun setVideoSort(sort: String) = safeEdit { it[Keys.videoSort] = sort }

    suspend fun setAudioSort(sort: String) = safeEdit { it[Keys.audioSort] = sort }
    suspend fun setDefaultSpeed(speed: Float) = safeEdit { it[Keys.speed] = speed }
    suspend fun setCaptionScale(scale: Float) = safeEdit { it[Keys.captionScale] = scale }
    suspend fun setCaptionTextColor(color: CaptionTextColor) = safeEdit { it[Keys.captionTextColor] = color.name }
    suspend fun setCaptionBackground(background: CaptionBackground) = safeEdit { it[Keys.captionBackground] = background.name }
    suspend fun setEqEnabled(enabled: Boolean) = safeEdit { it[Keys.eqEnabled] = enabled }
    suspend fun setEqLevels(levels: List<Float>) = safeEdit {
        it[Keys.eqLevels] = levels.joinToString(",")
    }

    // ---- Private folder ----

    suspend fun setPinHash(hash: String) = safeEdit {
        it[Keys.pinHash] = hash
        it.remove(Keys.pinFailures)
        it.remove(Keys.pinLockedUntil)
    }

    suspend fun setBiometricUnlockEnabled(enabled: Boolean) = safeEdit {
        it[Keys.biometricUnlockEnabled] = enabled
    }

    /** Milliseconds left on the lockout, measured with a clock the user cannot change. */
    suspend fun pinLockRemainingMs(): Long {
        val until = dataStore.data.first()[Keys.pinLockedUntil] ?: return 0L
        val now = android.os.SystemClock.elapsedRealtime()
        // A larger gap than one lockout means the phone restarted: start the minute again.
        if (until - now > 60_000) safeEdit { it[Keys.pinLockedUntil] = now + 60_000 }
        return (until - now).coerceIn(0L, 60_000L)
    }

    /** Every fifth wrong PIN locks the folder for a minute. */
    suspend fun recordPinAttempt(correct: Boolean) = safeEdit {
        val failures = if (correct) 0 else (it[Keys.pinFailures] ?: 0) + 1
        it[Keys.pinFailures] = failures
        if (failures > 0 && failures % 5 == 0) it[Keys.pinLockedUntil] = android.os.SystemClock.elapsedRealtime() + 60_000
    }

    suspend fun addPrivateId(id: String) = safeEdit { prefs ->
        prefs[Keys.privateIds] = (decodeIdSet(prefs[Keys.privateIds]) + id).joinToString("\n")
    }

    suspend fun removePrivateId(id: String) = safeEdit { prefs ->
        prefs[Keys.privateIds] = (decodeIdSet(prefs[Keys.privateIds]) - id).joinToString("\n")
    }

    // ---- Saved playlists, lyrics, and subtitles ----

    val playlists: Flow<Map<String, List<MediaTrack>>> = dataStore.data.map { decodePlaylists(it[Keys.playlists]) }

    val lyricUris: Flow<Map<String, String>> = dataStore.data.map { decodeStringMap(it[Keys.lyricUris]) }

    suspend fun savePlaylist(name: String, tracks: List<MediaTrack>) = safeEdit {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@safeEdit
        val updated = LinkedHashMap(decodePlaylists(it[Keys.playlists]))
        updated[trimmed] = tracks
        it[Keys.playlists] = encodePlaylists(updated)
    }

    suspend fun renamePlaylist(oldName: String, newName: String): Boolean {
        val target = newName.trim()
        if (target.isEmpty() || target == oldName) return false
        var renamed = false
        safeEdit {
            val current = decodePlaylists(it[Keys.playlists])
            val tracks = current[oldName] ?: return@safeEdit
            if (target in current) return@safeEdit
            val updated = linkedMapOf<String, List<MediaTrack>>()
            current.forEach { (key, value) ->
                if (key == oldName) updated[target] = tracks else updated[key] = value
            }
            it[Keys.playlists] = encodePlaylists(updated)
            renamed = true
        }
        return renamed
    }

    /** Appends tracks (skipping duplicates already in the playlist) and returns how many were added. */
    suspend fun addTracksToPlaylist(name: String, tracks: List<MediaTrack>): Int {
        val trimmed = name.trim()
        if (trimmed.isEmpty() || tracks.isEmpty()) return 0
        var addedCount = 0
        safeEdit {
            val updated = LinkedHashMap(decodePlaylists(it[Keys.playlists]))
            val existing = updated[trimmed].orEmpty()
            val existingIds = existing.map { t -> t.id }.toSet()
            val additions = tracks.distinctBy { t -> t.id }.filterNot { t -> t.id in existingIds }
            addedCount = additions.size
            updated[trimmed] = existing + additions
            it[Keys.playlists] = encodePlaylists(updated)
        }
        return addedCount
    }

    suspend fun removeTrackFromPlaylist(name: String, index: Int) = safeEdit {
        val updated = LinkedHashMap(decodePlaylists(it[Keys.playlists]))
        val existing = updated[name]?.toMutableList() ?: return@safeEdit
        val hidden = decodeIdSet(it[Keys.privateIds])
        val target = fullPlaylistIndex(existing.map { t -> t.id }, hidden, index)
        if (target < 0) return@safeEdit
        existing.removeAt(target)
        updated[name] = existing
        it[Keys.playlists] = encodePlaylists(updated)
    }

    suspend fun moveTrackInPlaylist(name: String, from: Int, to: Int) = safeEdit {
        val updated = LinkedHashMap(decodePlaylists(it[Keys.playlists]))
        val existing = updated[name]?.toMutableList() ?: return@safeEdit
        val hidden = decodeIdSet(it[Keys.privateIds])
        val ids = existing.map { t -> t.id }
        val source = fullPlaylistIndex(ids, hidden, from)
        val target = fullPlaylistIndex(ids, hidden, to)
        if (source < 0 || target < 0 || source == target) return@safeEdit
        val item = existing.removeAt(source)
        existing.add(target, item)
        updated[name] = existing
        it[Keys.playlists] = encodePlaylists(updated)
    }

    suspend fun deletePlaylist(name: String) = safeEdit {
        it[Keys.playlists] = encodePlaylists(decodePlaylists(it[Keys.playlists]) - name)
    }

    suspend fun restoreBackup(payload: BackupPayload, replace: Boolean) = safeEdit { prefs ->
        val newPlaylists = if (replace) {
            payload.playlists
        } else {
            val merged = LinkedHashMap(decodePlaylists(prefs[Keys.playlists]))
            payload.playlists.forEach { (name, tracks) ->
                val existing = merged[name].orEmpty()
                val seen = existing.map { t -> t.id }.toSet()
                merged[name] = existing + tracks.filterNot { t -> t.id in seen }
            }
            merged
        }
        prefs[Keys.playlists] = encodePlaylists(newPlaylists)

        val newFavorites = if (replace) {
            payload.favoriteIds
        } else {
            decodeIdSet(prefs[Keys.favoriteIds]) + payload.favoriteIds
        }
        if (newFavorites.isEmpty()) prefs.remove(Keys.favoriteIds)
        else prefs[Keys.favoriteIds] = newFavorites.joinToString("\n")
    }

    suspend fun setLyricUri(trackId: String, uri: String?) = safeEdit { prefs ->
        val updated = LinkedHashMap(decodeStringMap(prefs[Keys.lyricUris]))
        if (uri.isNullOrBlank()) updated.remove(trackId) else updated[trackId] = uri
        if (updated.isEmpty()) prefs.remove(Keys.lyricUris)
        else prefs[Keys.lyricUris] = encodeStringMap(updated)
    }

    suspend fun getLyricUri(trackId: String): String? =
        decodeStringMap(dataStore.data.first()[Keys.lyricUris])[trackId]

    suspend fun rememberSubtitles(track: MediaTrack) = safeEdit {
        val others = decodeTracks(it[Keys.subtitled]).filterNot { old -> old.id == track.id }
        it[Keys.subtitled] = encodeTracks((listOf(track) + others).take(100))
    }

    suspend fun withSavedSubtitles(tracks: List<MediaTrack>): List<MediaTrack> {
        val saved = decodeTracks(dataStore.data.first()[Keys.subtitled]).associateBy { it.id }
        return tracks.map { track -> saved[track.id]?.let { track.copy(subtitles = it.subtitles) } ?: track }
    }

    private fun encodeStringMap(map: Map<String, String>): String = buildJsonObject {
        map.forEach { (k, v) -> put(k, v) }
    }.toString()

    private fun decodeStringMap(raw: String?): Map<String, String> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            kotlinx.serialization.json.Json.parseToJsonElement(raw).jsonObject
                .mapValues { (_, value) -> value.jsonPrimitive.content }
        }.getOrDefault(emptyMap())
    }

    private fun encodePlaylists(playlists: Map<String, List<MediaTrack>>): String = buildJsonObject {
        playlists.forEach { (name, tracks) -> put(name, encodeTracks(tracks)) }
    }.toString()

    private fun decodePlaylists(raw: String?): Map<String, List<MediaTrack>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            kotlinx.serialization.json.Json.parseToJsonElement(raw).jsonObject
                .mapValues { (_, value) -> decodeTracks(value.jsonPrimitive.content) }
        }.getOrDefault(emptyMap())
    }

    // ---- Resume positions ----

    suspend fun savePosition(mediaId: String, positionMs: Long) {
        if (mediaId.isEmpty() || positionMs < MIN_RESUME_MS) return
        safeEdit { prefs ->
            val positions = decodePositions(prefs[Keys.positions]) + (mediaId to positionMs)
            prefs[Keys.positions] = encodePositions(positions)
        }
    }

    suspend fun getPosition(mediaId: String): Long =
        decodePositions(dataStore.data.first()[Keys.positions])[mediaId] ?: 0L

    suspend fun removePosition(mediaId: String) = safeEdit { prefs ->
        prefs[Keys.positions] = encodePositions(decodePositions(prefs[Keys.positions]) - mediaId)
    }

    suspend fun clearPositions() = safeEdit { it.remove(Keys.positions) }

    // ---- Queue ----

    suspend fun saveQueue(queue: SavedQueue) = safeEdit { prefs ->
        prefs[Keys.queue] = TrackCodec.encodeQueue(queue)
    }

    suspend fun clearQueue() = safeEdit { it.remove(Keys.queue) }

    suspend fun loadQueue(): SavedQueue? {
        val raw = dataStore.data.first()[Keys.queue] ?: return null
        val saved = TrackCodec.decodeQueue(raw) ?: return null
        val hidden = decodeIdSet(dataStore.data.first()[Keys.privateIds])
        return saved.without(hidden)
    }

    // ---- Recently opened local files ----

    suspend fun addLocalTrack(track: MediaTrack) = safeEdit { prefs ->
        val existing = decodeTracks(prefs[Keys.localTracks]).filterNot { it.id == track.id }
        prefs[Keys.localTracks] = encodeTracks((listOf(track) + existing).take(MAX_LOCAL_TRACKS))
    }

    /** Saves an app-private copy and updates references that share its stable id. */
    suspend fun storePrivateTrack(track: MediaTrack) = safeEdit { prefs ->
        fun replaceReference(items: List<MediaTrack>) = items.map { current ->
            if (current.id == track.id) track else current
        }

        val local = decodeTracks(prefs[Keys.localTracks]).filterNot { it.id == track.id }
        prefs[Keys.localTracks] = encodeTracks((listOf(track) + local).take(MAX_LOCAL_TRACKS))
        prefs[Keys.privateIds] = (decodeIdSet(prefs[Keys.privateIds]) + track.id).joinToString("\n")
        prefs[Keys.history] = encodeTracks(replaceReference(decodeTracks(prefs[Keys.history])))

        val playlists = decodePlaylists(prefs[Keys.playlists])
        if (playlists.isNotEmpty()) {
            prefs[Keys.playlists] = encodePlaylists(playlists.mapValues { (_, items) -> replaceReference(items) })
        }
        prefs[Keys.queue]?.let { raw ->
            TrackCodec.decodeQueue(raw)?.let { queue ->
                prefs[Keys.queue] = TrackCodec.encodeQueue(queue.copy(items = replaceReference(queue.items)))
            }
        }
    }

    /** Replaces the private copy with its newly restored shared-storage item. */
    suspend fun restorePrivateTrack(originalId: String, track: MediaTrack) = safeEdit { prefs ->
        fun replaceReference(items: List<MediaTrack>) = items.map { current ->
            if (current.id == originalId) track else current
        }

        val local = decodeTracks(prefs[Keys.localTracks])
            .filterNot { it.id == originalId || it.id == track.id }
        prefs[Keys.localTracks] = encodeTracks((listOf(track) + local).take(MAX_LOCAL_TRACKS))
        prefs[Keys.privateIds] = (decodeIdSet(prefs[Keys.privateIds]) - originalId).joinToString("\n")
        prefs[Keys.history] = encodeTracks(replaceReference(decodeTracks(prefs[Keys.history])))

        val favorites = decodeIdSet(prefs[Keys.favoriteIds])
        if (originalId in favorites) {
            prefs[Keys.favoriteIds] = (favorites - originalId + track.id).joinToString("\n")
        }
        val playlists = decodePlaylists(prefs[Keys.playlists])
        if (playlists.isNotEmpty()) {
            prefs[Keys.playlists] = encodePlaylists(playlists.mapValues { (_, items) -> replaceReference(items) })
        }
        prefs[Keys.queue]?.let { raw ->
            TrackCodec.decodeQueue(raw)?.let { queue ->
                prefs[Keys.queue] = TrackCodec.encodeQueue(queue.copy(items = replaceReference(queue.items)))
            }
        }
    }

    suspend fun replaceIptvPlaylist(tracks: List<MediaTrack>) = safeEdit { prefs ->
        require(tracks.isNotEmpty()) { "The playlist has no channels." }
        val sourcePrefix = tracks.first().id.substringBeforeLast('-') + "-"
        val (replaced, existing) = decodeTracks(prefs[Keys.iptvTracks]).partition { it.id.startsWith(sourcePrefix) }
        // Carry favorites and private marks over to the new ids (also upgrades old position-based ids).
        val newIds = tracks.associate { it.uri to it.id }
        val renamed = replaced.mapNotNull { old -> newIds[old.uri]?.let { old.id to it } }.toMap()
        listOf(Keys.favoriteIds, Keys.privateIds).forEach { key ->
            val ids = decodeIdSet(prefs[key])
            if (ids.isNotEmpty()) prefs[key] = ids.map { renamed[it] ?: it }.toSet().joinToString("\n")
        }
        require(existing.size + tracks.size <= MAX_IPTV_CHANNELS) {
            "Remove an IPTV playlist before adding more channels."
        }
        prefs[Keys.iptvTracks] = encodeTracks(tracks + existing)
    }

    suspend fun removeIptvTrack(id: String) = safeEdit { prefs ->
        prefs[Keys.iptvTracks] = encodeTracks(decodeTracks(prefs[Keys.iptvTracks]).filterNot { it.id == id })
    }

    suspend fun removeLocalTrack(id: String) = safeEdit { prefs ->
        prefs[Keys.localTracks] = encodeTracks(decodeTracks(prefs[Keys.localTracks]).filterNot { it.id == id })
    }

    suspend fun addToHistory(track: MediaTrack) = safeEdit { prefs ->
        val updated = (listOf(track) + decodeTracks(prefs[Keys.history]).filterNot { it.id == track.id })
            .take(MAX_HISTORY)
        prefs[Keys.history] = encodeTracks(updated)
    }

    suspend fun renameLocalTrack(id: String, title: String, uri: String? = null) = safeEdit { prefs ->
        val tracks = decodeTracks(prefs[Keys.localTracks]).map {
            if (it.id == id) it.copy(title = title, uri = uri ?: it.uri) else it
        }
        prefs[Keys.localTracks] = encodeTracks(tracks)
    }

    suspend fun removeFromHistory(ids: Collection<String>) = safeEdit { prefs ->
        prefs[Keys.history] = encodeTracks(
            decodeTracks(prefs[Keys.history]).filterNot { it.id in ids }
        )
    }

    /** Adds or removes an item atomically and returns its new favorite state. */
    suspend fun toggleFavorite(id: String): Boolean {
        var nowFavorite = false
        safeEdit { prefs ->
            val favoriteIds = decodeIdSet(prefs[Keys.favoriteIds])
            nowFavorite = id !in favoriteIds
            val updated = if (nowFavorite) favoriteIds + id else favoriteIds - id
            if (updated.isEmpty()) prefs.remove(Keys.favoriteIds)
            else prefs[Keys.favoriteIds] = updated.joinToString("\n")
        }
        return nowFavorite
    }

    suspend fun setFavorites(ids: Collection<String>, favorite: Boolean) = safeEdit { prefs ->
        val current = decodeIdSet(prefs[Keys.favoriteIds])
        val updated = if (favorite) current + ids else current - ids.toSet()
        if (updated.isEmpty()) prefs.remove(Keys.favoriteIds)
        else prefs[Keys.favoriteIds] = updated.joinToString("\n")
    }

    // ---- codecs ----

    private fun encodePositions(positions: Map<String, Long>): String = buildJsonObject {
        positions.forEach { (id, position) -> put(id, position) }
    }.toString()

    private fun decodePositions(raw: String?): Map<String, Long> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            kotlinx.serialization.json.Json.parseToJsonElement(raw).jsonObject
                .mapValues { (_, value) -> value.jsonPrimitive.long }
        }.getOrDefault(emptyMap())
    }

    private fun encodeTracks(tracks: List<MediaTrack>): String =
        kotlinx.serialization.json.buildJsonArray { tracks.forEach { add(TrackCodec.toJson(it)) } }.toString()

    private fun decodeTracks(raw: String?): List<MediaTrack> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            kotlinx.serialization.json.Json.parseToJsonElement(raw)
                .let { it as kotlinx.serialization.json.JsonArray }
                .mapNotNull { TrackCodec.fromJson(it.jsonObject) }
        }.getOrDefault(emptyList())
    }

    private fun decodeIdSet(raw: String?): Set<String> =
        raw?.split('\n')?.filter { it.isNotBlank() }?.toSet().orEmpty()

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val accent = stringPreferencesKey("accent")
        val customAccent = stringPreferencesKey("custom_accent")
        val resume = booleanPreferencesKey("resume")
        val autoplay = booleanPreferencesKey("autoplay")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val videoSort = stringPreferencesKey("video_sort")
        val audioSort = stringPreferencesKey("audio_sort")
        val speed = floatPreferencesKey("speed")
        val captionScale = floatPreferencesKey("caption_scale")
        val captionTextColor = stringPreferencesKey("caption_text_color")
        val captionBackground = stringPreferencesKey("caption_background")
        val positions = stringPreferencesKey("positions")
        val queue = stringPreferencesKey("queue")
        val localTracks = stringPreferencesKey("local_tracks")
        val iptvTracks = stringPreferencesKey("iptv_tracks")
        val history = stringPreferencesKey("history")
        val eqEnabled = booleanPreferencesKey("eq_enabled")
        val eqLevels = stringPreferencesKey("eq_levels")
        val privateIds = stringPreferencesKey("private_ids")
        val favoriteIds = stringPreferencesKey("favorite_ids")
        val pinHash = stringPreferencesKey("pin_hash")
        val biometricUnlockEnabled = booleanPreferencesKey("biometric_unlock_enabled")
        val playlists = stringPreferencesKey("playlists")
        val lyricUris = stringPreferencesKey("lyric_uris")
        val subtitled = stringPreferencesKey("subtitled_tracks")
        val pinFailures = intPreferencesKey("pin_failures")
        val pinLockedUntil = longPreferencesKey("pin_locked_until")
    }

    companion object {
        const val MIN_RESUME_MS = 5_000L
        private const val MAX_LOCAL_TRACKS = 1_000
        private const val MAX_IPTV_CHANNELS = 2_000
        private const val MAX_HISTORY = 15
    }
}
