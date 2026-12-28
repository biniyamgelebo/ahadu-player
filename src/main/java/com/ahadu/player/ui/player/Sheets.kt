package com.ahadu.player.ui.player

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayCircle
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
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.data.cleanTag
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.Chapter
import com.ahadu.player.data.MediaKind
import com.ahadu.player.ui.PlayerUiState
import com.ahadu.player.ui.QueueUiState
import com.ahadu.player.ui.components.Artwork
import com.ahadu.player.ui.components.PillChip
import com.ahadu.player.ui.components.VideoThumbnail
import com.ahadu.player.ui.screens.eqPresets
import com.ahadu.player.util.formatSpeed
import com.ahadu.player.util.formatTime
import kotlin.math.abs

private val sheetSpeedPresets = floatArrayOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f)

private fun speedLabel(speed: Float): String =
    if (abs(speed - 1f) < 0.001f) "Normal" else formatSpeed(speed)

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
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val colors = MaterialTheme.colorScheme
    val hasAudioChoices = state.trackChoices.audio.isNotEmpty()
    val hasTextChoices = state.trackChoices.text.isNotEmpty()
    val hasVideoChoices = state.trackChoices.video.isNotEmpty()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.background,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline.copy(alpha = 0.45f)) },
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 2.dp, bottom = 28.dp),
        ) {
            SheetHeader(
                icon = Icons.Rounded.Tune,
                title = "Player settings",
                subtitle = "${if (state.hasVideo) "Video" else "Audio"} settings",
                onClose = onDismiss,
            )

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.08f)),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.primary.copy(alpha = 0.10f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (state.hasVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            state.title ?: "Now playing",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            if (state.hasVideo) "Video playback" else "Audio playback",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    SheetValuePill(value = if (state.hasVideo) "Video" else "Audio", highlighted = true)
                }
            }

            // ---------- Speed ----------
            PlayerSheetCard("Playback speed", Icons.Rounded.Speed) {
                var localSpeed by remember(state.speed) { mutableFloatStateOf(state.speed) }
                SheetItem(
                    icon = Icons.Rounded.Speed,
                    title = "Speed",
                    subtitle = "Voices stay natural at any speed",
                ) {
                    SheetValuePill(
                        value = speedLabel(localSpeed),
                        highlighted = abs(localSpeed - 1f) > 0.001f,
                    )
                }
                Slider(
                    value = localSpeed,
                    onValueChange = { localSpeed = it },
                    valueRange = 0.25f..3f,
                    steps = 10,
                    onValueChangeFinished = { viewModel.setSpeed(localSpeed) },
                    colors = SliderDefaults.colors(
                        thumbColor = colors.primary,
                        activeTrackColor = colors.primary,
                        inactiveTrackColor = colors.primary.copy(alpha = 0.18f),
                        activeTickColor = Color.Transparent,
                        inactiveTickColor = Color.Transparent,
                    ),
                    modifier = Modifier.padding(top = 2.dp),
                )
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    sheetSpeedPresets.forEach { speed ->
                        PillChip(
                            selected = abs(state.speed - speed) < 0.001f,
                            onClick = { viewModel.setSpeed(speed) },
                            label = { Text(speedLabel(speed)) },
                        )
                    }
                }
            }

            // ---------- Video ----------
            if (state.hasVideo) {
                PlayerSheetCard("Video", Icons.Rounded.Movie) {
                    SheetItem(
                        icon = Icons.Rounded.AspectRatio,
                        title = "Screen fit",
                        subtitle = videoScale.description,
                    )
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        VideoScale.entries.forEach { scale ->
                            PillChip(
                                selected = videoScale == scale,
                                onClick = { onVideoScale(scale) },
                                label = { Text(scale.label) },
                            )
                        }
                    }

                    if (hasVideoChoices) {
                        SheetDivider()
                        SheetItem(
                            icon = Icons.Rounded.HighQuality,
                            title = "Quality",
                            subtitle = if (state.autoQuality) {
                                "Auto · picks the best track for this video"
                            } else {
                                "Manual selection"
                            },
                        ) {
                            if (state.autoQuality) SheetValuePill("Auto", highlighted = true)
                        }
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PillChip(
                                selected = state.autoQuality,
                                onClick = { viewModel.selectAutoQuality() },
                                label = { Text("Auto") },
                            )
                            state.trackChoices.video.forEach { choice ->
                                PillChip(
                                    selected = !state.autoQuality && choice.isSelected,
                                    onClick = { viewModel.selectVideoChoice(choice) },
                                    label = { Text(choice.label) },
                                )
                            }
                        }
                    }

                    if (chapters.isNotEmpty()) {
                        SheetDivider()
                        ChapterList(
                            chapters = chapters,
                            positionMs = state.positionMs,
                            onSeek = viewModel::seekTo,
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }

            // ---------- Language & captions ----------
            if (state.hasVideo || hasAudioChoices || hasTextChoices) {
                PlayerSheetCard("Language & captions", Icons.Rounded.Translate) {
                    if (hasAudioChoices) {
                        SheetItem(
                            icon = Icons.Rounded.Translate,
                            title = "Spoken language",
                            subtitle = "Choose the audio track",
                        )
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp, bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            state.trackChoices.audio.forEach { choice ->
                                PillChip(
                                    selected = choice.isSelected,
                                    onClick = { viewModel.selectAudioChoice(choice) },
                                    label = { Text(choice.label) },
                                )
                            }
                        }
                    }
                    if (hasAudioChoices && (state.hasVideo || hasTextChoices)) {
                        SheetDivider()
                    }
                    if (state.hasVideo || hasTextChoices) {
                        val activeCaption = state.trackChoices.text.firstOrNull { it.isSelected }
                        val captionsOn = state.trackChoices.captionsEnabled &&
                            state.trackChoices.text.any { it.isSelected }
                        SheetItem(
                            icon = Icons.Rounded.Subtitles,
                            title = "Subtitles",
                            subtitle = when {
                                captionsOn && activeCaption != null -> "On · ${activeCaption.label}"
                                hasTextChoices -> "Off · pick a track or add a file"
                                else -> "None found · add your own file"
                            },
                        ) {
                            if (captionsOn && activeCaption != null) {
                                SheetValuePill("On", highlighted = true)
                            }
                        }
                        if (hasTextChoices) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PillChip(
                                    selected = !captionsOn,
                                    onClick = { viewModel.selectTextChoice(null) },
                                    label = { Text("Off") },
                                )
                                state.trackChoices.text.forEach { choice ->
                                    PillChip(
                                        selected = captionsOn && choice.isSelected,
                                        onClick = { viewModel.selectTextChoice(choice) },
                                        label = { Text(choice.label) },
                                    )
                                }
                            }
                        }
                        if (hasTextChoices) {
                            SheetDivider()
                            SheetItem(
                                icon = Icons.Rounded.Subtitles,
                                title = "Subtitle timing",
                                subtitle = "Shift captions earlier or later to match speech",
                            ) {
                                SheetValuePill(
                                    value = String.format(java.util.Locale.US, "%+.1f s", state.subtitleOffsetMs / 1000f),
                                    highlighted = state.subtitleOffsetMs != 0L,
                                )
                            }
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PillChip(
                                    selected = false,
                                    onClick = { viewModel.adjustSubtitleOffset(-1_000L) },
                                    label = { Text("-1.0s") },
                                )
                                PillChip(
                                    selected = false,
                                    onClick = { viewModel.adjustSubtitleOffset(-500L) },
                                    label = { Text("-0.5s") },
                                )
                                PillChip(
                                    selected = state.subtitleOffsetMs == 0L,
                                    onClick = { viewModel.resetSubtitleOffset() },
                                    label = { Text("Reset") },
                                )
                                PillChip(
                                    selected = false,
                                    onClick = { viewModel.adjustSubtitleOffset(500L) },
                                    label = { Text("+0.5s") },
                                )
                                PillChip(
                                    selected = false,
                                    onClick = { viewModel.adjustSubtitleOffset(1_000L) },
                                    label = { Text("+1.0s") },
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = onAddSubtitle,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 2.dp, bottom = 8.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(if (hasTextChoices) "Add another subtitle file" else "Add subtitle file")
                        }
                    }
                }
            }

            // ---------- Sound ----------
            PlayerSheetCard("Sound", Icons.Rounded.GraphicEq) {
                SheetItem(
                    icon = Icons.Rounded.GraphicEq,
                    title = "Equalizer",
                    subtitle = if (settings.eqEnabled) {
                        "On · shape the bass and clarity"
                    } else {
                        "Off · turn on to shape the sound"
                    },
                ) {
                    Switch(
                        checked = settings.eqEnabled,
                        onCheckedChange = viewModel::setEqEnabled,
                    )
                }
                if (settings.eqEnabled) {
                    com.ahadu.player.ui.screens.EqCurve(
                        values = settings.eqLevels,
                        enabled = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp)
                            .padding(vertical = 4.dp),
                    )
                }
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    eqPresets.forEach { (name, preset) ->
                        PillChip(
                            label = { Text(name) },
                            selected = settings.eqLevels == preset,
                            enabled = settings.eqEnabled,
                            onClick = { viewModel.setEqLevels(preset) },
                        )
                    }
                }
                Text(
                    if (settings.eqEnabled) {
                        "Need Bass Boost, Surround & 5-band faders? Open Equalizer."
                    } else {
                        "Presets unlock when the equalizer is switched on."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }

            // ---------- Sleep timer ----------
            PlayerSheetCard("Sleep timer", Icons.Rounded.Bedtime) {
                SheetItem(
                    icon = Icons.Rounded.Bedtime,
                    title = "Sleep timer",
                    subtitle = state.sleepTimerRemainingMs?.let { ms ->
                        val totalSec = (ms / 1000).toInt()
                        val m = totalSec / 60
                        val s = totalSec % 60
                        "Stops in %d:%02d".format(m, s)
                    } ?: "Off · playback keeps going",
                ) {
                    state.sleepTimerRemainingMs?.let { ms ->
                        val totalSec = (ms / 1000).toInt()
                        val m = totalSec / 60
                        val s = totalSec % 60
                        SheetValuePill("%d:%02d".format(m, s), highlighted = true)
                    }
                }
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf<Pair<Int?, String>>(
                        null to "Off",
                        15 to "15 min",
                        30 to "30 min",
                        60 to "60 min",
                    ).forEach { (minutes, label) ->
                        PillChip(
                            selected = state.sleepTimerMinutes == minutes,
                            onClick = { viewModel.setSleepTimer(minutes) },
                            label = { Text(label) },
                        )
                    }
                }
            }

            // ---------- A-B repeat ----------
            PlayerSheetCard("A-B repeat", Icons.Rounded.Repeat) {
                val status = when {
                    state.repeatA == null -> "Mark a start and an end point to loop a section."
                    state.repeatB == null ->
                        "A set at ${formatTime(state.repeatA)}. Play ahead, then tap Set B."
                    else -> "Looping ${formatTime(state.repeatA)} – ${formatTime(state.repeatB)}"
                }
                SheetItem(
                    icon = Icons.Rounded.Repeat,
                    title = "Loop a section",
                    subtitle = status,
                ) {
                    when {
                        state.repeatB != null -> SheetValuePill("Looping", highlighted = true)
                        state.repeatA != null -> SheetValuePill("A set")
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = viewModel::setRepeatPointA,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.primary.copy(alpha = 0.14f),
                            contentColor = colors.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Set A") }
                    OutlinedButton(
                        onClick = viewModel::setRepeatPointB,
                        enabled = state.repeatA != null,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Set B") }
                    OutlinedButton(
                        onClick = viewModel::clearRepeatPoints,
                        enabled = state.repeatA != null,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) { Text("Clear") }
                }
            }

            // ---------- Playback controls ----------
            PlayerSheetCard("Playback", Icons.Rounded.PlayCircle) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilledTonalButton(
                        onClick = { viewModel.restart() },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colors.primary.copy(alpha = 0.14f),
                            contentColor = colors.primary,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Start over")
                    }
                    OutlinedButton(
                        onClick = { viewModel.stopPlayback() },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            Icons.Rounded.Stop,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Stop")
                    }
                }
            }

            // ---------- Tips ----------
            PlayerSheetCard("Tips", Icons.Rounded.Lightbulb) {
                Column(
                    Modifier.padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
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
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onClose != null) {
            Surface(
                onClick = onClose,
                shape = CircleShape,
                color = colors.surfaceContainerHigh.copy(alpha = 0.9f),
                contentColor = colors.onSurface,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
        }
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
    }
}

@Composable
private fun PlayerSheetCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 18.dp)) {
        Row(
            Modifier.padding(start = 2.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(28.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(colors.primary.copy(alpha = 0.10f)),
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
            shape = RoundedCornerShape(22.dp),
            color = colors.surfaceContainerLow.copy(alpha = 0.95f),
            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.08f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), content = content)
        }
    }
}

@Composable
private fun SheetItem(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SheetIcon(icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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
private fun SheetIcon(icon: ImageVector) {
    val tint = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tint.copy(alpha = 0.10f)),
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
private fun SheetDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 50.dp, top = 6.dp, bottom = 2.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
    )
}

@Composable
private fun SheetValuePill(value: String, highlighted: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(50),
        color = if (highlighted) colors.primary else colors.surfaceVariant.copy(alpha = 0.8f),
    ) {
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) colors.onPrimary else colors.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(
                onClickLabel = if (expanded) "Hide chapters" else "Show chapters",
            ) { expanded = !expanded }
            .padding(top = 6.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SheetIcon(Icons.Rounded.Bookmarks)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Chapters", style = MaterialTheme.typography.bodyLarge)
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
            if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
            contentDescription = null,
            tint = colors.onSurfaceVariant,
        )
    }

    if (expanded) {
        Column(
            Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            chapters.forEachIndexed { index, chapter ->
                val current = index == currentIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (current) colors.primary.copy(alpha = 0.10f) else Color.Transparent
                        )
                        .clickable(onClickLabel = "Jump to ${chapter.title}") {
                            onSeek(chapter.startMs)
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (current) {
                            colors.primary.copy(alpha = 0.16f)
                        } else {
                            colors.surfaceVariant.copy(alpha = 0.6f)
                        },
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
