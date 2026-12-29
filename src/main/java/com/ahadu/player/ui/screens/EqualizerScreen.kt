package com.ahadu.player.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.SurroundSound
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.ui.components.PillChip
import java.util.Locale
import kotlin.math.abs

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

private fun levelToDb(level: Float): Float = (level.coerceIn(0f, 1f) - 0.5f) * 30f

private fun formatDb(db: Float): String = when {
    abs(db) < 0.05f -> "0"
    db > 0f -> String.format(Locale.US, "+%.0f", db)
    else -> String.format(Locale.US, "%.0f", db)
}

@OptIn(ExperimentalLayoutApi::class)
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
    val activePreset = eqPresets.entries.firstOrNull { (_, p) ->
        p.size == levels.size && p.indices.all { abs(p[it] - levels[it]) < 0.015f }
    }?.key ?: "Custom"

    val statusDot by animateColorAsState(
        targetValue = if (settings.eqEnabled) colors.primary else colors.outline.copy(alpha = 0.5f),
        animationSpec = tween(220),
        label = "eqDot",
    )

    Column(modifier.fillMaxSize()) {
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            SubScreenHeader("Equalizer", onBack, subtitle = "Shape your sound")
            // Master status + power card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.92f),
                border = BorderStroke(
                    1.dp,
                    if (settings.eqEnabled) colors.primary.copy(alpha = 0.24f)
                    else colors.outline.copy(alpha = 0.10f),
                ),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (settings.eqEnabled) {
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
                            tint = if (settings.eqEnabled) Color.White else colors.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(statusDot)
                            )
                            Spacer(Modifier.width(7.dp))
                            Text(
                                if (settings.eqEnabled) "Active" else "Bypassed",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            if (settings.eqEnabled) {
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
                        Text(
                            if (settings.eqEnabled) "Double-tap any band to reset to 0 dB"
                            else "Turn on to shape frequencies & boost bass",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.eqEnabled,
                        onCheckedChange = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.setEqEnabled(it)
                        },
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

            // Studio curve + 5-band mixer console
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Frequency curve",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(
                            onClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                levels = eqPresets.getValue("Flat")
                                viewModel.resetEqualizer()
                            },
                            enabled = settings.eqEnabled,
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(colors.surfaceVariant.copy(alpha = 0.42f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        EqCurve(
                            values = levels,
                            enabled = settings.eqEnabled,
                            activeIndex = activeBand,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(106.dp),
                        )
                        Column(
                            Modifier
                                .align(Alignment.CenterStart)
                                .height(106.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("+15", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = colors.onSurfaceVariant.copy(alpha = 0.6f))
                            Text("0 dB", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = colors.onSurfaceVariant.copy(alpha = 0.7f))
                            Text("-15", style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace), color = colors.onSurfaceVariant.copy(alpha = 0.6f))
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        bandInfos.forEachIndexed { index, info ->
                            EqBand(
                                freq = info.freq,
                                role = info.role,
                                value = levels[index],
                                enabled = settings.eqEnabled,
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
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    levels = levels.toMutableList().also { it[index] = 0.5f }
                                    viewModel.setEqLevels(levels)
                                },
                            )
                        }
                    }
                }
            }

            // Presets card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Presets", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("Quick sound profiles", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = colors.primary.copy(alpha = 0.10f),
                        ) {
                            Text(
                                activePreset,
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        eqPresets.forEach { (name, preset) ->
                            PillChip(
                                label = { Text(name, style = MaterialTheme.typography.labelMedium) },
                                selected = activePreset == name,
                                enabled = settings.eqEnabled,
                                onClick = {
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    levels = preset
                                    viewModel.setEqLevels(preset)
                                },
                            )
                        }
                    }
                }
            }

            // Audio enhancements card with sleek modern gradient sliders
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text("Audio enhancements", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Fine-tune your listening", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)

                    EnhancementSlider(
                        icon = Icons.Rounded.Speaker,
                        title = "Bass boost",
                        valueText = "${(settings.bassBoost * 100).toInt()}%",
                        value = settings.bassBoost,
                        enabled = settings.eqEnabled,
                        onValueChange = viewModel::setBassBoost,
                    )
                    EnhancementSlider(
                        icon = Icons.Rounded.SurroundSound,
                        title = "Surround virtualizer",
                        valueText = "${(settings.virtualizer * 100).toInt()}%",
                        value = settings.virtualizer,
                        enabled = settings.eqEnabled,
                        onValueChange = viewModel::setVirtualizer,
                    )
                    EnhancementSlider(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = "Loudness boost",
                        valueText = String.format(Locale.US, "+%.1f dB", settings.loudnessGain * 10f),
                        value = settings.loudnessGain,
                        enabled = settings.eqEnabled,
                        onValueChange = viewModel::setLoudnessGain,
                    )
                }
            }

            Text(
                "Audio effects apply live during playback. Some devices limit specific hardware effects.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun EqCurve(
    values: List<Float>,
    enabled: Boolean = true,
    activeIndex: Int = -1,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.4f
    Canvas(modifier) {
        if (values.isEmpty()) return@Canvas

        val dash = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx()), 0f)
        listOf(0.08f, 0.5f, 0.92f).forEachIndexed { idx, frac ->
            val y = size.height * frac
            drawLine(
                color = if (idx == 1) colors.outline.copy(alpha = 0.45f)
                else colors.outline.copy(alpha = 0.22f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = if (idx == 1) 1.2.dp.toPx() else 0.8.dp.toPx(),
                pathEffect = if (idx == 1) null else dash,
            )
        }

        val points = values.mapIndexed { index, value ->
            Offset(
                x = size.width * (index + 0.5f) / values.size,
                y = size.height * (0.08f + (1f - value.coerceIn(0f, 1f)) * 0.84f),
            )
        }

        points.forEachIndexed { index, point ->
            drawLine(
                color = if (index == activeIndex) colors.primary.copy(alpha = 0.45f)
                else colors.outline.copy(alpha = 0.14f),
                start = Offset(point.x, 0f),
                end = Offset(point.x, size.height),
                strokeWidth = if (index == activeIndex) 1.5.dp.toPx() else 1.dp.toPx(),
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
                listOf(colors.primary.copy(alpha = 0.36f * alpha), Color.Transparent)
            ),
        )
        drawPath(
            path = line,
            brush = Brush.horizontalGradient(
                listOf(colors.primary.copy(alpha = 0.25f * alpha), colors.secondary.copy(alpha = 0.25f * alpha))
            ),
            style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round),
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
                color = colors.primary.copy(alpha = (if (isActive) 0.35f else 0.20f) * alpha),
                radius = (if (isActive) 10.dp else 6.dp).toPx(),
                center = point,
            )
            drawCircle(
                color = colors.surface,
                radius = (if (isActive) 5.5.dp else 4.dp).toPx(),
                center = point,
            )
            drawCircle(
                color = colors.primary.copy(alpha = alpha),
                radius = (if (isActive) 3.8.dp else 2.6.dp).toPx(),
                center = point,
            )
        }
    }
}

@Composable
private fun EqBand(
    freq: String,
    role: String,
    value: Float,
    enabled: Boolean,
    isDragging: Boolean,
    onChange: (Float) -> Unit,
    onCommit: () -> Unit,
    onResetBand: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.4f
    val db = levelToDb(value)

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = CircleShape,
            color = if (isDragging || (enabled && abs(db) >= 0.5f)) {
                colors.primary.copy(alpha = if (isDragging) 0.24f else 0.14f)
            } else {
                colors.surfaceVariant.copy(alpha = 0.6f)
            },
        ) {
            Text(
                text = formatDb(db),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold,
                ),
                color = (if (isDragging || abs(db) >= 0.5f) colors.primary else colors.onSurfaceVariant)
                    .copy(alpha = alpha),
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .width(44.dp)
                .height(148.dp)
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
                val trackWidth = 8.dp.toPx()
                val centerX = size.width / 2f
                val midY = size.height / 2f
                val radius = CornerRadius(trackWidth / 2f)

                drawRoundRect(
                    color = colors.surfaceVariant,
                    topLeft = Offset(centerX - trackWidth / 2f, 0f),
                    size = Size(trackWidth, size.height),
                    cornerRadius = radius,
                )
                drawLine(
                    color = colors.outline.copy(alpha = 0.5f),
                    start = Offset(centerX - 11.dp.toPx(), midY),
                    end = Offset(centerX + 11.dp.toPx(), midY),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )
                val thumbY = size.height * (1f - value.coerceIn(0f, 1f))
                val fillTop = minOf(midY, thumbY)
                val fillHeight = abs(midY - thumbY)
                if (fillHeight > 1f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            listOf(
                                colors.secondary.copy(alpha = alpha),
                                colors.primary.copy(alpha = alpha),
                            )
                        ),
                        topLeft = Offset(centerX - trackWidth / 2f, fillTop),
                        size = Size(trackWidth, fillHeight),
                        cornerRadius = radius,
                    )
                }
                drawCircle(
                    color = colors.primary.copy(alpha = (if (isDragging) 0.34f else 0.22f) * alpha),
                    radius = (if (isDragging) 14.dp else 11.dp).toPx(),
                    center = Offset(centerX, thumbY),
                )
                drawCircle(
                    color = colors.surface,
                    radius = 7.5.dp.toPx(),
                    center = Offset(centerX, thumbY),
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
            freq,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = colors.onSurface.copy(alpha = alpha),
            maxLines = 1,
        )
        Text(
            role,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.75f * alpha),
            maxLines = 1,
        )
    }
}

@Composable
private fun EnhancementSlider(
    icon: ImageVector,
    title: String,
    valueText: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.45f
    var dragging by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(colors.primary.copy(alpha = (if (value > 0.01f) 0.16f else 0.10f) * alpha)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = colors.primary.copy(alpha = alpha),
                    modifier = Modifier.size(19.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.onSurface.copy(alpha = alpha),
                modifier = Modifier.weight(1f),
            )
            Surface(
                shape = CircleShape,
                color = if (enabled && value > 0.01f) colors.primary.copy(alpha = 0.14f) else colors.surfaceVariant,
            ) {
                Text(
                    valueText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = (if (enabled && value > 0.01f) colors.primary else colors.onSurfaceVariant).copy(alpha = alpha),
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        // Sleek custom gradient slider bar matching the studio fader style.
        Box(
            Modifier
                .fillMaxWidth()
                .height(32.dp)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            dragging = true
                            onValueChange((offset.x / size.width).coerceIn(0f, 1f))
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            onValueChange((change.position.x / size.width).coerceIn(0f, 1f))
                        },
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                    )
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    detectTapGestures { offset ->
                        onValueChange((offset.x / size.width).coerceIn(0f, 1f))
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val trackHeight = (if (dragging) 9.dp else 7.dp).toPx()
                val centerY = size.height / 2f
                val radius = CornerRadius(trackHeight / 2f)
                val fraction = value.coerceIn(0f, 1f)
                val thumbX = (fraction * (size.width - 16.dp.toPx())) + 8.dp.toPx()

                drawRoundRect(
                    color = colors.surfaceVariant,
                    topLeft = Offset(0f, centerY - trackHeight / 2f),
                    size = Size(size.width, trackHeight),
                    cornerRadius = radius,
                )
                if (fraction > 0.005f) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            listOf(colors.primary.copy(alpha = alpha), colors.secondary.copy(alpha = alpha))
                        ),
                        topLeft = Offset(0f, centerY - trackHeight / 2f),
                        size = Size(thumbX.coerceAtLeast(trackHeight), trackHeight),
                        cornerRadius = radius,
                    )
                }
                drawCircle(
                    color = colors.primary.copy(alpha = (if (dragging) 0.34f else 0.22f) * alpha),
                    radius = (if (dragging) 13.dp else 11.dp).toPx(),
                    center = Offset(thumbX, centerY),
                )
                drawCircle(
                    color = colors.surface,
                    radius = 7.5.dp.toPx(),
                    center = Offset(thumbX, centerY),
                )
                drawCircle(
                    color = colors.primary.copy(alpha = alpha),
                    radius = 5.dp.toPx(),
                    center = Offset(thumbX, centerY),
                )
            }
        }
    }
}
