package com.ahadu.player.playback

import kotlinx.coroutines.flow.MutableStateFlow

/** Set by the UI and carried out by [PlaybackService], so they outlive the screen. */
object PlaybackTimers {
    data class Sleep(val minutes: Int, val endsAtMs: Long)
    data class Loop(val startMs: Long? = null, val endMs: Long? = null)

    val sleep = MutableStateFlow<Sleep?>(null)
    val loop = MutableStateFlow(Loop())

    /** Offset applied to subtitle cues in milliseconds (positive delays, negative advances). */
    val subtitleOffsetMs = MutableStateFlow(0L)
}
