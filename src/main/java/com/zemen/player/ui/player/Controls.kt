package com.zemen.player.ui.player

import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.zemen.player.data.cleanTag
import com.zemen.player.PlayerViewModel
import com.zemen.player.data.Chapter
import com.zemen.player.data.MediaKind
import com.zemen.player.ui.PlayerUiState
import com.zemen.player.ui.QueueUiState
import com.zemen.player.ui.components.Artwork
import com.zemen.player.util.formatRemaining
import com.zemen.player.util.formatSpeed
import com.zemen.player.util.formatTime

private val ControlTint = Color.White

@Composable
fun VideoControls(
    state: PlayerUiState,
    queue: QueueUiState,
    chapters: List<Chapter>,
    fullscreen: Boolean,
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    onFullscreen: () -> Unit,
    onPip: () -> Unit,
    onSettings: () -> Unit,
    onQueue: () -> Unit,
    onSpeed: () -> Unit,
    onLock: () -> Unit,
    onCycleScale: () -> Unit,
    onShare: () -> Unit,
    onRotate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeTint = MaterialTheme.colorScheme.secondary
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val captionsOn = state.trackChoices.captionsEnabled &&
        state.trackChoices.text.any { it.isSelected }
    val glass = Color.Black.copy(alpha = 0.38f)
    val glassShape = RoundedCornerShape(26.dp)

    fun tick() = haptics.performHapticFeedback(
        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
    )

    Box(modifier.fillMaxSize()) {
        // Soft gradients keep the controls readable over bright video.
        Box(
            Modifier
                .fillMaxWidth()
                .height(140.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.5f), Color.Transparent))
                )
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(260.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f)))
                )
        )

        // ---------- minimal top bar: back and title only ----------
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(40.dp)) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize player",
                    tint = ControlTint,
                    modifier = Modifier.size(30.dp),
                )
            }
            Text(
                text = state.title ?: "Ahadu Media Player",
                style = MaterialTheme.typography.titleMedium,
                color = ControlTint,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
            )
        }

        // ---------- center transport: previous, -10s, play, +10s, next ----------
        Row(
            Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CircleControl(
                icon = Icons.Rounded.SkipPrevious,
                label = "Previous",
                size = 44.dp,
                onClick = { tick(); viewModel.previous() },
            )
            CircleControl(
                icon = Icons.Rounded.Replay10,
                label = "Back 10 seconds",
                onClick = { tick(); viewModel.seekBy(-10_000) },
            )
            val playInteraction = remember { MutableInteractionSource() }
            val pressed by playInteraction.collectIsPressedAsState()
            val playScale by animateFloatAsState(
                targetValue = if (pressed) 0.9f else 1f,
                label = "playScale",
            )
            Box(
                modifier = Modifier
                    .size(74.dp)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    }
                    .shadow(18.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary,
                            )
                        )
                    )
                    .clickable(
                        interactionSource = playInteraction,
                        indication = LocalIndication.current,
                        onClickLabel = if (state.isPlaying) "Pause" else "Play",
                        onClick = { tick(); viewModel.playPause() },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }
            CircleControl(
                icon = Icons.Rounded.Forward10,
                label = "Forward 10 seconds",
                onClick = { tick(); viewModel.seekBy(10_000) },
            )
            CircleControl(
                icon = Icons.Rounded.SkipNext,
                label = "Next",
                size = 44.dp,
                onClick = { tick(); viewModel.next() },
            )
        }

        // ---------- floating glass bottom panel ----------
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = glass,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.10f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 6.dp)) {
                    PlayerSeekBar(
                        positionMs = state.positionMs,
                        durationMs = state.durationMs,
                        bufferedMs = state.bufferedMs,
                        chapters = chapters,
                        enabled = state.durationMs > 0,
                        onDarkSurface = true,
                        onSeek = viewModel::seekTo,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            formatTime(state.positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = ControlTint,
                        )
                        Text(
                            formatTime(state.durationMs),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = ControlTint.copy(alpha = 0.7f),
                        )
                    }

                    // Every action visible, nothing hidden behind a menu.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        LabeledGlassIcon(Icons.Rounded.Lock, "Lock", onClick = onLock)
                        LabeledGlassIcon(Icons.Rounded.VolumeUp, "Mute", onClick = viewModel::toggleMute)
                        LabeledGlassIcon(
                            Icons.Outlined.Shuffle,
                            "Shuffle",
                            tint = if (state.shuffle) activeTint else ControlTint,
                            onClick = viewModel::toggleShuffle,
                        )
                        LabeledGlassIcon(
                            if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                            "Repeat",
                            tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) activeTint else ControlTint,
                            onClick = viewModel::cycleRepeat,
                        )
                        LabeledGlassIcon(Icons.Rounded.Speed, "Speed", onClick = onSpeed)
                        LabeledGlassIcon(
                            Icons.Rounded.Subtitles,
                            "Captions",
                            tint = if (captionsOn) activeTint else ControlTint,
                            onClick = viewModel::toggleCaptions,
                        )
                        LabeledGlassIcon(Icons.Rounded.AspectRatio, "Fit", onClick = onCycleScale)
                        LabeledGlassIcon(Icons.Rounded.ScreenRotation, "Rotate", onClick = onRotate)
                        if (fullscreen) {
                            LabeledGlassIcon(Icons.Rounded.PictureInPictureAlt, "PiP", onClick = onPip)
                        }
                        LabeledGlassIcon(
                            if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                            "Full",
                            onClick = onFullscreen,
                        )
                        LabeledGlassIcon(Icons.AutoMirrored.Outlined.QueueMusic, "Playlist", onClick = onQueue)
                        LabeledGlassIcon(Icons.Outlined.Tune, "Settings", onClick = onSettings)
                        LabeledGlassIcon(Icons.Rounded.Share, "Share", onClick = onShare)
                    }

                    if (queue.upNext.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(top = 2.dp),
                        ) {
                            queue.upNext.take(8).forEachIndexed { offset, track ->
                                Artwork(
                                    uri = track.artworkUri,
                                    title = track.title,
                                    modifier = Modifier
                                        .size(width = 54.dp, height = 34.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(
                                            onClickLabel = "Play ${track.title}",
                                        ) { viewModel.playQueueItem(queue.index + 1 + offset) },
                                    corner = 8.dp,
                                    isVideo = track.kind == MediaKind.Video,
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
private fun VideoHelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = Color(0xFF1B1C22),
        title = { Text("Tips & shortcuts", color = ControlTint) },
        text = {
            Column {
                HelpLine("Tap the video", "Show or hide the controls")
                HelpLine("Double-tap right / left", "Skip 10 seconds")
                HelpLine("Swipe on the right", "Change the volume")
                HelpLine("Swipe on the left", "Change the brightness")
                HelpLine("Hold the seek bar", "Scrub to any moment")
                HelpLine("⋮ menu", "Speed, repeat, chapters and more")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Got it") }
        },
    )
}

@Composable
private fun HelpLine(action: String, meaning: String) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Text(
            action,
            style = MaterialTheme.typography.bodySmall,
            color = ControlTint,
            modifier = Modifier.width(150.dp),
        )
        Text(
            meaning,
            style = MaterialTheme.typography.bodySmall,
            color = ControlTint.copy(alpha = 0.7f),
        )
    }
}

/** A circular frosted button for the secondary transport actions. */
@Composable
private fun CircleControl(
    icon: ImageVector,
    label: String,
    size: androidx.compose.ui.unit.Dp = 52.dp,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.32f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = label,
                tint = ControlTint,
                modifier = Modifier.size(if (size > 48.dp) 28.dp else 24.dp),
            )
        }
    }
}

@Composable
private fun PlayerMenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, color = ControlTint) },
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = ControlTint.copy(alpha = 0.9f))
        },
        onClick = onClick,
        colors = MenuDefaults.itemColors(
            textColor = ControlTint,
            leadingIconColor = ControlTint,
        ),
    )
}

@Composable
private fun LabeledGlassIcon(
    icon: ImageVector,
    label: String,
    tint: Color = ControlTint,
    onClick: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClickLabel = label, onClick = onClick)
            .padding(horizontal = 7.dp, vertical = 6.dp)
            .widthIn(min = 44.dp),
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = tint.copy(alpha = 0.8f),
            maxLines = 1,
        )
    }
}

@Composable
fun AudioTopBar(
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tint = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = tint)
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onQueue) {
            Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = "Playlist", tint = tint)
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Outlined.Tune, contentDescription = "Player settings", tint = tint)
        }
    }
}

