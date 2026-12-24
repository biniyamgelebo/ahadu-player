package com.zemen.player

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.zemen.player.data.Accent
import com.zemen.player.data.CaptionBackground
import com.zemen.player.data.CaptionTextColor
import com.zemen.player.data.DeviceMedia
import com.zemen.player.data.AppRelease
import com.zemen.player.data.CustomAccent
import com.zemen.player.data.DeviceMediaRepository
import com.zemen.player.data.IptvPlaylistParser
import com.zemen.player.data.OnlineTheme
import com.zemen.player.data.ThemeRepository
import com.zemen.player.data.VersionCompare
import com.zemen.player.data.MediaKind
import com.zemen.player.data.MediaTrack
import com.zemen.player.data.PinHasher
import com.zemen.player.data.PlayerPrefs
import com.zemen.player.data.PlayerSettings
import com.zemen.player.data.SavedQueue
import com.zemen.player.data.ThemeMode
import com.zemen.player.data.TrackCodec
import com.zemen.player.data.TrackCodec.toMediaItem
import com.zemen.player.data.TrackCodec.toTrackOrNull
import com.zemen.player.playback.PlaybackService
import com.zemen.player.ui.PlayerError
import com.zemen.player.ui.PlayerUiState
import com.zemen.player.ui.QueueUiState
import com.zemen.player.ui.TrackChoice
import com.zemen.player.ui.buildTrackChoices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

/** Result of an online update check. */
data class UpdateState(
    val checking: Boolean = false,
    val release: AppRelease? = null,
    val upToDate: Boolean = false,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val apk: java.io.File? = null,
    val error: String? = null,
)

/** State of the online theme catalog screen. */
data class ThemeStoreState(
    val loading: Boolean = false,
    val themes: List<OnlineTheme> = emptyList(),
    val error: String? = null,
)

/**
 * Single UI-side owner of the MediaController connection and all user
 * commands. The service owns actual playback; this class mirrors it into
 * Compose-friendly state.
 */
@androidx.annotation.OptIn(UnstableApi::class)
class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val app: Application get() = getApplication()

    private val prefs = PlayerPrefs(application)

    private val controllerFuture = MediaController.Builder(
        application,
        SessionToken(application, ComponentName(application, PlaybackService::class.java)),
    ).buildAsync()

    private var connectedController: MediaController? = null
    private var autoQuality = true
    private var sleepTimerJob: Job? = null

    private val _controller = MutableStateFlow<MediaController?>(null)
    val controller: StateFlow<MediaController?> = _controller.asStateFlow()

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _queue = MutableStateFlow(QueueUiState())
    val queue: StateFlow<QueueUiState> = _queue.asStateFlow()

    private val _openPlayer = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openPlayer: SharedFlow<Unit> = _openPlayer.asSharedFlow()

    private val _playerVisible = MutableStateFlow(false)
    val playerVisible: StateFlow<Boolean> = _playerVisible.asStateFlow()

    private val _lastClearedQueue = MutableStateFlow<SavedQueue?>(null)
    val lastClearedQueue: StateFlow<SavedQueue?> = _lastClearedQueue.asStateFlow()

    // Undo/redo history for playlist edits (remove, reorder, clear).
    private val _undoStack = MutableStateFlow<List<SavedQueue>>(emptyList())
    private val _redoStack = MutableStateFlow<List<SavedQueue>>(emptyList())
    val undoDepth: StateFlow<Int> =
        _undoStack.map { it.size }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    val redoDepth: StateFlow<Int> =
        _redoStack.map { it.size }.stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    fun setPlayerVisible(visible: Boolean) {
        _playerVisible.value = visible
    }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val settings: StateFlow<PlayerSettings> = prefs.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerSettings())

    private val deviceMediaRepository = DeviceMediaRepository(application)
    private val themeRepository = ThemeRepository()

    private val _themeStore = MutableStateFlow(ThemeStoreState())
    val themeStore: StateFlow<ThemeStoreState> = _themeStore.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateState())
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _iptvImporting = MutableStateFlow(false)
    val iptvImporting: StateFlow<Boolean> = _iptvImporting.asStateFlow()

    private val _deviceMedia = MutableStateFlow(DeviceMedia())
    val deviceMedia: StateFlow<DeviceMedia> = _deviceMedia.asStateFlow()

    fun loadDeviceMedia() {
        viewModelScope.launch {
            _deviceMedia.value = deviceMediaRepository.load()
        }
    }

    val localTracks: StateFlow<List<MediaTrack>> = prefs.localTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val iptvTracks: StateFlow<List<MediaTrack>> = prefs.iptvTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val history: StateFlow<List<MediaTrack>> = prefs.history
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun removeFromHistory(track: MediaTrack) = viewModelScope.launch {
        prefs.removeFromHistory(listOf(track.id))
        _messages.tryEmit("Removed from history")
    }

    fun clearHistory(tracks: List<MediaTrack>, label: String) = viewModelScope.launch {
        if (tracks.isEmpty()) return@launch
        prefs.removeFromHistory(tracks.map { it.id })
        _messages.tryEmit("$label cleared")
    }

    val privateIds: StateFlow<Set<String>> = prefs.privateIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val favoriteIds: StateFlow<Set<String>> = prefs.favoriteIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val pinHash: StateFlow<String?> = prefs.pinHash
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun toggleFavorite(track: MediaTrack) = viewModelScope.launch {
        val favorite = prefs.toggleFavorite(track.id)
        _messages.tryEmit(if (favorite) "Added to favorites" else "Removed from favorites")
    }

    fun setFavorites(tracks: Collection<MediaTrack>, favorite: Boolean) = viewModelScope.launch {
        if (tracks.isEmpty()) return@launch
        prefs.setFavorites(tracks.map { it.id }, favorite)
        _messages.tryEmit(if (favorite) "Added to favorites" else "Removed from favorites")
    }

    init {
        controllerFuture.addListener({
            val mediaController = runCatching { controllerFuture.get() }.getOrNull()
            if (mediaController == null) {
                _messages.tryEmit("Playback service is unavailable")
                return@addListener
            }
            connectedController = mediaController
            _controller.value = mediaController
            mediaController.addListener(playerListener)
            syncFrom(mediaController, forceQueue = true)
            restoreQueueIfNeeded(mediaController)
            applyDefaultSpeed(mediaController)
        }, ContextCompat.getMainExecutor(application))

        viewModelScope.launch {
            while (isActive) {
                val player = connectedController?.takeIf { it.isConnected }
                if (player != null) {
                    syncPosition(player)
                    val repeatA = _uiState.value.repeatA
                    val repeatB = _uiState.value.repeatB
                    if (repeatA != null && repeatB != null && player.currentPosition >= repeatB) {
                        player.seekTo(repeatA)
                    }
                }
                delay(if (_uiState.value.repeatB != null) 200 else 500)
            }
        }
    }

    // ---- mirroring the player into state ----

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)) {
                _uiState.update { it.copy(repeatA = null, repeatB = null) }
            }
            val queueChanged = events.contains(Player.EVENT_TIMELINE_CHANGED) ||
                events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)
            syncFrom(player, forceQueue = queueChanged)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _uiState.update { it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height) }
        }
    }

    private fun syncFrom(player: Player, forceQueue: Boolean = false) {
        val duration = player.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: 0L
        val hasVideo = player.currentTracks.groups.any { group ->
            group.type == C.TRACK_TYPE_VIDEO && (0 until group.length).any { group.isTrackSelected(it) }
        }
        _uiState.update { current ->
            current.copy(
                isConnected = true,
                isPlaying = player.isPlaying,
                isLoading = player.playbackState == Player.STATE_BUFFERING,
                hasVideo = hasVideo,
                positionMs = player.currentPosition.coerceAtLeast(0),
                durationMs = duration,
                bufferedMs = player.bufferedPosition.coerceAtLeast(0),
                bufferedPercent = player.bufferedPercentage,
                isLive = player.isCurrentMediaItemLive,
                speed = player.playbackParameters.speed,
                repeatMode = player.repeatMode,
                shuffle = player.shuffleModeEnabled,
                title = player.mediaMetadata.title?.toString(),
                artist = player.mediaMetadata.artist?.toString(),
                album = player.mediaMetadata.albumTitle?.toString(),
                artworkUri = player.mediaMetadata.artworkUri?.toString(),
                mediaId = player.currentMediaItem?.mediaId,
                error = player.playerError?.let {
                    PlayerError(it.localizedMessage ?: "Playback failed", it.errorCodeName)
                },
                trackChoices = buildTrackChoices(player.currentTracks, player.trackSelectionParameters),
                autoQuality = autoQuality,
                playbackState = player.playbackState,
            )
        }
        if (forceQueue) updateQueue(player)
    }

    private fun syncPosition(player: Player) {
        val duration = player.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: 0L
        _uiState.update {
            it.copy(
                positionMs = player.currentPosition.coerceAtLeast(0),
                durationMs = duration,
                bufferedMs = player.bufferedPosition.coerceAtLeast(0),
                bufferedPercent = player.bufferedPercentage,
                isPlaying = player.isPlaying,
                isLoading = player.playbackState == Player.STATE_BUFFERING,
            )
        }
    }

    private fun updateQueue(player: Player) {
        val items = (0 until player.mediaItemCount).mapNotNull { index ->
            player.getMediaItemAt(index).toTrackOrNull()
        }
        _queue.value = QueueUiState(
            items = items,
            index = if (items.isEmpty()) 0 else player.currentMediaItemIndex.coerceIn(0, items.lastIndex),
        )
    }

    private fun snapshotQueue(player: Player): SavedQueue? {
        if (player.mediaItemCount == 0) return null
        return SavedQueue(
            items = (0 until player.mediaItemCount)
                .mapNotNull { player.getMediaItemAt(it).toTrackOrNull() },
            index = player.currentMediaItemIndex.coerceIn(0, player.mediaItemCount - 1),
            positionMs = player.currentPosition.coerceAtLeast(0),
        )
    }

    private fun recordQueueChange(player: Player) {
        val snapshot = snapshotQueue(player) ?: return
        _undoStack.update { (it + snapshot).takeLast(MAX_QUEUE_HISTORY) }
        _redoStack.value = emptyList()
    }

    private fun applyQueueSnapshot(player: MediaController, snapshot: SavedQueue) {
        if (snapshot.items.isEmpty()) {
            player.clearMediaItems()
            player.stop()
            updateQueue(player)
            return
        }
        val items = snapshot.items.map { it.toMediaItem() }
        player.setMediaItems(items, snapshot.index.coerceIn(0, items.lastIndex), snapshot.positionMs)
        player.prepare()
        updateQueue(player)
    }

    fun undoQueue() = withController { player ->
        val snapshot = _undoStack.value.lastOrNull() ?: return@withController
        _undoStack.update { it.dropLast(1) }
        snapshotQueue(player)?.let { current -> _redoStack.update { it + current } }
        _lastClearedQueue.value = null
        applyQueueSnapshot(player, snapshot)
        _messages.tryEmit("Change undone")
    }

    fun redoQueue() = withController { player ->
        val snapshot = _redoStack.value.lastOrNull() ?: return@withController
        _redoStack.update { it.dropLast(1) }
        snapshotQueue(player)?.let { current -> _undoStack.update { it + current } }
        applyQueueSnapshot(player, snapshot)
        _messages.tryEmit("Change redone")
    }

    private fun restoreQueueIfNeeded(player: MediaController) {
        if (player.mediaItemCount > 0) return
        viewModelScope.launch {
            val saved = prefs.loadQueue() ?: return@launch
            if (saved.items.isEmpty() || player.mediaItemCount > 0) return@launch
            val items = saved.items.map { it.toMediaItem() }
            player.setMediaItems(items, saved.index.coerceIn(0, items.lastIndex), saved.positionMs.coerceAtLeast(0))
            updateQueue(player)
        }
    }

    private fun applyDefaultSpeed(player: MediaController) {
        val speed = settings.value.defaultSpeed
        if (speed != 1f) player.setPlaybackParameters(PlaybackParameters(speed))
    }

    // ---- transport ----

    fun playPause() = withController { player ->
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        if (player.playWhenReady) player.pause() else player.play()
    }

    fun next() = withController { it.seekToNextMediaItem() }

    fun previous() = withController { player ->
        if (player.currentPosition > 3_000) player.seekTo(0) else player.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) = withController { player ->
        val duration = player.duration
        player.seekTo(if (duration > 0) positionMs.coerceIn(0, duration) else positionMs.coerceAtLeast(0))
    }

    fun seekBy(deltaMs: Long) = withController { seekTo(it.currentPosition + deltaMs) }

    fun seekToPercent(percent: Float) = withController { player ->
        if (player.duration > 0) seekTo((player.duration * percent.coerceIn(0f, 1f)).toLong())
    }

    fun setSpeed(speed: Float) = withController {
        it.setPlaybackParameters(PlaybackParameters(speed.coerceIn(0.25f, 3f)))
    }

    fun setDefaultSpeed(speed: Float) {
        setSpeed(speed)
        viewModelScope.launch { prefs.setDefaultSpeed(speed) }
    }

    fun cycleSpeed() = withController { player ->
        val presets = SPEED_PRESETS
        val current = player.playbackParameters.speed
        val next = presets.firstOrNull { it > current + 0.001f } ?: presets.first()
        player.setPlaybackParameters(PlaybackParameters(next))
    }

    fun cycleRepeat() = withController { player ->
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        _messages.tryEmit(
            when (player.repeatMode) {
                Player.REPEAT_MODE_ONE -> "Repeat one"
                Player.REPEAT_MODE_ALL -> "Repeat all"
                else -> "Repeat off"
            }
        )
    }

    fun toggleShuffle() = withController { player ->
        player.shuffleModeEnabled = !player.shuffleModeEnabled
        _messages.tryEmit(if (player.shuffleModeEnabled) "Shuffle on" else "Shuffle off")
    }

    /** True while the music stream is silent, so the speaker icon can reflect it. */
    private val _muted = MutableStateFlow(
        (app.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
            .getStreamVolume(AudioManager.STREAM_MUSIC) == 0
    )
    val muted: StateFlow<Boolean> = _muted.asStateFlow()

    fun adjustVolume(direction: Int) {
        val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val next = (audio.getStreamVolume(AudioManager.STREAM_MUSIC) + direction).coerceIn(0, max)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
        _muted.value = next == 0
    }

    /** Volume to restore when unmuting, so it never jumps louder by itself. */
    private var volumeBeforeMute: Int? = null

    fun toggleMute() {
        val audio = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (current == 0) {
            val restore = volumeBeforeMute?.coerceIn(1, max) ?: (max / 2)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, restore, 0)
            _muted.value = false
            volumeBeforeMute = null
        } else {
            volumeBeforeMute = current
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
            _muted.value = true
        }
    }

    // ---- track selection ----

    fun selectAutoQuality() = withController { player ->
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverridesOfType(C.TRACK_TYPE_VIDEO)
            .build()
        autoQuality = true
        syncFrom(player)
    }

    fun selectVideoChoice(choice: TrackChoice) = withController { player ->
        val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return@withController
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
            .build()
        autoQuality = false
        syncFrom(player)
    }

    fun selectAudioChoice(choice: TrackChoice) = withController { player ->
        val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return@withController
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
            .build()
        syncFrom(player)
    }

    fun selectTextChoice(choice: TrackChoice?) = withController { player ->
        val builder = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        if (choice == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
        } else {
            val group = player.currentTracks.groups.getOrNull(choice.groupIndex) ?: return@withController
            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
        }
        player.trackSelectionParameters = builder.build()
        syncFrom(player)
    }

    fun toggleCaptions() {
        val choices = _uiState.value.trackChoices
        if (choices.text.isEmpty()) return
        val selected = choices.text.firstOrNull { it.isSelected }
        if (choices.captionsEnabled && selected != null) selectTextChoice(null)
        else selectTextChoice(selected ?: choices.text.first())
    }

    // ---- A-B repeat ----

    fun setRepeatPointA() = _uiState.update { it.copy(repeatA = it.positionMs, repeatB = null) }

    fun setRepeatPointB() = _uiState.update { state ->
        val start = state.repeatA
        if (start != null && state.positionMs > start + 1_000) {
            state.copy(repeatB = state.positionMs)
        } else {
            state
        }
    }

    fun clearRepeatPoints() = _uiState.update { it.copy(repeatA = null, repeatB = null) }

    // ---- equalizer and private folder ----

    fun setEqEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setEqEnabled(enabled) }

    fun setEqLevels(levels: List<Float>) = viewModelScope.launch { prefs.setEqLevels(levels) }

    fun setPin(pin: String) = viewModelScope.launch {
        prefs.setPinHash(PinHasher.hash(pin))
        _messages.tryEmit("PIN saved")
    }

    fun verifyPin(pin: String): Boolean = pinHash.value == PinHasher.hash(pin)

    fun addPrivate(track: MediaTrack) = viewModelScope.launch {
        prefs.addPrivateId(track.id)
        _messages.tryEmit("Moved to private")
    }

    fun removePrivate(id: String) = viewModelScope.launch {
        prefs.removePrivateId(id)
        _messages.tryEmit("Exported to the library")
    }

    fun removePrivateAll(ids: Collection<String>) = viewModelScope.launch {
        ids.forEach { prefs.removePrivateId(it) }
        _messages.tryEmit("Exported ${ids.size} ${if (ids.size == 1) "item" else "items"} to the library")
    }

    // ---- queue ----

    fun playNow(track: MediaTrack) {
        val player = connectedController ?: return
        viewModelScope.launch {
            val resume = if (settings.value.resumeEnabled) prefs.getPosition(track.id) else 0L
            val existing = (0 until player.mediaItemCount).firstOrNull {
                player.getMediaItemAt(it).mediaId == track.id
            }
            val index = existing ?: run {
                player.addMediaItem(track.toMediaItem())
                player.mediaItemCount - 1
            }
            player.seekTo(index, resume)
            player.prepare()
            player.play()
            _openPlayer.tryEmit(Unit)
        }
    }

    fun playAll(tracks: List<MediaTrack>, startIndex: Int = 0) {
        val player = connectedController ?: return
        if (tracks.isEmpty()) return
        val index = startIndex.coerceIn(0, tracks.lastIndex)
        viewModelScope.launch {
            val resume = if (settings.value.resumeEnabled) prefs.getPosition(tracks[index].id) else 0L
            player.setMediaItems(tracks.map { it.toMediaItem() }, index, resume)
            player.prepare()
            player.play()
            _openPlayer.tryEmit(Unit)
        }
    }

    fun playQueueItem(index: Int) = withController { player ->
        if (index !in 0 until player.mediaItemCount) return@withController
        player.seekTo(index, 0)
        player.prepare()
        player.play()
        _openPlayer.tryEmit(Unit)
    }

    fun enqueue(track: MediaTrack) = withController { player ->
        player.addMediaItem(track.toMediaItem())
        if (player.mediaItemCount == 1) player.prepare()
        _messages.tryEmit("Added to playlist")
    }

    fun playNext(track: MediaTrack) = withController { player ->
        val index = (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount)
        player.addMediaItem(index, track.toMediaItem())
        _messages.tryEmit("Playing next: ${track.title}")
    }

    fun removeQueueItem(index: Int) = withController { player ->
        if (index !in 0 until player.mediaItemCount) return@withController
        recordQueueChange(player)
        val title = player.getMediaItemAt(index).toTrackOrNull()?.title
        player.removeMediaItem(index)
        if (player.mediaItemCount == 0) player.stop()
        updateQueue(player)
        _messages.tryEmit(title?.let { "Removed $it from playlist" } ?: "Removed from playlist")
    }

    fun moveQueueItem(from: Int, to: Int) = withController { player ->
        if (from !in 0 until player.mediaItemCount || to !in 0 until player.mediaItemCount) {
            return@withController
        }
        recordQueueChange(player)
        player.moveMediaItem(from, to)
        updateQueue(player)
        _messages.tryEmit("Playlist reordered")
    }

    fun clearQueue() = withController { player ->
        if (player.mediaItemCount == 0) return@withController
        recordQueueChange(player)
        _lastClearedQueue.value = SavedQueue(
            items = (0 until player.mediaItemCount).mapNotNull { player.getMediaItemAt(it).toTrackOrNull() },
            index = player.currentMediaItemIndex,
            positionMs = player.currentPosition.coerceAtLeast(0),
        )
        player.clearMediaItems()
        player.stop()
        updateQueue(player)
    }

    fun undoClearQueue() = undoQueue()

    fun restart() = withController { player ->
        player.seekTo(0)
        player.play()
    }

    fun stopPlayback() = withController { player ->
        player.pause()
        player.seekTo(0)
    }

    private fun trackForUri(uri: Uri): MediaTrack {
        val name = queryDisplayName(uri) ?: uri.lastPathSegment ?: "Local media"
        val mimeType = runCatching { app.contentResolver.getType(uri) }.getOrNull()
            ?: uri.lastPathSegment?.substringAfterLast('.', "")?.lowercase()
                ?.takeIf { it.isNotEmpty() }
                ?.let { android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(it) }
        val kind = when {
            mimeType?.startsWith("video/") == true -> MediaKind.Video
            mimeType?.startsWith("audio/") == true -> MediaKind.Audio
            else -> null
        }
        return MediaTrack(
            id = uri.toString(),
            uri = uri.toString(),
            title = name.substringBeforeLast('.').ifBlank { name },
            mimeType = mimeType,
            kind = kind,
        )
    }

    fun addLocalFile(uri: Uri) {
        viewModelScope.launch {
            val track = trackForUri(uri)
            prefs.addLocalTrack(track)
            // The intent can arrive before the media service has connected.
            _controller.filterNotNull().first()
            playNow(track)
        }
    }

    fun importPrivateFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            uris.forEach { uri ->
                val track = trackForUri(uri)
                prefs.addLocalTrack(track)
                prefs.addPrivateId(track.id)
            }
            _messages.tryEmit(
                if (uris.size == 1) "Added 1 file to private"
                else "Added ${uris.size} files to private"
            )
        }
    }

    /** Plays an https media link without saving it to the library. */
    fun openStream(url: String) {
        val uri = runCatching { Uri.parse(url.trim()) }.getOrNull() ?: return
        if (uri.scheme != "https") {
            _messages.tryEmit("Use an https link")
            return
        }
        val track = MediaTrack(
            id = uri.toString(),
            uri = uri.toString(),
            title = uri.lastPathSegment
                ?.substringBefore('?')
                ?.substringBeforeLast('.')
                ?.ifBlank { "Stream" }
                ?: "Stream",
        )
        viewModelScope.launch {
            _controller.filterNotNull().first()
            playNow(track)
        }
    }

    fun importLocalFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            uris.forEach { prefs.addLocalTrack(trackForUri(it)) }
            _messages.tryEmit(
                if (uris.size == 1) "Added 1 file to the library"
                else "Added ${uris.size} files to the library"
            )
        }
    }

    fun importIptvPlaylistUrl(rawUrl: String) {
        val source = rawUrl.trim()
        val parsed = runCatching { URI(source) }.getOrNull()
        if (parsed == null ||
            !(parsed.scheme.equals("http", ignoreCase = true) ||
                parsed.scheme.equals("https", ignoreCase = true)) ||
            parsed.host.isNullOrBlank()
        ) {
            _messages.tryEmit("Enter a valid HTTP or HTTPS playlist URL")
            return
        }
        importIptvPlaylist(source) {
            val connection = URL(source).openConnection() as HttpURLConnection
            connection.connectTimeout = 20_000
            connection.readTimeout = 30_000
            connection.instanceFollowRedirects = true
            connection.useCaches = false
            connection.setRequestProperty(
                "Accept",
                "application/vnd.apple.mpegurl, audio/x-mpegurl, text/plain, */*",
            )
            try {
                if (connection.responseCode !in 200..299) {
                    error("Playlist server returned HTTP ${connection.responseCode}.")
                }
                connection.inputStream.use(::readIptvPlaylist)
            } finally {
                connection.disconnect()
            }
        }
    }

    fun importIptvPlaylistFile(uri: Uri) {
        importIptvPlaylist(uri.toString()) {
            app.contentResolver.openInputStream(uri)?.use(::readIptvPlaylist)
                ?: error("Could not open the selected playlist file.")
        }
    }

    private fun importIptvPlaylist(source: String, readContents: suspend () -> String) {
        if (_iptvImporting.value) return
        viewModelScope.launch {
            _iptvImporting.value = true
            _messages.tryEmit("Importing IPTV playlist…")
            try {
                val contents = withContext(Dispatchers.IO) { readContents() }
                val name = Uri.parse(source).lastPathSegment
                    ?.substringBefore('?')
                    ?.ifBlank { "IPTV playlist" }
                    ?: "IPTV playlist"
                val tracks = IptvPlaylistParser.parse(contents, source, name)
                prefs.replaceIptvPlaylist(tracks)
                _messages.tryEmit("Added ${tracks.size} IPTV channels")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _messages.tryEmit(error.message ?: "Could not import the IPTV playlist")
            } finally {
                _iptvImporting.value = false
            }
        }
    }

    private fun readIptvPlaylist(input: InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (output.size() + count > MAX_IPTV_PLAYLIST_BYTES) {
                error("The IPTV playlist is larger than 8 MB.")
            }
            output.write(buffer, 0, count)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    fun removeIptvTrack(id: String) = viewModelScope.launch {
        prefs.removeIptvTrack(id)
        _messages.tryEmit("IPTV channel removed")
    }

    fun removeLocalTrack(id: String) {
        viewModelScope.launch {
            prefs.removeLocalTrack(id)
            _messages.tryEmit("Removed from library")
        }
    }

    /** Called after the system dialog deleted the media file. */
    fun onTrackDeleted() {
        loadDeviceMedia()
        _messages.tryEmit("File deleted")
    }

    fun notifyDeleteFailed() {
        _messages.tryEmit("Couldn't delete this file")
    }

    fun onTrackRenamed() {
        loadDeviceMedia()
        _messages.tryEmit("Renamed")
    }

    fun notifyRenameFailed() {
        _messages.tryEmit("Couldn't rename this file")
    }

    /** Renames a file that isn't in MediaStore (imported/SAF or plain file). */
    fun renameLocalTrack(track: MediaTrack, newName: String) = viewModelScope.launch {
        val renamedFile = runCatching {
            val uri = Uri.parse(track.uri)
            when (uri.scheme) {
                "content" -> android.provider.DocumentsContract
                    .renameDocument(app.contentResolver, uri, newName) != null
                "file" -> uri.path?.let { path ->
                    val file = java.io.File(path)
                    val extension = file.name.substringAfterLast('.', "")
                    val target = java.io.File(
                        file.parentFile,
                        if (extension.isEmpty()) newName else "$newName.$extension",
                    )
                    file.renameTo(target)
                } == true
                else -> false
            }
        }.getOrDefault(false)
        prefs.renameLocalTrack(track.id, newName)
        _messages.tryEmit(if (renamedFile) "Renamed" else "Renamed inside Ahadu only")
    }

    fun retry() = withController { player ->
        if (player.mediaItemCount == 0) return@withController
        player.prepare()
        player.play()
    }

    fun setSleepTimer(minutes: Int?) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        _uiState.update { it.copy(sleepTimerMinutes = minutes) }
        _messages.tryEmit(if (minutes == null) "Sleep timer off" else "Sleep timer: $minutes min")
        if (minutes == null) return
        sleepTimerJob = viewModelScope.launch {
            delay(minutes * 60_000L)
            connectedController?.pause()
            _uiState.update { it.copy(sleepTimerMinutes = null) }
            _messages.tryEmit("Sleep timer finished")
        }
    }

    fun addSubtitleFile(uri: Uri) {
        val player = connectedController ?: return
        viewModelScope.launch {
            val name = queryDisplayName(uri) ?: uri.lastPathSegment ?: "subtitle"
            val mimeType = TrackCodec.subtitleMimeType(name)
            if (mimeType == null) {
                _messages.tryEmit("Unsupported subtitle format")
                return@launch
            }
            val index = player.currentMediaItemIndex
            if (index !in 0 until player.mediaItemCount) return@launch
            val item = player.getMediaItemAt(index)
            val position = player.currentPosition
            val playWhenReady = player.playWhenReady
            val configuration = MediaItem.SubtitleConfiguration.Builder(uri)
                .setMimeType(mimeType)
                .setLabel(name.substringBeforeLast('.'))
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build()
            val updated = item.buildUpon()
                .setSubtitleConfigurations(item.localConfiguration?.subtitleConfigurations.orEmpty() + configuration)
                .build()
            player.replaceMediaItem(index, updated)
            player.seekTo(index, position)
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .build()
            if (playWhenReady) player.play() else player.pause()
            _messages.tryEmit("Subtitle added: ${name.substringBeforeLast('.')}")
        }
    }

    // ---- settings ----

    fun setThemeMode(mode: ThemeMode) = viewModelScope.launch {
        prefs.setThemeMode(mode)
        _messages.tryEmit("Theme: ${mode.name.lowercase().replaceFirstChar { it.uppercase() }}")
    }
    fun setAccent(accent: Accent) = viewModelScope.launch {
        prefs.setAccent(accent)
        _messages.tryEmit("Accent: ${accent.name}")
    }

    fun loadOnlineThemes(force: Boolean = false) {
        if (_themeStore.value.loading) return
        if (!force && _themeStore.value.themes.isNotEmpty()) return
        _themeStore.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            themeRepository.fetchCatalog()
                .onSuccess { themes -> _themeStore.value = ThemeStoreState(themes = themes) }
                .onFailure { error ->
                    _themeStore.value = ThemeStoreState(error = friendlyNetworkError(error))
                }
        }
    }

    fun applyOnlineTheme(theme: OnlineTheme) = viewModelScope.launch {
        prefs.setCustomAccent(CustomAccent(theme.name, theme.primary, theme.secondary))
        _messages.tryEmit("Theme applied: ${theme.name}")
    }

    fun clearOnlineTheme() = viewModelScope.launch {
        prefs.clearCustomAccent()
        _messages.tryEmit("Back to the built-in colors")
    }

    /** Only runs when the user asks: the update prompt never appears on its own. */
    fun checkForUpdates() {
        if (BuildConfig.DEBUG) {
            _updateState.value = UpdateState(error = DEBUG_UPDATE_MESSAGE)
            return
        }
        if (_updateState.value.checking || _updateState.value.downloading) return
        _updateState.value = UpdateState(checking = true)
        viewModelScope.launch {
            themeRepository.fetchLatestRelease()
                .onSuccess { release ->
                    val upToDate = if (release.buildId > 0) {
                        release.buildId <= BuildConfig.BUILD_ID
                    } else {
                        !VersionCompare.isNewer(release.versionName, BuildConfig.VERSION_NAME)
                    }
                    _updateState.value = UpdateState(release = release, upToDate = upToDate)
                }
                .onFailure { error ->
                    _updateState.value = UpdateState(error = friendlyNetworkError(error))
                }
        }
    }

    fun dismissUpdateCheck() {
        _updateState.value = UpdateState()
    }

    /** Downloads the release APK; the UI installs it once [UpdateState.apk] is set. */
    fun downloadUpdate() {
        if (BuildConfig.DEBUG) {
            _updateState.update { it.copy(error = DEBUG_UPDATE_MESSAGE) }
            return
        }
        val release = _updateState.value.release ?: return
        if (_updateState.value.downloading) return
        val url = release.apkUrl.ifBlank { release.url }
        // Never fetch an update from anywhere but the official release.
        if (!url.startsWith(TRUSTED_UPDATE_BASE)) {
            _updateState.update { it.copy(error = "This update comes from an unknown source.") }
            return
        }
        _updateState.update { it.copy(downloading = true, progress = 0f, error = null) }
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { downloadApk(url) }
            }.onSuccess { file ->
                _updateState.update { it.copy(downloading = false, progress = 1f, apk = file) }
            }.onFailure { error ->
                _updateState.update {
                    it.copy(downloading = false, error = friendlyNetworkError(error))
                }
            }
        }
    }

    fun consumeUpdateApk() = _updateState.update { it.copy(apk = null) }

    fun notifyUpdateInstallFailure() {
        _messages.tryEmit("Android couldn't start the update installer. The downloaded APK is still ready.")
    }

    /** Refuses a downloaded file that isn't actually a newer Ahadu APK. */
    private fun verifyUpdateApk(file: java.io.File) {
        val info = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            app.packageManager.getPackageArchiveInfo(
                file.absolutePath,
                android.content.pm.PackageManager.PackageInfoFlags.of(0),
            )
        } else {
            @Suppress("DEPRECATION")
            app.packageManager.getPackageArchiveInfo(file.absolutePath, 0)
        }
        if (info == null || info.packageName != app.packageName) {
            file.delete()
            error("The downloaded update was not a valid Ahadu build.")
        }
        val code = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            info.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            info.versionCode.toLong()
        }
        if (code < BuildConfig.VERSION_CODE) {
            file.delete()
            error("The downloaded update is older than the installed app.")
        }
    }

    private fun downloadApk(url: String): java.io.File {
        val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
        connection.connectTimeout = 20_000
        connection.readTimeout = 30_000
        connection.instanceFollowRedirects = true
        connection.requestMethod = "GET"
        try {
            if (connection.responseCode !in 200..299) {
                error("Server returned HTTP ${connection.responseCode}")
            }
            val total = connection.contentLengthLong
            val dir = java.io.File(app.cacheDir, "updates").apply { mkdirs() }
            val target = java.io.File(dir, "ahadu-update.apk")
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var copied = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        copied += read
                        if (total > 0) {
                            val progress = (copied.toFloat() / total).coerceIn(0f, 1f)
                            _updateState.update { it.copy(progress = progress) }
                        }
                    }
                }
            }
            if (target.length() == 0L) error("The update file was empty")
            verifyUpdateApk(target)
            return target
        } finally {
            connection.disconnect()
        }
    }
    fun setResumeEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setResumeEnabled(enabled) }
    fun setAutoplayNext(enabled: Boolean) = viewModelScope.launch { prefs.setAutoplayNext(enabled) }
    fun setDynamicColor(enabled: Boolean) = viewModelScope.launch { prefs.setDynamicColor(enabled) }
    fun setVideoSort(sort: String) = viewModelScope.launch { prefs.setVideoSort(sort) }
    fun setAudioSort(sort: String) = viewModelScope.launch { prefs.setAudioSort(sort) }
    fun setCaptionScale(scale: Float) = viewModelScope.launch { prefs.setCaptionScale(scale) }
    fun setCaptionTextColor(color: CaptionTextColor) = viewModelScope.launch { prefs.setCaptionTextColor(color) }
    fun setCaptionBackground(background: CaptionBackground) = viewModelScope.launch { prefs.setCaptionBackground(background) }
    fun clearResumePositions() = viewModelScope.launch {
        prefs.clearPositions()
        _messages.tryEmit("Resume positions cleared")
    }

    /** Turns network/parsing failures into messages users can act on. */
    private fun friendlyNetworkError(error: Throwable): String = when (error) {
        is java.net.UnknownHostException,
        is java.net.ConnectException,
        is java.net.SocketTimeoutException,
        -> "No internet connection. Check your network and try again."
        is org.json.JSONException -> "The server sent an unexpected response. Try again later."
        else -> "Could not connect right now. Try again in a moment."
    }

    // ---- helpers ----

    private fun queryDisplayName(uri: Uri): String? = runCatching {
        app.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
    }.getOrNull()

    private inline fun withController(block: (MediaController) -> Unit) {
        connectedController?.takeIf { it.isConnected }?.let(block)
    }

    override fun onCleared() {
        connectedController?.removeListener(playerListener)
        connectedController = null
        _controller.value = null
        MediaController.releaseFuture(controllerFuture)
        super.onCleared()
    }

    companion object {
        private const val DEBUG_UPDATE_MESSAGE =
            "App updates are only available in the official release build."
        private const val TRUSTED_UPDATE_BASE =
            "https://github.com/biniyamgelebo/ahadu-player/releases/download/"
        private const val MAX_IPTV_PLAYLIST_BYTES = 8 * 1024 * 1024
        private const val MAX_QUEUE_HISTORY = 20
        val SPEED_PRESETS = floatArrayOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)
    }
}
