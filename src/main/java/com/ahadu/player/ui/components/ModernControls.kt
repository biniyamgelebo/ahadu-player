package com.ahadu.player.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.round

/**
 * Modern horizontal slider with a gradient fill, glow thumb and optional value
 * snapping. Shared by the player speed control and the equalizer enhancements.
 *
 * Callers should give it a height via [modifier] (36-40dp works well).
 */
@Composable
fun GradientSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    snap: Float? = null,
    activeColors: List<Color>? = null,
    onValueChangeFinished: (() -> Unit)? = null,
    trackHeight: Dp = 7.dp,
    contentDescription: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val alpha = if (enabled) 1f else 0.38f
    var dragging by remember { mutableStateOf(false) }
    val animatedTrack by animateDpAsState(
        targetValue = if (dragging) trackHeight + 3.dp else trackHeight,
        animationSpec = tween(140),
        label = "sliderTrack",
    )
    val thumbScale by animateFloatAsState(
        targetValue = if (dragging) 1.16f else 1f,
        animationSpec = tween(140),
        label = "sliderThumb",
    )

    val onChange by rememberUpdatedState(onValueChange)
    val onFinished by rememberUpdatedState(onValueChangeFinished)
    val range by rememberUpdatedState(valueRange)
    val snapValue by rememberUpdatedState(snap)
    val insetPx = with(density) { 14.dp.toPx() }

    fun valueForX(x: Float, width: Float): Float {
        val usable = (width - insetPx * 2f).coerceAtLeast(1f)
        val fraction = ((x - insetPx) / usable).coerceIn(0f, 1f)
        val currentRange = range
        val raw = currentRange.start + fraction * (currentRange.endInclusive - currentRange.start)
        val step = snapValue
        val result = if (step != null && step > 0f) round(raw / step) * step else raw
        return result.coerceIn(currentRange.start, currentRange.endInclusive)
    }

    val span = valueRange.endInclusive - valueRange.start
    val fraction = (if (span == 0f) 0f else (value - valueRange.start) / span).coerceIn(0f, 1f)
    val active = activeColors ?: listOf(colors.primary, colors.secondary)
    val accent = active.first()

    Canvas(
        modifier
            .semantics {
                if (contentDescription != null) this.contentDescription = contentDescription
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        dragging = true
                        onChange(valueForX(offset.x, size.width.toFloat()))
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onChange(valueForX(change.position.x, size.width.toFloat()))
                    },
                    onDragEnd = {
                        dragging = false
                        onFinished?.invoke()
                    },
                    onDragCancel = {
                        dragging = false
                        onFinished?.invoke()
                    },
                )
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    onChange(valueForX(offset.x, size.width.toFloat()))
                    onFinished?.invoke()
                }
            },
    ) {
        val inset = 14.dp.toPx()
        val usable = (size.width - inset * 2f).coerceAtLeast(1f)
        val centerY = size.height / 2f
        val height = animatedTrack.toPx()
        val radius = CornerRadius(height / 2f)
        val trackLeft = inset
        val thumbX = inset + fraction * usable

        drawRoundRect(
            color = colors.surfaceContainerHighest.copy(alpha = 0.95f),
            topLeft = Offset(trackLeft, centerY - height / 2f),
            size = Size(usable, height),
            cornerRadius = radius,
        )
        val fillWidth = thumbX - trackLeft
        if (fillWidth > 1f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = if (active.size == 1) listOf(accent, accent) else active,
                    startX = trackLeft,
                    endX = thumbX.coerceAtLeast(trackLeft + 1f),
                ),
                topLeft = Offset(trackLeft, centerY - height / 2f),
                size = Size(fillWidth, height),
                cornerRadius = radius,
            )
        }

        drawCircle(
            color = accent.copy(alpha = (if (dragging) 0.34f else 0.22f) * alpha),
            radius = 17.dp.toPx() * thumbScale,
            center = Offset(thumbX, centerY),
        )
        drawCircle(
            color = colors.surfaceBright,
            radius = 9.5.dp.toPx() * thumbScale,
            center = Offset(thumbX, centerY),
        )
        drawCircle(
            color = accent.copy(alpha = 0.95f * alpha),
            radius = 9.5.dp.toPx() * thumbScale,
            center = Offset(thumbX, centerY),
            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.2.dp.toPx()),
        )
        drawCircle(
            color = accent.copy(alpha = alpha),
            radius = 4.6.dp.toPx() * thumbScale,
            center = Offset(thumbX, centerY),
        )
    }
}
