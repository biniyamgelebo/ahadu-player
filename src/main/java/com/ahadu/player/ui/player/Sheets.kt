package com.ahadu.player.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.Chapter
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.cleanTag
import com.ahadu.player.ui.PlayerUiState
import com.ahadu.player.ui.QueueUiState
import com.ahadu.player.ui.components.Artwork
import com.ahadu.player.ui.components.PillChip
import com.ahadu.player.ui.components.VideoThumbnail
import com.ahadu.player.ui.screens.activeEqPreset
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush
import com.ahadu.player.util.formatSpeed
import com.ahadu.player.util.formatTime
import java.util.Locale
import kotlin.math.abs

private val sheetSpeedPresets = floatArrayOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f)

private fun speedLabel(speed: Float): String =
    if (abs(speed - 1f) < 0.001f) "Normal" else formatSpeed(speed)

private fun formatRemaining(ms: Long): String {
    val totalSec = (ms / 1000L).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    return String.format(Locale.US, "%d:%02d", totalSec / 60, totalSec % 60)
}

private fun formatOffset(ms: Long): String = String.format(Locale.US, "%+.1f s", ms / 1000f)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerSettingsSheet(
    state: PlayerUiState,
    viewModel: PlayerViewModel,
    videoScale: VideoScale,
    onVideoScale: (VideoScale) -> Unit,
    onAddSubtitle: () -> Unit,
    onDismiss: () -> Unit,
    chapters: List<Chapter> = emptyList(),
    onOpenEqualizer: (() -> Unit)? = null,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    fun tick() = haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    val hasAudioChoices = state.trackChoices.audio.isNotEmpty()
    val hasTextChoices = state.trackChoices.text.isNotEmpty()
    val hasVideoChoices = state.trackChoices.video.isNotEmpty()
    val captionsOn = state.trackChoices.captionsEnabled &&
        state.trackChoices.text.any { it.isSelected }
    val activeCaption = state.trackChoices.text.firstOrNull { it.isSelected }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = {
            BottomSheetDefaults.DragHandle(color = colors.outline.copy(alpha = 0.35f))
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            SheetHeader(
                title = "Player settings",
                subtitle = "${state.title ?: "Now playing"} · ${if (state.hasVideo) "Video" else "Audio"}",
                onClose = onDismiss,
            )

            // ---------- Speed ----------
            SettingsSection("Speed", Icons.Rounded.Speed) {
                var localSpeed by remember(state.speed) { mutableFloatStateOf(state.speed) }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Playback speed",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        speedLabel(localSpeed),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (abs(localSpeed - 1f) > 0.001f) colors.primary else colors.onSurface,
                    )
                }
                Slider(
                    value = localSpeed,
                    onValueChange = { localSpeed = it },
                    onValueChangeFinished = { viewModel.setSpeed(localSpeed) },
                    valueRange = 0.25f..3f,
                    steps = 10,
                    colors = cleanSliderColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sheetSpeedPresets.forEach { speed ->
                        PillChip(
                            selected = abs(localSpeed - speed) < 0.001f,
                            onClick = {
                                tick()
                                localSpeed = speed
                                viewModel.setSpeed(speed)
                            },
                            label = { Text(speedLabel(speed)) },
                        )
                    }
                }
            }

            // ---------- Video ----------
            if (state.hasVideo) {
                SettingsSection("Video", Icons.Rounded.Movie) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Screen fit",
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            videoScale.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VideoScale.entries.forEach { scale ->
                            VideoFitOption(
                                scale = scale,
                                selected = videoScale == scale,
                                onClick = {
                                    tick()
                                    onVideoScale(scale)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    if (hasVideoChoices) {
                        Spacer(Modifier.height(16.dp))
                        Text("Quality", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PillChip(
                                selected = state.autoQuality,
                                onClick = {
                                    tick()
                                    viewModel.selectAutoQuality()
                                },
                                label = { Text("Auto") },
                            )
                            state.trackChoices.video.forEach { choice ->
                                PillChip(
                                    selected = !state.autoQuality && choice.isSelected,
                                    onClick = {
                                        tick()
                                        viewModel.selectVideoChoice(choice)
                                    },
                                    label = { Text(choice.label) },
                                )
                            }
                        }
                    }

                    if (chapters.isNotEmpty()) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            thickness = 1.dp,
                            color = colors.outlineVariant.copy(alpha = 0.5f),
                        )
                        ChapterList(
                            chapters = chapters,
                            positionMs = state.positionMs,
                            onSeek = viewModel::seekTo,
                        )
                    }
                }
            }

            // ---------- Language & captions ----------
            if (state.hasVideo || hasAudioChoices || hasTextChoices) {
                SettingsSection("Language & captions", Icons.Rounded.Translate) {
                    if (hasAudioChoices) {
                        Text("Audio track", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(8.dp))
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.trackChoices.audio.forEach { choice ->
                                PillChip(
                                    selected = choice.isSelected,
                                    onClick = {
                                        tick()
                                        viewModel.selectAudioChoice(choice)
                                    },
                                    label = { Text(choice.label) },
                                )
                            }
                        }
                    }

                    if (hasAudioChoices && (state.hasVideo || hasTextChoices)) {
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            thickness = 1.dp,
                            color = colors.outlineVariant.copy(alpha = 0.5f),
                        )
                    }

                    if (state.hasVideo || hasTextChoices) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Subtitles", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    when {
                                        captionsOn && activeCaption != null -> "On · ${activeCaption.label}"
                                        hasTextChoices -> "Off"
                                        else -> "No subtitle tracks found"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Switch(
                                checked = captionsOn,
                                onCheckedChange = {
                                    tick()
                                    viewModel.toggleCaptions()
                                },
                                enabled = hasTextChoices,
                                colors = playerSwitchColors(),
                            )
                        }
                        if (hasTextChoices) {
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .selectableGroup(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                state.trackChoices.text.forEach { choice ->
                                    PillChip(
                                        selected = captionsOn && choice.isSelected,
                                        onClick = {
                                            tick()
                                            viewModel.selectTextChoice(choice)
                                        },
                                        label = { Text(choice.label) },
                                    )
                                }
                            }
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 14.dp),
                            thickness = 1.dp,
                            color = colors.outlineVariant.copy(alpha = 0.5f),
                        )

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Subtitle timing",
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            if (state.subtitleOffsetMs != 0L) {
                                TextButton(
                                    onClick = {
                                        tick()
                                        viewModel.resetSubtitleOffset()
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                    modifier = Modifier.heightIn(min = 28.dp),
                                ) {
                                    Text("Reset", style = MaterialTheme.typography.labelMedium)
                                }
                                Spacer(Modifier.width(4.dp))
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (state.subtitleOffsetMs != 0L) {
                                    colors.primary.copy(alpha = 0.14f)
                                } else {
                                    colors.surfaceContainerHigh.copy(alpha = 0.72f)
                                },
                                border = BorderStroke(1.dp, glassBorderBrush(0.7f)),
                            ) {
                                Text(
                                    formatOffset(state.subtitleOffsetMs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (state.subtitleOffsetMs != 0L) colors.primary else colors.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            TimingButton("-1.0s", Modifier.weight(1f)) {
                                tick()
                                viewModel.adjustSubtitleOffset(-1_000L)
                            }
                            TimingButton("-0.5s", Modifier.weight(1f)) {
                                tick()
                                viewModel.adjustSubtitleOffset(-500L)
                            }
                            TimingButton("+0.5s", Modifier.weight(1f)) {
                                tick()
                                viewModel.adjustSubtitleOffset(500L)
                            }
                            TimingButton("+1.0s", Modifier.weight(1f)) {
                                tick()
                                viewModel.adjustSubtitleOffset(1_000L)
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        FilledTonalButton(
                            onClick = {
                                tick()
                                onAddSubtitle()
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = colors.primary.copy(alpha = 0.12f),
                                contentColor = colors.primary,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (hasTextChoices) "Add another subtitle file" else "Add subtitle file",
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            // ---------- Sound ----------
            SettingsSection("Sound", Icons.Rounded.GraphicEq) {
                val activePreset = activeEqPreset(settings.eqLevels)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Equalizer", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (settings.eqEnabled) "On · $activePreset" else "Off",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = settings.eqEnabled,
                        onCheckedChange = {
                            tick()
                            viewModel.setEqEnabled(it)
                        },
                        colors = playerSwitchColors(),
                    )
                }
                if (onOpenEqualizer != null) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 10.dp),
                        thickness = 1.dp,
                        color = colors.outlineVariant.copy(alpha = 0.5f),
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClickLabel = "Open equalizer") {
                                tick()
                                onOpenEqualizer()
                            }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Open equalizer",
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.primary,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // ---------- Sleep timer ----------
            SettingsSection("Sleep timer", Icons.Rounded.Bedtime) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Stop playback after",
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f),
                    )
                    state.sleepTimerRemainingMs?.let { ms ->
                        Surface(
                            shape = CircleShape,
                            color = colors.primary,
                        ) {
                            Text(
                                formatRemaining(ms),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onPrimary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf<Pair<Int?, String>>(
                        null to "Off",
                        15 to "15 min",
                        30 to "30 min",
                        45 to "45 min",
                        60 to "60 min",
                        90 to "90 min",
                    ).forEach { (minutes, label) ->
                        PillChip(
                            selected = state.sleepTimerMinutes == minutes,
                            onClick = {
                                tick()
                                viewModel.setSleepTimer(minutes)
                            },
                            label = { Text(label) },
                        )
                    }
                }
            }

            // ---------- A-B repeat ----------
            SettingsSection("A-B repeat", Icons.Rounded.Repeat) {
                val aSet = state.repeatA != null
                val looping = state.repeatB != null
                Text(
                    when {
                        !aSet -> "Loop a section by marking its start and end."
                        !looping -> "A set at ${formatTime(state.repeatA)}. Play ahead, then set B."
                        else -> "Looping ${formatTime(state.repeatA)} – ${formatTime(state.repeatB)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            tick()
                            viewModel.setRepeatPointA()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.primary.copy(alpha = 0.14f),
                            contentColor = colors.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Set A", fontWeight = FontWeight.SemiBold, maxLines = 1) }
                    OutlinedButton(
                        onClick = {
                            tick()
                            viewModel.setRepeatPointB()
                        },
                        enabled = aSet,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Set B", maxLines = 1) }
                    OutlinedButton(
                        onClick = {
                            tick()
                            viewModel.clearRepeatPoints()
                        },
                        enabled = aSet,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Clear", maxLines = 1) }
                }
            }

            // ---------- Playback ----------
            SettingsSection("Playback", Icons.Rounded.PlayCircle) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            tick()
                            viewModel.restart()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.primary.copy(alpha = 0.14f),
                            contentColor = colors.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 11.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Start over", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            tick()
                            viewModel.stopPlayback()
                        },
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 11.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Stop", fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun cleanSliderColors() = SliderDefaults.colors(
    thumbColor = MaterialTheme.colorScheme.primary,
    activeTrackColor = MaterialTheme.colorScheme.primary,
    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    activeTickColor = Color.Transparent,
    inactiveTickColor = Color.Transparent,
)

@Composable
private fun SettingsSection(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.padding(top = 18.dp)) {
        Row(
            Modifier.padding(start = 4.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(15.dp),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                color = colors.onSurfaceVariant,
            )
        }
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = colors.surfaceContainerLow.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, glassBorderBrush()),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier
                    .background(glassSheenBrush())
                    .padding(16.dp),
                content = content,
            )
        }
    }
}

@Composable
private fun VideoFitOption(
    scale: VideoScale,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) colors.primary.copy(alpha = 0.14f) else colors.surfaceContainerHigh.copy(alpha = 0.72f),
        animationSpec = tween(180),
        label = "fitBg",
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.onSurfaceVariant,
        animationSpec = tween(180),
        label = "fitContent",
    )
    val icon = when (scale) {
        VideoScale.Fit -> Icons.Rounded.FitScreen
        VideoScale.Crop -> Icons.Rounded.Crop
        VideoScale.Fill -> Icons.Rounded.Fullscreen
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = background,
        contentColor = contentColor,
        border = if (selected) {
            BorderStroke(1.dp, androidx.compose.ui.graphics.SolidColor(colors.primary.copy(alpha = 0.45f)))
        } else {
            BorderStroke(1.dp, glassBorderBrush(0.85f))
        },
        modifier = modifier.selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = onClick,
        ),
    ) {
        Row(
            Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(5.dp))
            Text(
                scale.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun TimingButton(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceContainerHigh.copy(alpha = 0.72f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
        modifier = modifier.height(38.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun playerSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = MaterialTheme.colorScheme.primary,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
    uncheckedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
)

@Composable
private fun SheetHeader(
    title: String,
    subtitle: String,
    onClose: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (onClose != null) {
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = onClose,
                shape = CircleShape,
                color = colors.surfaceContainerHigh.copy(alpha = 0.78f),
                contentColor = colors.onSurface,
                border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
                modifier = Modifier.size(38.dp),
            ) {
                Box(
                    Modifier.background(glassSheenBrush()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterList(
    chapters: List<Chapter>,
    positionMs: Long,
    onSeek: (Long) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val colors = MaterialTheme.colorScheme
    val currentIndex = chapters.indexOfLast { it.startMs <= positionMs }
    val currentChapter = chapters.getOrNull(currentIndex)
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(180),
        label = "chapterChevron",
    )

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(
                    onClickLabel = if (expanded) "Hide chapters" else "Show chapters",
                ) { expanded = !expanded }
                .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    "Chapters",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    when {
                        currentChapter != null && !expanded ->
                            "${formatTime(currentChapter.startMs)} · ${currentChapter.title}"
                        else -> "${chapters.size} chapters"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Hide chapters" else "Show chapters",
                tint = colors.onSurfaceVariant,
                modifier = Modifier.rotate(chevronRotation),
            )
        }

        if (expanded) {
            Spacer(Modifier.height(4.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                chapters.forEachIndexed { index, chapter ->
                    val current = index == currentIndex
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (current) colors.primary.copy(alpha = 0.10f) else Color.Transparent)
                            .clickable { onSeek(chapter.startMs) }
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            formatTime(chapter.startMs),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = if (current) colors.primary else colors.onSurfaceVariant,
                            modifier = Modifier.width(54.dp),
                        )
                        Text(
                            chapter.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (current) colors.primary else colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
    queue: QueueUiState,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.background,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline.copy(alpha = 0.35f)) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp, bottom = 24.dp),
        ) {
            SheetHeader(
                title = "Playlist",
                subtitle = if (queue.items.isEmpty()) {
                    "Your playlist is empty"
                } else {
                    "${queue.items.size} items · tap one to play it now"
                },
                onClose = onDismiss,
            )
            Spacer(Modifier.height(12.dp))
            if (queue.items.isEmpty()) {
                Text(
                    "Play something from your library to start building your playlist.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 440.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    itemsIndexed(
                        queue.items,
                        key = { index, track -> "$index-${track.id}" },
                    ) { index, track ->
                        val current = index == queue.index
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (current) {
                                colors.primary.copy(alpha = 0.12f)
                            } else {
                                colors.surfaceContainerLow.copy(alpha = 0.88f)
                            },
                            border = if (current) {
                                BorderStroke(1.dp, androidx.compose.ui.graphics.SolidColor(colors.primary.copy(alpha = 0.45f)))
                            } else {
                                BorderStroke(1.dp, glassBorderBrush(0.85f))
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(glassSheenBrush())
                                    .clickable(onClickLabel = "Play ${track.title}") {
                                        viewModel.playQueueItem(index)
                                        onDismiss()
                                    }
                                    .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${index + 1}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (current) colors.primary else colors.onSurfaceVariant,
                                    modifier = Modifier.width(26.dp),
                                )
                                if (track.kind == MediaKind.Video) {
                                    VideoThumbnail(
                                        uri = track.uri,
                                        modifier = Modifier.size(width = 60.dp, height = 40.dp),
                                        corner = 10.dp,
                                    )
                                } else {
                                    Artwork(
                                        uri = track.artworkUri,
                                        title = track.title,
                                        modifier = Modifier.size(40.dp),
                                        corner = 12.dp,
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        track.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (current) colors.primary else colors.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        track.artist.cleanTag() ?: track.album.cleanTag() ?: track.folder ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (current) {
                                    Icon(
                                        Icons.Rounded.GraphicEq,
                                        contentDescription = "Now playing",
                                        tint = colors.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
