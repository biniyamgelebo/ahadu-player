package com.ahadu.player

import android.app.Application
import android.app.RecoverableSecurityException
import android.content.ComponentName
import android.content.Context
import android.content.IntentSender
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
import com.ahadu.player.data.BackupCrypto
import com.ahadu.player.data.CaptionBackground
import com.ahadu.player.data.CaptionTextColor
import com.ahadu.player.data.DeviceMedia
import com.ahadu.player.data.CustomAccent
import com.ahadu.player.data.DeviceMediaCache
import com.ahadu.player.data.DeviceMediaRepository
import com.ahadu.player.data.LocalLyricsFinder
import com.ahadu.player.data.Lyrics
import com.ahadu.player.data.OnlineTheme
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
import com.ahadu.player.data.StorageAccess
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
import kotlinx.coroutines.flow.distinctUntilChanged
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
import java.util.UUID
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class ThemeStoreState(
    val loading: Boolean = false,
    val themes: List<OnlineTheme> = emptyList(),
    val error: String? = null,
)

data class PlayerSettingsState(
    val settings: PlayerSettings = PlayerSettings(),
    val loaded: Boolean = false,
)

data class MediaTransferRequest(
    val token: String,
    val uris: List<Uri>,
    val intentSender: IntentSender? = null,
)

data class DeviceFolderOption(
    val name: String,
    val relativePath: String,
    val count: Int,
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
    val intentSender: IntentSender? = null,
)

private data class StagedPrivateMove(
    val tracks: List<MediaTrack>,
    val files: List<File>,
    val completion: CompletableDeferred<Boolean>,
    val sourceUris: List<Uri>,
    val retryDeleteAfterApproval: Boolean,
    val announce: Boolean = true,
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

    private var controllerFuture: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
    private var controllerConnectionStarted = false
    private var pendingControllerAction: ((MediaController) -> Unit)? = null

    private var connectedController: MediaController? = null
    private var autoQuality = true
    private var appliedTrackPrefsForMediaId: String? = null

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
        if (visible) refreshMuteState()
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
    private val _privateMoveRequest = MutableStateFlow<PrivateMoveRequest?>(null)
    val privateMoveRequest: StateFlow<PrivateMoveRequest?> = _privateMoveRequest.asStateFlow()

    fun dismissPrivateMovePrompt(token: String) {
        if (_privateMoveRequest.value?.token == token) _privateMoveRequest.value = null
    }

    private data class PendingMediaTransfer(
        val tracks: List<MediaTrack>,
        val targetRelativePath: String,
        val displayFolder: String,
        val copy: Boolean,
        val completion: CompletableDeferred<Boolean>,
    )

    private val pendingMediaTransfers = mutableMapOf<String, PendingMediaTransfer>()
    private val _mediaTransferRequest = MutableStateFlow<MediaTransferRequest?>(null)
    val mediaTransferRequest: StateFlow<MediaTransferRequest?> = _mediaTransferRequest.asStateFlow()

    fun dismissMediaTransferPrompt(token: String) {
        if (_mediaTransferRequest.value?.token == token) _mediaTransferRequest.value = null
    }

    fun completeMediaTransfer(token: String, granted: Boolean) {
        val transfer = pendingMediaTransfers.remove(token) ?: return
        dismissMediaTransferPrompt(token)
        transfer.completion.complete(granted)
    }

    val settingsState: StateFlow<PlayerSettingsState> = prefs.settings
        .map { PlayerSettingsState(settings = it, loaded = true) }
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            PlayerSettingsState(settings = PlayerSettings(themeMode = prefs.cachedThemeMode)),
        )

    val settings: StateFlow<PlayerSettings> = settingsState
        .map { it.settings }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PlayerSettings())

    private val deviceMediaRepository = DeviceMediaRepository(application)
    private val deviceMediaCache = DeviceMediaCache(application)
    private val themeRepository = ThemeRepository()

    private val _themeStore = MutableStateFlow(ThemeStoreState())
    val themeStore: StateFlow<ThemeStoreState> = _themeStore.asStateFlow()

    private val _lyricsState = MutableStateFlow(LyricsUiState())
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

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
    private var libraryObserverRegistered = false
    private val libraryObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            if (!libraryLoaded) return
            refreshJob?.cancel()
            refreshJob = viewModelScope.launch {
                delay(1_000)
                refreshDeviceMedia()
            }
        }
    }

    private fun ensureLibraryObserverRegistered() {
        if (libraryObserverRegistered) return
        app.contentResolver.registerContentObserver(
            MediaStore.Files.getContentUri("external"),
            true,
            libraryObserver,
        )
        libraryObserverRegistered = true
    }

    fun loadDeviceMedia() {
        if (!hasDeviceMediaPermission()) {
            onMediaAccessRevoked()
            return
        }
        libraryLoaded = true
        ensureLibraryObserverRegistered()
        if (deviceMediaLoadJob?.isActive == true) return
        if (deviceMediaLoaded) return
        requestDeviceMediaLoad(forceRefresh = false)
    }

    fun refreshDeviceMedia() {
        if (!hasDeviceMediaPermission()) {
            onMediaAccessRevoked()
            return
        }
        libraryLoaded = true
        ensureLibraryObserverRegistered()
        if (deviceMediaLoadJob?.isActive == true) return
        deviceMediaLoaded = false
        requestDeviceMediaLoad(forceRefresh = true)
    }

    private var rawDeviceMedia = DeviceMedia()

    fun availableScanFolders(): List<String> =
        (rawDeviceMedia.videos.mapNotNull { it.folder } + rawDeviceMedia.audio.mapNotNull { it.folder })
            .distinct()
            .sorted()

    private fun applyDeviceMediaFilter() {
        val s = settings.value
        _deviceMedia.value = if (s.scanAllFolders || s.includedScanFolders.isEmpty()) {
            rawDeviceMedia
        } else {
            val allowed = s.includedScanFolders
            rawDeviceMedia.copy(
                videos = rawDeviceMedia.videos.filter { it.folder in allowed },
                audio = rawDeviceMedia.audio.filter { it.folder in allowed },
            )
        }
    }

    fun onMediaAccessRevoked() {
        libraryLoaded = false
        refreshJob?.cancel()
        deviceMediaLoadGeneration++
        deviceMediaLoadJob?.cancel()
        deviceMediaLoaded = false
        rawDeviceMedia = DeviceMedia()
        _deviceMedia.value = DeviceMedia()
        _deviceMediaLoading.value = false
    }

    private fun requestDeviceMediaLoad(forceRefresh: Boolean = false) {
        val generation = ++deviceMediaLoadGeneration
        val hasExisting = rawDeviceMedia.videos.isNotEmpty() || rawDeviceMedia.audio.isNotEmpty()
        deviceMediaLoadJob = viewModelScope.launch {
            try {
                var cacheAgeMs = Long.MAX_VALUE
                if (!hasExisting) {
                    val cached = runCatching { deviceMediaCache.read() }.getOrNull()
                    if (cached != null && generation == deviceMediaLoadGeneration) {
                        rawDeviceMedia = cached.media
                        cacheAgeMs = (System.currentTimeMillis() - cached.scannedAtMs).coerceAtLeast(0L)
                        applyDeviceMediaFilter()
                        // Show cached library immediately; refresh silently in background.
                        _deviceMediaLoading.value = false
                    } else {
                        _deviceMediaLoading.value = true
                    }
                } else {
                    _deviceMediaLoading.value = false
                }

                // VLC-style: use cached library instantly and skip frequent rescans.
                val shouldScan = forceRefresh || !hasExisting || cacheAgeMs > 10 * 60 * 1000L
                if (!shouldScan) {
                    deviceMediaLoaded = true
                    return@launch
                }

                // Refresh from MediaStore (silent when cache already shown).
                val videos = runCatching { deviceMediaRepository.loadVideos() }.getOrDefault(emptyList())
                if (generation != deviceMediaLoadGeneration) return@launch
                rawDeviceMedia = rawDeviceMedia.copy(videos = videos)
                applyDeviceMediaFilter()
                _deviceMediaLoading.value = false

                val audio = runCatching { deviceMediaRepository.loadAudio() }.getOrDefault(emptyList())
                if (generation != deviceMediaLoadGeneration) return@launch
                rawDeviceMedia = rawDeviceMedia.copy(audio = audio)
                applyDeviceMediaFilter()
                deviceMediaLoaded = true
                deviceMediaCache.write(rawDeviceMedia)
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

    data class PrivatePinState(val loaded: Boolean = false, val hash: String? = null)

    /** One atomic state prevents the Private screen from seeing "no PIN" before storage loads. */
    val privatePinState: StateFlow<PrivatePinState> = prefs.pinHash
        .map { PrivatePinState(loaded = true, hash = it) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PrivatePinState())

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

    fun initializePlaybackController() {
        if (controllerConnectionStarted || connectedController?.isConnected == true) return
        controllerConnectionStarted = true
        val future = MediaController.Builder(
            app,
            SessionToken(app, ComponentName(app, PlaybackService::class.java)),
        ).buildAsync()
        controllerFuture = future
        future.addListener({
            val mediaController = runCatching { future.get() }.getOrNull()
            if (mediaController == null) {
                controllerConnectionStarted = false
                controllerFuture = null
                _messages.tryEmit("Playback service is unavailable. Tap play to retry.")
                return@addListener
            }
            connectedController = mediaController
            _controller.value = mediaController
            mediaController.addListener(playerListener)
            syncFrom(mediaController, forceQueue = true)
            restoreQueueIfNeeded(mediaController)
            applyDefaultSpeed(mediaController)
            pendingControllerAction?.let { action ->
                pendingControllerAction = null
                runCatching { action(mediaController) }
                    .onFailure { _messages.tryEmit("Couldn't start playback") }
            }
        }, ContextCompat.getMainExecutor(app))
    }

    init {
        viewModelScope.launch {
            while (isActive) {
                val player = connectedController?.takeIf { it.isConnected }
                val visible = _playerVisible.value
                val sleep = PlaybackTimers.sleep.value
                // Only poll playback position while the player screen is on-screen;
                // background playback does not need 2 Hz Compose state updates.
                if (player != null && visible) {
                    val shouldSync = player.isPlaying || player.playbackState == Player.STATE_BUFFERING
                    if (shouldSync) {
                        syncPosition(player)
                    }
                }
                // Round to whole seconds so the sleep timer doesn't force a
                // recomposition every 500 ms.
                val remaining = sleep?.let {
                    ((it.endsAtMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L) / 1_000L) * 1_000L
                }
                _uiState.update { state ->
                    if (state.sleepTimerRemainingMs == remaining) state else state.copy(sleepTimerRemainingMs = remaining)
                }
                delay(
                    when {
                        visible -> 500L
                        sleep != null -> 1_000L
                        else -> 2_000L
                    }
                )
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
            _queue.map { it.current }.distinctUntilChanged().collect { track ->
                loadLyricsFor(track)
            }
        }
    }

    // ---- mirroring the player into state ----

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val player = connectedController ?: return
            appliedTrackPrefsForMediaId = null
            val speed = preferredSpeedFor(mediaItem?.toTrackOrNull()?.kind)
            if (kotlin.math.abs(player.playbackParameters.speed - speed) > 0.001f) {
                player.setPlaybackParameters(PlaybackParameters(speed))
            }
        }

        override fun onEvents(player: Player, events: Player.Events) {
            val queueChanged = events.contains(Player.EVENT_TIMELINE_CHANGED) ||
                events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION)
            val tracksChanged = events.contains(Player.EVENT_TRACKS_CHANGED) ||
                events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION) ||
                events.contains(Player.EVENT_TRACK_SELECTION_PARAMETERS_CHANGED)
            syncFrom(player, forceQueue = queueChanged, tracksChanged = tracksChanged)
        }


        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) = Unit

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _uiState.update { it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height) }
        }
    }

    private fun syncFrom(
        player: Player,
        forceQueue: Boolean = false,
        tracksChanged: Boolean = true,
    ) {
        val duration = player.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: 0L
        val selectedVideo = player.currentTracks.groups.any { group ->
            group.type == C.TRACK_TYPE_VIDEO && (0 until group.length).any { group.isTrackSelected(it) }
        }
        val currentKind = player.currentMediaItem?.toTrackOrNull()?.kind
        val hasVideo = when (currentKind) {
            MediaKind.Audio -> false
            MediaKind.Video -> true
            null -> selectedVideo
        }
        val title = player.mediaMetadata.title?.toString()
        val artist = player.mediaMetadata.artist?.toString()
        val album = player.mediaMetadata.albumTitle?.toString()
        val artworkUri = player.mediaMetadata.artworkUri?.toString()
        val mediaId = player.currentMediaItem?.mediaId
        val error = player.playerError?.let { PlayerError(playbackErrorMessage(it), it.errorCodeName) }
        val positionMs = player.currentPosition.coerceAtLeast(0)
        val bufferedMs = player.bufferedPosition.coerceAtLeast(0)
        val bufferedPercent = player.bufferedPercentage
        val isPlaying = player.isPlaying
        val isLoading = player.playbackState == Player.STATE_BUFFERING
        val isLive = player.isCurrentMediaItemLive
        val speed = player.playbackParameters.speed
        val repeatMode = player.repeatMode
        val shuffle = player.shuffleModeEnabled
        val playbackState = player.playbackState

        val nextChoicesForApply = if (tracksChanged) buildTrackChoices(player.currentTracks, player.trackSelectionParameters) else null
        _uiState.update { current ->
            val nextChoices = nextChoicesForApply ?: current.trackChoices
            if (!tracksChanged &&
                current.isConnected &&
                current.isPlaying == isPlaying &&
                current.isLoading == isLoading &&
                current.hasVideo == hasVideo &&
                current.positionMs == positionMs &&
                current.durationMs == duration &&
                current.bufferedMs == bufferedMs &&
                current.bufferedPercent == bufferedPercent &&
                current.isLive == isLive &&
                current.speed == speed &&
                current.repeatMode == repeatMode &&
                current.shuffle == shuffle &&
                current.title == title &&
                current.artist == artist &&
                current.album == album &&
                current.artworkUri == artworkUri &&
                current.mediaId == mediaId &&
                current.error == error &&
                current.autoQuality == autoQuality &&
                current.playbackState == playbackState
            ) return@update current

            current.copy(
                isConnected = true,
                isPlaying = isPlaying,
                isLoading = isLoading,
                hasVideo = hasVideo,
                positionMs = positionMs,
                durationMs = duration,
                bufferedMs = bufferedMs,
                bufferedPercent = bufferedPercent,
                isLive = isLive,
                speed = speed,
                repeatMode = repeatMode,
                shuffle = shuffle,
                title = title,
                artist = artist,
                album = album,
                artworkUri = artworkUri,
                mediaId = mediaId,
                error = error,
                trackChoices = nextChoices,
                autoQuality = autoQuality,
                playbackState = playbackState,
            )
        }
        if (forceQueue) updateQueue(player)
        if (tracksChanged) applySavedTrackChoicesIfNeeded(player, tracksChanged = true)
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
        val position = player.currentPosition.coerceAtLeast(0)
        val buffered = player.bufferedPosition.coerceAtLeast(0)
        val bufferedPercent = player.bufferedPercentage
        val isPlaying = player.isPlaying
        val isLoading = player.playbackState == Player.STATE_BUFFERING
        _uiState.update { current ->
            if (current.positionMs == position &&
                current.durationMs == duration &&
                current.bufferedMs == buffered &&
                current.bufferedPercent == bufferedPercent &&
                current.isPlaying == isPlaying &&
                current.isLoading == isLoading
            ) current else current.copy(
                positionMs = position,
                durationMs = duration,
                bufferedMs = buffered,
                bufferedPercent = bufferedPercent,
                isPlaying = isPlaying,
                isLoading = isLoading,
            )
        }
    }

    private data class QueueSnapshotBuild(val items: List<MediaTrack>, val index: Int)

    private fun buildQueueSnapshot(player: Player): QueueSnapshotBuild? {
        if (player.mediaItemCount == 0) return null
        val items = ArrayList<MediaTrack>(player.mediaItemCount)
        var currentIndex = -1
        for (index in 0 until player.mediaItemCount) {
            val track = player.getMediaItemAt(index).toTrackOrNull() ?: continue
            if (index == player.currentMediaItemIndex) currentIndex = items.size
            items.add(track)
        }
        if (items.isEmpty()) return null
        val index = (if (currentIndex >= 0) currentIndex else player.currentMediaItemIndex)
            .coerceIn(0, items.lastIndex)
        return QueueSnapshotBuild(items, index)
    }

    private fun updateQueue(player: Player) {
        val snapshot = buildQueueSnapshot(player)
        _queue.value = QueueUiState(
            items = snapshot?.items.orEmpty(),
            index = snapshot?.index ?: 0,
        )
    }

    private fun snapshotQueue(player: Player): SavedQueue? {
        val snapshot = buildQueueSnapshot(player) ?: return null
        return SavedQueue(
            items = snapshot.items,
            index = snapshot.index,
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
        val speed = preferredSpeedFor(player.currentMediaItem?.toTrackOrNull()?.kind)
        if (speed != 1f) player.setPlaybackParameters(PlaybackParameters(speed))
    }

    private fun preferredSpeedFor(kind: MediaKind?): Float {
        val s = settings.value
        return when (kind) {
            MediaKind.Video -> s.videoSpeed
            MediaKind.Audio -> s.audioSpeed
            null -> s.defaultSpeed
        }.coerceIn(0.25f, 3f)
    }

    // ---- transport ----

    fun playPause() = withController { player ->
        player.currentMediaItem?.toTrackOrNull()?.let { requireLocalNetwork(listOf(it.uri)) }
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        if (player.playWhenReady) player.pause() else player.play()
    }

    fun next() = withController { it.seekToNextMediaItem() }

    fun previous() = withController { player ->
        val position = player.currentPosition
        if (position > 3_000) seekTo(0) else player.seekToPreviousMediaItem()
    }

    fun seekTo(positionMs: Long) = withController { player ->
        val duration = player.duration
        val target = if (duration > 0) positionMs.coerceIn(0, duration) else positionMs.coerceAtLeast(0)
        player.seekTo(target)
    }

    fun seekBy(deltaMs: Long) = withController {
        seekTo(it.currentPosition + deltaMs)
    }

    fun seekToPercent(percent: Float) = withController { player ->
        if (player.duration > 0) seekTo((player.duration * percent.coerceIn(0f, 1f)).toLong())
    }

    fun setSpeed(speed: Float) = withController { player ->
        val s = speed.coerceIn(0.25f, 3f)
        player.setPlaybackParameters(PlaybackParameters(s))
        persistSpeedForCurrentMedia(player, s)
    }

    fun setDefaultSpeed(speed: Float) {
        val s = speed.coerceIn(0.25f, 3f)
        withController { player ->
            player.setPlaybackParameters(PlaybackParameters(s))
            persistSpeedForCurrentMedia(player, s)
        }
        viewModelScope.launch { prefs.setDefaultSpeed(s) }
    }

    fun cycleSpeed() = withController { player ->
        val presets = SPEED_PRESETS
        val current = player.playbackParameters.speed
        val next = presets.firstOrNull { it > current + 0.001f } ?: presets.first()
        player.setPlaybackParameters(PlaybackParameters(next))
        persistSpeedForCurrentMedia(player, next)
    }

    private fun persistSpeedForCurrentMedia(player: Player, speed: Float) {
        val kind = player.currentMediaItem?.toTrackOrNull()?.kind
        viewModelScope.launch {
            when (kind) {
                MediaKind.Video -> prefs.setVideoSpeed(speed)
                MediaKind.Audio -> prefs.setAudioSpeed(speed)
                null -> prefs.setDefaultSpeed(speed)
            }
        }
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

    private val audioManager = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var lastKnownVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

    /** True while the music stream is silent, so the speaker icon can reflect it. */
    private val _muted = MutableStateFlow(lastKnownVolume == 0)
    val muted: StateFlow<Boolean> = _muted.asStateFlow()

    /** Volume to restore when unmuting, so it never jumps louder by itself. */
    private var volumeBeforeMute: Int? = null

    private fun refreshMuteState() {
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (current == 0) {
            if (lastKnownVolume > 0) volumeBeforeMute = lastKnownVolume
            _muted.value = true
        } else {
            _muted.value = false
            volumeBeforeMute = null
        }
        lastKnownVolume = current
    }

    // Hardware volume keys update Settings.System; watch it so the in-app mute
    // icon and restore level stay in sync with the real stream volume.
    private val volumeObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            refreshMuteState()
        }
    }.also { observer ->
        runCatching {
            app.contentResolver.registerContentObserver(
                android.provider.Settings.System.CONTENT_URI,
                true,
                observer,
            )
        }
    }

    fun adjustVolume(direction: Int) {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val next = (current + direction).coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
        lastKnownVolume = current
        refreshMuteState()
    }

    fun toggleMute() {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val current = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        if (current == 0) {
            val restore = volumeBeforeMute?.coerceIn(1, max) ?: (max / 2).coerceAtLeast(1)
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, restore, 0)
            lastKnownVolume = restore
            volumeBeforeMute = null
            _muted.value = false
        } else {
            volumeBeforeMute = current
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
            lastKnownVolume = 0
            _muted.value = true
        }
    }

    private fun currentPlaybackPositionMs(): Long =
        connectedController?.takeIf { it.isConnected }?.currentPosition?.coerceAtLeast(0L)
            ?: _uiState.value.positionMs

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
        player.currentMediaItem?.mediaId?.let { mediaId ->
            viewModelScope.launch { prefs.saveTrackChoice(mediaId, "audio", trackPrefKey(choice)) }
        }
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
        val mediaId = player.currentMediaItem?.mediaId
        if (mediaId != null) {
            val value = choice?.let { trackPrefKey(it) } ?: "__off__"
            viewModelScope.launch { prefs.saveTrackChoice(mediaId, "text", value) }
        }
        syncFrom(player)
    }

    private fun trackPrefKey(choice: TrackChoice): String =
        listOf(choice.language.orEmpty(), choice.label).joinToString("|")

    private fun applySavedTrackChoicesIfNeeded(player: Player, tracksChanged: Boolean) {
        if (!tracksChanged) return
        val mediaId = player.currentMediaItem?.mediaId ?: return
        if (appliedTrackPrefsForMediaId == mediaId) return
        val choices = buildTrackChoices(player.currentTracks, player.trackSelectionParameters)
        if (choices.audio.isEmpty() && choices.text.isEmpty()) return
        appliedTrackPrefsForMediaId = mediaId
        viewModelScope.launch {
            val audioPref = prefs.getTrackChoice(mediaId, "audio")
            val textPref = prefs.getTrackChoice(mediaId, "text")
            withController { p ->
                if (p.currentMediaItem?.mediaId != mediaId) return@withController
                var changed = false
                val builder = p.trackSelectionParameters.buildUpon()
                if (!audioPref.isNullOrBlank()) {
                    val match = choices.audio.firstOrNull { trackPrefKey(it) == audioPref }
                    if (match != null) {
                        val group = p.currentTracks.groups.getOrNull(match.groupIndex)
                        if (group != null) {
                            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, match.trackIndex))
                            changed = true
                        }
                    }
                }
                if (!textPref.isNullOrBlank()) {
                    if (textPref == "__off__") {
                        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
                        changed = true
                    } else {
                        val match = choices.text.firstOrNull { trackPrefKey(it) == textPref }
                        if (match != null) {
                            val group = p.currentTracks.groups.getOrNull(match.groupIndex)
                            if (group != null) {
                                builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, match.trackIndex))
                                changed = true
                            }
                        }
                    }
                }
                if (changed) {
                    p.trackSelectionParameters = builder.build()
                    syncFrom(p, forceQueue = false, tracksChanged = true)
                }
            }
        }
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
        PlaybackTimers.loop.value = PlaybackTimers.Loop(startMs = currentPlaybackPositionMs())
    }

    fun setRepeatPointB() {
        val start = PlaybackTimers.loop.value.startMs ?: return
        val end = currentPlaybackPositionMs()
        if (end > start + 1_000) PlaybackTimers.loop.value = PlaybackTimers.Loop(start, end)
    }

    fun clearRepeatPoints() {
        PlaybackTimers.loop.value = PlaybackTimers.Loop()
    }

    // ---- equalizer and private folder ----

    fun setEqEnabled(enabled: Boolean) = viewModelScope.launch { prefs.setEqEnabled(enabled) }

    fun setEqLevels(levels: List<Float>) = viewModelScope.launch { prefs.setEqLevels(levels) }

    fun setBassBoost(strength: Float) = viewModelScope.launch { prefs.setBassBoost(strength) }

    fun setVirtualizer(strength: Float) = viewModelScope.launch { prefs.setVirtualizer(strength) }

    fun setLoudnessGain(gain: Float) = viewModelScope.launch { prefs.setLoudnessGain(gain) }

    fun resetEqualizer() = viewModelScope.launch {
        prefs.setEqLevels(PlayerSettings.DEFAULT_EQ_LEVELS)
        prefs.setBassBoost(0f)
        prefs.setVirtualizer(0f)
        prefs.setLoudnessGain(0f)
    }

    fun setPin(pin: String, onSaved: (Boolean) -> Unit = {}) = viewModelScope.launch {
        if (pin.length !in 4..8 || pin.any { !it.isDigit() }) {
            _messages.tryEmit("Use a PIN with 4–8 digits")
            onSaved(false)
            return@launch
        }
        val saved = try {
            val hash = withContext(Dispatchers.Default) { PinHasher.hash(pin) }
            prefs.setPinHash(hash)
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
        if (saved) _messages.tryEmit("PIN saved")
        else _messages.tryEmit("Couldn't save the PIN")
        onSaved(saved)
    }

    /** Calls [onResult] with null on success, or with the message to show. */
    fun verifyPin(pin: String, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            try {
                if (pin.length !in 4..8 || pin.any { !it.isDigit() }) {
                    onResult("Enter your 4–8 digit PIN")
                    return@launch
                }
                val stored = prefs.pinHash.first() ?: run {
                    onResult("Create a PIN before unlocking")
                    return@launch
                }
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
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                onResult("Couldn't verify the PIN. Please try again.")
            }
        }
    }

    fun addPrivate(track: MediaTrack) = viewModelScope.launch {
        if (prefs.pinHash.first() == null) {
            _messages.tryEmit("Set a PIN before moving items to private")
            return@launch
        }
        privateMoveMutex.withLock { moveTracksToPrivate(listOf(track)) }
    }

    fun securePrivateFiles(tracks: List<MediaTrack>) = viewModelScope.launch {
        if (prefs.pinHash.first() == null) {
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
        try {
            val hash = withContext(Dispatchers.Default) { PinHasher.hash(pin) }
            prefs.setPinHash(hash)
            _messages.tryEmit("PIN saved")
            privateMoveMutex.withLock { moveTracksToPrivate(listOf(track)) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _messages.tryEmit("Couldn't finish setting up Private. Reopen Ahadu to recover any interrupted move.")
        }
    }

    private data class PrivateMoveOutcome(val moved: Int = 0, val failed: Int = 0)

    private suspend fun moveTracksToPrivate(
        tracks: List<MediaTrack>,
        announce: Boolean = true,
    ): PrivateMoveOutcome {
        if (tracks.isEmpty()) return PrivateMoveOutcome()
        val streamTracks = mutableListOf<MediaTrack>()
        val stagedTracks = mutableListOf<MediaTrack>()
        val mediaStoreTracks = mutableListOf<MediaTrack>()
        val mediaStoreFiles = mutableListOf<File>()
        val mediaStoreUris = mutableListOf<Uri>()
        var moved = 0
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                source.scheme == "content" && source.authority == "media" &&
                !StorageAccess.hasSilentFileAccess(app)
            ) {
                mediaStoreTracks += privateTrack
                mediaStoreFiles += privateFile
                mediaStoreUris += source
            } else {
                // Journal before deleting the user's original. If the process
                // is killed after deletion but before DataStore commits, the
                // next launch can recover the app-private copy.
                try {
                    writePrivateMoveJournal(source, privateTrack)
                } catch (error: Throwable) {
                    withContext(Dispatchers.IO) { privateFile.delete() }
                    throw error
                }
                try {
                    if (deleteSource(source)) {
                        stagedTracks += privateTrack
                    } else {
                        // Some document providers can return false even after the
                        // row has disappeared. Verify before deleting our only copy.
                        when (sourceExists(source)) {
                            false -> stagedTracks += privateTrack
                            true -> {
                                val removed = withContext(Dispatchers.IO) {
                                    !privateFile.exists() || privateFile.delete()
                                }
                                if (removed) clearPrivateMoveJournal(privateTrack)
                                // If cleanup fails, keep the journal so startup recovery can retry.
                                failed++
                            }
                            null -> {
                                // Keep both the staged copy and the journal until the
                                // provider can answer reliably on a later launch.
                                failed++
                            }
                        }
                    }
                } catch (e: SecurityException) {
                    val recoverableSender = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is android.app.RecoverableSecurityException) {
                        e.userAction.actionIntent.intentSender
                    } else null
                    if (recoverableSender != null) {
                        val confirmed = awaitPrivateMoveConfirmation(
                            tracks = listOf(privateTrack),
                            files = listOf(privateFile),
                            sourceUris = listOf(source),
                            retryDeleteAfterApproval = true,
                            intentSender = recoverableSender,
                            announce = announce,
                        )
                        if (confirmed) {
                            moved++
                        } else if (!announce) {
                            failed++
                        }
                    } else {
                        throw e
                    }
                }
            }
        }

        if (stagedTracks.isNotEmpty()) {
            // Leave journal entries in place unless persistence succeeds.
            try {
                savePrivateTracks(stagedTracks, announce = announce)
                stagedTracks.forEach { clearPrivateMoveJournal(it) }
                loadDeviceMedia()
                moved += stagedTracks.size
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (announce) {
                    _messages.tryEmit("The original was removed; Ahadu kept a recovery copy and will retry saving it.")
                } else {
                    failed += stagedTracks.size
                }
            }
        }
        if (streamTracks.isNotEmpty()) {
            streamTracks.forEach { prefs.addPrivateId(it.id) }
            removeFromQueues(streamTracks.map { it.id }.toSet())
            moved += streamTracks.size
            if (announce) {
                _messages.tryEmit(
                    if (streamTracks.size == 1) "Moved to the private section"
                    else "Moved ${streamTracks.size} streams to the private section"
                )
            }
        }
        if (mediaStoreTracks.isNotEmpty()) {
            try {
                mediaStoreTracks.forEachIndexed { index, movedTrack ->
                    writePrivateMoveJournal(mediaStoreUris[index], movedTrack)
                }
            } catch (error: Throwable) {
                withContext(Dispatchers.IO) { mediaStoreFiles.forEach { it.delete() } }
                throw error
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val confirmed = awaitPrivateMoveConfirmation(
                    tracks = mediaStoreTracks,
                    files = mediaStoreFiles,
                    sourceUris = mediaStoreUris,
                    retryDeleteAfterApproval = false,
                    announce = announce,
                )
                if (confirmed) {
                    moved += mediaStoreTracks.size
                } else if (!announce) {
                    failed += mediaStoreTracks.size
                }
            } else {
                // Android 10 (API 29) uses RecoverableSecurityException instead
                // of MediaStore.createDeleteRequest. Ask the system to grant
                // deletion access, then retry the exact selected URI.
                mediaStoreTracks.forEachIndexed { index, track ->
                    val source = mediaStoreUris[index]
                    val file = mediaStoreFiles[index]
                    try {
                        val removed = deleteSource(source) || sourceExists(source) == false
                        if (removed) {
                            savePrivateTracks(listOf(track), announce = announce)
                            clearPrivateMoveJournal(track)
                            moved++
                        } else {
                            val cleaned = withContext(Dispatchers.IO) { !file.exists() || file.delete() }
                            if (cleaned) clearPrivateMoveJournal(track)
                            failed++
                        }
                    } catch (e: SecurityException) {
                        val recoverableSender = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is android.app.RecoverableSecurityException) {
                            e.userAction.actionIntent.intentSender
                        } else null
                        if (recoverableSender != null) {
                            val confirmed = awaitPrivateMoveConfirmation(
                                tracks = listOf(track),
                                files = listOf(file),
                                sourceUris = listOf(source),
                                retryDeleteAfterApproval = true,
                                intentSender = recoverableSender,
                                announce = announce,
                            )
                            if (confirmed) {
                                moved++
                            } else if (!announce) {
                                failed++
                            }
                        } else {
                            throw e
                        }
                    }
                }
            }
        }
        if (announce) {
            when {
                failed > 0 && stagedTracks.isEmpty() && mediaStoreTracks.isEmpty() ->
                    _messages.tryEmit("Couldn't move the file. The original was left in place.")
                failed > 0 -> _messages.tryEmit("Some items couldn't be moved; their originals were left in place")
            }
        }
        return PrivateMoveOutcome(moved = moved, failed = failed)
    }

    private suspend fun awaitPrivateMoveConfirmation(
        tracks: List<MediaTrack>,
        files: List<File>,
        sourceUris: List<Uri>,
        retryDeleteAfterApproval: Boolean,
        intentSender: IntentSender? = null,
        announce: Boolean = true,
    ): Boolean {
        val token = UUID.randomUUID().toString()
        val completion = CompletableDeferred<Boolean>()
        pendingPrivateMoves[token] = StagedPrivateMove(
            tracks = tracks,
            files = files,
            completion = completion,
            sourceUris = sourceUris,
            retryDeleteAfterApproval = retryDeleteAfterApproval,
            announce = announce,
        )
        if (announce) _messages.tryEmit("Confirm moving the selected file to private storage")
        _privateMoveRequest.value = PrivateMoveRequest(token, sourceUris, intentSender)
        val result = withTimeoutOrNull(PRIVATE_MOVE_CONFIRM_TIMEOUT_MS) { completion.await() }
        if (result == null) {
            // Release the pending request and the mutex. Staged copies stay in
            // place with their journal so recovery can finish the move if the
            // system dialog deleted the original after the timeout.
            pendingPrivateMoves.remove(token)
            dismissPrivateMovePrompt(token)
            if (announce) _messages.tryEmit("Move confirmation timed out. The original file was left unchanged.")
            return false
        }
        return result
    }

    private val moveJournal by lazy { app.getSharedPreferences("private_moves", Context.MODE_PRIVATE) }
    private val privateDeleteJournal by lazy { app.getSharedPreferences("private_deletes", Context.MODE_PRIVATE) }
    private val privateCleanupJournal by lazy { app.getSharedPreferences("private_cleanup", Context.MODE_PRIVATE) }

    private suspend fun writePrivateDeleteJournal(track: MediaTrack) = withContext(Dispatchers.IO) {
        check(privateDeleteJournal.edit().putString(track.id, track.uri).commit()) {
            "Could not save the private-delete recovery record"
        }
    }

    private suspend fun clearPrivateDeleteJournal(id: String) = withContext(Dispatchers.IO) {
        check(privateDeleteJournal.edit().remove(id).commit()) {
            "Could not clear the private-delete recovery record"
        }
    }

    private suspend fun writePrivateCleanupJournal(track: MediaTrack) = withContext(Dispatchers.IO) {
        check(privateCleanupJournal.edit().putString(track.id, track.uri).commit()) {
            "Could not save the private-cleanup recovery record"
        }
    }

    private suspend fun clearPrivateCleanupJournal(id: String) = withContext(Dispatchers.IO) {
        check(privateCleanupJournal.edit().remove(id).commit()) {
            "Could not clear the private-cleanup recovery record"
        }
    }

    /**
     * Finishes cleanup after a restore committed. If the item is still marked
     * private, the restore did not commit and its only copy must be retained.
     */
    private suspend fun recoverInterruptedPrivateCleanup() {
        privateCleanupJournal.all.forEach { (rawId, rawUri) ->
            try {
                val id = rawId as? String ?: return@forEach
                val uriText = rawUri as? String ?: return@forEach
                val uri = runCatching { Uri.parse(uriText) }.getOrNull() ?: return@forEach
                if (id in prefs.privateIds.first()) {
                    // Restore never committed: keep the private item and discard
                    // only this stale cleanup intent.
                    clearPrivateCleanupJournal(id)
                    return@forEach
                }
                if (!isInPrivateStorage(uri)) {
                    clearPrivateCleanupJournal(id)
                    return@forEach
                }
                val path = uri.path ?: return@forEach
                val removed = withContext(Dispatchers.IO) {
                    File(path).let { !it.exists() || it.delete() }
                }
                if (removed) clearPrivateCleanupJournal(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep this entry so the cleanup can be retried on a later launch.
            }
        }
    }

    /** Completes deletes interrupted after the user confirmed them. */
    private suspend fun recoverInterruptedPrivateDeletes() {
        privateDeleteJournal.all.forEach { (rawId, rawUri) ->
            try {
                val id = rawId as? String ?: return@forEach
                val uriText = rawUri as? String ?: return@forEach
                val uri = runCatching { Uri.parse(uriText) }.getOrNull() ?: return@forEach
                if (isInPrivateStorage(uri)) {
                    val path = uri.path ?: return@forEach
                    val file = File(path)
                    val removed = withContext(Dispatchers.IO) { !file.exists() || file.delete() }
                    if (!removed) return@forEach
                }
                // This also removes stale references from playlists, history, favorites,
                // subtitle metadata and the persisted queue.
                prefs.forgetTracks(setOf(id))
                clearPrivateDeleteJournal(id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep this journal entry for the next application start.
            }
        }
    }

    private suspend fun writePrivateMoveJournal(
        source: Uri,
        track: MediaTrack,
        copyOnly: Boolean = false,
    ) {
        withContext(Dispatchers.IO) {
            val mode = if (copyOnly) "copy-only\n" else ""
            check(moveJournal.edit()
                .putString(track.uri, mode + source.toString() + "\n" + TrackCodec.encode(track))
                .commit()) { "Could not save the private-file recovery record" }
        }
    }

    private suspend fun clearPrivateMoveJournal(track: MediaTrack) {
        withContext(Dispatchers.IO) {
            check(moveJournal.edit().remove(track.uri).commit()) {
                "Could not clear the private-file recovery record"
            }
        }
    }

    /** Finishes moves that were cut off between copying, deleting and saving metadata. */
    private suspend fun recoverInterruptedMoves() {
        moveJournal.all.forEach { (key, value) ->
            try {
                val raw = value as? String ?: return@forEach
                val copyOnly = raw.startsWith("copy-only\n")
                val record = if (copyOnly) raw.removePrefix("copy-only\n") else raw
                val parts = record.split("\n", limit = 2)
                val sourceUri = runCatching { Uri.parse(parts[0]) }.getOrNull() ?: return@forEach
                val track = parts.getOrNull(1)?.let(TrackCodec::decode) ?: return@forEach
                val privateUri = Uri.parse(track.uri)
                if (!isInPrivateStorage(privateUri)) return@forEach
                val copy = File(privateUri.path ?: return@forEach)
                if (!copy.exists()) {
                    withContext(Dispatchers.IO) { moveJournal.edit().remove(key).commit() }
                    return@forEach
                }
                val isAlreadySaved = track.id in prefs.privateIds.first() &&
                    prefs.localTracks.first().any { it.id == track.id && it.uri == track.uri }
                if (isAlreadySaved) {
                    withContext(Dispatchers.IO) { moveJournal.edit().remove(key).commit() }
                    return@forEach
                }
                if (copyOnly) {
                    // Imports never delete the selected source, so recovery can
                    // safely commit the private copy even if the provider is offline.
                    savePrivateTracks(listOf(track))
                    withContext(Dispatchers.IO) { moveJournal.edit().remove(key).commit() }
                    return@forEach
                }

                // null means the provider denied or could not answer the check; do
                // not delete either copy or make assumptions in that case.
                val originalExists = sourceExists(sourceUri) ?: return@forEach
                if (!originalExists) {
                    // The original is gone. Keep the recovery record until this
                    // metadata write succeeds; retrying is idempotent by stable id.
                    savePrivateTracks(listOf(track))
                    withContext(Dispatchers.IO) { moveJournal.edit().remove(key).commit() }
                } else if (System.currentTimeMillis() - copy.lastModified() > PRIVATE_MOVE_RECOVERY_TTL_MS) {
                    // Original is still safe in shared storage; discard stale staged data.
                    withContext(Dispatchers.IO) {
                        copy.delete()
                        moveJournal.edit().remove(key).commit()
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Retain the recovery journal so an I/O or DataStore failure is retried later.
            }
        }
    }

    private suspend fun sourceExists(uri: Uri): Boolean? = withContext(Dispatchers.IO) {
        runCatching {
            when (uri.scheme) {
                "file" -> File(uri.path ?: return@withContext null).exists()
                "content" -> app.contentResolver.query(
                    uri,
                    arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { it.count > 0 } ?: return@withContext null
                else -> return@withContext null
            }
        }.getOrNull()
    }

    private suspend fun savePrivateTracks(
        tracks: List<MediaTrack>,
        successMessage: String? = null,
        announce: Boolean = true,
    ) {
        prefs.storePrivateTracks(tracks)
        removeFromQueues(tracks.map { it.id }.toSet())
        refreshDeviceMedia()
        if (announce) {
            _messages.tryEmit(successMessage ?: if (tracks.size == 1) "Moved to private storage"
            else "Moved ${tracks.size} items to private storage")
        }
    }

    /** Called after Android's MediaStore delete confirmation has completed. */
    fun completePrivateMove(token: String, deleted: Boolean) {
        val pending = pendingPrivateMoves.remove(token) ?: return
        dismissPrivateMovePrompt(token)
        viewModelScope.launch {
            var persisted = false
            var cleanupComplete = false
            try {
                if (deleted) {
                    val sourcesRemoved = if (pending.retryDeleteAfterApproval) {
                        pending.sourceUris.all { source ->
                            deleteSource(source) || sourceExists(source) == false
                        }
                    } else true
                    if (sourcesRemoved) {
                        savePrivateTracks(pending.tracks, announce = pending.announce)
                        persisted = true
                    } else {
                        val originalsStillExist = pending.sourceUris.all { source -> sourceExists(source) == true }
                        if (originalsStillExist) {
                            val allCopiesRemoved = withContext(Dispatchers.IO) {
                                pending.files.all { file -> !file.exists() || file.delete() }
                            }
                            if (allCopiesRemoved) {
                                pending.tracks.forEach { clearPrivateMoveJournal(it) }
                                cleanupComplete = true
                            }
                            if (pending.announce) _messages.tryEmit("The original file was not removed. It remains in your library.")
                        } else {
                            if (pending.announce) _messages.tryEmit("The original could not be verified; Ahadu kept a recovery copy.")
                        }
                    }
                } else {
                    val allCopiesRemoved = withContext(Dispatchers.IO) {
                        pending.files.all { file -> !file.exists() || file.delete() }
                    }
                    if (allCopiesRemoved) {
                        pending.tracks.forEach { clearPrivateMoveJournal(it) }
                        cleanupComplete = true
                    }
                    // If a staged copy could not be removed, retain its journal;
                    // recovery will remove it later after confirming the source exists.
                    if (pending.announce) _messages.tryEmit("Move cancelled. The original file is unchanged.")
                }
            } catch (cancelled: CancellationException) {
                // Keep journal + staged file: recovery will finish the move if
                // Android already deleted the original.
                throw cancelled
            } catch (_: Exception) {
                if (pending.announce) {
                    _messages.tryEmit(
                        if (deleted) "The original was removed; Ahadu kept a recovery copy and will retry saving it."
                        else "Couldn't finish cancelling the move. Please reopen Private to check the file."
                    )
                }
            } finally {
                try {
                    if (persisted || cleanupComplete) {
                        pending.tracks.forEach { track ->
                            runCatching { clearPrivateMoveJournal(track) }
                        }
                    }
                } finally {
                    pending.completion.complete(persisted)
                }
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

    /**
     * Copies an app-private vault file back to shared storage before removing its private marker.
     *
     * Some OEM MediaStore implementations expose custom folder names (for example "snaptube/")
     * in RELATIVE_PATH but reject them when an app inserts a new media row. Restore therefore
     * validates the original top-level directory and falls back to a standard public media folder.
     * The private source is never removed here; the caller only removes it after metadata commits.
     */
    private suspend fun restoreFromPrivateStorage(track: MediaTrack): MediaTrack = withContext(Dispatchers.IO) {
        val source = Uri.parse(track.uri)
        check(isInPrivateStorage(source)) { "This item is not stored in Ahadu's private files" }
        val privateFile = File(source.path ?: error("Private file path is unavailable"))
        check(privateFile.isFile && privateFile.exists()) { "The private file is missing" }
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

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val collection = if (kind == MediaKind.Audio) {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }

            // RELATIVE_PATH must start with a directory allowed for the media collection.
            // Vendor folders such as "snaptube/" are not valid top-level destinations.
            val allowedRoots = if (kind == MediaKind.Audio) {
                setOf("Music", "Podcasts", "Ringtones", "Alarms", "Notifications", "Audiobooks", "Recordings")
            } else {
                setOf("DCIM", "Movies", "Pictures")
            }
            fun validatedRelativePath(raw: String?): String? {
                if (raw.isNullOrBlank()) return null
                val pieces = raw.replace('\\', '/').trim('/').split('/')
                    .filter { it.isNotBlank() }
                if (pieces.isEmpty() || pieces.any { it == "." || it == ".." || it.contains(':') }) return null
                if (pieces.first() !in allowedRoots) return null
                return pieces.joinToString("/", postfix = "/")
            }

            val rootFolder = if (kind == MediaKind.Audio) "Music/" else "Movies/"
            val relativePathCandidates = listOfNotNull(
                validatedRelativePath(track.restoreRelativePath),
                "$defaultFolder/",
                rootFolder,
            ).distinct()

            var destination: Uri? = null
            var actualRelativePath: String? = null
            var lastInsertError: Exception? = null
            for (relativePath in relativePathCandidates) {
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                    if (kind == MediaKind.Audio) put(MediaStore.Audio.Media.IS_MUSIC, 1)
                }
                try {
                    val inserted = app.contentResolver.insert(collection, values)
                    if (inserted != null) {
                        destination = inserted
                        actualRelativePath = relativePath
                        break
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    // Try the next standard location. Keep the last failure for a useful message.
                    lastInsertError = error
                }
            }
            val destinationUri = destination ?: throw IllegalStateException(
                "Android would not allow restoring this file to Music or Movies. Check storage space and permissions.",
                lastInsertError,
            )
            val publishedPath = actualRelativePath ?: rootFolder
            try {
                privateFile.inputStream().use { input ->
                    app.contentResolver.openOutputStream(destinationUri, "w")
                        ?.use { output -> input.copyTo(output) }
                        ?: error("Could not write the restored file")
                }
                val published = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                check(app.contentResolver.update(destinationUri, published, null, null) > 0) {
                    "Could not finish restoring the file"
                }
            } catch (cancelled: CancellationException) {
                runCatching { app.contentResolver.delete(destinationUri, null, null) }
                throw cancelled
            } catch (error: Exception) {
                runCatching { app.contentResolver.delete(destinationUri, null, null) }
                throw error
            }
            // Normalize VOLUME_EXTERNAL_PRIMARY -> VOLUME_EXTERNAL so the restored
            // URI matches DeviceMediaRepository exactly and never creates duplicates.
            val canonicalUri = runCatching {
                val id = android.content.ContentUris.parseId(destinationUri)
                val externalCollection = if (kind == MediaKind.Audio) {
                    MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                } else {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                }
                android.content.ContentUris.withAppendedId(externalCollection, id)
            }.getOrDefault(destinationUri)
            return@withContext track.copy(
                id = canonicalUri.toString(),
                uri = canonicalUri.toString(),
                mimeType = mimeType,
                kind = kind,
                folder = publishedPath.trimEnd('/').substringAfterLast('/'),
                restoreDisplayName = displayName,
                restoreRelativePath = publishedPath,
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
                restoreRelativePath = "$defaultFolder/",
            )
        } catch (error: Throwable) {
            destinationFile.delete()
            throw error
        }
    }

    // ---- private file manager ----

    fun privateFileSize(track: MediaTrack): Long {
        val uri = Uri.parse(track.uri)
        val path = uri.path ?: return 0L
        return if (isInPrivateStorage(uri)) File(path).length().coerceAtLeast(0L) else 0L
    }

    /** Folders are labels on the items; a blank name means the top level. */
    fun movePrivateToFolder(tracks: Collection<MediaTrack>, folder: String) = viewModelScope.launch {
        val target = folder.trim().ifEmpty { null }
        prefs.updateTracks(tracks.map { it.id }.toSet()) { it.copy(folder = target) }
        val count = tracks.size
        _messages.tryEmit(
            when {
                target == null && count == 1 -> "Moved to Private root"
                target == null -> "Moved $count items to Private root"
                count == 1 -> "Moved to $target"
                else -> "Moved $count items to $target"
            }
        )
    }

    /** Moves or copies device MediaStore files to a real folder on shared storage. */
    fun transferMediaToFolder(
        tracks: Collection<MediaTrack>,
        targetRelativePath: String,
        displayFolder: String,
        copy: Boolean,
    ) = viewModelScope.launch {
        val candidates = tracks.distinctBy { it.id }.filter { track ->
            val uri = Uri.parse(track.uri)
            uri.scheme == "content" && uri.authority == "media"
        }
        val normalizedPath = normalizeRelativePath(
            targetRelativePath,
            candidates.firstOrNull()?.kind ?: tracks.firstOrNull()?.kind,
        )
        if (candidates.isEmpty()) {
            _messages.tryEmit("Only device media files can be moved or copied between folders")
            return@launch
        }
        val effective = if (copy) {
            candidates
        } else {
            candidates.filter {
                normalizeRelativePath(it.restoreRelativePath.orEmpty(), it.kind) != normalizedPath
            }
        }
        if (effective.isEmpty()) {
            _messages.tryEmit("Already in $displayFolder")
            return@launch
        }
        if (copy) {
            val copied = copyMediaItemsToRelativePath(effective, normalizedPath)
            loadDeviceMedia()
            _messages.tryEmit(
                when {
                    copied == 0 -> "Couldn't copy to $displayFolder"
                    copied == effective.size && copied == 1 -> "Copied to $displayFolder"
                    copied == effective.size -> "Copied $copied items to $displayFolder"
                    else -> "Copied $copied of ${effective.size} items to $displayFolder"
                }
            )
            return@launch
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            _messages.tryEmit("Folder move requires Android 10 or newer")
            return@launch
        }
        val movedDirect = mutableListOf<MediaTrack>()
        val needsPermission = mutableListOf<MediaTrack>()
        var lastRecoverableSender: IntentSender? = null
        var failed = 0
        for (track in effective) {
            val uri = Uri.parse(track.uri)
            try {
                val moved = if (StorageAccess.hasSilentFileAccess(app)) {
                    val direct = withContext(Dispatchers.IO) {
                        StorageAccess.moveDirect(app, uri, normalizedPath)
                    }
                    direct.moved || updateRelativePath(uri, normalizedPath)
                } else {
                    updateRelativePath(uri, normalizedPath)
                }
                if (moved) movedDirect += track
                else needsPermission += track
            } catch (recoverable: RecoverableSecurityException) {
                needsPermission += track
                lastRecoverableSender = recoverable.userAction.actionIntent.intentSender
            } catch (_: SecurityException) {
                needsPermission += track
            } catch (_: Exception) {
                failed++
            }
        }
        var movedAfterApproval = 0
        if (needsPermission.isNotEmpty()) {
            val uris = needsPermission.map { Uri.parse(it.uri) }
            val sender = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> runCatching {
                    MediaStore.createWriteRequest(app.contentResolver, uris).intentSender
                }.getOrNull()
                else -> lastRecoverableSender
            }
            if (sender != null) {
                val token = UUID.randomUUID().toString()
                val completion = CompletableDeferred<Boolean>()
                pendingMediaTransfers[token] = PendingMediaTransfer(
                    tracks = needsPermission,
                    targetRelativePath = normalizedPath,
                    displayFolder = displayFolder,
                    copy = false,
                    completion = completion,
                )
                _mediaTransferRequest.value = MediaTransferRequest(
                    token = token,
                    uris = uris,
                    intentSender = sender,
                )
                val granted = withTimeoutOrNull(120_000L) { completion.await() } ?: false
                pendingMediaTransfers.remove(token)
                dismissMediaTransferPrompt(token)
                if (granted) {
                    for (track in needsPermission) {
                        val uri = Uri.parse(track.uri)
                        val ok = runCatching { updateRelativePath(uri, normalizedPath) }.getOrDefault(false)
                        if (ok) movedAfterApproval++ else failed++
                    }
                } else {
                    _messages.tryEmit("Move cancelled")
                    if (movedDirect.isEmpty()) return@launch
                }
            } else {
                failed += needsPermission.size
            }
        }
        val totalMoved = movedDirect.size + movedAfterApproval
        if (totalMoved > 0) loadDeviceMedia()
        _messages.tryEmit(
            when {
                totalMoved == 0 -> "Couldn't move to $displayFolder"
                failed == 0 && totalMoved == 1 -> "Moved to $displayFolder"
                failed == 0 -> "Moved $totalMoved items to $displayFolder"
                else -> "Moved $totalMoved items to $displayFolder ($failed failed)"
            }
        )
    }

    private fun normalizeRelativePath(raw: String, kind: MediaKind? = null): String {
        val cleaned = raw.trim().replace('\\', '/').trim('/')
        if (cleaned.isEmpty()) return if (kind == MediaKind.Audio) "Music/" else "Movies/"
        return "$cleaned/"
    }

    private suspend fun updateRelativePath(uri: Uri, relativePath: String): Boolean = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
        val values = android.content.ContentValues().apply {
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
        }
        app.contentResolver.update(uri, values, null, null) > 0
    }

    private suspend fun copyMediaItemsToRelativePath(
        tracks: List<MediaTrack>,
        relativePath: String,
    ): Int = withContext(Dispatchers.IO) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext 0
        var copied = 0
        for (track in tracks) {
            val source = Uri.parse(track.uri)
            val collection = if (track.kind == MediaKind.Video) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }
            val displayName = track.restoreDisplayName
                ?: queryDisplayName(source)
                ?: track.title.ifBlank { if (track.kind == MediaKind.Video) "video.mp4" else "audio.mp3" }
            val values = android.content.ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, track.mimeType ?: if (track.kind == MediaKind.Video) "video/*" else "audio/*")
                put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val dest = runCatching { app.contentResolver.insert(collection, values) }.getOrNull() ?: continue
            val ok = runCatching {
                val input = app.contentResolver.openInputStream(source) ?: error("Unreadable source")
                val output = app.contentResolver.openOutputStream(dest) ?: error("Unwritable destination")
                input.use { src -> output.use { dst -> src.copyTo(dst, 64 * 1024) } }
                val publish = android.content.ContentValues().apply {
                    put(MediaStore.MediaColumns.IS_PENDING, 0)
                }
                app.contentResolver.update(dest, publish, null, null)
                true
            }.getOrElse {
                runCatching { app.contentResolver.delete(dest, null, null) }
                false
            }
            if (ok) copied++
        }
        copied
    }

    /** Changes the shown name, which is also used when the file is unhidden. */
    fun renamePrivate(track: MediaTrack, name: String) = viewModelScope.launch {
        val title = name.trim().replace('/', '_').replace('\\', '_')
        if (title.isEmpty()) return@launch
        val extension = Uri.parse(track.uri).lastPathSegment.orEmpty().substringAfterLast('.', "")
        val fileName = if (extension.isEmpty() || title.endsWith(".$extension", true)) title else "$title.$extension"
        prefs.updateTracks(setOf(track.id)) { it.copy(title = title, restoreDisplayName = fileName) }
    }

    fun deletePrivateForever(tracks: Collection<MediaTrack>) = viewModelScope.launch {
        privateMoveMutex.withLock {
            val selected = tracks.distinctBy { it.id }
            removeFromQueues(selected.map { it.id }.toSet())
            var deleted = 0
            var failed = 0
            for (track in selected) {
                try {
                    // Commit intent before deleting the only copy. If DataStore
                    // fails or Android kills the process afterward, startup can
                    // finish the same confirmed deletion without losing track data.
                    writePrivateDeleteJournal(track)
                    val uri = Uri.parse(track.uri)
                    val fileRemoved = if (!isInPrivateStorage(uri)) {
                        // Streams and legacy hidden entries have no Ahadu-owned file.
                        true
                    } else {
                        val path = uri.path ?: throw IllegalStateException("Private file path is unavailable")
                        withContext(Dispatchers.IO) {
                            File(path).let { !it.exists() || it.delete() }
                        }
                    }
                    if (!fileRemoved) {
                        failed++
                        continue
                    }
                    prefs.forgetTracks(setOf(track.id))
                    clearPrivateDeleteJournal(track.id)
                    deleted++
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    failed++
                }
            }
            _messages.tryEmit(
                when {
                    failed == 0 && deleted == 1 -> "Deleted"
                    failed == 0 -> "Deleted $deleted items"
                    deleted > 0 -> "Deleted $deleted items; $failed remain in Private"
                    else -> "Couldn't delete the selected items. They remain in Private."
                }
            )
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
        try {
            if (StorageAccess.hasSilentFileAccess(app)) {
                return@withContext StorageAccess.deleteDirect(app, uri)
            }
            when (uri.scheme) {
                "content" -> {
                    val documentDeleted = if (android.provider.DocumentsContract.isDocumentUri(app, uri)) {
                        android.provider.DocumentsContract.deleteDocument(app.contentResolver, uri)
                    } else false
                    documentDeleted || app.contentResolver.delete(uri, null, null) > 0
                }
                "file" -> uri.path?.let(::File)?.delete() == true
                else -> false
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: SecurityException) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && e is android.app.RecoverableSecurityException) throw e
            false
        } catch (_: Exception) {
            false
        }
    }

    /** Called when the app leaves the screen, so private items don't stay loaded. */
    fun unloadPrivateItems() {
        viewModelScope.launch {
            val hidden = prefs.privateIds.first()
            if (_queue.value.items.any { it.id in hidden }) removeFromQueues(hidden)
        }
    }

    private fun removeFromQueues(hidden: Set<String>) {
        // cast removed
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
        privateMoveMutex.withLock {
            // Do not keep a player or notification pointed at a file that is about
            // to be copied back to shared storage and removed from the vault.
            val selected = tracks.distinctBy { it.id }
            removeFromQueues(selected.map { it.id }.toSet())
            var restored = 0
            var failed = 0
            var cleanupPending = 0
            for (track in selected) {
                val uri = Uri.parse(track.uri)
                if (!isInPrivateStorage(uri)) {
                    // Streams and legacy hidden library entries have no app-private file to copy back.
                    try {
                        prefs.removePrivateId(track.id)
                        restored++
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        failed++
                    }
                    continue
                }
                var sharedCopy: MediaTrack? = null
                try {
                    sharedCopy = restoreFromPrivateStorage(track)
                    // Write cleanup intent before replacing the Private metadata.
                    // Recovery checks the private ID first, so a failed metadata
                    // commit never deletes the only remaining private copy.
                    writePrivateCleanupJournal(track)
                    prefs.restorePrivateTrack(track.id, sharedCopy)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // The private copy is kept intact unless the metadata restore
                    // completes, so a failed restore can always be retried.
                    sharedCopy?.let { restoredItem ->
                        withContext(Dispatchers.IO) {
                            val restoredUri = Uri.parse(restoredItem.uri)
                            if (restoredUri.scheme == "content") {
                                runCatching { app.contentResolver.delete(restoredUri, null, null) }
                            } else if (restoredUri.scheme == "file") {
                                runCatching { restoredUri.path?.let(::File)?.delete() }
                            }
                            Unit
                        }
                    }
                    failed++
                    continue
                }

                // At this point the shared copy and its metadata are committed.
                // A failed vault-file cleanup must not roll back or hide the
                // newly restored shared copy.
                val privateCopyRemoved = runCatching {
                    withContext(Dispatchers.IO) {
                        uri.path?.let { path -> File(path).let { !it.exists() || it.delete() } } ?: false
                    }
                }.getOrDefault(false)
                if (privateCopyRemoved) {
                    // If clearing this record fails, startup recovery sees the
                    // file is already gone and clears the stale record safely.
                    // A stale journal is harmless: startup recovery will observe
                    // that the file is gone and clear the record.
                    runCatching { clearPrivateCleanupJournal(track.id) }
                    restored++
                } else {
                    cleanupPending++
                    restored++
                }
            }
            if (restored > 0 && failed == 0 && cleanupPending == 0) {
                _messages.tryEmit(if (restored == 1) "Restored to shared storage" else "Restored $restored items to shared storage")
            } else if (restored > 0) {
                val detail = buildString {
                    append("Restored $restored items")
                    if (failed > 0) append("; $failed remain in Private")
                    if (cleanupPending > 0) append("; $cleanupPending old private copies could not be cleaned up")
                }
                _messages.tryEmit(detail)
            } else if (failed > 0) {
                _messages.tryEmit("Could not restore the selected items. They remain in Private")
            }
            if (restored > 0) refreshDeviceMedia()
        }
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

    val damagedData: StateFlow<String?> = prefs.damagedData
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun exportDamagedData(uri: Uri) = viewModelScope.launch {
        val text = prefs.damagedData.first() ?: return@launch
        val saved = withContext(Dispatchers.IO) {
            runCatching {
                val output = app.contentResolver.openOutputStream(uri, "wt")
                    ?: error("The selected destination could not be opened")
                output.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            }.isSuccess
        }
        _messages.tryEmit(if (saved) "Recovery file saved" else "Couldn't save the file")
    }

    fun exportBackup(uri: Uri, password: String) = viewModelScope.launch {
        val result = runCatching {
            require(password.isEmpty() || password.length >= 8) {
                "Use at least 8 characters for a protected backup password."
            }
            val hidden = prefs.privateIds.first()
            val favorites = prefs.favoriteIds.first() - hidden
            val known = runCatching { deviceMediaRepository.load() }.getOrNull()
                ?.let { it.videos + it.audio }.orEmpty() +
                prefs.localTracks.first()
            val payload = BackupPayload(
                playlists = prefs.playlists.first().mapValues { (_, tracks) -> tracks.filterNot { it.id in hidden } },
                favoriteIds = favorites,
                favoriteTracks = known.filter { it.id in favorites }.distinctBy { it.id },
            )
            val plain = BackupCodec.encode(prefs.backupExtras(payload))
            val json = if (password.isEmpty()) plain
            else withContext(Dispatchers.Default) { BackupCrypto.encrypt(plain, password) }
            withContext(Dispatchers.IO) {
                try {
                    val out = app.contentResolver.openOutputStream(uri, "wt")
                        ?: error("Could not write to the selected file.")
                    out.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                } catch (error: Throwable) {
                    // Do not leave a half-written backup behind.
                    runCatching { app.contentResolver.delete(uri, null, null) }
                    throw error
                }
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

    fun readBackup(
        uri: Uri,
        password: String?,
        onNeedPassword: () -> Unit,
        onLoaded: (BackupPayload) -> Unit,
    ) = viewModelScope.launch {
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val raw = app.contentResolver.openInputStream(uri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        if (out.size() + n > BackupPayload.MAX_BACKUP_BYTES) {
                            error("Backup file is larger than 12 MB.")
                        }
                        out.write(buf, 0, n)
                    }
                    out.toString(Charsets.UTF_8.name())
                } ?: error("Could not open the selected file.")
                if (!BackupCrypto.isEncrypted(raw)) BackupCodec.decode(raw).getOrThrow()
                else if (password == null) null
                else BackupCodec.decode(
                    BackupCrypto.decrypt(raw, password) ?: error("Wrong password or damaged file.")
                ).getOrThrow()
            }
        }
        result.onSuccess { if (it == null) onNeedPassword() else onLoaded(it) }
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
        val player = connectedController?.takeIf { it.isConnected }
        if (player == null) {
            pendingControllerAction = { playNow(track) }
            initializePlaybackController()
            _messages.tryEmit("Connecting player…")
            return
        }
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
        if (tracks.isEmpty()) return
        requireLocalNetwork(tracks.map { it.uri })
        val player = connectedController?.takeIf { it.isConnected }
        if (player == null) {
            pendingControllerAction = { playAll(tracks, startIndex) }
            initializePlaybackController()
            _messages.tryEmit("Connecting player…")
            return
        }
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

    fun enqueue(track: MediaTrack) = viewModelScope.launch {
        val item = prefs.withSavedSubtitles(listOf(track)).first().toMediaItem()
        withController { player ->
            player.addMediaItem(item)
            if (player.mediaItemCount == 1) player.prepare()
            _messages.tryEmit("Added to playlist")
        }
    }

    fun playNext(track: MediaTrack) = viewModelScope.launch {
        val item = prefs.withSavedSubtitles(listOf(track)).first().toMediaItem()
        withController { player ->
            val index = (player.currentMediaItemIndex + 1).coerceAtMost(player.mediaItemCount)
            player.addMediaItem(index, item)
            _messages.tryEmit("Playing next: ${track.title}")
        }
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
        _lastClearedQueue.value = snapshotQueue(player)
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
            val isMediaStore = uri.scheme == "content" && uri.authority == "media"
            // Temporary access from another app would leave a broken library entry.
            val lasting = uri.scheme == "file" || isMediaStore ||
                app.contentResolver.persistedUriPermissions.any { it.uri == uri }
            // MediaStore items are already queried live by the device library;
            // saving a second copy here would duplicate them.
            if (lasting && !isMediaStore) prefs.addLocalTrack(track)
            // The intent can arrive before the media service has connected.
            initializePlaybackController()
            val ready = withTimeoutOrNull(8_000) { _controller.filterNotNull().first() }
            if (ready == null) {
                _messages.tryEmit("Couldn't connect to the player")
                return@launch
            }
            playNow(track)
        }
    }

    fun importPrivateFiles(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            if (prefs.pinHash.first() == null) {
                _messages.tryEmit("Set a PIN before adding items to private")
                return@launch
            }
            privateMoveMutex.withLock {
                val known = (deviceMedia.value.videos + deviceMedia.value.audio + localTracks.value)
                val handledUris = mutableSetOf<String>()
                val handledExisting = mutableSetOf<String>()
                val staged = mutableListOf<Pair<MediaTrack, File>>()
                var movedExisting = 0
                var movedFailed = 0
                var copiesFailed = 0
                for (sourceUri in uris.distinct()) {
                    val resolvedUri = resolveMediaStoreUri(sourceUri) ?: sourceUri
                    if (!handledUris.add(resolvedUri.toString())) continue
                    val sourceTrack = trackForUri(resolvedUri)
                    val existing = known.firstOrNull {
                        it.uri == sourceTrack.uri || it.id == sourceTrack.id ||
                        it.uri == sourceUri.toString() || it.id == sourceUri.toString()
                    }
                    if (existing != null) {
                        if (!handledExisting.add(existing.id)) continue
                        try {
                            // Move the real library file instead of only hiding it,
                            // otherwise the original would stay in shared storage.
                            val outcome = moveTracksToPrivate(listOf(existing), announce = false)
                            movedExisting += outcome.moved
                            movedFailed += outcome.failed
                            if (outcome.moved == 0 && outcome.failed == 0) movedFailed++
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            movedFailed++
                        }
                        continue
                    }
                    try {
                        // External/imported file: copy a private copy and leave the source intact.
                        val (privateTrack, privateFile) = copyIntoPrivateStorage(sourceTrack)
                        try {
                            writePrivateMoveJournal(Uri.parse(sourceTrack.uri), privateTrack, copyOnly = true)
                            staged += privateTrack to privateFile
                        } catch (error: Throwable) {
                            withContext(Dispatchers.IO) { privateFile.delete() }
                            throw error
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        copiesFailed++
                    }
                }
                var savedCopies = 0
                if (staged.isNotEmpty()) {
                    try {
                        prefs.storePrivateTracks(staged.map { it.first })
                        removeFromQueues(staged.map { it.first.id }.toSet())
                        refreshDeviceMedia()
                        staged.forEach { clearPrivateMoveJournal(it.first) }
                        savedCopies = staged.size
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        copiesFailed += staged.size
                        _messages.tryEmit("Couldn't finish saving imported files. Please try again.")
                    }
                }
                val total = movedExisting + savedCopies
                if (total > 0) {
                    _messages.tryEmit(
                        when {
                            movedExisting > 0 && savedCopies > 0 ->
                                "Moved $movedExisting and copied $savedCopies items to Private"
                            movedExisting > 0 ->
                                if (movedExisting == 1) "Moved to Private" else "Moved $movedExisting items to Private"
                            savedCopies == 1 -> "Copied to Private"
                            else -> "Copied $savedCopies items to Private"
                        }
                    )
                }
                val failed = movedFailed + copiesFailed
                if (failed > 0) {
                    _messages.tryEmit(
                        if (total == 0) "Couldn't add the selected files" else "$failed file(s) couldn't be added"
                    )
                }
            }
        }
    }

    private fun resolveMediaStoreUri(uri: Uri): Uri? {
        return runCatching {
            if (uri.authority == "com.android.providers.media.documents") {
                val docId = android.provider.DocumentsContract.getDocumentId(uri)
                val parts = docId.split(":")
                if (parts.size == 2) {
                    val type = parts[0]
                    val id = parts[1].toLongOrNull() ?: return@runCatching null
                    val base = when (type.lowercase()) {
                        "video" -> android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                        "audio" -> android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                        else -> return@runCatching null
                    }
                    return@runCatching android.content.ContentUris.withAppendedId(base, id)
                }
            }
            null
        }.getOrNull()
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
        val uri = Uri.parse(track.uri)
        val safeName = newName.trim().replace('/', '_').replace('\\', '_')
        if (safeName.isEmpty()) {
            _messages.tryEmit("Couldn't rename this file")
            return@launch
        }
        val originalName = track.restoreDisplayName?.takeIf { it.isNotBlank() }
            ?: uri.lastPathSegment?.substringAfterLast('/')
        val extension = originalName
            ?.substringAfterLast('.', "")
            ?.takeIf { it.isNotEmpty() && it.length < originalName.length && it.matches(Regex("[A-Za-z0-9]{1,10}")) }
        val fileName = if (extension == null || safeName.endsWith(".$extension", ignoreCase = true)) {
            safeName
        } else {
            "$safeName.$extension"
        }
        val title = if (extension != null && fileName.endsWith(".$extension", ignoreCase = true)) {
            fileName.dropLast(extension.length + 1).ifBlank { fileName }
        } else {
            fileName
        }
        var newUri: String? = null
        val renamedFile = runCatching {
            when (uri.scheme) {
                "content" -> {
                    val renamedUri = android.provider.DocumentsContract
                        .renameDocument(app.contentResolver, uri, fileName)
                    if (renamedUri != null) {
                        newUri = renamedUri.toString()
                        true
                    } else false
                }
                "file" -> uri.path?.let { path ->
                    val file = java.io.File(path)
                    val target = java.io.File(file.parentFile, fileName)
                    if (target.exists() &&
                        runCatching { target.canonicalPath == file.canonicalPath }.getOrDefault(false).not()
                    ) {
                        false
                    } else {
                        file.renameTo(target).also { if (it) newUri = Uri.fromFile(target).toString() }
                    }
                } == true
                else -> false
            }
        }.getOrDefault(false)
        prefs.renameLocalTrack(
            id = track.id,
            title = title,
            uri = newUri,
            displayName = if (renamedFile) fileName else null,
        )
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
    fun setLiteMode(enabled: Boolean) = viewModelScope.launch { prefs.setLiteMode(enabled) }
    fun setPrivateAutoLockMinutes(minutes: Int) = viewModelScope.launch { prefs.setPrivateAutoLockMinutes(minutes) }
    fun setHighQualityThumbnails(enabled: Boolean) = viewModelScope.launch { prefs.setHighQualityThumbnails(enabled) }
    fun setScanAllFolders(enabled: Boolean) = viewModelScope.launch {
        prefs.setScanAllFolders(enabled)
        kotlinx.coroutines.delay(50)
        applyDeviceMediaFilter()
    }
    fun setIncludedScanFolders(folders: Set<String>) = viewModelScope.launch {
        prefs.setIncludedScanFolders(folders)
        kotlinx.coroutines.delay(50)
        applyDeviceMediaFilter()
    }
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
        val c = connectedController?.takeIf { it.isConnected }
        if (c != null) {
            block(c)
        } else {
            initializePlaybackController()
        }
    }

    override fun onCleared() {
        if (libraryObserverRegistered) {
            runCatching { app.contentResolver.unregisterContentObserver(libraryObserver) }
        }
        runCatching { app.contentResolver.unregisterContentObserver(volumeObserver) }
        connectedController?.removeListener(playerListener)
        connectedController = null
        pendingControllerAction = null
        controllerConnectionStarted = false
        _controller.value = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }

    companion object {
        private const val MAX_QUEUE_HISTORY = 20
        private const val PRIVATE_MOVE_RECOVERY_TTL_MS = 86_400_000L
        private const val PRIVATE_MOVE_CONFIRM_TIMEOUT_MS = 5 * 60_000L
        const val MAX_SUBTITLE_OFFSET_MS = 30_000L
        val SPEED_PRESETS = floatArrayOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f, 2.5f, 3f)
    }

    // Kept last so every property above is set up before this runs.
    init {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                privateMoveMutex.withLock {
                    recoverInterruptedMoves()
                    recoverInterruptedPrivateDeletes()
                    recoverInterruptedPrivateCleanup()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                _messages.tryEmit("Private storage recovery is incomplete. Reopen Ahadu to retry.")
            }
        }
    }
}
