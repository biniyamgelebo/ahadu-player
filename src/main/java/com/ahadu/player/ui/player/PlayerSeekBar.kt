package com.ahadu.player.ui.player

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.ahadu.player.data.Chapter
import com.ahadu.player.util.formatTime
import kotlin.math.roundToInt

/**
 * Modern seek bar with animated scrub expansion, glowing thumb, buffered range,
 * chapter ticks and a bounds-clamped floating preview pill.
 */
@Composable
fun PlayerSeekBar(
    positionMs: Long,
    durationMs: Long,
    bufferedMs: Long,
    chapters: List<Chapter>,
    enabled: Boolean,
    onDarkSurface: Boolean = false,
    modifier: Modifier = Modifier,
    onSeek: (Long) -> Unit,
) {
    var widthPx by remember { mutableIntStateOf(0) }
    var scrubMs by remember { mutableStateOf<Long?>(null) }
    val scrubbing = scrubMs != null

    val animatedTrackHeight by animateDpAsState(
        targetValue = if (scrubbing) 7.dp else 4.5.dp,
        animationSpec = tween(140),
        label = "trackHeight",
    )
    val animatedThumbRadius by animateDpAsState(
        targetValue = if (scrubbing) 9.5.dp else 6.5.dp,
        animationSpec = tween(140),
        label = "thumbRadius",
    )

    val duration = durationMs.coerceAtLeast(0)
    val shownMs = scrubMs ?: positionMs
    val playedFraction = if (duration > 0) (shownMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val bufferedFraction = if (duration > 0) (bufferedMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current

    val trackColor = if (onDarkSurface) Color.White.copy(alpha = 0.22f) else colors.outline.copy(alpha = 0.30f)
    val bufferColor = if (onDarkSurface) Color.White.copy(alpha = 0.42f) else colors.onSurface.copy(alpha = 0.22f)
    val chapterColor = if (onDarkSurface) Color.White.copy(alpha = 0.72f) else colors.onSurface.copy(alpha = 0.55f)
    val thumbGlow = colors.primary.copy(alpha = if (scrubbing) 0.42f else 0.26f)

    val primaryColor = colors.primary
    val secondaryColor = colors.secondary
    val tertiaryColor = colors.tertiary
    val progressBrush = remember(primaryColor, secondaryColor, tertiaryColor) {
        Brush.horizontalGradient(listOf(primaryColor, secondaryColor, tertiaryColor))
    }
    val chapterHeightPx = with(density) { 6.dp.toPx() }
    val chapterStrokePx = with(density) { 1.4.dp.toPx() }
    val thumbGlowRadiusAddPx = with(density) { 5.dp.toPx() }
    val thumbBorderAddPx = with(density) { 1.2.dp.toPx() }
    val thumbInnerSubPx = with(density) { 1.dp.toPx() }

    fun timeFor(x: Float): Long =
        if (widthPx <= 0 || duration <= 0) 0L else ((x / widthPx).coerceIn(0f, 1f) * duration).toLong()

    val chapterAtScrub = chapters.lastOrNull { it.startMs <= (scrubMs ?: -1) }

    Box(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .onSizeChanged { widthPx = it.width }
            .focusable(enabled)
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> { onSeek((shownMs - 5_000).coerceAtLeast(0)); true }
                    Key.DirectionRight -> { onSeek((shownMs + 5_000).coerceAtMost(duration)); true }
                    else -> false
                }
            }
            .semantics {
                contentDescription = "Playback position"
                progressBarRangeInfo = ProgressBarRangeInfo(playedFraction, 0f..1f)
                stateDescription = "${formatTime(positionMs)} of ${formatTime(durationMs)}"
                if (enabled && duration > 0) {
                    setProgress { target ->
                        onSeek((target * duration).toLong())
                        true
                    }
                }
            }
            .pointerInput(enabled, duration, widthPx) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset -> scrubMs = timeFor(offset.x) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        scrubMs = timeFor(change.position.x)
                    },
                    onDragEnd = {
                        scrubMs?.let(onSeek)
                        scrubMs = null
                    },
                    onDragCancel = { scrubMs = null },
                )
            }
            .pointerInput(enabled, duration, widthPx) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset -> onSeek(timeFor(offset.x)) }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val centerY = size.height / 2
            val trackHeight = animatedTrackHeight.toPx()
            val radius = trackHeight / 2
            val thumbRadius = animatedThumbRadius.toPx()

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, centerY - radius),
                size = Size(size.width, trackHeight),
                cornerRadius = CornerRadius(radius),
            )
            if (bufferedFraction > 0f) {
                drawRoundRect(
                    color = bufferColor,
                    topLeft = Offset(0f, centerY - radius),
                    size = Size(size.width * bufferedFraction, trackHeight),
                    cornerRadius = CornerRadius(radius),
                )
            }
            if (playedFraction > 0f) {
                drawRoundRect(
                    brush = progressBrush,
                    topLeft = Offset(0f, centerY - radius),
                    size = Size(size.width * playedFraction, trackHeight),
                    cornerRadius = CornerRadius(radius),
                )
            }
            chapters.forEach { chapter ->
                if (duration > 0 && chapter.startMs in 1 until duration) {
                    val x = size.width * chapter.startMs / duration.toFloat()
                    drawLine(
                        color = chapterColor,
                        start = Offset(x, centerY - chapterHeightPx),
                        end = Offset(x, centerY + chapterHeightPx),
                        strokeWidth = chapterStrokePx,
                    )
                }
            }
            val thumbX = size.width * playedFraction
            drawCircle(thumbGlow, thumbRadius + thumbGlowRadiusAddPx, Offset(thumbX, centerY))
            drawCircle(Color.White, thumbRadius + thumbBorderAddPx, Offset(thumbX, centerY))
            drawCircle(
                brush = progressBrush,
                radius = thumbRadius - thumbInnerSubPx,
                center = Offset(thumbX, centerY),
            )
        }

        scrubMs?.let { preview ->
            val maxOffset = (widthPx - with(density) { 104.dp.roundToPx() }).coerceAtLeast(0)
            val desiredOffset = (widthPx * playedFraction).roundToInt() - with(density) { 42.dp.roundToPx() }
            Surface(
                color = if (onDarkSurface) Color(0xE6181A24) else colors.inverseSurface,
                shape = RoundedCornerShape(50),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(desiredOffset.coerceIn(0, maxOffset), -with(density) { 12.dp.roundToPx() }) },
            ) {
                Text(
                    text = formatTime(preview) + (chapterAtScrub?.let { " · ${it.title}" } ?: ""),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    color = if (onDarkSurface) Color.White else colors.inverseOnSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}
