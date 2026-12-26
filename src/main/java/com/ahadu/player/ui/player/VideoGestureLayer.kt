package com.ahadu.player.ui.player

import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.ahadu.player.ui.components.findActivity
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sqrt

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
    onPan: (Offset) -> Unit = {},
    onInteract: () -> Unit = {},
    zoom: Float = 1f,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    // Pointer-input handlers outlive ordinary recompositions. Keep their callbacks
    // current without restarting an in-progress gesture on every frame.
    val latestToggle by rememberUpdatedState(onToggleControls)
    val latestSeek by rememberUpdatedState(onDoubleTapSeek)
    val latestVolumeStep by rememberUpdatedState(onVolumeStep)
    val latestZoom by rememberUpdatedState(onZoom)
    val latestPan by rememberUpdatedState(onPan)
    val latestInteract by rememberUpdatedState(onInteract)

    var hud by remember { mutableStateOf<GestureHud?>(null) }
    var seekHint by remember { mutableStateOf<SeekHint?>(null) }

    // Video brightness is a temporary per-window override. Restore the exact
    // previous value (including the system-default sentinel) when leaving video.
    DisposableEffect(activity) {
        val window = activity?.window
        val originalBrightness = window?.attributes?.screenBrightness
        onDispose {
            if (window != null && originalBrightness != null) {
                window.attributes = window.attributes.apply {
                    screenBrightness = originalBrightness
                }
            }
        }
    }

    LaunchedEffect(hud) {
        if (hud != null) {
            delay(650)
            hud = null
        }
    }
    LaunchedEffect(seekHint) {
        if (seekHint != null) {
            delay(650)
            seekHint = null
        }
    }

    Box(
        modifier
            .fillMaxSize()
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                detectTapGestures(
                    onTap = { latestToggle() },
                    onDoubleTap = { offset ->
                        val forward = offset.x > size.width / 2
                        latestSeek(if (forward) 10_000 else -10_000)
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
                        latestInteract()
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
                                    repeat(abs(steps)) { latestVolumeStep(if (steps > 0) 1 else -1) }
                                    hud = GestureHud(volume = currentVolume(audioManager))
                                }
                                GestureSide.Brightness -> {
                                    val next = (currentBrightness(activity) + steps * 0.06f).coerceIn(0.05f, 1f)
                                    activity?.window?.let { window ->
                                        window.attributes = window.attributes.apply { screenBrightness = next }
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
            }
            // Once zoomed, one-finger dragging pans the image. At normal scale,
            // the same gesture surface remains available for brightness/volume.
            .pointerInput(enabled, zoom) {
                if (!enabled || zoom <= 1.001f) return@pointerInput
                detectDragGestures(
                    onDragStart = { latestInteract() },
                    onDrag = { change, amount ->
                        change.consume()
                        latestPan(amount)
                        latestInteract()
                    },
                )
            }
            // Multi-touch only: a one-finger transform detector also consumes
            // ordinary vertical swipes, which would break volume/brightness.
            // Track two pointers here and leave all one-finger gestures alone.
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    var wasMultiTouch = false
                    var previousCentroid = Offset.Zero
                    var previousSpan = 0f
                    do {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size >= 2) {
                            // Claim the gesture immediately so the outer one-finger
                            // brightness/volume and tap detectors cannot also react.
                            event.changes.forEach { it.consume() }
                            val centroid = pressed.fold(Offset.Zero) { total, pointer -> total + pointer.position } / pressed.size.toFloat()
                            val meanSquaredDistance = pressed.sumOf { pointer ->
                                val dx = pointer.position.x - centroid.x
                                val dy = pointer.position.y - centroid.y
                                (dx * dx + dy * dy).toDouble()
                            } / pressed.size.toDouble()
                            val span = sqrt(meanSquaredDistance).toFloat().coerceAtLeast(1f)
                            if (wasMultiTouch && previousSpan > 0f) {
                                val scaleChange = span / previousSpan
                                val panChange = centroid - previousCentroid
                                if (panChange != Offset.Zero) {
                                    latestPan(panChange)
                                    latestInteract()
                                }
                                if (abs(scaleChange - 1f) > 0.002f) {
                                    latestZoom(scaleChange)
                                    latestInteract()
                                }
                            }
                            previousCentroid = centroid
                            previousSpan = span
                            wasMultiTouch = true
                        } else {
                            wasMultiTouch = false
                            previousSpan = 0f
                        }
                    } while (event.changes.any { it.pressed })
                }
            },
    ) {
        hud?.let {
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

private fun currentBrightness(activity: android.app.Activity?): Float {
    val windowValue = activity?.window?.attributes?.screenBrightness
    if (windowValue != null && windowValue >= 0f) return windowValue.coerceIn(0.05f, 1f)
    val systemValue = runCatching {
        Settings.System.getInt(activity?.contentResolver, Settings.System.SCREEN_BRIGHTNESS)
    }.getOrNull()
    return (systemValue?.div(255f) ?: 0.5f).coerceIn(0.05f, 1f)
}

@Composable
private fun GestureHudOverlay(hud: GestureHud, modifier: Modifier = Modifier) {
    val level = (hud.volume ?: hud.brightness ?: 0f).coerceIn(0f, 1f)
    val percent = (level * 100).toInt()
    val colors = MaterialTheme.colorScheme
    Surface(
        color = Color(0xCC12141E),
        shape = RoundedCornerShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shadowElevation = 10.dp,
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
                    .width(7.dp)
                    .height(120.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(level)
                        .clip(CircleShape)
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(colors.secondary, colors.primary)
                            )
                        )
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "$percent%",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
            )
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
