package com.ahadu.player.ui.player

import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.ahadu.player.ui.components.findActivity
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Touch layer over the video: single tap toggles controls, double tap seeks,
 * vertical swipe on the right changes volume and on the left brightness.
 */
@Composable
fun VideoGestureLayer(
    enabled: Boolean,
    onToggleControls: () -> Unit,
    onDoubleTapSeek: (Long) -> Unit,
    onVolumeStep: (Int) -> Unit,
    onZoom: (Float) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    var hud by remember { mutableStateOf<GestureHud?>(null) }
    var seekHint by remember { mutableStateOf<SeekHint?>(null) }

    LaunchedEffect(hud) {
        if (hud != null) {
            delay(350)
            hud = null
        }
    }
    LaunchedEffect(seekHint) {
        if (seekHint != null) {
            delay(350)
            seekHint = null
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTransformGestures { _, _, zoomChange, _ ->
                    if (zoomChange != 1f) onZoom(zoomChange)
                }
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onTap = { onToggleControls() },
                    onDoubleTap = { offset ->
                        val forward = offset.x > size.width / 2
                        onDoubleTapSeek(if (forward) 10_000 else -10_000)
                        seekHint = SeekHint(forward)
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                )
            }
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                var side = GestureSide.None
                var accumulator = 0f
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        side = if (offset.x > size.width / 2) GestureSide.Volume else GestureSide.Brightness
                        accumulator = 0f
                        hud = when (side) {
                            GestureSide.Volume -> GestureHud(volume = currentVolume(audioManager))
                            else -> GestureHud(brightness = currentBrightness(activity))
                        }
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        accumulator += -dragAmount
                        val threshold = 48.dp.toPx()
                        if (abs(accumulator) >= threshold) {
                            val steps = (accumulator / threshold).toInt()
                            accumulator -= steps * threshold
                            if (steps != 0) {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            when (side) {
                                GestureSide.Volume -> {
                                    repeat(abs(steps)) { onVolumeStep(if (steps > 0) 1 else -1) }
                                    hud = GestureHud(volume = currentVolume(audioManager))
                                }
                                GestureSide.Brightness -> {
                                    val next = (currentBrightness(activity) + steps * 0.08f).coerceIn(0.05f, 1f)
                                    activity?.window?.let { window ->
                                        val attributes = window.attributes
                                        attributes.screenBrightness = next
                                        window.attributes = attributes
                                    }
                                    hud = GestureHud(brightness = next)
                                }
                                GestureSide.None -> Unit
                            }
                        }
                    },
                    onDragEnd = { hud = null },
                    onDragCancel = { hud = null },
                )
            },
    ) {
        hud?.let {
            // Volume on the right, brightness on the left - where the swipe happens.
            GestureHudOverlay(
                it,
                Modifier
                    .align(if (it.volume != null) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 28.dp),
            )
        }
        seekHint?.let {
            SeekHintOverlay(
                it,
                Modifier
                    .align(if (it.forward) Alignment.CenterEnd else Alignment.CenterStart)
                    .padding(horizontal = 36.dp),
            )
        }
    }
}

private data class GestureHud(val volume: Float? = null, val brightness: Float? = null)

private data class SeekHint(val forward: Boolean)

private enum class GestureSide { None, Volume, Brightness }

private fun currentVolume(audioManager: AudioManager): Float {
    val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    if (max <= 0) return 0f
    return audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
}

private fun currentBrightness(activity: android.app.Activity?): Float =
    activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.5f

@Composable
private fun GestureHudOverlay(hud: GestureHud, modifier: Modifier = Modifier) {
    Surface(
        color = Color.Black.copy(alpha = 0.65f),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.springIn(),
    ) {
        Column(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = if (hud.volume != null) Icons.AutoMirrored.Rounded.VolumeUp else Icons.Rounded.BrightnessHigh,
                contentDescription = null,
                tint = Color.White,
            )
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier
                    .width(5.dp)
                    .height(120.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.3f)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight((hud.volume ?: hud.brightness ?: 0f).coerceIn(0f, 1f))
                        .background(Color.White)
                )
            }
        }
    }
}

@Composable
private fun SeekHintOverlay(hint: SeekHint, modifier: Modifier = Modifier) {
    Surface(
        color = Color.Black.copy(alpha = 0.55f),
        shape = RoundedCornerShape(50),
        modifier = modifier.springIn(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = if (hint.forward) Icons.Rounded.Forward10 else Icons.Rounded.Replay10,
                contentDescription = null,
                tint = Color.White,
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (hint.forward) "+10s" else "-10s",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

/** Small bouncy entrance for the gesture overlays. */
@Composable
private fun Modifier.springIn(): Modifier {
    val scale = remember { Animatable(0.75f) }
    LaunchedEffect(Unit) {
        scale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
        alpha = scale.value.coerceIn(0f, 1f)
    }
}
