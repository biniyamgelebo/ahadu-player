package com.ahadu.player.ui

import androidx.compose.runtime.Immutable
import androidx.media3.common.Player
import com.ahadu.player.data.MediaTrack

@Immutable
data class PlayerUiState(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val hasVideo: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val bufferedMs: Long = 0,
    val bufferedPercent: Int = 0,
    val isLive: Boolean = false,
    val speed: Float = 1f,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val shuffle: Boolean = false,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val artworkUri: String? = null,
    val mediaId: String? = null,
    val error: PlayerError? = null,
    val trackChoices: TrackChoices = TrackChoices(),
    val autoQuality: Boolean = true,
    val sleepTimerMinutes: Int? = null,
    val sleepTimerRemainingMs: Long? = null,
    val repeatA: Long? = null,
    val repeatB: Long? = null,
    val subtitleOffsetMs: Long = 0L,
    val playbackState: Int = Player.STATE_IDLE,
) {
    val hasMedia: Boolean get() = mediaId != null

    val progress: Float
        get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    val canEnterPip: Boolean get() = hasVideo
}

@Immutable
data class PlayerError(
    val message: String,
    val codeName: String?,
)

@Immutable
data class QueueUiState(
    val items: List<MediaTrack> = emptyList(),
    val index: Int = 0,
) {
    val current: MediaTrack? get() = items.getOrNull(index)
    val upNext: List<MediaTrack> get() = if (items.isEmpty()) emptyList() else items.drop(index + 1)
}
