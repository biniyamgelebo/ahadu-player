package com.ahadu.player.playback

import android.util.Log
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

data class AnalyticsEntry(
    val timestampMs: Long,
    val event: String,
    val detail: String = "",
)

/**
 * Process-wide quality-of-experience counters. The playback service feeds it
 * and the settings screen displays it. Swap [record] for a real analytics SDK
 * (Firebase, Snowplow, ...) without touching the player.
 */
object PlaybackAnalytics {

    private const val TAG = "AhaduAnalytics"
    private const val MAX_ENTRIES = 40

    private val _counters = MutableStateFlow(PlaybackCounters())
    val counters: StateFlow<PlaybackCounters> = _counters.asStateFlow()

    private val _events = MutableStateFlow<List<AnalyticsEntry>>(emptyList())
    val events: StateFlow<List<AnalyticsEntry>> = _events.asStateFlow()

    fun record(event: String, detail: String = "") {
        Log.d(TAG, if (detail.isEmpty()) event else "$event · $detail")
        _events.update { current ->
            (listOf(AnalyticsEntry(System.currentTimeMillis(), event, detail)) + current).take(MAX_ENTRIES)
        }
    }

    fun update(transform: (PlaybackCounters) -> PlaybackCounters) {
        _counters.update(transform)
    }

    fun reset() {
        _counters.value = PlaybackCounters()
        _events.value = emptyList()
    }
}
