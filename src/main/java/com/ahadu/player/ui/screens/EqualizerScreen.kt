package com.ahadu.player.ui.screens

import androidx.compose.material3.SwitchDefaults
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.ui.components.PillChip

private val bandNames = listOf("Bass", "Low", "Voice", "Clarity", "Treble")

internal val eqPresets = linkedMapOf(
    "Flat" to listOf(0.5f, 0.5f, 0.5f, 0.5f, 0.5f),
    "Bass" to listOf(0.85f, 0.7f, 0.45f, 0.4f, 0.45f),
    "Voice" to listOf(0.4f, 0.5f, 0.8f, 0.6f, 0.45f),
    "Treble" to listOf(0.45f, 0.5f, 0.55f, 0.72f, 0.85f),
    "Rock" to listOf(0.7f, 0.55f, 0.4f, 0.6f, 0.75f),
    "Pop" to listOf(0.5f, 0.65f, 0.75f, 0.6f, 0.5f),
    "Jazz" to listOf(0.6f, 0.5f, 0.55f, 0.65f, 0.65f),
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EqualizerScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    var levels by remember(settings.eqLevels) { mutableStateOf(settings.eqLevels) }
    val colors = MaterialTheme.colorScheme

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        SubScreenHeader("Equalizer", onBack, subtitle = "Shape the sound of your media")

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = colors.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Sound", style = MaterialTheme.typography.titleLarge)
                        Text(
                            if (settings.eqEnabled) {
                                "On · adjust the bands below."
                            } else {
                                "Off · turn on to adjust the bands."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.eqEnabled,
                        onCheckedChange = viewModel::setEqEnabled,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = MaterialTheme.colorScheme.primary,
                            checkedBorderColor = Color.Transparent,
                            uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                            uncheckedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                        ),
                    )
                }

                Spacer(Modifier.height(10.dp))
                EqCurve(levels, Modifier.fillMaxWidth().height(96.dp))
                Spacer(Modifier.height(10.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    bandNames.forEachIndexed { index, name ->
                        EqBand(
                            label = name,
                            value = levels[index],
                            enabled = settings.eqEnabled,
                            onChange = { value ->
                                levels = levels.toMutableList().also { it[index] = value }
                            },
                            onCommit = { viewModel.setEqLevels(levels) },
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Drag a band up or down to boost or cut it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant.copy(alpha = if (settings.eqEnabled) 1f else 0.6f),
                )

                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Presets",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = {
                            levels = eqPresets.getValue("Flat")
                            viewModel.setEqLevels(levels)
                        },
                        enabled = settings.eqEnabled,
                    ) { Text("Reset to flat") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    eqPresets.forEach { (name, preset) ->
                        PillChip(
                            label = { Text(name) },
                            selected = levels == preset,
                            enabled = settings.eqEnabled,
                            onClick = {
                                levels = preset
                                viewModel.setEqLevels(preset)
                            },
                        )
                    }
                }
            }
        }

        Text(
            "The equalizer applies while something is playing. Some phones limit audio effects.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun EqCurve(values: List<Float>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Canvas(modifier) {
        if (values.isEmpty()) return@Canvas
        val points = values.mapIndexed { index, value ->
            Offset(
                x = size.width * (index + 0.5f) / values.size,
                y = size.height * (1f - value),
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
                listOf(colors.primary.copy(alpha = 0.35f), Color.Transparent)
            ),
        )
        drawPath(
            path = line,
            brush = Brush.horizontalGradient(listOf(colors.primary, colors.secondary)),
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
        )
        points.forEach { point ->
            drawCircle(color = colors.primary, radius = 3.dp.toPx(), center = point)
        }
    }
}

@Composable
private fun EqBand(
    label: String,
    value: Float,
    enabled: Boolean,
    onChange: (Float) -> Unit,
    onCommit: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.4f

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .width(38.dp)
                .height(132.dp)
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
                val trackWidth = 8.dp.toPx()
                val centerX = size.width / 2f
                val radius = CornerRadius(trackWidth / 2f)

                drawRoundRect(
                    color = colors.surfaceVariant,
                    topLeft = Offset(centerX - trackWidth / 2f, 0f),
                    size = Size(trackWidth, size.height),
                    cornerRadius = radius,
                )
                val fillHeight = size.height * value
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(colors.secondary, colors.primary)),
                    topLeft = Offset(centerX - trackWidth / 2f, size.height - fillHeight),
                    size = Size(trackWidth, fillHeight),
                    cornerRadius = radius,
                )
                val thumbY = size.height - fillHeight
                drawCircle(
                    color = colors.primary.copy(alpha = 0.25f * alpha),
                    radius = 11.dp.toPx(),
                    center = Offset(centerX, thumbY),
                )
                drawCircle(
                    color = colors.primary.copy(alpha = alpha),
                    radius = 6.5.dp.toPx(),
                    center = Offset(centerX, thumbY),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant.copy(alpha = alpha),
            maxLines = 1,
        )
    }
}
