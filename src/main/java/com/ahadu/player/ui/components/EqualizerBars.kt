package com.ahadu.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
    val reducedMotion = rememberReducedMotion()
    val animate = playing && !reducedMotion
    val transition = rememberInfiniteTransition(label = "equalizer")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "phase",
    )
    val colors = MaterialTheme.colorScheme
    val primary = colors.primary
    val secondary = colors.secondary
    val brush = androidx.compose.runtime.remember(primary, secondary) {
        Brush.horizontalGradient(listOf(primary, secondary))
    }

    Canvas(modifier) {
        val slot = size.width / (barCount * 1.7f)
        val barWidth = slot * 0.75f
        repeat(barCount) { index ->
            val wobble = if (animate) phase else 0f
            val level = 0.2f + 0.8f * abs(sin(wobble * (1f + index % 3) + index * 0.45f))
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
