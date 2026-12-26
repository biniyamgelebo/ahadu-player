package com.ahadu.player.playback

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PlaybackCounters(
    val plays: Int = 0,
    val pauses: Int = 0,
    val seeks: Int = 0,
    val rebuffers: Int = 0,
    val errors: Int = 0,
    val droppedFrames: Int = 0,
    val bitrateSwitches: Int = 0,
    val bandwidthSamples: Int = 0,
    val completions: Int = 0,
    val lastBitrateEstimate: Long = 0,
)

/** Process-wide playback quality counters shown in the settings screen. */
object PlaybackAnalytics {

    private val _counters = MutableStateFlow(PlaybackCounters())
    val counters: StateFlow<PlaybackCounters> = _counters.asStateFlow()

    fun update(transform: (PlaybackCounters) -> PlaybackCounters) {
        _counters.update(transform)
    }

    fun reset() {
        _counters.value = PlaybackCounters()
    }
}
