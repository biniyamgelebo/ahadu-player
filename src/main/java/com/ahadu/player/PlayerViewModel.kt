package com.ahadu.player

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.net.Uri
import androidx.media3.common.PlaybackException
import java.net.InetAddress
import android.provider.MediaStore
import android.os.Looper
import android.os.Handler
import android.database.ContentObserver
import android.os.SystemClock
import com.ahadu.player.playback.PlaybackTimers
import com.ahadu.player.data.LocalNetwork
import android.os.Build
import android.content.pm.PackageManager
import android.content.ContentValues
import android.provider.OpenableColumns
import android.os.Environment
import android.media.MediaScannerConnection
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.ahadu.player.data.Accent
import com.ahadu.player.data.BackupCodec
import com.ahadu.player.data.BackupPayload
import com.ahadu.player.data.CaptionBackground
import com.ahadu.player.data.CaptionTextColor
import com.ahadu.player.data.DeviceMedia
import com.ahadu.player.data.CustomAccent
import com.ahadu.player.data.DeviceMediaRepository
import com.ahadu.player.data.IptvPlaylistParser
import com.ahadu.player.data.LocalLyricsFinder
import com.ahadu.player.data.Lyrics
import com.ahadu.player.data.OnlineTheme
import com.ahadu.player.cast.CastManager
import com.ahadu.player.cast.CastUiState
import com.ahadu.player.data.ThemeRepository
import com.ahadu.player.data.SubtitleSpec
import com.ahadu.player.data.without
import com.ahadu.player.data.relinkBackup
import com.ahadu.player.data.VersionCompare
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.MediaTrack
import com.ahadu.player.data.PinHasher
import com.ahadu.player.data.PlayerPrefs
import com.ahadu.player.data.PlayerSettings
import com.ahadu.player.data.SavedQueue
import com.ahadu.player.data.ThemeMode
import com.ahadu.player.data.TrackCodec
import com.ahadu.player.data.TrackCodec.toMediaItem
import com.ahadu.player.data.TrackCodec.toTrackOrNull
import com.ahadu.player.playback.PlaybackService
import com.ahadu.player.ui.PlayerError
import com.ahadu.player.ui.PlayerUiState
import com.ahadu.player.ui.QueueUiState
import com.ahadu.player.ui.TrackChoice
import com.ahadu.player.ui.buildTrackChoices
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
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ThemeStoreState(
    val loading: Boolean = false,
    val themes: List<OnlineTheme> = emptyList(),
    val error: String? = null,
)

data class LyricsUiState(
    val trackId: String? = null,
    val lyrics: Lyrics? = null,
    val loading: Boolean = false,
    val isCustomFile: Boolean = false,
)

data class PrivateMoveRequest(
    val token: String,
    val sourceUris: List<Uri>,
)

private data class StagedPrivateMove(
    val tracks: List<MediaTrack>,
    val files: List<File>,
    val completion: CompletableDeferred<Boolean>,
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

    private val _localNetworkRequest = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val localNetworkRequest: SharedFlow<Unit> = _localNetworkRequest.asSharedFlow()
    private val _localNetworkPermissionResult = MutableStateFlow<Boolean?>(null)

    fun onLocalNetworkPermissionResult(granted: Boolean) {
        _localNetworkPermissionResult.value = granted
    }

    private suspend fun ensureLocalNetworkAccess(urls: List<String>): Boolean {
        if (Build.VERSION.SDK_INT < 37 ||
            app.checkSelfPermission(LocalNetwork.PERMISSION) == PackageManager.PERMISSION_GRANTED
        ) return true

        val local = withContext(Dispatchers.IO) {
            val web = urls.filter { it.startsWith("http", ignoreCase = true) }
            web.any { LocalNetwork.isLocal(it) } || web.mapNotNull { Uri.parse(it).host }.distinct().take(5).any { host ->
                runCatching {
                    InetAddress.getByName(host).let { it.isSiteLocalAddress || it.isLinkLocalAddress }
                }.getOrDefault(false)
            }
        }
        if (!local) return true
        _localNetworkPermissionResult.value = null
        _localNetworkRequest.tryEmit(Unit)
        val granted = withTimeoutOrNull(60_000L) {
            _localNetworkPermissionResult.filterNotNull().first()
        } ?: false
        if (!granted) _messages.tryEmit("Allow local network access to use this playlist")
        return granted
    }

    private fun requireLocalNetwork(urls: List<String>) {
        if (Build.VERSION.SDK_INT < 37) return
        if (app.checkSelfPermission(LocalNetwork.PERMISSION) == PackageManager.PERMISSION_GRANTED) return
        viewModelScope.launch(Dispatchers.IO) {
            val web = urls.filter { it.startsWith("http", ignoreCase = true) }
            val local = web.any { LocalNetwork.isLocal(it) } ||
                web.mapNotNull { Uri.parse(it).host }.distinct().take(5).any { host ->
                    runCatching {
                        InetAddress.getByName(host).let { it.isSiteLocalAddress || it.isLinkLocalAddress }
                    }.getOrDefault(false)
                }
            if (local) _localNetworkRequest.tryEmit(Unit)
        }
    }

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val privateMoveMutex = Mutex()
    private val pendingPrivateMoves = mutableMapOf<String, StagedPrivateMove>()
    private val _privateMoveRequests = Channel<PrivateMoveRequest>(Channel.BUFFERED)
    val privateMoveRequests = _privateMoveRequests.receiveAsFlow()

    val settings: StateFlow<PlayerSettings> = prefs.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerSettings())

    private val deviceMediaRepository = DeviceMediaRepository(application)
    private val themeRepository = ThemeRepository()

    private val _themeStore = MutableStateFlow(ThemeStoreState())
    val themeStore: StateFlow<ThemeStoreState> = _themeStore.asStateFlow()

    private val _lyricsState = MutableStateFlow(LyricsUiState())
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    private val castManager: CastManager = CastManager(
        context = application,
        onSessionConnected = { handleCastSessionConnected() },
        onSessionEnded = {
            resumeLocallyAfterCast()
            _messages.tryEmit("Disconnected from Chromecast")
        },
        onMessage = { _messages.tryEmit(it) },
        onFinished = { onCastItemFinished() },
    )

    private fun onCastItemFinished() {
        val player = connectedController ?: return
        if (player.repeatMode == Player.REPEAT_MODE_ONE) {
            castMediaId = null
            player.seekTo(0)
        } else if (settings.value.autoplayNext && player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
        }
    }

    private fun handleCastSessionConnected() {
        val current = _queue.value.current ?: return
        val position = _uiState.value.positionMs
        val wasPlaying = _uiState.value.isPlaying
        castMediaId = current.id
        connectedController?.pause()
        castManager.castTrack(current, position, wasPlaying)
    }

    val castState: StateFlow<CastUiState> = castManager.state

    private var castMediaId: String? = null

    private val casting: Boolean get() = castState.value.connected

    /** Keeps the phone silent and sends new items or play requests to the TV. */
    private fun forwardToCast(player: Player) {
        val controller = connectedController ?: return
        val track = player.currentMediaItem?.toTrackOrNull() ?: return
        if (track.id != castMediaId) {
            val position = player.currentPosition
            castMediaId = track.id
            controller.pause()
            castManager.castTrack(track, position, true)
        } else if (player.playWhenReady) {
            controller.pause()
            castManager.play()
        }
    }

    private fun resumeLocallyAfterCast() {
        val position = _uiState.value.positionMs
        val player = connectedController ?: return
        if (player.currentMediaItem?.mediaId == castMediaId) player.seekTo(position)
        castMediaId = null
    }

    /** Shows the TV's position and play state while casting. */
    private fun syncFromCast() {
        if (!casting) return
        val position = castManager.positionMs() ?: return
        _uiState.update { it.copy(positionMs = position, isPlaying = castManager.isPlaying()) }
    }

    fun castCurrentTrack() {
        val current = _queue.value.current ?: return
        castMediaId = current.id
        connectedController?.pause()
        castManager.castTrack(current, _uiState.value.positionMs, true)
    }

    fun endCastSession() = castManager.endSession()

    private val _iptvImporting = MutableStateFlow(false)
    val iptvImporting: StateFlow<Boolean> = _iptvImporting.asStateFlow()

    private val _deviceMedia = MutableStateFlow(DeviceMedia())
    val deviceMedia: StateFlow<DeviceMedia> = _deviceMedia.asStateFlow()
    private val _deviceMediaLoading = MutableStateFlow(false)
    val deviceMediaLoading: StateFlow<Boolean> = _deviceMediaLoading.asStateFlow()

    private var libraryLoaded = false
    private var deviceMediaLoaded = false
    private var deviceMediaLoadGeneration = 0
    private var deviceMediaLoadJob: Job? = null
    private var refreshJob: Job? = null

    /** Reloads the library shortly after files are added, renamed or deleted. */
    private val libraryObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            if (!libraryLoaded) return
            refreshJob?.cancel()
            refreshJob = viewModelScope.launch {
                delay(1_000)
                refreshDeviceMedia()
            }
        }
    }.also {
        application.contentResolver.registerContentObserver(MediaStore.Files.getContentUri("external"), true, it)
    }

    fun loadDeviceMedia() {
        if (!hasDeviceMediaPermission()) {
            onMediaAccessRevoked()
            return
        }
        libraryLoaded = true
        if (deviceMediaLoaded || deviceMediaLoadJob?.isActive == true) return
        requestDeviceMediaLoad()
    }

    fun refreshDeviceMedia() {
        if (!hasDeviceMediaPermission()) {
            onMediaAccessRevoked()
            return
        }
        libraryLoaded = true
        if (deviceMediaLoadJob?.isActive == true) return
        deviceMediaLoaded = false
        requestDeviceMediaLoad()
    }

    fun onMediaAccessRevoked() {
        libraryLoaded = false
        refreshJob?.cancel()
        deviceMediaLoadGeneration++
        deviceMediaLoadJob?.cancel()
        deviceMediaLoaded = false
        _deviceMedia.value = DeviceMedia()
        _deviceMediaLoading.value = false
    }

    private fun requestDeviceMediaLoad() {
        val generation = ++deviceMediaLoadGeneration
        _deviceMediaLoading.value = true
        deviceMediaLoadJob = viewModelScope.launch {
            try {
                _deviceMedia.value = deviceMediaRepository.load()
                if (generation == deviceMediaLoadGeneration) deviceMediaLoaded = true
            } finally {
                if (generation == deviceMediaLoadGeneration) _deviceMediaLoading.value = false
            }
        }
    }

    private fun hasDeviceMediaPermission(): Boolean = when {
        Build.VERSION.SDK_INT >= 34 -> listOf(
            android.Manifest.permission.READ_MEDIA_VIDEO,
            android.Manifest.permission.READ_MEDIA_AUDIO,
            android.Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
        ).any { app.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        Build.VERSION.SDK_INT >= 33 -> listOf(
            android.Manifest.permission.READ_MEDIA_VIDEO,
            android.Manifest.permission.READ_MEDIA_AUDIO,
        ).any { app.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
        else -> app.checkSelfPermission(android.Manifest.permission.READ_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED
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
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    val favoriteIds: StateFlow<Set<String>> = prefs.favoriteIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val pinHash: StateFlow<String?> = prefs.pinHash
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val biometricUnlockEnabled: StateFlow<Boolean> = prefs.biometricUnlockEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setBiometricUnlockEnabled(enabled: Boolean) = viewModelScope.launch {
        prefs.setBiometricUnlockEnabled(enabled)
    }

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
        // Defer cast initialization to avoid blocking app launch
        viewModelScope.launch(Dispatchers.Main) {
            castManager.initialize()
        }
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
                    syncFromCast()
                }
                delay(500)
            }
        }
    }

    init {
        viewModelScope.launch {
            PlaybackTimers.sleep.collect { sleep ->
                _uiState.update { it.copy(sleepTimerMinutes = sleep?.minutes) }
            }
        }
        viewModelScope.launch {
            PlaybackTimers.loop.collect { loop ->
                _uiState.update { it.copy(repeatA = loop.startMs, repeatB = loop.endMs) }
            }
        }
        viewModelScope.launch {
            PlaybackTimers.subtitleOffsetMs.collect { offset ->
                _uiState.update { it.copy(subtitleOffsetMs = offset) }
            }
        }
        viewModelScope.launch {
            _queue.map { it.current }.collect { track ->
                loadLyricsFor(track)
            }
        }
    }

    // ---- mirroring the player into state ----

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            val queueChanged = events.contains(Player.EVENT_TIMELINE_CHANGED) ||
                events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)
            syncFrom(player, forceQueue = queueChanged)
            if (casting) forwardToCast(player)
            syncFromCast()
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
                    PlayerError(playbackErrorMessage(it), it.errorCodeName)
                },
                trackChoices = buildTrackChoices(player.currentTracks, player.trackSelectionParameters),
                autoQuality = autoQuality,
                playbackState = player.playbackState,
            )
        }
        if (forceQueue) updateQueue(player)
    }

    private fun playbackErrorMessage(error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        -> "Can't reach this stream. Check your connection and try again."
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS -> "The server refused this stream. It may be offline."
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND -> "This file was moved or deleted."
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION -> "Ahadu no longer has access to this file. Add it again."
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        -> "This phone can't play this file format."
        else -> "Playback failed. Try again."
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
        if (casting) {
            castManager.togglePlayback()
            return@withController
        }
        player.currentMediaItem?.toTrackOrNull()?.let { requireLocalNetwork(listOf(it.uri)) }
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        if (player.playWhenReady) player.pause() else player.play()
    }

    fun next() = withController { it.seekToNextMediaItem() }

    fun previous() = withController { player ->
        val position = if (casting) _uiState.value.positionMs else player.currentPosition
        if (position > 3_000) seekTo(0) else player.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) = withController { player ->
        val duration = player.duration
        val target = if (duration > 0) positionMs.coerceIn(0, duration) else positionMs.coerceAtLeast(0)
        if (casting) castManager.seekTo(target) else player.seekTo(target)
    }

    fun seekBy(deltaMs: Long) = withController {
        seekTo((if (casting) _uiState.value.positionMs else it.currentPosition) + deltaMs)
    }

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

    fun setRepeatPointA() {
        PlaybackTimers.loop.value = PlaybackTimers.Loop(startMs = _uiState.value.positionMs)
    }

    fun setRepeatPointB() {
        val start = PlaybackTimers.loop.value.startMs ?: return
        val end = _uiState.value.positionMs
        if (end > start + 1_000) PlaybackTimers.loop.value = PlaybackTimers.Loop(start, end)
    }

    fun clearRepeatPoints() {
        PlaybackTimers.loop.value = PlaybackTimers.Loop()
    }

    // ---- equalizer and private folder ----

    fun setEqEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setEqEnabled(enabled) }

    fun setEqLevels(levels: List<Float>) = viewModelScope.launch { prefs.setEqLevels(levels) }

    fun setPin(pin: String) = viewModelScope.launch {
        if (pin.length !in 4..8 || pin.any { !it.isDigit() }) {
            _messages.tryEmit("Use a PIN with 4–8 digits")
            return@launch
        }
        prefs.setPinHash(withContext(Dispatchers.Default) { PinHasher.hash(pin) })
        _messages.tryEmit("PIN saved")
    }

    /** Calls [onResult] with null on success, or with the message to show. */
    fun verifyPin(pin: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            if (pin.isEmpty()) {
                onResult("Enter your PIN")
                return@launch
            }
            val stored = pinHash.value ?: return@launch
            val waitMs = prefs.pinLockRemainingMs()
            if (waitMs > 0) {
                onResult("Too many tries. Wait ${waitMs / 1000 + 1} seconds.")
                return@launch
            }
            val correct = withContext(Dispatchers.Default) { PinHasher.verify(pin, stored) }
            prefs.recordPinAttempt(correct)
            if (correct && PinHasher.isLegacy(stored)) {
                prefs.setPinHash(withContext(Dispatchers.Default) { PinHasher.hash(pin) })
            }
            onResult(if (correct) null else "Wrong PIN · try again")
        }
    }

    fun addPrivate(track: MediaTrack) = viewModelScope.launch {
        if (pinHash.value == null) {
            _messages.tryEmit("Set a PIN before moving items to private")
            return@launch
        }
        privateMoveMutex.withLock { moveTracksToPrivate(listOf(track)) }
    }

    fun securePrivateFiles(tracks: List<MediaTrack>) = viewModelScope.launch {
        if (pinHash.value == null) {
            _messages.tryEmit("Set a PIN before moving items to private")
            return@launch
        }
        privateMoveMutex.withLock { moveTracksToPrivate(tracks) }
    }

    fun setPinAndAddPrivate(pin: String, track: MediaTrack) = viewModelScope.launch {
        if (pin.length !in 4..8 || pin.any { !it.isDigit() }) {
            _messages.tryEmit("Use a PIN with 4–8 digits")
            return@launch
        }
        prefs.setPinHash(withContext(Dispatchers.Default) { PinHasher.hash(pin) })
        _messages.tryEmit("PIN saved")
        privateMoveMutex.withLock { moveTracksToPrivate(listOf(track)) }
    }

    private suspend fun moveTracksToPrivate(tracks: List<MediaTrack>) {
        if (tracks.isEmpty()) return
        val streamTracks = mutableListOf<MediaTrack>()
        val stagedTracks = mutableListOf<MediaTrack>()
        val mediaStoreTracks = mutableListOf<MediaTrack>()
        val mediaStoreFiles = mutableListOf<File>()
        val mediaStoreUris = mutableListOf<Uri>()
        var failed = 0

        for (track in tracks.distinctBy { it.id }) {
            val source = Uri.parse(track.uri)
            if (source.scheme.equals("http", true) || source.scheme.equals("https", true)) {
                // Streams have no local source file. The private PIN still
                // keeps them out of the rest of Ahadu's UI.
                streamTracks += track
                continue
            }
            if (isInPrivateStorage(source)) {
                stagedTracks += track
                continue
            }
            if (source.scheme !in setOf("content", "file")) {
                failed++
                continue
            }

            val staged = try {
                copyIntoPrivateStorage(track)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
            if (staged == null) {
                failed++
                continue
            }
            val (privateTrack, privateFile) = staged
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                source.scheme == "content" && source.authority == "media"
            ) {
                mediaStoreTracks += privateTrack
                mediaStoreFiles += privateFile
                mediaStoreUris += source
            } else if (deleteSource(source)) {
                stagedTracks += privateTrack
            } else {
                // The original is still public, so don't claim it was hidden.
                withContext(Dispatchers.IO) { privateFile.delete() }
                failed++
            }
        }

        if (stagedTracks.isNotEmpty()) savePrivateTracks(stagedTracks)
        if (streamTracks.isNotEmpty()) {
            streamTracks.forEach { prefs.addPrivateId(it.id) }
            removeFromQueues(streamTracks.map { it.id }.toSet())
            _messages.tryEmit(
                if (streamTracks.size == 1) "Moved to the private section"
                else "Moved ${streamTracks.size} streams to the private section"
            )
        }
        if (mediaStoreTracks.isNotEmpty()) {
            val token = UUID.randomUUID().toString()
            val completion = CompletableDeferred<Boolean>()
            pendingPrivateMoves[token] = StagedPrivateMove(
                tracks = mediaStoreTracks,
                files = mediaStoreFiles,
                completion = completion,
            )
            _messages.tryEmit("Confirm moving the selected file to private storage")
            _privateMoveRequests.send(PrivateMoveRequest(token, mediaStoreUris))
            completion.await()
        }
        when {
            failed > 0 && stagedTracks.isEmpty() && mediaStoreTracks.isEmpty() ->
                _messages.tryEmit("Couldn't move the file. The original was left in place.")
            failed > 0 -> _messages.tryEmit("Some items couldn't be moved; their originals were left in place")
        }
    }

    private suspend fun savePrivateTracks(tracks: List<MediaTrack>) {
        for (track in tracks) prefs.storePrivateTrack(track)
        removeFromQueues(tracks.map { it.id }.toSet())
        refreshDeviceMedia()
        _messages.tryEmit(
            if (tracks.size == 1) "Moved to private storage"
            else "Moved ${tracks.size} items to private storage"
        )
    }

    /** Called after Android's MediaStore delete confirmation has completed. */
    fun completePrivateMove(token: String, deleted: Boolean) {
        val pending = pendingPrivateMoves.remove(token) ?: return
        viewModelScope.launch {
            try {
                if (deleted) savePrivateTracks(pending.tracks)
                else {
                    withContext(Dispatchers.IO) { pending.files.forEach { it.delete() } }
                    _messages.tryEmit("Move cancelled. The original file is unchanged.")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _messages.tryEmit("Couldn't update the private library")
            } finally {
                pending.completion.complete(deleted)
            }
        }
    }

    private suspend fun copyIntoPrivateStorage(track: MediaTrack): Pair<MediaTrack, File> =
        withContext(Dispatchers.IO) {
            val source = Uri.parse(track.uri)
            val directory = File(app.filesDir, "private_media")
            check(directory.exists() || directory.mkdirs()) { "Could not create private storage" }
            val mimeType = track.mimeType ?: app.contentResolver.getType(source)
            val input = when (source.scheme) {
                "content" -> app.contentResolver.openInputStream(source)
                "file" -> source.path?.let(::File)?.let(::FileInputStream)
                else -> null
            } ?: error("Could not read the selected file")
            val extension = source.lastPathSegment
                ?.substringAfterLast('.', "")
                ?.lowercase()
                ?.takeIf { it.matches(Regex("[a-z0-9]{1,10}")) }
                ?: mimeType
                    ?.let(android.webkit.MimeTypeMap.getSingleton()::getExtensionFromMimeType)
                    ?.takeIf { it.matches(Regex("[a-z0-9]{1,10}")) }
            val destination = File(
                directory,
                UUID.randomUUID().toString() + extension?.let { ".$it" }.orEmpty(),
            )
            try {
                input.use { sourceStream ->
                    FileOutputStream(destination).use { output -> sourceStream.copyTo(output) }
                }
            } catch (error: Throwable) {
                destination.delete()
                throw error
            }
            track.copy(
                uri = Uri.fromFile(destination).toString(),
                mimeType = mimeType,
                folder = "Private folder",
                restoreDisplayName = track.restoreDisplayName
                    ?: queryDisplayName(source)
                    ?: source.lastPathSegment?.substringAfterLast('/')
                    ?: track.title,
            ) to destination
        }

    /** Copies an app-private vault file back to shared storage before removing its private marker. */
    private suspend fun restoreFromPrivateStorage(track: MediaTrack): MediaTrack = withContext(Dispatchers.IO) {
        val source = Uri.parse(track.uri)
        check(isInPrivateStorage(source)) { "This item is not stored in Ahadu's private files" }
        val privateFile = File(source.path ?: error("Private file path is unavailable"))
        val mimeType = track.mimeType
            ?: android.webkit.MimeTypeMap.getSingleton()
                .getMimeTypeFromExtension(privateFile.extension.lowercase())
            ?: "application/octet-stream"
        val kind = track.kind ?: if (mimeType.startsWith("audio/")) MediaKind.Audio else MediaKind.Video
        val extension = privateFile.extension.takeIf { it.matches(Regex("[A-Za-z0-9]{1,10}")) }
        val candidateName = track.restoreDisplayName?.substringAfterLast('/')?.substringAfterLast('\\')
            ?.takeIf { it.isNotBlank() }
            ?: track.title.trim().takeIf { it.isNotBlank() }
            ?: "Media"
        val displayName = if (candidateName.contains('.') || extension == null) candidateName
        else "$candidateName.$extension"
        val defaultFolder = if (kind == MediaKind.Audio) "Music/Ahadu" else "Movies/Ahadu"
        val relativePath = track.restoreRelativePath
            ?.takeIf { it.isNotBlank() && !it.startsWith('/') && !it.contains("..") }
            ?.let { if (it.endsWith('/')) it else "$it/" }
            ?: "$defaultFolder/"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (kind == MediaKind.Audio) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                if (kind == MediaKind.Audio) put(MediaStore.Audio.Media.IS_MUSIC, 1)
            }
            val destination = app.contentResolver.insert(collection, values)
                ?: error("Could not create a shared-storage file")
            try {
                privateFile.inputStream().use { input ->
                    app.contentResolver.openOutputStream(destination, "w")
                        ?.use { output -> input.copyTo(output) }
                        ?: error("Could not write the restored file")
                }
                val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                check(app.contentResolver.update(destination, published, null, null) > 0) {
                    "Could not finish restoring the file"
                }
            } catch (error: Throwable) {
                runCatching { app.contentResolver.delete(destination, null, null) }
                throw error
            }
            return@withContext track.copy(
                id = destination.toString(),
                uri = destination.toString(),
                mimeType = mimeType,
                kind = kind,
                folder = relativePath.trimEnd('/').substringAfterLast('/'),
                restoreDisplayName = displayName,
                restoreRelativePath = relativePath,
            )
        }

        check(ContextCompat.checkSelfPermission(app, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
            PackageManager.PERMISSION_GRANTED) { "Allow storage access to restore this file" }
        val root = if (kind == MediaKind.Audio) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        }
        val targetDirectory = File(root, "Ahadu")
        check(targetDirectory.exists() || targetDirectory.mkdirs()) { "Could not create the shared folder" }
        var destinationFile = File(targetDirectory, displayName)
        if (destinationFile.exists()) {
            val base = displayName.substringBeforeLast('.', displayName)
            val suffix = displayName.substringAfterLast('.', "").takeIf { it != displayName }
            var index = 1
            do {
                val name = if (suffix == null) "$base ($index)" else "$base ($index).$suffix"
                destinationFile = File(targetDirectory, name)
                index++
            } while (destinationFile.exists())
        }
        try {
            privateFile.inputStream().use { input ->
                destinationFile.outputStream().use { output -> input.copyTo(output) }
            }
            val scannedUri = suspendCancellableCoroutine { continuation ->
                MediaScannerConnection.scanFile(
                    app,
                    arrayOf(destinationFile.absolutePath),
                    arrayOf(mimeType),
                ) { _, scanned ->
                    if (continuation.isActive) continuation.resume(scanned)
                }
            }
            val uri = scannedUri ?: Uri.fromFile(destinationFile)
            track.copy(
                id = uri.toString(),
                uri = uri.toString(),
                mimeType = mimeType,
                kind = kind,
                folder = "Ahadu",
                restoreDisplayName = destinationFile.name,
                restoreRelativePath = relativePath,
            )
        } catch (error: Throwable) {
            destinationFile.delete()
            throw error
        }
    }

    private fun isInPrivateStorage(uri: Uri): Boolean {
        val path = uri.path ?: return false
        val privateDirectory = File(app.filesDir, "private_media")
        return runCatching {
            File(path).canonicalPath.startsWith(privateDirectory.canonicalPath + File.separator)
        }.getOrDefault(false)
    }

    private suspend fun deleteSource(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            when (uri.scheme) {
                "content" -> {
                    val documentDeleted = runCatching {
                        if (android.provider.DocumentsContract.isDocumentUri(app, uri)) {
                            android.provider.DocumentsContract.deleteDocument(app.contentResolver, uri)
                        } else false
                    }.getOrDefault(false)
                    documentDeleted || app.contentResolver.delete(uri, null, null) > 0
                }
                "file" -> uri.path?.let(::File)?.delete() == true
                else -> false
            }
        }.getOrDefault(false)
    }

    /** Called when the app leaves the screen, so private items don't stay loaded. */
    fun unloadPrivateItems() {
        viewModelScope.launch {
            val hidden = prefs.privateIds.first()
            if (_queue.value.items.any { it.id in hidden }) removeFromQueues(hidden)
        }
    }

    private fun removeFromQueues(hidden: Set<String>) {
        _undoStack.update { stack -> stack.map { it.without(hidden) } }
        _redoStack.update { stack -> stack.map { it.without(hidden) } }
        _lastClearedQueue.update { it?.without(hidden) }
        withController { player ->
            for (index in player.mediaItemCount - 1 downTo 0) {
                if (player.getMediaItemAt(index).mediaId in hidden) player.removeMediaItem(index)
            }
            if (player.mediaItemCount == 0) player.stop()
            updateQueue(player)
        }
    }

    fun unhidePrivate(tracks: Collection<MediaTrack>) = viewModelScope.launch {
        var restored = 0
        var failed = 0
        for (track in tracks.distinctBy { it.id }) {
            val uri = Uri.parse(track.uri)
            if (!isInPrivateStorage(uri)) {
                // Streams and legacy hidden library entries have no app-private file to copy back.
                prefs.removePrivateId(track.id)
                restored++
                continue
            }
            try {
                val restoredTrack = restoreFromPrivateStorage(track)
                prefs.restorePrivateTrack(track.id, restoredTrack)
                restored++
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                failed++
            }
        }
        if (restored > 0 && failed == 0) {
            _messages.tryEmit(if (restored == 1) "Restored to shared storage" else "Restored $restored items to shared storage")
        } else if (restored > 0) {
            _messages.tryEmit("Restored $restored items; $failed could not be restored and remain in Private")
        } else if (failed > 0) {
            _messages.tryEmit("Could not restore the file. It remains in Private")
        }
        if (restored > 0) refreshDeviceMedia()
    }

    // ---- subtitle timing adjustment ----

    fun adjustSubtitleOffset(deltaMs: Long) = setSubtitleOffset(PlaybackTimers.subtitleOffsetMs.value + deltaMs)

    fun setSubtitleOffset(offsetMs: Long) {
        val clamped = offsetMs.coerceIn(-MAX_SUBTITLE_OFFSET_MS, MAX_SUBTITLE_OFFSET_MS)
        PlaybackTimers.subtitleOffsetMs.value = clamped
        reparseSubtitlesAtCurrentPosition()
        val label = if (clamped == 0L) "Subtitles synced (0.0 s)"
        else String.format(java.util.Locale.US, "Subtitle timing: %+.1f s", clamped / 1000f)
        _messages.tryEmit(label)
    }

    fun resetSubtitleOffset() = setSubtitleOffset(0L)

    private fun reparseSubtitlesAtCurrentPosition() = withController { player ->
        val index = player.currentMediaItemIndex
        if (index !in 0 until player.mediaItemCount) return@withController
        val position = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        // Replacing the item forces Media3 to re-read and re-parse subtitle samples with the new offset.
        val item = player.getMediaItemAt(index)
        player.replaceMediaItem(index, item)
        player.seekTo(index, position)
        player.prepare()
        if (wasPlaying) player.play() else player.pause()
    }

    // ---- local .lrc lyrics ----

    private var lyricsJob: Job? = null

    private fun loadLyricsFor(track: MediaTrack?) {
        lyricsJob?.cancel()
        if (track == null) {
            _lyricsState.value = LyricsUiState()
            return
        }
        lyricsJob = viewModelScope.launch {
            _lyricsState.value = LyricsUiState(trackId = track.id, loading = true)
            val savedUri = prefs.getLyricUri(track.id)
            val result = withContext(Dispatchers.IO) {
                if (!savedUri.isNullOrBlank()) {
                    val uri = Uri.parse(savedUri)
                    val label = queryDisplayName(uri) ?: "Saved lyrics"
                    val loaded = LocalLyricsFinder.readUri(app, uri, label)
                    if (loaded != null) return@withContext loaded to true
                }
                LocalLyricsFinder.findCompanion(app, track) to false
            }
            _lyricsState.value = LyricsUiState(
                trackId = track.id,
                lyrics = result.first,
                loading = false,
                isCustomFile = result.second,
            )
        }
    }

    fun attachLyricsFile(uri: Uri) {
        val track = _queue.value.current ?: return
        viewModelScope.launch {
            runCatching {
                app.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            val label = queryDisplayName(uri) ?: uri.lastPathSegment ?: "Lyrics"
            val parsed = withContext(Dispatchers.IO) {
                LocalLyricsFinder.readUri(app, uri, label)
            }
            if (parsed == null) {
                _messages.tryEmit("Couldn't read lyrics from this file")
                return@launch
            }
            prefs.setLyricUri(track.id, uri.toString())
            _lyricsState.value = LyricsUiState(
                trackId = track.id,
                lyrics = parsed,
                loading = false,
                isCustomFile = true,
            )
            _messages.tryEmit("Lyrics loaded: $label")
        }
    }

    fun clearLyricsForCurrentTrack() {
        val track = _queue.value.current ?: return
        viewModelScope.launch {
            prefs.setLyricUri(track.id, null)
            loadLyricsFor(track)
            _messages.tryEmit("Lyrics removed")
        }
    }

    // ---- saved playlists ----

    val playlists: StateFlow<Map<String, List<MediaTrack>>> = prefs.playlists
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    fun savePlaylist(name: String) = viewModelScope.launch {
        val items = _queue.value.items
        if (name.isBlank() || items.isEmpty()) return@launch
        val base = name.trim()
        val taken = prefs.playlists.first().keys
        val unique = if (base !in taken) base
        else generateSequence(2) { it + 1 }.map { "$base ($it)" }.first { it !in taken }
        prefs.savePlaylist(unique, items)
        _messages.tryEmit("Playlist saved as \"$unique\"")
    }

    fun createPlaylist(name: String, initialTracks: List<MediaTrack> = emptyList()) = viewModelScope.launch {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@launch
        if (trimmed in playlists.value) {
            _messages.tryEmit("A playlist named \"$trimmed\" already exists")
            return@launch
        }
        prefs.savePlaylist(trimmed, initialTracks)
        _messages.tryEmit("Playlist created: $trimmed")
    }

    fun renamePlaylist(oldName: String, newName: String) = viewModelScope.launch {
        val trimmed = newName.trim()
        if (trimmed.isEmpty() || trimmed == oldName) return@launch
        if (prefs.renamePlaylist(oldName, trimmed)) {
            _messages.tryEmit("Renamed to \"$trimmed\"")
        } else {
            _messages.tryEmit("Couldn't rename — name may already exist")
        }
    }

    fun addTrackToPlaylist(name: String, track: MediaTrack) = viewModelScope.launch {
        val added = prefs.addTracksToPlaylist(name, listOf(track))
        _messages.tryEmit(
            if (added > 0) "Added to \"$name\"" else "Already in \"$name\""
        )
    }

    fun addTracksToPlaylist(name: String, tracks: List<MediaTrack>) = viewModelScope.launch {
        if (tracks.isEmpty()) return@launch
        val added = prefs.addTracksToPlaylist(name, tracks)
        _messages.tryEmit(
            when (added) {
                0 -> "All selected items are already in \"$name\""
                1 -> "Added 1 item to \"$name\""
                else -> "Added $added items to \"$name\""
            }
        )
    }

    fun removeTrackFromPlaylist(name: String, index: Int) = viewModelScope.launch {
        prefs.removeTrackFromPlaylist(name, index)
    }

    fun moveTrackInPlaylist(name: String, from: Int, to: Int) = viewModelScope.launch {
        prefs.moveTrackInPlaylist(name, from, to)
    }

    fun playPlaylist(name: String, startIndex: Int = 0) = viewModelScope.launch {
        val hidden = prefs.privateIds.first()
        val tracks = playlists.value[name].orEmpty().filterNot { it.id in hidden }
        if (tracks.isEmpty()) {
            _messages.tryEmit("This playlist is empty")
            return@launch
        }
        playAll(tracks, startIndex)
    }

    fun deletePlaylist(name: String) = viewModelScope.launch {
        prefs.deletePlaylist(name)
        _messages.tryEmit("Playlist deleted")
    }

    // ---- backup & restore ----

    fun exportBackup(uri: Uri) = viewModelScope.launch {
        val result = runCatching {
            val hidden = prefs.privateIds.first()
            val favorites = prefs.favoriteIds.first() - hidden
            val known = runCatching { deviceMediaRepository.load() }.getOrNull()
                ?.let { it.videos + it.audio }.orEmpty() +
                prefs.localTracks.first() + prefs.iptvTracks.first()
            val payload = BackupPayload(
                playlists = prefs.playlists.first().mapValues { (_, tracks) -> tracks.filterNot { it.id in hidden } },
                favoriteIds = favorites,
                favoriteTracks = known.filter { it.id in favorites }.distinctBy { it.id },
            )
            val json = BackupCodec.encode(payload)
            withContext(Dispatchers.IO) {
                app.contentResolver.openOutputStream(uri, "wt")?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Could not write to the selected file.")
            }
            payload
        }
        result.onSuccess { payload ->
            _messages.tryEmit(
                "Backed up ${payload.playlists.size} playlists and ${payload.favoriteIds.size} favorites"
            )
        }.onFailure { error ->
            _messages.tryEmit(error.message ?: "Backup failed")
        }
    }

    fun readBackup(uri: Uri, onLoaded: (BackupPayload) -> Unit) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val raw = app.contentResolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        if (out.size() + n > BackupPayload.MAX_BACKUP_BYTES) {
                            error("Backup file is larger than 8 MB.")
                        }
                        out.write(buf, 0, n)
                    }
                    out.toString(Charsets.UTF_8.name())
                } ?: error("Could not open the selected file.")
                BackupCodec.decode(raw).getOrThrow()
            }
        }
        result.onSuccess(onLoaded)
            .onFailure { _messages.tryEmit(it.message ?: "Could not read backup file") }
    }

    fun applyBackup(payload: BackupPayload, replace: Boolean) = viewModelScope.launch {
        val library = runCatching { deviceMediaRepository.load() }.getOrNull()
            ?.let { it.videos + it.audio }.orEmpty()
        prefs.restoreBackup(relinkBackup(payload, library), replace)
        _messages.tryEmit(
            if (replace) {
                "Restored ${payload.playlists.size} playlists and ${payload.favoriteIds.size} favorites"
            } else {
                "Merged ${payload.playlists.size} playlists and ${payload.favoriteIds.size} favorites"
            }
        )
    }

    // ---- queue ----

    fun playNow(track: MediaTrack) {
        requireLocalNetwork(listOf(track.uri))
        val player = connectedController ?: return
        viewModelScope.launch {
            val resume = if (settings.value.resumeEnabled) prefs.getPosition(track.id) else 0L
            val existing = (0 until player.mediaItemCount).firstOrNull {
                player.getMediaItemAt(it).mediaId == track.id
            }
            val index = existing ?: run {
                player.addMediaItem(prefs.withSavedSubtitles(listOf(track)).first().toMediaItem())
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
        requireLocalNetwork(tracks.map { it.uri })
        val index = startIndex.coerceIn(0, tracks.lastIndex)
        viewModelScope.launch {
            val resume = if (settings.value.resumeEnabled) prefs.getPosition(tracks[index].id) else 0L
            player.setMediaItems(prefs.withSavedSubtitles(tracks).map { it.toMediaItem() }, index, resume)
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
            restoreDisplayName = name,
        )
    }

    fun addLocalFile(uri: Uri) {
        viewModelScope.launch {
            val track = trackForUri(uri)
            // Temporary access from another app would leave a broken library entry.
            val lasting = uri.scheme == "file" || uri.authority == "media" ||
                app.contentResolver.persistedUriPermissions.any { it.uri == uri }
            if (lasting) prefs.addLocalTrack(track)
            // The intent can arrive before the media service has connected.
            _controller.filterNotNull().first()
            playNow(track)
        }
    }

    fun importPrivateFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            if (pinHash.value == null) {
                _messages.tryEmit("Set a PIN before adding items to private")
                return@launch
            }
            // Keep the exact document URI chosen by the user. Matching by
            // filename and size could select a different duplicate for deletion.
            val tracks = uris.map(::trackForUri)
            privateMoveMutex.withLock { moveTracksToPrivate(tracks) }
        }
    }

    /** Plays a direct HTTP(S) media link without saving it to the library. */
    fun openStream(url: String) {
        val uri = runCatching { Uri.parse(url.trim()) }.getOrNull()
        val scheme = uri?.scheme?.lowercase()
        if (uri == null || scheme !in setOf("http", "https") || uri.host.isNullOrBlank()) {
            _messages.tryEmit("Enter a valid HTTP or HTTPS media link")
            return
        }
        val extension = uri.lastPathSegment
            ?.substringAfterLast('.', "")
            ?.lowercase()
            .orEmpty()
        val mimeType = when (extension) {
            "m3u8" -> MimeTypes.APPLICATION_M3U8
            "mpd" -> MimeTypes.APPLICATION_MPD
            else -> null
        }
        val kind = when (extension) {
            "mp3", "m4a", "m4b", "aac", "ogg", "oga", "opus", "flac", "wav", "wma" -> MediaKind.Audio
            "mp4", "m4v", "mov", "mkv", "webm", "ts", "m3u8", "mpd" -> MediaKind.Video
            else -> null
        }
        val track = MediaTrack(
            id = uri.toString(),
            uri = uri.toString(),
            title = uri.lastPathSegment
                ?.substringBeforeLast('.')
                ?.takeIf { it.isNotBlank() }
                ?: uri.host.orEmpty().ifBlank { "Stream" },
            mimeType = mimeType,
            kind = kind,
            isLive = extension == "m3u8",
        )
        viewModelScope.launch {
            if (!ensureLocalNetworkAccess(listOf(uri.toString()))) return@launch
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
            connection.setRequestProperty("User-Agent", "AhaduMediaPlayer/${BuildConfig.VERSION_NAME}")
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
                if (!ensureLocalNetworkAccess(listOf(source))) return@launch
                val contents = withContext(Dispatchers.IO) { readContents() }
                val name = Uri.parse(source).lastPathSegment
                    ?.substringBefore('?')
                    ?.ifBlank { "IPTV playlist" }
                    ?: "IPTV playlist"
                val tracks = withContext(Dispatchers.Default) { IptvPlaylistParser.parse(contents, source, name) }
                prefs.replaceIptvPlaylist(tracks)
                _messages.tryEmit(
                    if (tracks.size == IptvPlaylistParser.MAX_CHANNELS) "Added the first ${tracks.size} IPTV channels"
                    else "Added ${tracks.size} IPTV channels"
                )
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
        refreshDeviceMedia()
        _messages.tryEmit("File deleted")
    }

    fun notifyDeleteFailed() {
        _messages.tryEmit("Couldn't delete this file")
    }

    fun onTrackRenamed() {
        refreshDeviceMedia()
        _messages.tryEmit("Renamed")
    }

    fun notifyRenameFailed() {
        _messages.tryEmit("Couldn't rename this file")
    }

    /** Renames a file that isn't in MediaStore (imported/SAF or plain file). */
    fun renameLocalTrack(track: MediaTrack, newName: String) = viewModelScope.launch {
        var newUri: String? = null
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
                    file.renameTo(target).also { if (it) newUri = Uri.fromFile(target).toString() }
                } == true
                else -> false
            }
        }.getOrDefault(false)
        prefs.renameLocalTrack(track.id, newName, newUri)
        _messages.tryEmit(if (renamedFile) "Renamed" else "Renamed inside Ahadu only")
    }

    fun retry() = withController { player ->
        if (player.mediaItemCount == 0) return@withController
        player.prepare()
        player.play()
    }

    fun setSleepTimer(minutes: Int?) {
        PlaybackTimers.sleep.value = minutes?.let {
            PlaybackTimers.Sleep(it, SystemClock.elapsedRealtime() + it * 60_000L)
        }
        _messages.tryEmit(if (minutes == null) "Sleep timer off" else "Sleep timer: $minutes min")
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
            val track = item.toTrackOrNull() ?: return@launch
            val subtitle = SubtitleSpec(
                uri = uri.toString(),
                mimeType = mimeType,
                label = name.substringBeforeLast('.'),
            )
            // Stored on the track, so it survives a saved and restored queue.
            val withSubtitle = track.copy(subtitles = track.subtitles + subtitle)
            prefs.rememberSubtitles(withSubtitle)
            val updated = withSubtitle.toMediaItem()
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

    fun checkForUpdate() = viewModelScope.launch {
        _messages.tryEmit("Checking for updates…")
        themeRepository.fetchLatestRelease()
            .onSuccess { release ->
                val newer = release.buildId > BuildConfig.BUILD_ID && BuildConfig.BUILD_ID > 0 ||
                    VersionCompare.isNewer(release.versionName, BuildConfig.VERSION_NAME)
                if (!newer) {
                    _messages.tryEmit("You have the latest version")
                    return@onSuccess
                }
                _messages.tryEmit("Version ${release.versionName} is available")
                val page = release.url.takeIf { it.startsWith("https://github.com/biniyamgelebo/") }
                    ?: "https://github.com/biniyamgelebo/ahadu-player/releases/latest"
                runCatching {
                    app.startActivity(
                        android.content.Intent(android.content.Intent.ACTION_VIEW, Uri.parse(page))
                            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
            .onFailure { _messages.tryEmit("Couldn't check for updates") }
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
        castManager.release()
        app.contentResolver.unregisterContentObserver(libraryObserver)
        connectedController?.removeListener(playerListener)
        connectedController = null
        _controller.value = null
        MediaController.releaseFuture(controllerFuture)
        super.onCleared()
    }

    companion object {
        private const val MAX_IPTV_PLAYLIST_BYTES = 8 * 1024 * 1024
        private const val MAX_QUEUE_HISTORY = 20
        const val MAX_SUBTITLE_OFFSET_MS = 30_000L
        val SPEED_PRESETS = floatArrayOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)
    }
}
