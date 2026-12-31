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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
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
    val videoSpeed: Float = 1f,
    val audioSpeed: Float = 1f,
    val captionScale: Float = 1f,
    val captionTextColor: CaptionTextColor = CaptionTextColor.White,
    val captionBackground: CaptionBackground = CaptionBackground.Translucent,
    val eqEnabled: Boolean = false,
    val eqLevels: List<Float> = DEFAULT_EQ_LEVELS,
    val bassBoost: Float = 0f,
    val virtualizer: Float = 0f,
    val loudnessGain: Float = 0f,
    val dynamicColor: Boolean = false,
    val videoSort: String = "date",
    val audioSort: String = "name",
    val liteMode: Boolean = false,
    val privateAutoLockMinutes: Int = 0,
    val highQualityThumbnails: Boolean = false,
    val scanAllFolders: Boolean = true,
    val includedScanFolders: Set<String> = emptySet(),
) {
    companion object {
        val DEFAULT_EQ_LEVELS = listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f)
    }
}

/** Local persistence: settings, resume positions, the queue and recently opened files. */
class PlayerPrefs(context: Context) {

    private val appContext = context.applicationContext
    private val cachedThemePrefs = appContext.getSharedPreferences("player_theme_cache", Context.MODE_PRIVATE)

    val cachedThemeMode: ThemeMode
        get() = cachedThemePrefs.getString(THEME_CACHE_KEY, null)
            ?.let { saved -> ThemeMode.entries.firstOrNull { it.name == saved } }
            ?: ThemeMode.Dark

    private fun cacheThemeMode(mode: ThemeMode) {
        if (cachedThemePrefs.getString(THEME_CACHE_KEY, null) == mode.name) return
        cachedThemePrefs.edit().putString(THEME_CACHE_KEY, mode.name).apply()
    }

    @Volatile
    private var damageChecked = false

    /** Before the first write, keeps a copy of any saved JSON that can no longer be read. */
    private suspend fun safeEdit(transform: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) =
        dataStore.edit { prefs ->
            if (!damageChecked) {
                listOf(Keys.localTracks, Keys.history, Keys.playlists, Keys.queue, Keys.subtitled)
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

    private val dataStore = appContext.playerDataStore

    val settings: Flow<PlayerSettings> = dataStore.data.map { prefs ->
        PlayerSettings(
            themeMode = prefs[Keys.theme]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.Dark,
            accent = prefs[Keys.accent]?.let { name -> Accent.entries.firstOrNull { it.name == name } } ?: Accent.Amber,
            customAccent = CustomAccent.decode(prefs[Keys.customAccent]),
            resumeEnabled = prefs[Keys.resume] ?: true,
            autoplayNext = prefs[Keys.autoplay] ?: true,
            defaultSpeed = (prefs[Keys.speed] ?: 1f).finiteIn(0.25f..3f, 1f),
            videoSpeed = (prefs[Keys.videoSpeed] ?: prefs[Keys.speed] ?: 1f).finiteIn(0.25f..3f, 1f),
            audioSpeed = (prefs[Keys.audioSpeed] ?: prefs[Keys.speed] ?: 1f).finiteIn(0.25f..3f, 1f),
            captionScale = (prefs[Keys.captionScale] ?: 1f).finiteIn(0.75f..2f, 1f),
            captionTextColor = prefs[Keys.captionTextColor]?.let { name -> CaptionTextColor.entries.firstOrNull { it.name == name } } ?: CaptionTextColor.White,
            captionBackground = prefs[Keys.captionBackground]?.let { name -> CaptionBackground.entries.firstOrNull { it.name == name } } ?: CaptionBackground.Translucent,
            dynamicColor = prefs[Keys.dynamicColor] ?: false,
            videoSort = prefs[Keys.videoSort] ?: "date",
            audioSort = prefs[Keys.audioSort] ?: "name",
            liteMode = prefs[Keys.liteMode] ?: false,
            privateAutoLockMinutes = (prefs[Keys.privateAutoLockMinutes] ?: 0).coerceIn(0, 60),
            highQualityThumbnails = prefs[Keys.highQualityThumbnails] ?: false,
            scanAllFolders = prefs[Keys.scanAllFolders] ?: true,
            includedScanFolders = decodeIdSet(prefs[Keys.includedScanFolders]),
            eqEnabled = prefs[Keys.eqEnabled] ?: false,
            eqLevels = parseEqLevels(prefs[Keys.eqLevels]),
            bassBoost = (prefs[Keys.bassBoost] ?: 0f).finiteIn(0f..1f, 0f),
            virtualizer = (prefs[Keys.virtualizer] ?: 0f).finiteIn(0f..1f, 0f),
            loudnessGain = (prefs[Keys.loudnessGain] ?: 0f).finiteIn(0f..1f, 0f),
        )
    }.onEach { cacheThemeMode(it.themeMode) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    val localTracks: Flow<List<MediaTrack>> = dataStore.data.map { prefs ->
        decodeTracks(prefs[Keys.localTracks])
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    val history: Flow<List<MediaTrack>> = dataStore.data.map { prefs ->
        decodeTracks(prefs[Keys.history])
    }.distinctUntilChanged().flowOn(Dispatchers.Default)

    val privateIds: Flow<Set<String>> = dataStore.data.map { prefs ->
        decodeIdSet(prefs[Keys.privateIds])
    }.distinctUntilChanged()

    val favoriteIds: Flow<Set<String>> = dataStore.data.map { prefs ->
        decodeIdSet(prefs[Keys.favoriteIds])
    }.distinctUntilChanged()

    val pinHash: Flow<String?> = dataStore.data.map { prefs -> prefs[Keys.pinHash] }.distinctUntilChanged()
    val biometricUnlockEnabled: Flow<Boolean> = dataStore.data.map { prefs ->
        prefs[Keys.biometricUnlockEnabled] ?: false
    }.distinctUntilChanged()

    suspend fun setThemeMode(mode: ThemeMode) {
        cacheThemeMode(mode)
        safeEdit { it[Keys.theme] = mode.name }
    }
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

    suspend fun setLiteMode(enabled: Boolean) = safeEdit { it[Keys.liteMode] = enabled }

    suspend fun setPrivateAutoLockMinutes(minutes: Int) = safeEdit { it[Keys.privateAutoLockMinutes] = minutes.coerceIn(0, 60) }

    suspend fun setHighQualityThumbnails(enabled: Boolean) = safeEdit { it[Keys.highQualityThumbnails] = enabled }
    suspend fun setScanAllFolders(enabled: Boolean) = safeEdit { it[Keys.scanAllFolders] = enabled }
    suspend fun setIncludedScanFolders(folders: Set<String>) = safeEdit { it[Keys.includedScanFolders] = folders.joinToString("\n") }
    suspend fun setDefaultSpeed(speed: Float) = safeEdit { it[Keys.speed] = speed.finiteIn(0.25f..3f, 1f) }
    suspend fun setVideoSpeed(speed: Float) = safeEdit { it[Keys.videoSpeed] = speed.finiteIn(0.25f..3f, 1f) }
    suspend fun setAudioSpeed(speed: Float) = safeEdit { it[Keys.audioSpeed] = speed.finiteIn(0.25f..3f, 1f) }

    suspend fun saveTrackChoice(mediaId: String, type: String, value: String) {
        if (mediaId.isBlank()) return
        safeEdit { prefs ->
            val key = if (type == "audio") Keys.audioTrackChoices else Keys.textTrackChoices
            val map = decodeStringMap(prefs[key]).toMutableMap()
            map[mediaId] = value
            // keep bounded
            while (map.size > 300) {
                val first = map.keys.firstOrNull() ?: break
                map.remove(first)
            }
            prefs[key] = encodeStringMap(map)
        }
    }

    suspend fun getTrackChoice(mediaId: String, type: String): String? {
        if (mediaId.isBlank()) return null
        val prefs = dataStore.data.first()
        val key = if (type == "audio") Keys.audioTrackChoices else Keys.textTrackChoices
        return decodeStringMap(prefs[key])[mediaId]
    }

    suspend fun setCaptionScale(scale: Float) = safeEdit { it[Keys.captionScale] = scale.finiteIn(0.75f..2f, 1f) }
    suspend fun setCaptionTextColor(color: CaptionTextColor) = safeEdit { it[Keys.captionTextColor] = color.name }
    suspend fun setCaptionBackground(background: CaptionBackground) = safeEdit { it[Keys.captionBackground] = background.name }
    suspend fun setEqEnabled(enabled: Boolean) = safeEdit { it[Keys.eqEnabled] = enabled }
    suspend fun setEqLevels(levels: List<Float>) = safeEdit {
        it[Keys.eqLevels] = levels.map { level -> level.finiteIn(0f..1f, 0.5f) }.joinToString(",")
    }
    suspend fun setBassBoost(strength: Float) = safeEdit {
        it[Keys.bassBoost] = strength.coerceIn(0f, 1f)
    }
    suspend fun setVirtualizer(strength: Float) = safeEdit {
        it[Keys.virtualizer] = strength.coerceIn(0f, 1f)
    }
    suspend fun setLoudnessGain(gain: Float) = safeEdit {
        it[Keys.loudnessGain] = gain.coerceIn(0f, 1f)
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

    val playlists: Flow<Map<String, List<MediaTrack>>> = dataStore.data
        .map { decodePlaylists(it[Keys.playlists]) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    val lyricUris: Flow<Map<String, String>> = dataStore.data
        .map { decodeStringMap(it[Keys.lyricUris]) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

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

    private val booleanSettings = listOf(
        Keys.resume, Keys.autoplay, Keys.dynamicColor, Keys.eqEnabled,
        Keys.liteMode, Keys.highQualityThumbnails, Keys.scanAllFolders,
    )
    private val floatSettings = listOf(
        Keys.speed, Keys.videoSpeed, Keys.audioSpeed, Keys.captionScale,
        Keys.bassBoost, Keys.virtualizer, Keys.loudnessGain,
    )
    private val textSettings = listOf(
        Keys.theme, Keys.accent, Keys.customAccent, Keys.videoSort, Keys.audioSort,
        Keys.captionTextColor, Keys.captionBackground, Keys.eqLevels,
        Keys.includedScanFolders,
    )
    private val intSettings = listOf(Keys.privateAutoLockMinutes)

    private val allSettingKeys: List<Preferences.Key<*>> =
        booleanSettings + floatSettings + textSettings + intSettings

    /** Settings, history and resume positions, without anything private. */
    suspend fun backupExtras(payload: BackupPayload): BackupPayload {
        val prefs = dataStore.data.first()
        val hidden = decodeIdSet(prefs[Keys.privateIds])
        val settings = allSettingKeys
            .mapNotNull { key -> prefs[key]?.let { key.name to it.toString() } }.toMap()
        return payload.copy(
            history = decodeTracks(prefs[Keys.history]).filterNot { it.id in hidden },
            positions = decodePositions(prefs[Keys.positions]).filterKeys { it !in hidden },
            settings = settings,
        )
    }

    /** JSON that could not be read and was set aside, or null. */
    val damagedData: Flow<String?> = dataStore.data.map { prefs ->
        prefs.asMap().filterKeys { it.name.startsWith("damaged_") }
            .entries.joinToString("\n\n") { "${it.key.name}\n${it.value}" }
            .ifEmpty { null }
    }.distinctUntilChanged()

    suspend fun restoreBackup(payload: BackupPayload, replace: Boolean) = safeEdit { prefs ->
        if (replace) {
            allSettingKeys.forEach { key -> prefs.remove(key) }
            booleanSettings.forEach { key ->
                payload.settings[key.name]?.toBooleanStrictOrNull()?.let { prefs[key] = it }
            }
            floatSettings.forEach { key ->
                payload.settings[key.name]?.let { raw ->
                    val value = raw.toFloatOrNull()?.takeIf { it.isFinite() } ?: return@let
                    prefs[key] = when (key) {
                        Keys.speed, Keys.videoSpeed, Keys.audioSpeed -> value.coerceIn(0.25f, 3f)
                        Keys.captionScale -> value.coerceIn(0.75f, 2f)
                        Keys.bassBoost, Keys.virtualizer, Keys.loudnessGain -> value.coerceIn(0f, 1f)
                        else -> value
                    }
                }
            }
            textSettings.forEach { key ->
                val raw = payload.settings[key.name] ?: return@forEach
                when (key) {
                    Keys.theme -> ThemeMode.entries.firstOrNull { it.name == raw }?.let { prefs[key] = it.name }
                    Keys.accent -> Accent.entries.firstOrNull { it.name == raw }?.let { prefs[key] = it.name }
                    Keys.captionTextColor -> CaptionTextColor.entries.firstOrNull { it.name == raw }?.let { prefs[key] = it.name }
                    Keys.captionBackground -> CaptionBackground.entries.firstOrNull { it.name == raw }?.let { prefs[key] = it.name }
                    Keys.eqLevels -> prefs[key] = parseEqLevels(raw).joinToString(",")
                    else -> prefs[key] = raw
                }
            }
            intSettings.forEach { key ->
                payload.settings[key.name]?.toIntOrNull()?.let { prefs[key] = it.coerceIn(0, 60) }
            }
        }
        val newHistory = if (replace) payload.history else decodeTracks(prefs[Keys.history]) + payload.history
        if (newHistory.isEmpty()) {
            prefs.remove(Keys.history)
        } else {
            prefs[Keys.history] = encodeTracks(newHistory.distinctBy { it.id }.take(MAX_HISTORY))
        }
        val newPositions = if (replace) payload.positions else payload.positions + decodePositions(prefs[Keys.positions])
        if (newPositions.isEmpty()) {
            prefs.remove(Keys.positions)
        } else {
            prefs[Keys.positions] = encodePositions(newPositions)
        }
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

    private fun removeFromStoredQueue(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        ids: Set<String>,
    ) {
        if (ids.isEmpty()) return
        val saved = prefs[Keys.queue]?.let(TrackCodec::decodeQueue) ?: return
        val remaining = saved.without(ids)
        if (remaining.items.isEmpty()) prefs.remove(Keys.queue)
        else prefs[Keys.queue] = TrackCodec.encodeQueue(remaining)
    }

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
        val hidden = decodeIdSet(prefs[Keys.privateIds])
        prefs[Keys.localTracks] = encodeTracks(
            (listOf(track) + existing).filterIndexed { index, item -> index < MAX_LOCAL_TRACKS || item.id in hidden }
        )
    }

    suspend fun hideTracks(ids: Collection<String>) = safeEdit { prefs ->
        if (ids.isEmpty()) return@safeEdit
        prefs[Keys.privateIds] = (decodeIdSet(prefs[Keys.privateIds]) + ids).joinToString("\n")
    }

    /** Saves app-private copies atomically and updates references sharing their stable ids. */
    suspend fun storePrivateTrack(track: MediaTrack) = storePrivateTracks(listOf(track))

    suspend fun storePrivateTracks(tracks: Collection<MediaTrack>) = safeEdit { prefs ->
        val byId = tracks.associateBy { it.id }
        if (byId.isEmpty()) return@safeEdit
        fun replaceReference(items: List<MediaTrack>) = items.map { current ->
            byId[current.id] ?: current
        }

        val local = decodeTracks(prefs[Keys.localTracks]).filterNot { it.id in byId.keys }
        val hidden = decodeIdSet(prefs[Keys.privateIds]) + byId.keys
        val privateFirst = byId.values.toList() + local
        prefs[Keys.localTracks] = encodeTracks(
            privateFirst.filterIndexed { index, item -> index < MAX_LOCAL_TRACKS || item.id in hidden }
        )
        prefs[Keys.privateIds] = hidden.joinToString("\n")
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

        val isMediaStoreItem = track.uri.startsWith("content://media/")
        val canonicalNew = track.id.replace("/external_primary/", "/external/")
        val local = decodeTracks(prefs[Keys.localTracks])
            .filterNot {
                it.id == originalId ||
                    it.id == track.id ||
                    it.id.replace("/external_primary/", "/external/") == canonicalNew
            }
        val remainingHidden = decodeIdSet(prefs[Keys.privateIds]) - originalId
        // Restored MediaStore items are queried live by DeviceMediaRepository, so
        // keeping a second copy in localTracks caused duplicate entries after unhide.
        val updatedLocal = if (isMediaStoreItem) local else listOf(track) + local
        prefs[Keys.localTracks] = encodeTracks(
            updatedLocal.filterIndexed { index, item ->
                index < MAX_LOCAL_TRACKS || item.id in remainingHidden
            }
        )
        prefs[Keys.privateIds] = remainingHidden.joinToString("\n")
        prefs[Keys.history] = encodeTracks(replaceReference(decodeTracks(prefs[Keys.history])))
        // Refresh legacy channel records too, so an older saved reference
        // cannot retain a deleted app-private URI after Unhide.

        val favorites = decodeIdSet(prefs[Keys.favoriteIds])
        if (originalId in favorites) {
            prefs[Keys.favoriteIds] = (favorites - originalId + track.id).joinToString("\n")
        }
        val positions = decodePositions(prefs[Keys.positions])
        positions[originalId]?.let { position ->
            prefs[Keys.positions] = encodePositions((positions - originalId) + (track.id to position))
        }
        val lyrics = LinkedHashMap(decodeStringMap(prefs[Keys.lyricUris]))
        lyrics.remove(originalId)?.let { lyrics[track.id] = it }
        if (lyrics.isEmpty()) prefs.remove(Keys.lyricUris)
        else prefs[Keys.lyricUris] = encodeStringMap(lyrics)
        val subtitles = decodeTracks(prefs[Keys.subtitled])
        if (subtitles.any { it.id == originalId }) {
            prefs[Keys.subtitled] = encodeTracks(replaceReference(subtitles))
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

    /** Applies one change to the chosen tracks everywhere they are saved. */
    suspend fun updateTracks(ids: Set<String>, change: (MediaTrack) -> MediaTrack) = safeEdit { prefs ->
        fun apply(items: List<MediaTrack>) = items.map { if (it.id in ids) change(it) else it }
        prefs[Keys.localTracks] = encodeTracks(apply(decodeTracks(prefs[Keys.localTracks])))
        prefs[Keys.history] = encodeTracks(apply(decodeTracks(prefs[Keys.history])))
        prefs[Keys.playlists] = encodePlaylists(
            decodePlaylists(prefs[Keys.playlists]).mapValues { (_, tracks) -> apply(tracks) }
        )
        prefs[Keys.subtitled] = encodeTracks(apply(decodeTracks(prefs[Keys.subtitled])))
        prefs[Keys.queue]?.let { raw ->
            TrackCodec.decodeQueue(raw)?.let { queue ->
                prefs[Keys.queue] = TrackCodec.encodeQueue(queue.copy(items = apply(queue.items)))
            }
        }
    }

    /** Forgets deleted private items completely. */
    suspend fun forgetTracks(ids: Set<String>) = safeEdit { prefs ->
        fun drop(items: List<MediaTrack>) = items.filterNot { it.id in ids }
        prefs[Keys.localTracks] = encodeTracks(drop(decodeTracks(prefs[Keys.localTracks])))
        prefs[Keys.history] = encodeTracks(drop(decodeTracks(prefs[Keys.history])))
        prefs[Keys.playlists] = encodePlaylists(
            decodePlaylists(prefs[Keys.playlists]).mapValues { (_, tracks) -> drop(tracks) }
        )
        prefs[Keys.favoriteIds] = (decodeIdSet(prefs[Keys.favoriteIds]) - ids).joinToString("\n")
        prefs[Keys.privateIds] = (decodeIdSet(prefs[Keys.privateIds]) - ids).joinToString("\n")
        prefs[Keys.positions] = encodePositions(decodePositions(prefs[Keys.positions]) - ids)
        val lyrics = decodeStringMap(prefs[Keys.lyricUris]) - ids
        if (lyrics.isEmpty()) prefs.remove(Keys.lyricUris)
        else prefs[Keys.lyricUris] = encodeStringMap(lyrics)
        prefs[Keys.subtitled] = encodeTracks(decodeTracks(prefs[Keys.subtitled]).filterNot { it.id in ids })
        removeFromStoredQueue(prefs, ids)
    }

    suspend fun removeLocalTrack(id: String) = safeEdit { prefs ->
        prefs[Keys.localTracks] = encodeTracks(decodeTracks(prefs[Keys.localTracks]).filterNot { it.id == id })
        removeFromStoredQueue(prefs, setOf(id))
    }

    suspend fun addToHistory(track: MediaTrack) = safeEdit { prefs ->
        val updated = (listOf(track) + decodeTracks(prefs[Keys.history]).filterNot { it.id == track.id })
            .take(MAX_HISTORY)
        prefs[Keys.history] = encodeTracks(updated)
    }

    suspend fun renameLocalTrack(
        id: String,
        title: String,
        uri: String? = null,
        displayName: String? = null,
    ) = updateTracks(setOf(id)) { track ->
        track.copy(
            title = title,
            uri = uri ?: track.uri,
            restoreDisplayName = displayName ?: track.restoreDisplayName,
        )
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

    private fun parseEqLevels(raw: String?): List<Float> {
        val values = raw?.split(',')?.mapNotNull { it.trim().toFloatOrNull() }
            ?: return PlayerSettings.DEFAULT_EQ_LEVELS
        if (values.size != 5 || values.any { !it.isFinite() }) return PlayerSettings.DEFAULT_EQ_LEVELS
        return values.map { it.coerceIn(0f, 1f) }
    }

    private fun Float.finiteIn(range: ClosedFloatingPointRange<Float>, default: Float): Float =
        if (isFinite()) coerceIn(range) else default

    private object Keys {
        val theme = stringPreferencesKey("theme")
        val accent = stringPreferencesKey("accent")
        val customAccent = stringPreferencesKey("custom_accent")
        val resume = booleanPreferencesKey("resume")
        val autoplay = booleanPreferencesKey("autoplay")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val videoSort = stringPreferencesKey("video_sort")
        val audioSort = stringPreferencesKey("audio_sort")
        val liteMode = booleanPreferencesKey("lite_mode")
        val privateAutoLockMinutes = intPreferencesKey("private_auto_lock_minutes")
        val highQualityThumbnails = booleanPreferencesKey("high_quality_thumbnails")
        val scanAllFolders = booleanPreferencesKey("scan_all_folders")
        val includedScanFolders = stringPreferencesKey("included_scan_folders")
        val speed = floatPreferencesKey("speed")
        val videoSpeed = floatPreferencesKey("video_speed")
        val audioSpeed = floatPreferencesKey("audio_speed")
        val audioTrackChoices = stringPreferencesKey("audio_track_choices")
        val textTrackChoices = stringPreferencesKey("text_track_choices")
        val captionScale = floatPreferencesKey("caption_scale")
        val captionTextColor = stringPreferencesKey("caption_text_color")
        val captionBackground = stringPreferencesKey("caption_background")
        val positions = stringPreferencesKey("positions")
        val queue = stringPreferencesKey("queue")
        val localTracks = stringPreferencesKey("local_tracks")
        val history = stringPreferencesKey("history")
        val eqEnabled = booleanPreferencesKey("eq_enabled")
        val eqLevels = stringPreferencesKey("eq_levels")
        val bassBoost = floatPreferencesKey("bass_boost")
        val virtualizer = floatPreferencesKey("virtualizer")
        val loudnessGain = floatPreferencesKey("loudness_gain")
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
        private const val MAX_HISTORY = 15
        private const val THEME_CACHE_KEY = "selected_theme"
    }
}
