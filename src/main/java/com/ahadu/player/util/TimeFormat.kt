package com.ahadu.player.util

import java.util.Locale

/** Formats milliseconds as m:ss, or h:mm:ss for long media. Negative values mean unknown. */
fun formatTime(ms: Long): String {
    if (ms < 0) return "--:--"
    val totalSeconds = ms / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}

fun formatRemaining(positionMs: Long, durationMs: Long): String =
    "-" + formatTime((durationMs - positionMs).coerceAtLeast(0))

fun formatSpeed(speed: Float): String = when (speed) {
    0.25f -> "0.25×"
    0.5f -> "0.5×"
    0.75f -> "0.75×"
    1f -> "1×"
    1.25f -> "1.25×"
    1.5f -> "1.5×"
    1.75f -> "1.75×"
    2f -> "2×"
    2.5f -> "2.5×"
    3f -> "3×"
    else -> String.format(Locale.US, "%.2f×", speed)
}
