package com.ahadu.player.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.ui.components.GradientSlider
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private data class BandInfo(val freq: String, val role: String)

private val bandInfos = listOf(
    BandInfo("60 Hz", "Sub"),
    BandInfo("230 Hz", "Bass"),
    BandInfo("910 Hz", "Vocal"),
    BandInfo("3.6 kHz", "Clarity"),
    BandInfo("14 kHz", "Air"),
)

internal val eqPresets = linkedMapOf(
    "Flat" to listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
    "Bass" to listOf(0.86f, 0.72f, 0.46f, 0.42f, 0.48f),
    "Vocal" to listOf(0.38f, 0.48f, 0.82f, 0.64f, 0.46f),
    "Treble" to listOf(0.46f, 0.50f, 0.56f, 0.74f, 0.88f),
    "Rock" to listOf(0.74f, 0.58f, 0.40f, 0.64f, 0.78f),
    "Pop" to listOf(0.48f, 0.66f, 0.76f, 0.62f, 0.52f),
    "Jazz" to listOf(0.62f, 0.52f, 0.56f, 0.66f, 0.68f),
    "Classical" to listOf(0.64f, 0.58f, 0.48f, 0.62f, 0.72f),
    "Electronic" to listOf(0.82f, 0.66f, 0.44f, 0.68f, 0.80f),
    "Hip-Hop" to listOf(0.88f, 0.76f, 0.48f, 0.54f, 0.62f),
)

/** Name of the preset matching [levels], or "Custom" when none is close enough. */
internal fun activeEqPreset(levels: List<Float>): String = eqPresets.entries.firstOrNull { (_, preset) ->
    preset.size == levels.size && preset.indices.all { abs(preset[it] - levels[it]) < 0.015f }
}?.key ?: "Custom"

private fun levelToDb(level: Float): Float = (level.coerceIn(0f, 1f) - 0.5f) * 30f

private fun formatDb(db: Float): String = when {
    abs(db) < 0.05f -> "0"
    db > 0f -> String.format(Locale.US, "+%.0f", db)
    else -> String.format(Locale.US, "%.0f", db)
}

@Composable
fun EqualizerScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    var levels by remember(settings.eqLevels) { mutableStateOf(settings.eqLevels) }
    var activeBand by remember { mutableIntStateOf(-1) }
    val activePreset = activeEqPreset(levels)
    val enabled = settings.eqEnabled

    fun tick() = haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

    val animatedLevels = levels.mapIndexed { index, level ->
        animateFloatAsState(
            targetValue = level,
            animationSpec = spring(dampingRatio = 0.9f, stiffness = 900f),
            label = "eqLevel$index",
        ).value
    }
    val contentAlpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.55f,
        animationSpec = tween(220),
        label = "eqEnabledAlpha",
    )

    fun applyLevels(updated: List<Float>) {
        levels = updated
        viewModel.setEqLevels(updated)
    }

    Column(modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SubScreenHeader("Equalizer", onBack, subtitle = "Shape your sound")

            EqualizerHeroCard(
                enabled = enabled,
                activePreset = activePreset,
                onToggle = {
                    tick()
                    viewModel.setEqEnabled(it)
                },
            )

            // ---------- Studio curve + 5-band console ----------
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Response curve",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                if (enabled) "Drag the curve or a fader to tune"
                                else "Turn on to adjust the frequency curve",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = {
                                tick()
                                applyLevels(eqPresets.getValue("Flat"))
                            },
                            enabled = enabled && (activePreset != "Flat" || levels.any { abs(it - 0.5f) > 0.001f }),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(colors.surfaceVariant.copy(alpha = 0.36f))
                            .padding(start = 10.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                    ) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .height(178.dp),
                        ) {
                            Column(
                                Modifier
                                    .width(28.dp)
                                    .fillMaxHeight()
                                    .padding(vertical = 6.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.Start,
                            ) {
                                Text("+15", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = colors.onSurfaceVariant.copy(alpha = 0.65f))
                                Text("0", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = colors.onSurfaceVariant.copy(alpha = 0.85f))
                                Text("-15", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = colors.onSurfaceVariant.copy(alpha = 0.65f))
                            }
                            Spacer(Modifier.width(4.dp))
                            EqCurve(
                                values = animatedLevels,
                                enabled = enabled,
                                activeIndex = activeBand,
                                onBandActive = { activeBand = it },
                                onBandChange = { index, value ->
                                    activeBand = index
                                    levels = levels.toMutableList().also { it[index] = value }
                                },
                                onBandCommit = {
                                    activeBand = -1
                                    viewModel.setEqLevels(levels)
                                },
                                onBandReset = { index ->
                                    tick()
                                    activeBand = -1
                                    applyLevels(levels.toMutableList().also { it[index] = 0.5f })
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .alpha(contentAlpha),
                    ) {
                        Spacer(Modifier.width(32.dp))
                        bandInfos.forEachIndexed { index, info ->
                            EqBand(
                                info = info,
                                value = animatedLevels.getOrElse(index) { 0.5f },
                                enabled = enabled,
                                isDragging = activeBand == index,
                                onChange = { value ->
                                    activeBand = index
                                    levels = levels.toMutableList().also { it[index] = value }
                                },
                                onCommit = {
                                    activeBand = -1
                                    viewModel.setEqLevels(levels)
                                },
                                onResetBand = {
                                    tick()
                                    applyLevels(levels.toMutableList().also { it[index] = 0.5f })
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Double-tap a band or point on the curve to reset it to 0 dB",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // ---------- Presets ----------
            PresetsCard(
                activePreset = activePreset,
                currentLevels = levels,
                enabled = enabled,
                onSelect = { _, preset ->
                    tick()
                    applyLevels(preset)
                },
            )

            // ---------- Audio enhancements ----------
            EnhancementsCard(
                bassBoost = settings.bassBoost,
                virtualizer = settings.virtualizer,
                loudnessGain = settings.loudnessGain,
                enabled = enabled,
                onBassBoost = viewModel::setBassBoost,
                onVirtualizer = viewModel::setVirtualizer,
                onLoudnessGain = viewModel::setLoudnessGain,
                onResetAll = {
                    tick()
                    viewModel.setBassBoost(0f)
                    viewModel.setVirtualizer(0f)
                    viewModel.setLoudnessGain(0f)
                },
            )

            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    Icons.Rounded.Info,
                    contentDescription = null,
                    tint = colors.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier
                        .padding(top = 1.dp)
                        .size(14.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Audio effects apply live during playback. Some devices limit specific hardware effects.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
private fun EqualizerHeroCard(
    enabled: Boolean,
    activePreset: String,
    onToggle: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val statusDot by animateColorAsState(
        targetValue = if (enabled) colors.primary else colors.outline.copy(alpha = 0.55f),
        animationSpec = tween(220),
        label = "eqDot",
    )
    val borderColor by animateColorAsState(
        targetValue = if (enabled) colors.primary.copy(alpha = 0.30f) else colors.outline.copy(alpha = 0.10f),
        animationSpec = tween(220),
        label = "eqBorder",
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (enabled) 0.16f else 0.04f,
        animationSpec = tween(260),
        label = "eqGlow",
    )

    Surface(
        shape = RoundedCornerShape(26.dp),
        color = colors.surfaceContainerLow.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            Modifier.background(
                Brush.linearGradient(
                    listOf(colors.primary.copy(alpha = glowAlpha), Color.Transparent)
                )
            )
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            if (enabled) {
                                Brush.linearGradient(listOf(colors.primary, colors.secondary))
                            } else {
                                Brush.linearGradient(listOf(colors.surfaceVariant, colors.surfaceVariant))
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = if (enabled) Color.White else colors.onSurfaceVariant,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Spacer(Modifier.width(13.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusDot)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            if (enabled) "Equalizer on" else "Equalizer off",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (enabled) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = colors.primary.copy(alpha = 0.14f),
                            ) {
                                Text(
                                    activePreset,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (enabled) "Audio effects applied live during playback"
                        else "Turn on to shape frequencies and boost bass",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = colors.primary,
                        checkedBorderColor = Color.Transparent,
                        uncheckedThumbColor = colors.onSurfaceVariant,
                        uncheckedTrackColor = colors.surfaceVariant,
                        uncheckedBorderColor = colors.outline.copy(alpha = 0.4f),
                    ),
                )
            }
        }
    }
}

/**
 * Interactive frequency response curve. When [onBandChange] is provided the
 * user can drag a point vertically or tap/double-tap the curve to adjust bands.
 */
@Composable
fun EqCurve(
    values: List<Float>,
    enabled: Boolean = true,
    activeIndex: Int = -1,
    modifier: Modifier = Modifier,
    onBandActive: ((Int) -> Unit)? = null,
    onBandChange: ((Int, Float) -> Unit)? = null,
    onBandCommit: (() -> Unit)? = null,
    onBandReset: ((Int) -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.4f
    val interactive = enabled && onBandChange != null && onBandActive != null && onBandCommit != null
    val activeState = rememberUpdatedState(onBandActive)
    val changeState = rememberUpdatedState(onBandChange)
    val commitState = rememberUpdatedState(onBandCommit)
    val resetState = rememberUpdatedState(onBandReset)

    val gestureModifier = if (interactive) {
        Modifier
            .pointerInput(values.size) {
                val count = values.size
                if (count == 0) return@pointerInput
                var dragBand = -1
                fun bandAt(x: Float, width: Float): Int =
                    ((x / width.coerceAtLeast(1f)) * count).toInt().coerceIn(0, count - 1)
                fun levelAt(y: Float, height: Float): Float {
                    val pad = height * 0.08f
                    val usable = (height - pad * 2f).coerceAtLeast(1f)
                    return (1f - (y - pad) / usable).coerceIn(0f, 1f)
                }
                detectVerticalDragGestures(
                    onDragStart = { offset ->
                        dragBand = bandAt(offset.x, size.width.toFloat())
                        activeState.value?.invoke(dragBand)
                        changeState.value?.invoke(dragBand, levelAt(offset.y, size.height.toFloat()))
                    },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        if (dragBand in 0 until count) {
                            changeState.value?.invoke(
                                dragBand,
                                levelAt(change.position.y, size.height.toFloat()),
                            )
                        }
                    },
                    onDragEnd = {
                        dragBand = -1
                        commitState.value?.invoke()
                    },
                    onDragCancel = {
                        dragBand = -1
                        commitState.value?.invoke()
                    },
                )
            }
            .pointerInput(values.size) {
                val count = values.size
                if (count == 0) return@pointerInput
                fun bandAt(x: Float, width: Float): Int =
                    ((x / width.coerceAtLeast(1f)) * count).toInt().coerceIn(0, count - 1)
                fun levelAt(y: Float, height: Float): Float {
                    val pad = height * 0.08f
                    val usable = (height - pad * 2f).coerceAtLeast(1f)
                    return (1f - (y - pad) / usable).coerceIn(0f, 1f)
                }
                detectTapGestures(
                    onTap = { offset ->
                        val index = bandAt(offset.x, size.width.toFloat())
                        activeState.value?.invoke(index)
                        changeState.value?.invoke(index, levelAt(offset.y, size.height.toFloat()))
                        commitState.value?.invoke()
                    },
                    onDoubleTap = { offset ->
                        val index = bandAt(offset.x, size.width.toFloat())
                        resetState.value?.invoke(index)
                    },
                )
            }
    } else {
        Modifier
    }

    Canvas(modifier.then(gestureModifier)) {
        if (values.isEmpty()) return@Canvas

        val padY = size.height * 0.08f
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
        val dash = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()), 0f)

        // Horizontal reference lines (+15, +7.5, 0, -7.5, -15 dB)
        listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { frac ->
            val y = padY + usableH * frac
            val isMid = frac == 0.5f
            drawLine(
                color = if (isMid) colors.outline.copy(alpha = 0.5f)
                else colors.outline.copy(alpha = 0.20f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = if (isMid) 1.2.dp.toPx() else 0.8.dp.toPx(),
                pathEffect = if (isMid) null else dash,
            )
        }

        // Vertical guides at each band centre
        values.indices.forEach { index ->
            val x = size.width * (index + 0.5f) / values.size
            val isActive = index == activeIndex
            drawLine(
                color = if (isActive) colors.primary.copy(alpha = 0.35f * alpha)
                else colors.outline.copy(alpha = 0.12f),
                start = Offset(x, padY),
                end = Offset(x, padY + usableH),
                strokeWidth = if (isActive) 1.4.dp.toPx() else 0.8.dp.toPx(),
                pathEffect = if (isActive) null else dash,
            )
        }

        val points = values.mapIndexed { index, value ->
            Offset(
                x = size.width * (index + 0.5f) / values.size,
                y = padY + (1f - value.coerceIn(0f, 1f)) * usableH,
            )
        }

        val line = Path().apply {
            moveTo(0f, points.first().y)
            points.forEachIndexed { index, point ->
                if (index == 0) {
                    lineTo(point.x, point.y)
                } else {
                    val previous = points[index - 1]
                    val midX = (previous.x + point.x) / 2f
                    cubicTo(midX, previous.y, midX, point.y, point.x, point.y)
                }
            }
            lineTo(size.width, points.last().y)
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        }
        drawPath(
            path = fill,
            brush = Brush.verticalGradient(
                0f to colors.primary.copy(alpha = 0.34f * alpha),
                0.55f to colors.secondary.copy(alpha = 0.08f * alpha),
                1f to Color.Transparent,
                startY = 0f,
                endY = size.height,
            ),
        )
        drawPath(
            path = line,
            brush = Brush.horizontalGradient(
                listOf(colors.primary.copy(alpha = 0.22f * alpha), colors.secondary.copy(alpha = 0.22f * alpha))
            ),
            style = Stroke(width = 9.dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
            path = line,
            brush = Brush.horizontalGradient(
                listOf(colors.primary.copy(alpha = alpha), colors.secondary.copy(alpha = alpha))
            ),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )

        points.forEachIndexed { index, point ->
            val isActive = index == activeIndex
            drawCircle(
                color = colors.primary.copy(alpha = (if (isActive) 0.34f else 0.18f) * alpha),
                radius = (if (isActive) 12.dp else 7.dp).toPx(),
                center = point,
            )
            drawCircle(
                color = colors.surface,
                radius = (if (isActive) 6.2.dp else 4.6.dp).toPx(),
                center = point,
            )
            drawCircle(
                color = colors.primary.copy(alpha = alpha),
                radius = (if (isActive) 3.8.dp else 2.7.dp).toPx(),
                center = point,
            )
        }
    }
}

@Composable
private fun EqBand(
    info: BandInfo,
    value: Float,
    enabled: Boolean,
    isDragging: Boolean,
    onChange: (Float) -> Unit,
    onCommit: () -> Unit,
    onResetBand: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.4f
    val db = levelToDb(value)
    val highlighted = isDragging || abs(db) >= 0.5f
    val pillColor by animateColorAsState(
        targetValue = when {
            isDragging -> colors.primary.copy(alpha = 0.26f)
            highlighted -> colors.primary.copy(alpha = 0.14f)
            else -> colors.surfaceVariant.copy(alpha = 0.6f)
        },
        animationSpec = tween(160),
        label = "bandPill",
    )

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = CircleShape,
            color = pillColor,
        ) {
            Text(
                text = formatDb(db),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                ),
                color = (if (highlighted) colors.primary else colors.onSurfaceVariant).copy(alpha = alpha),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(142.dp)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            onChange((1f - offset.y / size.height).coerceIn(0f, 1f))
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            onChange((1f - change.position.y / size.height).coerceIn(0f, 1f))
                        },
                        onDragEnd = onCommit,
                        onDragCancel = onCommit,
                    )
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures(
                        onDoubleTap = { onResetBand() },
                        onTap = { offset ->
                            onChange((1f - offset.y / size.height).coerceIn(0f, 1f))
                            onCommit()
                        },
                    )
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val trackWidth = 10.dp.toPx()
                val centerX = size.width / 2f
                val midY = size.height / 2f
                val thumbY = size.height * (1f - value.coerceIn(0f, 1f))
                val radius = CornerRadius(trackWidth / 2f)

                drawRoundRect(
                    color = colors.surfaceVariant.copy(alpha = 0.85f),
                    topLeft = Offset(centerX - trackWidth / 2f, 0f),
                    size = Size(trackWidth, size.height),
                    cornerRadius = radius,
                )
                drawLine(
                    color = colors.outline.copy(alpha = 0.55f),
                    start = Offset(centerX - 12.dp.toPx(), midY),
                    end = Offset(centerX + 12.dp.toPx(), midY),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                val fillTop = minOf(midY, thumbY)
                val fillBottom = maxOf(midY, thumbY)
                val fillHeight = fillBottom - fillTop
                if (fillHeight > 1f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                colors.secondary.copy(alpha = alpha),
                                colors.primary.copy(alpha = alpha),
                            ),
                            startY = fillTop,
                            endY = fillBottom,
                        ),
                        topLeft = Offset(centerX - trackWidth / 2f, fillTop),
                        size = Size(trackWidth, fillHeight),
                        cornerRadius = radius,
                    )
                }

                drawCircle(
                    color = colors.primary.copy(alpha = (if (isDragging) 0.34f else 0.20f) * alpha),
                    radius = (if (isDragging) 17.dp else 13.dp).toPx(),
                    center = Offset(centerX, thumbY),
                )
                drawCircle(
                    color = colors.surface,
                    radius = 9.5.dp.toPx(),
                    center = Offset(centerX, thumbY),
                )
                drawCircle(
                    color = colors.primary.copy(alpha = 0.9f * alpha),
                    radius = 9.5.dp.toPx(),
                    center = Offset(centerX, thumbY),
                    style = Stroke(width = 2.dp.toPx()),
                )
                drawCircle(
                    color = colors.primary.copy(alpha = alpha),
                    radius = 5.dp.toPx(),
                    center = Offset(centerX, thumbY),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            info.freq,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.onSurface.copy(alpha = alpha),
            maxLines = 1,
        )
        Text(
            info.role,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.75f * alpha),
            maxLines = 1,
        )
    }
}

@Composable
private fun PresetsCard(
    activePreset: String,
    currentLevels: List<Float>,
    enabled: Boolean,
    onSelect: (String, List<Float>) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = colors.surfaceContainerLow.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.10f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = 16.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Presets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Tap a profile to tune instantly", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                Surface(
                    shape = CircleShape,
                    color = colors.primary.copy(alpha = 0.12f),
                ) {
                    Text(
                        activePreset,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                eqPresets.forEach { (name, preset) ->
                    PresetCard(
                        name = name,
                        values = preset,
                        selected = activePreset == name,
                        enabled = enabled,
                        onClick = { onSelect(name, preset) },
                    )
                }
            }
        }
    }
}

@Composable
private fun PresetCard(
    name: String,
    values: List<Float>,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant.copy(alpha = 0.42f),
        animationSpec = tween(180),
        label = "presetBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary.copy(alpha = 0.85f) else colors.outline.copy(alpha = 0.10f),
        animationSpec = tween(180),
        label = "presetBorder",
    )
    val contentAlpha = if (enabled) 1f else 0.45f

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = background,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .width(106.dp)
            .height(104.dp)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.Tab,
                onClick = onClick,
            ),
    ) {
        Column(Modifier.padding(10.dp)) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                MiniEqCurve(
                    values = values,
                    highlighted = selected,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(contentAlpha),
                )
                if (selected) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = colors.primary.copy(alpha = contentAlpha),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                name,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = (if (selected) colors.primary else colors.onSurface).copy(alpha = contentAlpha),
                maxLines = 1,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun MiniEqCurve(
    values: List<Float>,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val lineColor = if (highlighted) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.7f)
    val fillColor = if (highlighted) colors.primary.copy(alpha = 0.22f) else colors.onSurfaceVariant.copy(alpha = 0.10f)
    Canvas(modifier) {
        if (values.isEmpty()) return@Canvas
        val pad = 4.dp.toPx()
        val usableH = (size.height - pad * 2f).coerceAtLeast(1f)
        val points = values.mapIndexed { index, value ->
            Offset(
                x = size.width * (index + 0.5f) / values.size,
                y = pad + (1f - value.coerceIn(0f, 1f)) * usableH,
            )
        }
        val line = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.forEachIndexed { index, point ->
                if (index == 0) {
                    lineTo(point.x, point.y)
                } else {
                    val previous = points[index - 1]
                    val midX = (previous.x + point.x) / 2f
                    cubicTo(midX, previous.y, midX, point.y, point.x, point.y)
                }
            }
        }
        val fill = Path().apply {
            addPath(line)
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(fill, fillColor)
        drawPath(
            line,
            lineColor,
            style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
        )
    }
}

@Composable
private fun EnhancementsCard(
    bassBoost: Float,
    virtualizer: Float,
    loudnessGain: Float,
    enabled: Boolean,
    onBassBoost: (Float) -> Unit,
    onVirtualizer: (Float) -> Unit,
    onLoudnessGain: (Float) -> Unit,
    onResetAll: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val anyActive = bassBoost > 0.005f || virtualizer > 0.005f || loudnessGain > 0.005f
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = colors.surfaceContainerLow.copy(alpha = 0.92f),
        border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.10f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Audio enhancements", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Fine-tune your listening", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
                if (anyActive && enabled) {
                    TextButton(onClick = onResetAll) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Reset")
                    }
                }
            }
            EnhancementSlider(
                icon = Icons.Rounded.Speaker,
                title = "Bass boost",
                subtitle = "Extra low-end punch",
                valueText = "${(bassBoost * 100).roundToInt()}%",
                value = bassBoost,
                enabled = enabled,
                onValueChange = onBassBoost,
            )
            EnhancementSlider(
                icon = Icons.Rounded.SurroundSound,
                title = "Surround virtualizer",
                subtitle = "Wider, more immersive stage",
                valueText = "${(virtualizer * 100).roundToInt()}%",
                value = virtualizer,
                enabled = enabled,
                onValueChange = onVirtualizer,
            )
            EnhancementSlider(
                icon = Icons.AutoMirrored.Rounded.VolumeUp,
                title = "Loudness boost",
                subtitle = "Lift quiet details",
                valueText = String.format(Locale.US, "+%.1f dB", loudnessGain * 10f),
                value = loudnessGain,
                enabled = enabled,
                onValueChange = onLoudnessGain,
            )
        }
    }
}

@Composable
private fun EnhancementSlider(
    icon: ImageVector,
    title: String,
    subtitle: String,
    valueText: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.45f
    val active = enabled && value > 0.01f

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(
                        if (active) {
                            Brush.linearGradient(
                                listOf(
                                    colors.primary.copy(alpha = 0.28f * alpha),
                                    colors.secondary.copy(alpha = 0.20f * alpha),
                                )
                            )
                        } else {
                            Brush.linearGradient(
                                listOf(
                                    colors.surfaceVariant.copy(alpha = 0.7f * alpha),
                                    colors.surfaceVariant.copy(alpha = 0.7f * alpha),
                                )
                            )
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = (if (active) colors.primary else colors.onSurfaceVariant).copy(alpha = alpha),
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.onSurface.copy(alpha = alpha),
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant.copy(alpha = alpha),
                )
            }
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = CircleShape,
                color = if (active) colors.primary.copy(alpha = 0.14f) else colors.surfaceVariant,
            ) {
                Text(
                    valueText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = (if (active) colors.primary else colors.onSurfaceVariant).copy(alpha = alpha),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        GradientSlider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            valueRange = 0f..1f,
            snap = 0.01f,
            trackHeight = 7.dp,
            contentDescription = title,
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
        )
    }
}
