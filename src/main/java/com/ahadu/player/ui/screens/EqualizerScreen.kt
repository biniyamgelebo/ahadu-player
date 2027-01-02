package com.ahadu.player.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.RestartAlt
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
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.ui.components.GradientSlider
import com.ahadu.player.ui.theme.auroraTriBrush
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val bandLabels = listOf("60 Hz", "230 Hz", "910 Hz", "3.6 kHz", "14 kHz")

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
    val contentAlpha = if (enabled) 1f else 0.45f
    val isFlat = activePreset == "Flat" && levels.none { abs(it - 0.5f) > 0.001f }

    fun tick() = haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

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
                .padding(horizontal = 20.dp),
        ) {
            // ---------- Header ----------
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 10.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = colors.surfaceContainerLow.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, glassBorderBrush()),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(
                        Modifier.background(glassSheenBrush()),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Equalizer",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        if (enabled) "5-band equalizer" else "Off",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = enabled,
                    onCheckedChange = {
                        tick()
                        viewModel.setEqEnabled(it)
                    },
                    colors = eqSwitchColors(),
                )
            }

            Spacer(Modifier.height(8.dp))

            // ---------- Sound profile card with live curve ----------
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, glassBorderBrush()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    colors.primary.copy(alpha = 0.28f),
                                    colors.secondary.copy(alpha = 0.14f),
                                    colors.surfaceContainerLow.copy(alpha = 0f),
                                )
                            )
                        )
                        .background(glassSheenBrush()),
                ) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(
                                Modifier
                                    .weight(1f)
                                    .alpha(if (enabled) 1f else 0.55f),
                            ) {
                                Text(
                                    "SOUND PROFILE",
                                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp),
                                    fontWeight = FontWeight.Bold,
                                    color = colors.primary,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    activePreset,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            TextButton(
                                onClick = {
                                    tick()
                                    applyLevels(eqPresets.getValue("Flat"))
                                },
                                enabled = enabled && !isFlat,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    Icons.Rounded.RestartAlt,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text("Reset", style = MaterialTheme.typography.labelMedium)
                            }
                        }

                        Spacer(Modifier.height(4.dp))

                        Row(
                            Modifier
                                .fillMaxWidth()
                                .alpha(contentAlpha),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                Modifier
                                    .height(94.dp)
                                    .width(28.dp)
                                    .padding(vertical = 4.dp),
                                verticalArrangement = Arrangement.SpaceBetween,
                                horizontalAlignment = Alignment.End,
                            ) {
                                listOf("+15", "0", "-15").forEach { label ->
                                    Text(
                                        label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = colors.onSurfaceVariant.copy(alpha = 0.75f),
                                    )
                                }
                            }
                            Spacer(Modifier.width(6.dp))
                            EqCurveVisual(
                                levels = levels,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(94.dp),
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // ---------- 5-band equalizer ----------
            EqSectionLabel("5-band equalizer")
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, glassBorderBrush()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(glassSheenBrush())
                        .alpha(contentAlpha)
                        .padding(horizontal = 8.dp, vertical = 16.dp),
                ) {
                    bandLabels.forEachIndexed { index, label ->
                        EqBandSlider(
                            label = label,
                            value = levels.getOrElse(index) { 0.5f },
                            enabled = enabled,
                            isActive = activeBand == index,
                            onChange = { value ->
                                activeBand = index
                                levels = levels.toMutableList().also { it[index] = value }
                            },
                            onCommit = {
                                activeBand = -1
                                viewModel.setEqLevels(levels)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // ---------- Presets ----------
            EqSectionLabel("Presets")
            Row(
                Modifier
                    .fillMaxWidth()
                    .alpha(contentAlpha)
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                eqPresets.forEach { (name, preset) ->
                    PresetChip(
                        label = name,
                        selected = activePreset == name,
                        enabled = enabled,
                        onClick = {
                            tick()
                            applyLevels(preset)
                        },
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // ---------- Audio enhancements ----------
            val anyEnhancement = settings.bassBoost > 0.005f ||
                settings.virtualizer > 0.005f ||
                settings.loudnessGain > 0.005f
            EqSectionLabel(
                title = "Enhancements",
                trailing = if (anyEnhancement && enabled) {
                    {
                        SectionReset(
                            onClick = {
                                tick()
                                viewModel.setBassBoost(0f)
                                viewModel.setVirtualizer(0f)
                                viewModel.setLoudnessGain(0f)
                            },
                        )
                    }
                } else {
                    null
                },
            )
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, glassBorderBrush()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(glassSheenBrush())
                        .alpha(contentAlpha)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    EnhancementRow(
                        icon = Icons.Rounded.Speaker,
                        title = "Bass boost",
                        valueText = "${(settings.bassBoost * 100).roundToInt()}%",
                        value = settings.bassBoost,
                        enabled = enabled,
                        onValueChange = viewModel::setBassBoost,
                    )
                    EnhancementRow(
                        icon = Icons.Rounded.SurroundSound,
                        title = "Virtualizer",
                        valueText = "${(settings.virtualizer * 100).roundToInt()}%",
                        value = settings.virtualizer,
                        enabled = enabled,
                        onValueChange = viewModel::setVirtualizer,
                    )
                    EnhancementRow(
                        icon = Icons.AutoMirrored.Rounded.VolumeUp,
                        title = "Loudness",
                        valueText = String.format(Locale.US, "+%.1f dB", settings.loudnessGain * 10f),
                        value = settings.loudnessGain,
                        enabled = enabled,
                        onValueChange = viewModel::setLoudnessGain,
                    )
                }
            }

            Spacer(Modifier.height(28.dp))
        }
    }
}

@Composable
private fun EqSectionLabel(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, bottom = 4.dp)
            .height(28.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        trailing?.invoke()
    }
}

@Composable
private fun SectionReset(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "Reset",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.primary,
        )
    }
}

/** Smooth response curve drawn from the live band levels. Purely visual feedback. */
@Composable
private fun EqCurveVisual(
    levels: List<Float>,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val values = remember(levels) { List(5) { levels.getOrElse(it) { 0.5f }.coerceIn(0f, 1f) } }

    Canvas(
        modifier.semantics { contentDescription = "Equalizer response curve" },
    ) {
        val padX = 12.dp.toPx()
        val padY = 10.dp.toPx()
        val usableW = (size.width - padX * 2f).coerceAtLeast(1f)
        val usableH = (size.height - padY * 2f).coerceAtLeast(1f)
        val centerY = size.height / 2f

        // Faint grid lines and a dashed 0 dB line
        listOf(0.25f, 0.75f).forEach { fraction ->
            val y = padY + usableH * fraction
            drawLine(
                color = colors.outline.copy(alpha = 0.12f),
                start = Offset(padX, y),
                end = Offset(size.width - padX, y),
                strokeWidth = 1.dp.toPx(),
            )
        }
        drawLine(
            color = colors.outline.copy(alpha = 0.40f),
            start = Offset(padX, centerY),
            end = Offset(size.width - padX, centerY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
        )

        val points = values.mapIndexed { index, value ->
            val x = padX + usableW * (index / (values.size - 1f).coerceAtLeast(1f))
            val y = padY + (1f - value) * usableH
            Offset(x, y)
        }
        fun curvePath(): Path {
            val path = Path()
            path.moveTo(points.first().x, points.first().y)
            for (i in 0 until points.size - 1) {
                val a = points[i]
                val b = points[i + 1]
                val midX = (a.x + b.x) / 2f
                path.cubicTo(midX, a.y, midX, b.y, b.x, b.y)
            }
            return path
        }

        // Soft fill under the curve
        val fillPath = curvePath().apply {
            lineTo(points.last().x, size.height)
            lineTo(points.first().x, size.height)
            close()
        }
        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(colors.primary.copy(alpha = 0.32f), colors.primary.copy(alpha = 0f)),
                startY = padY,
                endY = size.height,
            ),
        )

        // Glow + gradient stroke
        val linePath = curvePath()
        drawPath(
            path = linePath,
            color = colors.primary.copy(alpha = 0.20f),
            style = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawPath(
            path = linePath,
            brush = Brush.horizontalGradient(listOf(colors.primary, colors.secondary, colors.tertiary)),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )

        // Band markers
        points.forEachIndexed { index, point ->
            drawLine(
                color = colors.primary.copy(alpha = 0.12f),
                start = Offset(point.x, point.y),
                end = Offset(point.x, size.height),
                strokeWidth = 1.dp.toPx(),
            )
            drawCircle(color = colors.surfaceBright, radius = 5.5.dp.toPx(), center = point)
            drawCircle(
                color = when (index % 3) {
                    0 -> colors.primary
                    1 -> colors.secondary
                    else -> colors.tertiary
                },
                radius = 3.5.dp.toPx(),
                center = point,
            )
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    val background = if (selected) {
        Modifier
            .background(Brush.horizontalGradient(listOf(colors.primary, colors.secondary)), shape)
            .background(glassSheenBrush(), shape)
    } else {
        Modifier
            .background(colors.surfaceContainerLow.copy(alpha = 0.82f), shape)
            .border(1.dp, glassBorderBrush(0.85f), shape)
    }
    Box(
        Modifier
            .alpha(if (enabled) 1f else 0.45f)
            .clip(shape)
            .then(background)
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun EqBandSlider(
    label: String,
    value: Float,
    enabled: Boolean,
    isActive: Boolean,
    onChange: (Float) -> Unit,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val db = levelToDb(value)
    val highlighted = isActive || abs(db) >= 0.5f
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnCommit by rememberUpdatedState(onCommit)
    val haloScale by animateFloatAsState(
        targetValue = if (isActive) 1.15f else 1f,
        animationSpec = tween(140),
        label = "bandHalo",
    )

    fun valueForY(y: Float, height: Float, pad: Float): Float {
        val usable = (height - pad * 2f).coerceAtLeast(1f)
        return (1f - (y - pad) / usable).coerceIn(0f, 1f)
    }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            shape = RoundedCornerShape(50),
            color = if (highlighted) colors.primary.copy(alpha = 0.14f) else Color.Transparent,
        ) {
            Text(
                text = formatDb(db),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (highlighted) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(142.dp)
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    val pad = 12.dp.toPx()
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            currentOnChange(valueForY(offset.y, size.height.toFloat(), pad))
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            currentOnChange(valueForY(change.position.y, size.height.toFloat(), pad))
                        },
                        onDragEnd = { currentOnCommit() },
                        onDragCancel = { currentOnCommit() },
                    )
                }
                .pointerInput(enabled) {
                    if (!enabled) return@pointerInput
                    val pad = 12.dp.toPx()
                    detectTapGestures { offset ->
                        currentOnChange(valueForY(offset.y, size.height.toFloat(), pad))
                        currentOnCommit()
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val pad = 12.dp.toPx()
                val usable = (size.height - pad * 2f).coerceAtLeast(1f)
                val centerX = size.width / 2f
                val midY = size.height / 2f
                val thumbY = pad + (1f - value.coerceIn(0f, 1f)) * usable
                val trackWidth = 7.dp.toPx()
                val radius = CornerRadius(trackWidth / 2f)

                // Track
                drawRoundRect(
                    color = colors.surfaceContainerHighest.copy(alpha = 0.95f),
                    topLeft = Offset(centerX - trackWidth / 2f, pad),
                    size = Size(trackWidth, usable),
                    cornerRadius = radius,
                )

                // Fill from the 0 dB center toward the thumb
                val fillTop = minOf(midY, thumbY)
                val fillHeight = abs(thumbY - midY)
                if (fillHeight > 1f) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(colors.tertiary, colors.secondary, colors.primary),
                            startY = pad,
                            endY = size.height - pad,
                        ),
                        topLeft = Offset(centerX - trackWidth / 2f, fillTop),
                        size = Size(trackWidth, fillHeight),
                        cornerRadius = radius,
                    )
                }

                // 0 dB tick
                drawLine(
                    color = colors.outline.copy(alpha = 0.55f),
                    start = Offset(centerX - 9.dp.toPx(), midY),
                    end = Offset(centerX + 9.dp.toPx(), midY),
                    strokeWidth = 1.5.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                // Glow + thumb
                drawCircle(
                    color = colors.primary.copy(alpha = if (isActive) 0.30f else 0.15f),
                    radius = 15.dp.toPx() * haloScale,
                    center = Offset(centerX, thumbY),
                )
                drawCircle(
                    color = colors.surfaceBright,
                    radius = 10.dp.toPx(),
                    center = Offset(centerX, thumbY),
                )
                drawCircle(
                    color = colors.primary,
                    radius = 10.dp.toPx(),
                    center = Offset(centerX, thumbY),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
                drawCircle(
                    color = colors.primary,
                    radius = 4.8.dp.toPx(),
                    center = Offset(centerX, thumbY),
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun EnhancementRow(
    icon: ImageVector,
    title: String,
    valueText: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val active = enabled && value > 0.005f
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.primary.copy(alpha = 0.28f),
                            colors.secondary.copy(alpha = 0.16f),
                        )
                    )
                )
                .border(1.dp, glassBorderBrush(0.6f), RoundedCornerShape(13.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(21.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    valueText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (active) colors.primary else colors.onSurfaceVariant,
                )
            }
            GradientSlider(
                value = value,
                onValueChange = onValueChange,
                enabled = enabled,
                valueRange = 0f..1f,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(36.dp),
                trackHeight = 6.dp,
                contentDescription = title,
            )
        }
    }
}

@Composable
private fun eqSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = MaterialTheme.colorScheme.primary,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    uncheckedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
)
