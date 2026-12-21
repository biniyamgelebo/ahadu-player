package com.zemen.player.ui.player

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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zemen.player.data.Chapter
import com.zemen.player.util.formatTime
import kotlin.math.roundToInt

/**
 * Seek bar with buffered range, played range, chapter ticks and a scrub
 * preview. Fully keyboard and screen-reader operable.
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

    val duration = durationMs.coerceAtLeast(0)
    val shownMs = scrubMs ?: positionMs
    val playedFraction = if (duration > 0) (shownMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val bufferedFraction = if (duration > 0) (bufferedMs.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    // Over the video surface the bar sits on black, so light-theme dark
    // tracks would vanish; use white-tinted tracks there instead.
    val trackColor = if (onDarkSurface) Color.White.copy(alpha = 0.24f) else colors.outline.copy(alpha = 0.35f)
    val bufferColor = if (onDarkSurface) Color.White.copy(alpha = 0.42f) else colors.onSurface.copy(alpha = 0.25f)
    val chapterColor = if (onDarkSurface) Color.White.copy(alpha = 0.65f) else colors.onSurface.copy(alpha = 0.5f)
    val thumbHalo = if (onDarkSurface) Color.Black.copy(alpha = 0.4f) else colors.onBackground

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
            val trackHeight = 4.dp.toPx()
            val radius = trackHeight / 2
            val thumbRadius = 7.dp.toPx()

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, centerY - radius),
                size = Size(size.width, trackHeight),
                cornerRadius = CornerRadius(radius),
            )
            drawRoundRect(
                color = bufferColor,
                topLeft = Offset(0f, centerY - radius),
                size = Size(size.width * bufferedFraction, trackHeight),
                cornerRadius = CornerRadius(radius),
            )
            drawRoundRect(
                brush = Brush.horizontalGradient(listOf(colors.primary, colors.secondary)),
                topLeft = Offset(0f, centerY - radius),
                size = Size(size.width * playedFraction, trackHeight),
                cornerRadius = CornerRadius(radius),
            )
            chapters.forEach { chapter ->
                if (duration > 0 && chapter.startMs in 1 until duration) {
                    val x = size.width * chapter.startMs / duration.toFloat()
                    drawLine(
                        color = chapterColor,
                        start = Offset(x, centerY - 6.dp.toPx()),
                        end = Offset(x, centerY + 6.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )
                }
            }
            val thumbX = size.width * playedFraction
            drawCircle(thumbHalo, thumbRadius + 2.dp.toPx(), Offset(thumbX, centerY))
            drawCircle(colors.primary, thumbRadius, Offset(thumbX, centerY))
        }

        scrubMs?.let { preview ->
            val xDp = with(density) { (widthPx * playedFraction).toDp() }
            Surface(
                color = colors.inverseSurface,
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset((xDp - 36.dp).coerceAtLeast(0.dp).roundToPx(), 0) },
            ) {
                Text(
                    text = formatTime(preview) + (chapterAtScrub?.let { " · ${it.title}" } ?: ""),
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.inverseOnSurface,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }
    }
}
