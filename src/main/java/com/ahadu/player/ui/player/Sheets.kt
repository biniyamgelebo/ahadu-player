package com.ahadu.player.ui.player

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.Chapter
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.PlayerSettings
import com.ahadu.player.data.cleanTag
import com.ahadu.player.ui.PlayerUiState
import com.ahadu.player.ui.QueueUiState
import com.ahadu.player.ui.components.Artwork
import com.ahadu.player.ui.components.GradientSlider
import com.ahadu.player.ui.components.PillChip
import com.ahadu.player.ui.components.VideoThumbnail
import com.ahadu.player.ui.screens.EqCurve
import com.ahadu.player.ui.screens.activeEqPreset
import com.ahadu.player.ui.screens.eqPresets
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

private val VideoScale.description: String
    get() = when (this) {
        VideoScale.Fit -> "Show the whole frame with letterboxing"
        VideoScale.Crop -> "Fill the screen and crop the edges"
        VideoScale.Fill -> "Stretch the picture to fill the screen"
    }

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

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
        dragHandle = {
            Box(
                Modifier
                    .padding(top = 10.dp, bottom = 4.dp)
                    .size(width = 38.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.outline.copy(alpha = 0.45f))
            )
        },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(top = 2.dp, bottom = 28.dp),
        ) {
            SheetHeader(
                icon = Icons.Rounded.Tune,
                title = "Player settings",
                subtitle = "${if (state.hasVideo) "Video" else "Audio"} · ${state.title ?: "Now playing"}",
                onClose = onDismiss,
            )

            Spacer(Modifier.height(12.dp))

            NowPlayingHero(state = state, videoScale = videoScale, settings = settings)

            // ---------- Speed ----------
            PlayerSection("Playback speed", Icons.Rounded.Speed) {
                var localSpeed by remember(state.speed) { mutableFloatStateOf(state.speed) }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Speed",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "Voices stay natural at any speed",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Text(
                        speedLabel(localSpeed),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = if (abs(localSpeed - 1f) > 0.001f) colors.primary else colors.onSurface,
                    )
                }
                Spacer(Modifier.height(2.dp))
                GradientSlider(
                    value = localSpeed,
                    onValueChange = { localSpeed = it },
                    onValueChangeFinished = { viewModel.setSpeed(localSpeed) },
                    valueRange = 0.25f..3f,
                    snap = 0.25f,
                    contentDescription = "Playback speed",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("0.25×", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant.copy(alpha = 0.7f))
                    Text("1×", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant.copy(alpha = 0.7f))
                    Text("3×", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant.copy(alpha = 0.7f))
                }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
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
                PlayerSection("Video", Icons.Rounded.Movie) {
                    SettingRow(
                        icon = Icons.Rounded.AspectRatio,
                        title = "Screen fit",
                        subtitle = videoScale.description,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VideoScale.entries.forEach { scale ->
                            VideoFitTile(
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
                        SectionDivider()
                        SettingRow(
                            icon = Icons.Rounded.HighQuality,
                            title = "Quality",
                            subtitle = if (state.autoQuality) {
                                "Auto · picks the best track for this video"
                            } else {
                                "Manual selection"
                            },
                        ) {
                            if (state.autoQuality) ValuePill("Auto", highlighted = true)
                        }
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectableGroup(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ChoiceTile(
                                label = "Auto",
                                selected = state.autoQuality,
                                onClick = {
                                    tick()
                                    viewModel.selectAutoQuality()
                                },
                            )
                            state.trackChoices.video.forEach { choice ->
                                ChoiceTile(
                                    label = choice.label,
                                    selected = !state.autoQuality && choice.isSelected,
                                    onClick = {
                                        tick()
                                        viewModel.selectVideoChoice(choice)
                                    },
                                )
                            }
                        }
                    }

                    if (chapters.isNotEmpty()) {
                        SectionDivider()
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
                PlayerSection("Language & captions", Icons.Rounded.Translate) {
                    if (hasAudioChoices) {
                        SettingRow(
                            icon = Icons.Rounded.Translate,
                            title = "Spoken language",
                            subtitle = "Choose the audio track",
                        )
                        Spacer(Modifier.height(8.dp))
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.selectableGroup(),
                        ) {
                            state.trackChoices.audio.forEach { choice ->
                                TrackChoiceRow(
                                    label = choice.label,
                                    selected = choice.isSelected,
                                    onClick = {
                                        tick()
                                        viewModel.selectAudioChoice(choice)
                                    },
                                )
                            }
                        }
                    }
                    if (hasAudioChoices && (state.hasVideo || hasTextChoices)) {
                        SectionDivider()
                    }
                    if (state.hasVideo || hasTextChoices) {
                        val activeCaption = state.trackChoices.text.firstOrNull { it.isSelected }
                        val captionsOn = state.trackChoices.captionsEnabled &&
                            state.trackChoices.text.any { it.isSelected }
                        SettingRow(
                            icon = Icons.Rounded.Subtitles,
                            title = "Subtitles",
                            subtitle = when {
                                captionsOn && activeCaption != null -> "On · ${activeCaption.label}"
                                hasTextChoices -> "Off · pick a track or add a file"
                                else -> "None found · add your own file"
                            },
                        ) {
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
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.selectableGroup(),
                            ) {
                                state.trackChoices.text.forEach { choice ->
                                    TrackChoiceRow(
                                        label = choice.label,
                                        selected = captionsOn && choice.isSelected,
                                        onClick = {
                                            tick()
                                            viewModel.selectTextChoice(choice)
                                        },
                                    )
                                }
                            }
                            SectionDivider()
                            SettingRow(
                                icon = Icons.Rounded.Subtitles,
                                title = "Subtitle timing",
                                subtitle = "Shift captions earlier or later to match speech",
                            ) {
                                ValuePill(
                                    value = String.format(Locale.US, "%+.1f s", state.subtitleOffsetMs / 1000f),
                                    highlighted = state.subtitleOffsetMs != 0L,
                                )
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
                            if (state.subtitleOffsetMs != 0L) {
                                TextButton(
                                    onClick = {
                                        tick()
                                        viewModel.resetSubtitleOffset()
                                    },
                                    modifier = Modifier
                                        .align(Alignment.End)
                                        .padding(top = 2.dp),
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset timing")
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        FilledTonalButton(
                            onClick = {
                                tick()
                                onAddSubtitle()
                            },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = colors.primary.copy(alpha = 0.12f),
                                contentColor = colors.primary,
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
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
            PlayerSection("Sound", Icons.Rounded.GraphicEq) {
                val activePreset = activeEqPreset(settings.eqLevels)
                SettingRow(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Equalizer",
                    subtitle = if (settings.eqEnabled) {
                        "On · $activePreset preset"
                    } else {
                        "Off · turn on to shape the sound"
                    },
                ) {
                    Switch(
                        checked = settings.eqEnabled,
                        onCheckedChange = {
                            tick()
                            viewModel.setEqEnabled(it)
                        },
                        colors = playerSwitchColors(),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Surface(
                    onClick = {
                        if (onOpenEqualizer != null) {
                            tick()
                            onOpenEqualizer()
                        }
                    },
                    enabled = onOpenEqualizer != null,
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.08f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        EqCurve(
                            values = settings.eqLevels,
                            enabled = settings.eqEnabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp),
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "5-band EQ · Bass boost · Surround",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            if (onOpenEqualizer != null) {
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = "Open Equalizer",
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
                if (settings.eqEnabled) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        eqPresets.forEach { (name, preset) ->
                            PillChip(
                                label = { Text(name) },
                                selected = activePreset == name,
                                onClick = {
                                    tick()
                                    viewModel.setEqLevels(preset)
                                },
                            )
                        }
                    }
                } else {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Turn on the equalizer to unlock presets, bass boost and surround.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (onOpenEqualizer != null) {
                    Spacer(Modifier.height(12.dp))
                    FilledTonalButton(
                        onClick = {
                            tick()
                            onOpenEqualizer()
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.primary.copy(alpha = 0.12f),
                            contentColor = colors.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 11.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open Equalizer", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // ---------- Sleep timer ----------
            PlayerSection("Sleep timer", Icons.Rounded.Bedtime) {
                SettingRow(
                    icon = Icons.Rounded.Bedtime,
                    title = "Sleep timer",
                    subtitle = state.sleepTimerRemainingMs?.let { ms ->
                        "Stops in ${formatRemaining(ms)}"
                    } ?: "Off · playback keeps going",
                ) {
                    state.sleepTimerRemainingMs?.let { ms ->
                        ValuePill(formatRemaining(ms), highlighted = true)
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
                        ChoiceTile(
                            label = label,
                            selected = state.sleepTimerMinutes == minutes,
                            onClick = {
                                tick()
                                viewModel.setSleepTimer(minutes)
                            },
                        )
                    }
                }
            }

            // ---------- A-B repeat ----------
            PlayerSection("A-B repeat", Icons.Rounded.Repeat) {
                val aSet = state.repeatA != null
                val looping = state.repeatB != null
                val status = when {
                    !aSet -> "Mark a start and an end point to loop a section."
                    !looping -> "A set at ${formatTime(state.repeatA)}. Play ahead, then tap Set B."
                    else -> "Looping ${formatTime(state.repeatA)} – ${formatTime(state.repeatB)}"
                }
                SettingRow(
                    icon = Icons.Rounded.Repeat,
                    title = "Loop a section",
                    subtitle = status,
                ) {
                    when {
                        looping -> ValuePill("Looping", highlighted = true)
                        aSet -> ValuePill("A set")
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RepeatMarker(
                        label = "A",
                        time = state.repeatA?.let { formatTime(it) } ?: "—",
                        active = aSet,
                        modifier = Modifier.weight(1f),
                    )
                    Box(
                        Modifier
                            .width(16.dp)
                            .height(2.dp)
                            .clip(CircleShape)
                            .background(colors.outline.copy(alpha = 0.35f))
                    )
                    RepeatMarker(
                        label = "B",
                        time = state.repeatB?.let { formatTime(it) } ?: "—",
                        active = looping,
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            tick()
                            viewModel.setRepeatPointA()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.primary.copy(alpha = 0.14f),
                            contentColor = colors.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Set A", fontWeight = FontWeight.SemiBold) }
                    OutlinedButton(
                        onClick = {
                            tick()
                            viewModel.setRepeatPointB()
                        },
                        enabled = aSet,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Set B") }
                    OutlinedButton(
                        onClick = {
                            tick()
                            viewModel.clearRepeatPoints()
                        },
                        enabled = aSet,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Clear") }
                }
            }

            // ---------- Playback controls ----------
            PlayerSection("Playback", Icons.Rounded.PlayCircle) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    FilledTonalButton(
                        onClick = {
                            tick()
                            viewModel.restart()
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.primary.copy(alpha = 0.14f),
                            contentColor = colors.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Start over", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            tick()
                            viewModel.stopPlayback()
                        },
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Stop", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // ---------- Tips ----------
            PlayerSection("Tips", Icons.Rounded.Lightbulb) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.hasVideo) {
                        TipRow(
                            Icons.Rounded.TouchApp,
                            "Tap the video to show or hide the controls.",
                        )
                        TipRow(
                            Icons.Rounded.Swipe,
                            "Swipe up or down on the right for volume, on the left for brightness.",
                        )
                        TipRow(
                            Icons.Rounded.GraphicEq,
                            "Double-tap either side of the video to skip 10 seconds.",
                        )
                        TipRow(
                            Icons.Rounded.Lock,
                            "Lock hides the buttons. Tap the lock pill or press Back to unlock.",
                        )
                    } else {
                        TipRow(
                            Icons.Rounded.MusicNote,
                            "Audio keeps playing in the background — control it from the notification or lock screen.",
                        )
                        TipRow(
                            Icons.AutoMirrored.Rounded.QueueMusic,
                            "Open the playlist to see what plays next and reorder songs.",
                        )
                        TipRow(
                            Icons.Rounded.Speed,
                            "Speed, sleep timer and equalizer stay available here for every song.",
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NowPlayingHero(
    state: PlayerUiState,
    videoScale: VideoScale,
    settings: PlayerSettings,
) {
    val colors = MaterialTheme.colorScheme
    val isVideo = state.hasVideo
    val gradient = if (isVideo) {
        listOf(Color(0xFF2563EB), Color(0xFF7C3AED))
    } else {
        listOf(colors.primary, colors.secondary)
    }
    val subtitle = listOfNotNull(state.artist, state.album)
        .map { it.cleanTag() }
        .filterNotNull()
        .firstOrNull { it.isNotBlank() }
        ?: if (isVideo) "Video playback" else "Audio playback"
    val captionsOn = state.trackChoices.captionsEnabled &&
        state.trackChoices.text.any { it.isSelected }

    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(gradient))
    ) {
        Canvas(Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.10f),
                radius = size.width * 0.42f,
                center = Offset(size.width * 1.02f, -size.height * 0.25f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.07f),
                radius = size.width * 0.30f,
                center = Offset(size.width * 0.05f, size.height * 1.15f),
            )
        }
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        state.title ?: "Now playing",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.82f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.20f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                ) {
                    Text(
                        if (isVideo) "VIDEO" else "AUDIO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HeroStat(Icons.Rounded.Speed, speedLabel(state.speed))
                HeroStat(Icons.Rounded.GraphicEq, if (settings.eqEnabled) "EQ on" else "EQ off")
                if (isVideo) HeroStat(Icons.Rounded.AspectRatio, videoScale.label)
                state.sleepTimerRemainingMs?.let { ms ->
                    HeroStat(Icons.Rounded.Bedtime, "Sleep ${formatRemaining(ms)}")
                }
                if (captionsOn) HeroStat(Icons.Rounded.Subtitles, "Captions")
            }
        }
    }
}

@Composable
private fun HeroStat(icon: ImageVector, label: String) {
    Surface(
        shape = CircleShape,
        color = Color.White.copy(alpha = 0.16f),
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
    }
}

@Composable
private fun PlayerSection(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.padding(top = 14.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 2.dp, end = 2.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colors.primary.copy(alpha = 0.24f),
                                colors.secondary.copy(alpha = 0.18f),
                            )
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
        }
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = colors.surfaceContainerLow.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), content = content)
        }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    tint: Color? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val accent = tint ?: colors.primary
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SheetIcon(icon, tint = accent)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurface,
            )
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

@Composable
private fun SheetIcon(icon: ImageVector, tint: Color = MaterialTheme.colorScheme.primary) {
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.11f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun SectionDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(top = 12.dp, bottom = 12.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.10f),
    )
}

@Composable
private fun ValuePill(value: String, highlighted: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (highlighted) colors.primary else colors.surfaceVariant.copy(alpha = 0.8f),
        animationSpec = tween(180),
        label = "valuePillBg",
    )
    val foreground by animateColorAsState(
        targetValue = if (highlighted) colors.onPrimary else colors.onSurfaceVariant,
        animationSpec = tween(180),
        label = "valuePillFg",
    )
    Surface(
        shape = CircleShape,
        color = background,
    ) {
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            color = foreground,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun VideoFitTile(
    scale: VideoScale,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) colors.primary.copy(alpha = 0.16f) else colors.surfaceVariant.copy(alpha = 0.45f),
        animationSpec = tween(180),
        label = "fitBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary.copy(alpha = 0.75f) else colors.outline.copy(alpha = 0.10f),
        animationSpec = tween(180),
        label = "fitBorder",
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
        shape = RoundedCornerShape(18.dp),
        color = background,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, borderColor),
        modifier = modifier.selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = onClick,
        ),
    ) {
        Column(
            Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(icon, contentDescription = null, tint = contentColor, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(6.dp))
            Text(
                scale.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
            )
        }
    }
}

@Composable
private fun ChoiceTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.surfaceVariant.copy(alpha = 0.55f),
        animationSpec = tween(180),
        label = "choiceBg",
    )
    val foreground by animateColorAsState(
        targetValue = if (selected) colors.onPrimary else colors.onSurfaceVariant,
        animationSpec = tween(180),
        label = "choiceFg",
    )
    Surface(
        shape = RoundedCornerShape(50),
        color = background,
        modifier = modifier.selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = onClick,
        ),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = foreground, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = foreground)
        }
    }
}

@Composable
private fun TrackChoiceRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) colors.primary.copy(alpha = 0.12f) else colors.surfaceVariant.copy(alpha = 0.35f),
        animationSpec = tween(180),
        label = "trackBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) colors.primary.copy(alpha = 0.32f) else Color.Transparent,
        animationSpec = tween(180),
        label = "trackBorder",
    )
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = background,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onClick,
            ),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioMark(selected)
            Spacer(Modifier.width(10.dp))
            Text(
                label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                color = if (selected) colors.onSurface else colors.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun RadioMark(selected: Boolean) {
    val colors = MaterialTheme.colorScheme
    val ring by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.outline.copy(alpha = 0.6f),
        animationSpec = tween(160),
        label = "radioRing",
    )
    val dot by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(160),
        label = "radioDot",
    )
    Canvas(Modifier.size(20.dp)) {
        drawCircle(
            color = ring,
            radius = size.minDimension / 2f,
            style = Stroke(width = 2.dp.toPx()),
        )
        if (dot > 0f) {
            drawCircle(
                color = colors.primary,
                radius = size.minDimension * 0.28f * dot,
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
        shape = RoundedCornerShape(14.dp),
        color = colors.surfaceVariant.copy(alpha = 0.55f),
        contentColor = colors.onSurface,
        modifier = modifier.height(38.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun RepeatMarker(
    label: String,
    time: String,
    active: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (active) colors.primary.copy(alpha = 0.12f) else colors.surfaceVariant.copy(alpha = 0.35f),
        animationSpec = tween(180),
        label = "repeatMarkerBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) colors.primary.copy(alpha = 0.28f) else colors.outline.copy(alpha = 0.08f),
        animationSpec = tween(180),
        label = "repeatMarkerBorder",
    )
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = background,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(if (active) colors.primary else colors.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (active) colors.onPrimary else colors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    if (label == "A") "Start" else "End",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
                Text(
                    time,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    color = if (active) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.7f),
                )
            }
        }
    }
}

@Composable
private fun playerSwitchColors() = SwitchDefaults.colors(
    checkedThumbColor = Color.White,
    checkedTrackColor = MaterialTheme.colorScheme.primary,
    checkedBorderColor = Color.Transparent,
    uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
    uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
    uncheckedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
)

@Composable
private fun SheetHeader(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClose: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(colors.primary, colors.secondary))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onClose != null) {
            Spacer(Modifier.width(8.dp))
            Surface(
                onClick = onClose,
                shape = CircleShape,
                color = colors.surfaceContainerHigh.copy(alpha = 0.9f),
                contentColor = colors.onSurface,
                modifier = Modifier.size(40.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close",
                        modifier = Modifier.size(20.dp),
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
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SheetIcon(Icons.Rounded.Bookmarks)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "Chapters",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    when {
                        expanded -> "${chapters.size} chapters · tap one to jump"
                        currentChapter != null -> "${formatTime(currentChapter.startMs)} · ${currentChapter.title}"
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
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.graphicsLayer { rotationZ = chevronRotation },
            )
        }

        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                chapters.forEachIndexed { index, chapter ->
                    val current = index == currentIndex
                    Surface(
                        onClick = { onSeek(chapter.startMs) },
                        shape = RoundedCornerShape(14.dp),
                        color = if (current) colors.primary.copy(alpha = 0.12f) else colors.surfaceVariant.copy(alpha = 0.30f),
                        border = if (current) BorderStroke(1.dp, colors.primary.copy(alpha = 0.28f)) else null,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (current) colors.primary.copy(alpha = 0.18f) else colors.surfaceVariant.copy(alpha = 0.7f),
                            ) {
                                Text(
                                    formatTime(chapter.startMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = FontFamily.Monospace,
                                    color = if (current) colors.primary else colors.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                chapter.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (current) colors.primary else colors.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (current) {
                                Icon(
                                    Icons.Rounded.GraphicEq,
                                    contentDescription = "Current chapter",
                                    tint = colors.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TipRow(icon: ImageVector, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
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
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline.copy(alpha = 0.45f)) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp, bottom = 24.dp),
        ) {
            SheetHeader(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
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
                                colors.surface
                            },
                            border = if (current) {
                                BorderStroke(1.dp, colors.primary.copy(alpha = 0.4f))
                            } else {
                                null
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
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
