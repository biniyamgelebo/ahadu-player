package com.ahadu.player.playback

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.SystemClock
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.ahadu.player.MainActivity
import com.ahadu.player.data.DeviceMediaRepository
import com.ahadu.player.data.MediaTrack
import com.ahadu.player.data.PlayerPrefs
import com.ahadu.player.data.PlayerSettings
import com.ahadu.player.data.SavedQueue
import com.ahadu.player.data.TrackCodec.toMediaItem
import com.ahadu.player.data.TrackCodec.toTrackOrNull
import com.ahadu.player.data.cleanTag
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Hosts the player and [MediaLibrarySession] so playback survives UI changes,
 * continues in the background with a media notification, updates the home
 * screen widget, and exposes a browse tree to Android Auto.
 */
@UnstableApi
class PlaybackService : MediaLibraryService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val shutdownScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private lateinit var prefs: PlayerPrefs
    private lateinit var deviceMedia: DeviceMediaRepository
    private lateinit var player: ExoPlayer
    private var session: MediaLibrarySession? = null

    private var resumeEnabled = true
    private var latestSettings = PlayerSettings()
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var equalizerSessionId = 0

    override fun onCreate() {
        super.onCreate()
        prefs = PlayerPrefs(this)
        deviceMedia = DeviceMediaRepository(this)
        player = buildPlayer()
        installListeners()

        session = MediaLibrarySession.Builder(this, player, LibraryCallback())
            .setSessionActivity(openAppIntent())
            .build()

        pushWidgetState(isPlaying = false)

        serviceScope.launch {
            prefs.settings.collect { settings ->
                player.pauseAtEndOfMediaItems = !settings.autoplayNext
                resumeEnabled = settings.resumeEnabled
                latestSettings = settings
                applyEqualizer()
            }
        }
        serviceScope.launch {
            PlaybackTimers.sleep.collectLatest { sleep ->
                if (sleep == null) return@collectLatest
                delay((sleep.endsAtMs - SystemClock.elapsedRealtime()).coerceAtLeast(0))
                player.pause()
                PlaybackTimers.sleep.value = null
            }
        }
        serviceScope.launch {
            PlaybackTimers.loop.collectLatest { loop ->
                val start = loop.startMs ?: return@collectLatest
                val end = loop.endMs ?: return@collectLatest
                while (isActive) {
                    if (player.currentPosition >= end) player.seekTo(start)
                    delay(200)
                }
            }
        }
        serviceScope.launch {
            while (isActive) {
                delay(SAVE_INTERVAL_MS)
                if (player.isPlaying) saveSnapshot()
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.isPlaying) stopSelf()
    }

    override fun onDestroy() {
        // Save the final snapshot off the main thread. Earlier periodic and
        // pause/transition snapshots remain the fallback if Android kills the process.
        val last = snapshotQueue()
        val lastId = player.currentMediaItem?.mediaId
        val live = player.isCurrentMediaItemLive
        val shouldSavePosition = resumeEnabled && lastId != null && !live
        if (last != null) shutdownScope.launch {
            try {
                // A persistence error during teardown must not crash the process.
                runCatching {
                    prefs.saveQueue(last)
                    if (shouldSavePosition) lastId?.let { prefs.savePosition(it, last.positionMs) }
                }
            } finally {
                shutdownScope.cancel()
            }
        } else {
            shutdownScope.cancel()
        }
        pushWidgetState(isPlaying = false)
        serviceScope.cancel()
        PlaybackTimers.sleep.value = null
        PlaybackTimers.loop.value = PlaybackTimers.Loop()
        PlaybackTimers.subtitleOffsetMs.value = 0L
        releaseAudioEffects()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    // ---- player ----

    private fun buildPlayer(): ExoPlayer {
        val dataSourceFactory = DefaultDataSource.Factory(this)
        val offsetFactory = OffsetSubtitleParserFactory({ PlaybackTimers.subtitleOffsetMs.value })
        val extractorsFactory = DefaultExtractorsFactory()
            .setSubtitleParserFactory(offsetFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory, extractorsFactory)
            .setSubtitleParserFactory(offsetFactory)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs= */ 15_000,
                /* maxBufferMs= */ 60_000,
                /* bufferForPlaybackMs= */ 2_500,
                /* bufferForPlaybackAfterRebufferMs= */ 5_000,
            )
            .build()

        return ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus= */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
    }

    private fun installListeners() {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                pushWidgetState(isPlaying)
                if (isPlaying) {
                    PlaybackAnalytics.update { it.copy(plays = it.plays + 1) }
                } else {
                    PlaybackAnalytics.update { it.copy(pauses = it.pauses + 1) }
                    saveSnapshot()
                }
            }

            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                // Only a playlist edit counts, so an idle new player never erases the saved queue.
                if (reason == Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED && timeline.isEmpty) {
                    serviceScope.launch { prefs.clearQueue() }
                }
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                pushWidgetState(player.isPlaying)
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                PlaybackTimers.loop.value = PlaybackTimers.Loop()
                PlaybackTimers.subtitleOffsetMs.value = 0L
                pushWidgetState(player.isPlaying)
                saveSnapshot()
                mediaItem?.toTrackOrNull()?.let { track ->
                    serviceScope.launch { prefs.addToHistory(track) }
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        PlaybackAnalytics.update { it.copy(rebuffers = it.rebuffers + 1) }
                    }
                    Player.STATE_ENDED -> {
                        PlaybackAnalytics.update { it.copy(completions = it.completions + 1) }
                        saveSnapshot()
                        pushWidgetState(isPlaying = false)
                        player.currentMediaItem?.mediaId?.let(::forgetPosition)
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                PlaybackAnalytics.update { it.copy(errors = it.errors + 1) }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                val oldId = oldPosition.mediaItem?.mediaId
                val finished = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                val rewound = reason == Player.DISCONTINUITY_REASON_SEEK &&
                    oldId == newPosition.mediaItem?.mediaId &&
                    newPosition.positionMs < PlayerPrefs.MIN_RESUME_MS
                if (finished || rewound) oldId?.let(::forgetPosition)

                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    PlaybackAnalytics.update { it.copy(seeks = it.seeks + 1) }
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                ensureEqualizer(audioSessionId)
                applyEqualizer()
            }
        })

        player.addAnalyticsListener(object : AnalyticsListener {
            override fun onDroppedVideoFrames(
                eventTime: AnalyticsListener.EventTime,
                droppedFrames: Int,
                elapsedMs: Long,
            ) {
                PlaybackAnalytics.update { it.copy(droppedFrames = it.droppedFrames + droppedFrames) }
            }

            override fun onBandwidthEstimate(
                eventTime: AnalyticsListener.EventTime,
                totalLoadTimeMs: Int,
                totalBytesLoaded: Long,
                bitrateEstimate: Long,
            ) {
                PlaybackAnalytics.update {
                    it.copy(bandwidthSamples = it.bandwidthSamples + 1, lastBitrateEstimate = bitrateEstimate)
                }
            }

            override fun onDownstreamFormatChanged(
                eventTime: AnalyticsListener.EventTime,
                mediaLoadData: androidx.media3.exoplayer.source.MediaLoadData,
            ) {
                PlaybackAnalytics.update { it.copy(bitrateSwitches = it.bitrateSwitches + 1) }
            }
        })
    }

    private fun pushWidgetState(isPlaying: Boolean) {
        val meta = player.mediaMetadata
        val title = meta.title?.toString()
        val subtitle = meta.artist?.toString().cleanTag() ?: meta.albumTitle?.toString().cleanTag()
        AhaduWidgetProvider.updateState(
            context = this,
            title = title,
            subtitle = subtitle,
            isPlaying = isPlaying,
        )
    }

    // ---- equalizer ----

    private fun ensureEqualizer(sessionId: Int) {
        if (sessionId == 0) return
        if (equalizer != null && equalizerSessionId == sessionId) return
        releaseAudioEffects()
        equalizerSessionId = sessionId
        equalizer = runCatching { Equalizer(0, sessionId) }.getOrNull()
        bassBoost = runCatching { BassBoost(0, sessionId) }.getOrNull()
        @Suppress("DEPRECATION")
        virtualizer = runCatching { Virtualizer(0, sessionId) }.getOrNull()
        loudnessEnhancer = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
    }

    private fun releaseAudioEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
    }

    private fun applyEqualizer() {
        val enabled = latestSettings.eqEnabled
        equalizer?.let { eq ->
            runCatching {
                eq.enabled = enabled
                val range = eq.bandLevelRange
                val bands = minOf(eq.numberOfBands.toInt(), latestSettings.eqLevels.size)
                for (band in 0 until bands) {
                    val fraction = latestSettings.eqLevels[band].coerceIn(0f, 1f)
                    val level = (range[0] + (range[1] - range[0]) * fraction).toInt()
                    eq.setBandLevel(band.toShort(), level.toShort())
                }
            }
        }
        bassBoost?.let { fx ->
            runCatching {
                val strength = (latestSettings.bassBoost.coerceIn(0f, 1f) * 1000).toInt().toShort()
                fx.enabled = enabled && strength > 0
                if (fx.strengthSupported) fx.setStrength(strength)
            }
        }
        @Suppress("DEPRECATION")
        virtualizer?.let { fx ->
            runCatching {
                val strength = (latestSettings.virtualizer.coerceIn(0f, 1f) * 1000).toInt().toShort()
                fx.enabled = enabled && strength > 0
                if (fx.strengthSupported) fx.setStrength(strength)
            }
        }
        loudnessEnhancer?.let { fx ->
            runCatching {
                val gainMb = (latestSettings.loudnessGain.coerceIn(0f, 1f) * 1000f).toInt()
                fx.enabled = enabled && gainMb > 0
                fx.setTargetGain(gainMb)
            }
        }
    }

    // ---- persistence ----

    private fun forgetPosition(mediaId: String) {
        serviceScope.launch { prefs.removePosition(mediaId) }
    }

    private fun saveSnapshot() {
        val queue = snapshotQueue() ?: return
        val mediaId = player.currentMediaItem?.mediaId
        val live = player.isCurrentMediaItemLive
        serviceScope.launch {
            prefs.saveQueue(queue)
            if (resumeEnabled && mediaId != null && !live) prefs.savePosition(mediaId, queue.positionMs)
        }
    }

    private fun snapshotQueue(): SavedQueue? {
        if (player.mediaItemCount == 0) return null
        val items = (0 until player.mediaItemCount).mapNotNull { index ->
            player.getMediaItemAt(index).toTrackOrNull()
        }
        if (items.isEmpty()) return null
        val index = player.currentMediaItemIndex.coerceIn(0, items.lastIndex)
        val raw = player.currentPosition
        val position = if (raw > 0 && raw != C.TIME_UNSET) raw else 0L
        return SavedQueue(
            items = items,
            index = index,
            positionMs = if (player.playbackState == Player.STATE_ENDED || player.isCurrentMediaItemLive) 0L else position,
        )
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    // ---- Android Auto / MediaLibraryService helpers ----

    private suspend fun allVisibleAudio(): List<MediaTrack> {
        val hidden = prefs.privateIds.first()
        val library = runCatching { deviceMedia.load().audio }.getOrDefault(emptyList())
        val local = prefs.localTracks.first().filter { it.kind == com.ahadu.player.data.MediaKind.Audio }
        return (library + local).distinctBy { it.id }.filterNot { it.id in hidden }
    }

    private suspend fun allVisibleTracks(): List<MediaTrack> {
        val hidden = prefs.privateIds.first()
        val media = runCatching { deviceMedia.load() }.getOrNull()
        val local = prefs.localTracks.first()
        val iptv = prefs.iptvTracks.first()
        return (media?.audio.orEmpty() + media?.videos.orEmpty() + local + iptv)
            .distinctBy { it.id }
            .filterNot { it.id in hidden }
    }

    private fun browsableFolder(id: String, title: String, mediaType: Int): MediaItem =
        MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(mediaType)
                    .build()
            )
            .build()

    private fun MediaTrack.toPlayableBrowserItem(): MediaItem =
        toMediaItem().buildUpon()
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(artist.cleanTag())
                    .setAlbumTitle(album.cleanTag())
                    .setArtworkUri(artworkUri?.let(Uri::parse))
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                    .setExtras(toMediaItem().mediaMetadata.extras)
                    .build()
            )
            .build()

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        /** Only this app, the system, trusted controllers and Android Auto may connect. */
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult {
            val allowed = controller.packageName == packageName ||
                controller.isTrusted ||
                session.isAutoCompanionController(controller) ||
                session.isAutomotiveController(controller)
            return if (allowed) super.onConnect(session, controller)
            else MediaSession.ConnectionResult.reject()
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> = Futures.immediateFuture(
            LibraryResult.ofItem(
                browsableFolder(ROOT_ID, "Ahadu Media Player", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                params,
            )
        )

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch {
                val items = when {
                    parentId == ROOT_ID -> listOf(
                        browsableFolder(MUSIC_ID, "Music", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                        browsableFolder(FAVORITES_ID, "Favorites", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
                        browsableFolder(PLAYLISTS_ID, "Playlists", MediaMetadata.MEDIA_TYPE_FOLDER_PLAYLISTS),
                        browsableFolder(RECENT_ID, "Recently played", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED),
                    )
                    parentId == MUSIC_ID -> allVisibleAudio().map { it.toPlayableBrowserItem() }
                    parentId == FAVORITES_ID -> {
                        val favIds = prefs.favoriteIds.first()
                        allVisibleTracks().filter { it.id in favIds }.map { it.toPlayableBrowserItem() }
                    }
                    parentId == PLAYLISTS_ID -> {
                        prefs.playlists.first().keys.map { name ->
                            browsableFolder(PLAYLIST_PREFIX + name, name, MediaMetadata.MEDIA_TYPE_PLAYLIST)
                        }
                    }
                    parentId.startsWith(PLAYLIST_PREFIX) -> {
                        val hidden = prefs.privateIds.first()
                        val name = parentId.removePrefix(PLAYLIST_PREFIX)
                        prefs.playlists.first()[name].orEmpty()
                            .filterNot { it.id in hidden }
                            .map { it.toPlayableBrowserItem() }
                    }
                    parentId == RECENT_ID -> {
                        val hidden = prefs.privateIds.first()
                        prefs.history.first().filterNot { it.id in hidden }.map { it.toPlayableBrowserItem() }
                    }
                    else -> emptyList()
                }
                val start = (page * pageSize).coerceAtLeast(0)
                val slice = if (start >= items.size || pageSize <= 0) {
                    if (page == 0) items else emptyList()
                } else {
                    items.subList(start, minOf(start + pageSize, items.size))
                }
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(slice), params))
            }
            return future
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val future = SettableFuture.create<LibraryResult<MediaItem>>()
            serviceScope.launch {
                val track = allVisibleTracks().firstOrNull { it.id == mediaId }
                if (track != null) {
                    future.set(LibraryResult.ofItem(track.toPlayableBrowserItem(), null))
                } else {
                    future.set(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
                }
            }
            return future
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> {
            val future = SettableFuture.create<LibraryResult<Void>>()
            serviceScope.launch {
                val count = allVisibleTracks().count {
                    it.title.contains(query, ignoreCase = true) ||
                        it.artist?.contains(query, ignoreCase = true) == true ||
                        it.album?.contains(query, ignoreCase = true) == true
                }
                session.notifySearchResultChanged(browser, query, count, params)
                future.set(LibraryResult.ofVoid(params))
            }
            return future
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val future = SettableFuture.create<LibraryResult<ImmutableList<MediaItem>>>()
            serviceScope.launch {
                val matches = allVisibleTracks().filter {
                    it.title.contains(query, ignoreCase = true) ||
                        it.artist?.contains(query, ignoreCase = true) == true ||
                        it.album?.contains(query, ignoreCase = true) == true
                }.map { it.toPlayableBrowserItem() }
                future.set(LibraryResult.ofItemList(ImmutableList.copyOf(matches), params))
            }
            return future
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> {
            val future = SettableFuture.create<List<MediaItem>>()
            serviceScope.launch {
                val catalog = allVisibleTracks().associateBy { it.id }
                val resolved = mediaItems.map { item ->
                    when {
                        item.localConfiguration != null -> item
                        item.mediaId in catalog -> catalog.getValue(item.mediaId).toMediaItem()
                        else -> item
                    }
                }
                future.set(resolved)
            }
            return future
        }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            if (!resumeEnabled) {
                return Futures.immediateFuture(MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L))
            }
            val future = SettableFuture.create<MediaSession.MediaItemsWithStartPosition>()
            serviceScope.launch {
                val saved = prefs.loadQueue()
                if (saved == null || saved.items.isEmpty()) {
                    future.set(MediaSession.MediaItemsWithStartPosition(emptyList(), 0, 0L))
                } else {
                    val items = saved.items.map { it.toMediaItem() }
                    future.set(
                        MediaSession.MediaItemsWithStartPosition(
                            items,
                            saved.index.coerceIn(0, items.lastIndex),
                            saved.positionMs,
                        )
                    )
                }
            }
            return future
        }
    }

    companion object {
        private const val SAVE_INTERVAL_MS = 10_000L
        private const val ROOT_ID = "root"
        private const val MUSIC_ID = "music"
        private const val FAVORITES_ID = "favorites"
        private const val PLAYLISTS_ID = "playlists"
        private const val RECENT_ID = "recent"
        private const val PLAYLIST_PREFIX = "playlist:"
    }
}
