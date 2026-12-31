package com.ahadu.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.ui.components.PillChip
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
                    .padding(top = 10.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = colors.surfaceVariant.copy(alpha = 0.75f),
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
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
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        if (enabled) "On · $activePreset" else "Off",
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

            Spacer(Modifier.height(10.dp))

            // ---------- 5-band equalizer ----------
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "5-BAND EQUALIZER",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(
                    onClick = {
                        tick()
                        applyLevels(eqPresets.getValue("Flat"))
                    },
                    enabled = enabled && (activePreset != "Flat" || levels.any { abs(it - 0.5f) > 0.001f }),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                    modifier = Modifier.heightIn(min = 28.dp),
                ) {
                    Text("Reset", style = MaterialTheme.typography.labelMedium)
                }
            }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .alpha(contentAlpha)
                        .padding(horizontal = 10.dp, vertical = 16.dp),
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
            Text(
                "PRESETS",
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .alpha(contentAlpha)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                eqPresets.forEach { (name, preset) ->
                    PillChip(
                        selected = activePreset == name,
                        enabled = enabled,
                        onClick = {
                            tick()
                            applyLevels(preset)
                        },
                        label = { Text(name) },
                    )
                }
            }

            Spacer(Modifier.height(18.dp))

            // ---------- Audio enhancements ----------
            val anyEnhancement = settings.bassBoost > 0.005f ||
                settings.virtualizer > 0.005f ||
                settings.loudnessGain > 0.005f
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 4.dp, end = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "ENHANCEMENTS",
                    style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (anyEnhancement && enabled) {
                    TextButton(
                        onClick = {
                            tick()
                            viewModel.setBassBoost(0f)
                            viewModel.setVirtualizer(0f)
                            viewModel.setLoudnessGain(0f)
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.heightIn(min = 28.dp),
                    ) {
                        Text("Reset", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .alpha(contentAlpha)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    EnhancementSlider(
                        title = "Bass boost",
                        valueText = "${(settings.bassBoost * 100).roundToInt()}%",
                        value = settings.bassBoost,
                        enabled = enabled,
                        onValueChange = viewModel::setBassBoost,
                    )
                    EnhancementSlider(
                        title = "Virtualizer",
                        valueText = "${(settings.virtualizer * 100).roundToInt()}%",
                        value = settings.virtualizer,
                        enabled = enabled,
                        onValueChange = viewModel::setVirtualizer,
                    )
                    EnhancementSlider(
                        title = "Loudness",
                        valueText = String.format(Locale.US, "+%.1f dB", settings.loudnessGain * 10f),
                        value = settings.loudnessGain,
                        enabled = enabled,
                        onValueChange = viewModel::setLoudnessGain,
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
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

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = formatDb(db),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (highlighted) colors.primary else colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(136.dp)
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
                    detectTapGestures { offset ->
                        onChange((1f - offset.y / size.height).coerceIn(0f, 1f))
                        onCommit()
                    }
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val trackWidth = 5.dp.toPx()
                val centerX = size.width / 2f
                val midY = size.height / 2f
                val thumbY = size.height * (1f - value.coerceIn(0f, 1f))
                val radius = CornerRadius(trackWidth / 2f)

                drawRoundRect(
                    color = colors.surfaceVariant,
                    topLeft = Offset(centerX - trackWidth / 2f, 0f),
                    size = Size(trackWidth, size.height),
                    cornerRadius = radius,
                )
                drawLine(
                    color = colors.outline.copy(alpha = 0.5f),
                    start = Offset(centerX - 8.dp.toPx(), midY),
                    end = Offset(centerX + 8.dp.toPx(), midY),
                    strokeWidth = 1.dp.toPx(),
                    cap = StrokeCap.Round,
                )

                val fillTop = minOf(midY, thumbY)
                val fillHeight = abs(thumbY - midY)
                if (fillHeight > 0.5f) {
                    drawRoundRect(
                        color = colors.primary,
                        topLeft = Offset(centerX - trackWidth / 2f, fillTop),
                        size = Size(trackWidth, fillHeight),
                        cornerRadius = radius,
                    )
                }

                drawCircle(
                    color = colors.surface,
                    radius = 9.dp.toPx(),
                    center = Offset(centerX, thumbY),
                )
                drawCircle(
                    color = colors.primary,
                    radius = 9.dp.toPx(),
                    center = Offset(centerX, thumbY),
                    style = Stroke(width = 2.5.dp.toPx()),
                )
                if (isActive) {
                    drawCircle(
                        color = colors.primary,
                        radius = 3.5.dp.toPx(),
                        center = Offset(centerX, thumbY),
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun EnhancementSlider(
    title: String,
    valueText: String,
    value: Float,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val active = enabled && value > 0.005f
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Text(
                valueText,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (active) colors.primary else colors.onSurfaceVariant,
            )
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = colors.primary,
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.surfaceVariant,
                activeTickColor = Color.Transparent,
                inactiveTickColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
