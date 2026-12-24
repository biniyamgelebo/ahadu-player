package com.zemen.player.playback

import android.app.PendingIntent
import android.content.Intent
import android.os.SystemClock
import android.media.audiofx.Equalizer
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.SettableFuture
import com.zemen.player.MainActivity
import com.zemen.player.data.PlayerPrefs
import com.zemen.player.data.PlayerSettings
import com.zemen.player.data.SavedQueue
import com.zemen.player.data.TrackCodec.toMediaItem
import com.zemen.player.data.TrackCodec.toTrackOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Hosts the player and media session so playback survives UI changes and
 * continues in the background with a media notification.
 */
@UnstableApi
class PlaybackService : MediaSessionService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var prefs: PlayerPrefs
    private lateinit var player: ExoPlayer
    private var session: MediaSession? = null

    private var autoplayNext = true
    private var resumeEnabled = true
    private var latestSettings = PlayerSettings()
    private var equalizer: Equalizer? = null
    private var equalizerSessionId = 0

    override fun onCreate() {
        super.onCreate()
        prefs = PlayerPrefs(this)
        player = buildPlayer()
        installListeners()

        session = MediaSession.Builder(this, player)
            .setSessionActivity(openAppIntent())
            .setCallback(SessionCallback())
            .build()

        serviceScope.launch {
            prefs.settings.collect { settings ->
                autoplayNext = settings.autoplayNext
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

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.isPlaying) stopSelf()
    }

    override fun onDestroy() {
        saveSnapshot()
        serviceScope.cancel()
        PlaybackTimers.sleep.value = null
        PlaybackTimers.loop.value = PlaybackTimers.Loop()
        equalizer?.release()
        equalizer = null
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

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs= */ 15_000,
                /* maxBufferMs= */ 60_000,
                /* bufferForPlaybackMs= */ 2_500,
                /* bufferForPlaybackAfterRebufferMs= */ 5_000,
            )
            .build()

        return ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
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
                if (isPlaying) {
                    PlaybackAnalytics.record("play")
                    PlaybackAnalytics.update { it.copy(plays = it.plays + 1) }
                } else {
                    PlaybackAnalytics.record("pause")
                    PlaybackAnalytics.update { it.copy(pauses = it.pauses + 1) }
                    saveSnapshot()
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                PlaybackTimers.loop.value = PlaybackTimers.Loop()
                saveSnapshot()
                mediaItem?.toTrackOrNull()?.let { track ->
                    serviceScope.launch { prefs.addToHistory(track) }
                }
                if (!autoplayNext && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    player.pause()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> {
                        PlaybackAnalytics.record("buffer")
                        PlaybackAnalytics.update { it.copy(rebuffers = it.rebuffers + 1) }
                    }
                    Player.STATE_ENDED -> {
                        PlaybackAnalytics.record("completed")
                        PlaybackAnalytics.update { it.copy(completions = it.completions + 1) }
                        saveSnapshot()
                        player.currentMediaItem?.mediaId?.let(::forgetPosition)
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                PlaybackAnalytics.record("error", "${error.errorCodeName}: ${error.message}")
                PlaybackAnalytics.update { it.copy(errors = it.errors + 1) }
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int,
            ) {
                val oldId = oldPosition.mediaItem?.mediaId
                // A finished or rewound item starts from the beginning next time.
                val finished = reason == Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                val rewound = reason == Player.DISCONTINUITY_REASON_SEEK &&
                    oldId == newPosition.mediaItem?.mediaId &&
                    newPosition.positionMs < PlayerPrefs.MIN_RESUME_MS
                if (finished || rewound) oldId?.let(::forgetPosition)

                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                    PlaybackAnalytics.record("seek", "${newPosition.positionMs} ms")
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

    // ---- equalizer ----

    private fun ensureEqualizer(sessionId: Int) {
        if (sessionId == 0) return
        if (equalizer != null && equalizerSessionId == sessionId) return
        equalizer?.release()
        equalizerSessionId = sessionId
        equalizer = runCatching { Equalizer(0, sessionId) }.getOrNull()
    }

    private fun applyEqualizer() {
        val eq = equalizer ?: return
        runCatching {
            eq.enabled = latestSettings.eqEnabled
            val range = eq.bandLevelRange
            val bands = minOf(eq.numberOfBands.toInt(), latestSettings.eqLevels.size)
            for (band in 0 until bands) {
                val fraction = latestSettings.eqLevels[band].coerceIn(0f, 1f)
                val level = (range[0] + (range[1] - range[0]) * fraction).toInt()
                eq.setBandLevel(band.toShort(), level.toShort())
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
        serviceScope.launch {
            prefs.saveQueue(queue)
            if (resumeEnabled && mediaId != null) prefs.savePosition(mediaId, queue.positionMs)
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
            positionMs = if (player.playbackState == Player.STATE_ENDED) 0L else position,
        )
    }

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    // ---- session callback ----

    private inner class SessionCallback : MediaSession.Callback {
        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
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
    }
}
