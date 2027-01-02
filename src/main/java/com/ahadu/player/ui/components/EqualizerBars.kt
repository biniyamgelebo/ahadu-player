package com.ahadu.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Decorative audio visualizer. It animates with the playback state instead of
 * reading raw audio samples, which would require the RECORD_AUDIO permission.
 */
@Composable
fun EqualizerBars(
    playing: Boolean,
    modifier: Modifier = Modifier,
    barCount: Int = 28,
) {
    // Frame-driven animation avoids Compose tween duration-scale issues and keeps
    // the wave moving reliably while playing. Stops when paused to avoid idle work.
    val phaseState = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(playing) {
        if (!playing) return@LaunchedEffect
        var lastFrameNs = 0L
        while (true) {
            val frameNs = withFrameNanos { it }
            if (lastFrameNs != 0L) {
                val dtSec = ((frameNs - lastFrameNs).coerceAtMost(50_000_000L)) / 1_000_000_000f
                val speed = (2f * PI.toFloat()) / 2.4f
                phaseState.floatValue = (phaseState.floatValue + dtSec * speed) % (2f * PI.toFloat())
            }
            lastFrameNs = frameNs
        }
    }

    val colors = MaterialTheme.colorScheme
    val primary = colors.primary
    val secondary = colors.secondary
    val tertiary = colors.tertiary
    val brush = remember(primary, secondary, tertiary) {
        Brush.horizontalGradient(listOf(primary, secondary, tertiary))
    }

    Canvas(modifier) {
        val slot = size.width / (barCount * 1.7f)
        val barWidth = slot * 0.75f
        val phase = if (playing) phaseState.floatValue else 0f
        repeat(barCount) { index ->
            val level = 0.2f + 0.8f * abs(sin(phase * (1f + index % 3) + index * 0.45f))
            val height = size.height * level * (if (playing) 1f else 0.45f)
            drawRoundRect(
                brush = brush,
                topLeft = Offset(index * slot * 1.7f, size.height - height),
                size = Size(barWidth, height),
                cornerRadius = CornerRadius(barWidth / 2, barWidth / 2),
            )
        }
    }
}
