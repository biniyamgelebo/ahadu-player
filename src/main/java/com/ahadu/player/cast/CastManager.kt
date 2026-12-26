package com.ahadu.player.cast

import android.content.Context
import android.net.Uri
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.images.WebImage
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.MediaTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class CastUiState(
    val available: Boolean = false,
    val connected: Boolean = false,
    val deviceName: String? = null,
)

/**
 * Safely bridges Chromecast sessions with the player. Checks Google Play
 * Services availability first so de-Googled devices never crash.
 */
class CastManager(
    private val context: Context,
    private val onSessionConnected: () -> Unit,
    private val onSessionEnded: () -> Unit,
    private val onMessage: (String) -> Unit,
    private val onFinished: () -> Unit,
) {
    private val localServer = LocalCastServer(context.applicationContext)
    private var castContext: CastContext? = null

    private val _state = MutableStateFlow(CastUiState())
    val state: StateFlow<CastUiState> = _state.asStateFlow()

    private var finishHandled = true

    private val mediaCallback = object : com.google.android.gms.cast.framework.media.RemoteMediaClient.Callback() {
        override fun onStatusUpdated() {
            val client = remote ?: return
            val finished = client.playerState == com.google.android.gms.cast.MediaStatus.PLAYER_STATE_IDLE &&
                client.idleReason == com.google.android.gms.cast.MediaStatus.IDLE_REASON_FINISHED
            if (!finished) {
                if (client.isPlaying) finishHandled = false
            } else if (!finishHandled) {
                finishHandled = true
                onFinished()
            }
        }
    }

    private fun watch(session: CastSession) {
        session.remoteMediaClient?.unregisterCallback(mediaCallback)
        session.remoteMediaClient?.registerCallback(mediaCallback)
    }

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarting(session: CastSession) = Unit

        override fun onSessionStarted(session: CastSession, sessionId: String) {
            _state.value = CastUiState(
                available = true,
                connected = true,
                deviceName = session.castDevice?.friendlyName,
            )
            watch(session)
            onSessionConnected()
        }

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            localServer.stop()
            _state.value = CastUiState(available = true, connected = false)
            onMessage("Couldn't connect to Chromecast")
        }

        override fun onSessionEnding(session: CastSession) = Unit

        override fun onSessionEnded(session: CastSession, error: Int) {
            localServer.stop()
            _state.value = CastUiState(available = true, connected = false)
            onSessionEnded()
        }

        override fun onSessionResuming(session: CastSession, sessionId: String) = Unit

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) {
            watch(session)
            _state.value = CastUiState(
                available = true,
                connected = true,
                deviceName = session.castDevice?.friendlyName,
            )
        }

        override fun onSessionResumeFailed(session: CastSession, error: Int) {
            localServer.stop()
            _state.value = CastUiState(available = true, connected = false)
        }

        override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
    }

    fun initialize() {
        val gmsStatus = runCatching {
            GoogleApiAvailability.getInstance().isGooglePlayServicesAvailable(context)
        }.getOrDefault(ConnectionResult.SERVICE_MISSING)
        if (gmsStatus != ConnectionResult.SUCCESS) {
            _state.value = CastUiState(available = false)
            return
        }
        runCatching {
            @Suppress("DEPRECATION")
            val ctx = CastContext.getSharedInstance(context.applicationContext)
            castContext = ctx
            val current = ctx.sessionManager.currentCastSession
            _state.value = CastUiState(
                available = true,
                connected = current?.isConnected == true,
                deviceName = current?.castDevice?.friendlyName,
            )
            ctx.sessionManager.addSessionManagerListener(sessionListener, CastSession::class.java)
        }.onFailure {
            _state.value = CastUiState(available = false)
        }
    }

    fun castTrack(track: MediaTrack, positionMs: Long, autoPlay: Boolean): Boolean {
        val session = castContext?.sessionManager?.currentCastSession?.takeIf { it.isConnected } ?: return false
        val remoteClient = session.remoteMediaClient ?: return false

        val uri = runCatching { Uri.parse(track.uri) }.getOrNull() ?: return false
        val mimeType = track.mimeType ?: when (track.kind) {
            MediaKind.Audio -> "audio/mpeg"
            else -> "video/mp4"
        }

        val streamUrl = when (uri.scheme?.lowercase()) {
            "http", "https" -> track.uri
            "content", "file" -> {
                localServer.serve(uri, mimeType) ?: run {
                    onMessage("Connect to Wi-Fi to cast local files")
                    return false
                }
            }
            else -> {
                onMessage("This media source can't be cast")
                return false
            }
        }

        val metaType = if (track.kind == MediaKind.Audio) {
            MediaMetadata.MEDIA_TYPE_MUSIC_TRACK
        } else {
            MediaMetadata.MEDIA_TYPE_MOVIE
        }
        val metadata = MediaMetadata(metaType).apply {
            putString(MediaMetadata.KEY_TITLE, track.title)
            track.artist?.let { putString(MediaMetadata.KEY_ARTIST, it) }
            track.album?.let { putString(MediaMetadata.KEY_ALBUM_TITLE, it) }
            track.artworkUri?.takeIf { it.startsWith("http") }?.let {
                addImage(WebImage(Uri.parse(it)))
            }
        }

        val mediaInfo = MediaInfo.Builder(streamUrl)
            .setStreamType(
                if (track.isLive) MediaInfo.STREAM_TYPE_LIVE else MediaInfo.STREAM_TYPE_BUFFERED
            )
            .setContentType(mimeType)
            .setMetadata(metadata)
            .apply {
                track.durationMs?.takeIf { it > 0 }?.let { setStreamDuration(it) }
            }
            .build()

        val request = MediaLoadRequestData.Builder()
            .setMediaInfo(mediaInfo)
            .setAutoplay(autoPlay)
            .setCurrentTime(positionMs.coerceAtLeast(0L))
            .build()

        remoteClient.load(request)
        val device = session.castDevice?.friendlyName ?: "TV"
        onMessage("Casting to $device")
        return true
    }

    private val remote
        get() = castContext?.sessionManager?.currentCastSession
            ?.takeIf { it.isConnected }?.remoteMediaClient

    fun isPlaying(): Boolean = remote?.isPlaying == true

    fun positionMs(): Long? = remote?.takeIf { it.hasMediaSession() }?.approximateStreamPosition

    fun play() {
        remote?.play()
    }

    fun togglePlayback() {
        remote?.togglePlayback()
    }

    fun seekTo(positionMs: Long) {
        remote?.seek(
            com.google.android.gms.cast.MediaSeekOptions.Builder().setPosition(positionMs).build()
        )
    }

    /** Chromecast accepts speeds from 0.5 to 2. */
    fun setSpeed(speed: Float) {
        remote?.setPlaybackRate(speed.coerceIn(0.5f, 2f).toDouble())
    }

    fun endSession() {
        localServer.stop()
        runCatching { castContext?.sessionManager?.endCurrentSession(true) }
    }

    fun release() {
        localServer.stop()
        runCatching {
            castContext?.sessionManager?.removeSessionManagerListener(sessionListener, CastSession::class.java)
        }
        castContext = null
    }
}
