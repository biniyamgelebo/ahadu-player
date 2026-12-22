package com.zemen.player.ui.player

import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    var menuOpen by remember { mutableStateOf(false) }
    val captionsOn = state.trackChoices.captionsEnabled &&
        state.trackChoices.text.any { it.isSelected }

    Box(modifier.fillMaxSize()) {
        // Soft gradients keep the controls readable over bright video.
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.75f), Color.Transparent))
                )
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(230.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.9f)))
                )
        )

        // ---------- top bar ----------
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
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
                    .padding(start = 4.dp),
            )
            IconButton(onClick = viewModel::toggleCaptions) {
                Icon(
                    Icons.Rounded.Subtitles,
                    contentDescription = "Captions",
                    tint = if (captionsOn) activeTint else ControlTint,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = ControlTint)
                }
                DropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    shape = RoundedCornerShape(22.dp),
                    containerColor = Color(0xFF1B1C22),
                    shadowElevation = 12.dp,
                ) {
                    PlayerMenuItem(Icons.Rounded.Speed, "Speed · ${formatSpeed(state.speed)}") {
                        menuOpen = false
                        onSpeed()
                    }
                    PlayerMenuItem(
                        if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                        "Repeat · " + when (state.repeatMode) {
                            Player.REPEAT_MODE_ONE -> "one"
                            Player.REPEAT_MODE_ALL -> "all"
                            else -> "off"
                        },
                    ) {
                        menuOpen = false
                        viewModel.cycleRepeat()
                    }
                    PlayerMenuItem(
                        Icons.Outlined.Shuffle,
                        "Shuffle " + if (state.shuffle) "on" else "off",
                    ) {
                        menuOpen = false
                        viewModel.toggleShuffle()
                    }
                    if (chapters.isNotEmpty()) {
                        PlayerMenuItem(Icons.Rounded.FastRewind, "Previous chapter") {
                            menuOpen = false
                            val previous = chapters.lastOrNull { it.startMs < state.positionMs - 3_000 }
                            viewModel.seekTo(previous?.startMs ?: 0L)
                        }
                        PlayerMenuItem(Icons.Rounded.FastForward, "Next chapter") {
                            menuOpen = false
                            chapters.firstOrNull { it.startMs > state.positionMs + 500 }?.let {
                                viewModel.seekTo(it.startMs)
                            }
                        }
                    }
                    PlayerMenuItem(Icons.Rounded.AspectRatio, "Change screen fit") {
                        menuOpen = false
                        onCycleScale()
                    }
                    PlayerMenuItem(Icons.Rounded.ScreenRotation, "Rotate screen") {
                        menuOpen = false
                        onRotate()
                    }
                    PlayerMenuItem(
                        if (fullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                        if (fullscreen) "Exit fullscreen" else "Fullscreen",
                    ) {
                        menuOpen = false
                        onFullscreen()
                    }
                    if (fullscreen) {
                        PlayerMenuItem(Icons.Rounded.PictureInPictureAlt, "Picture in picture") {
                            menuOpen = false
                            onPip()
                        }
                    }
                    PlayerMenuItem(Icons.AutoMirrored.Outlined.QueueMusic, "Playlist") {
                        menuOpen = false
                        onQueue()
                    }
                    PlayerMenuItem(Icons.Rounded.Share, "Share") {
                        menuOpen = false
                        onShare()
                    }
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.padding(end = 8.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(width = 16.dp, height = 9.dp)
                            .border(1.5.dp, ControlTint, RoundedCornerShape(2.dp))
                            .padding(1.5.dp)
                    ) {
                        Box(
                            Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(0.55f)
                                .background(ControlTint, RoundedCornerShape(1.dp))
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        formatTime(state.durationMs),
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = ControlTint,
                    )
                }
            }
        }

        // ---------- center transport ----------
        Row(
            Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            IconButton(onClick = { viewModel.seekBy(-10_000) }, modifier = Modifier.size(56.dp)) {
                Icon(
                    Icons.Rounded.Replay10,
                    contentDescription = "Back 10 seconds",
                    tint = ControlTint,
                    modifier = Modifier.size(38.dp),
                )
            }
            IconButton(onClick = viewModel::playPause, modifier = Modifier.size(84.dp)) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = ControlTint,
                    modifier = Modifier.size(64.dp),
                )
            }
            IconButton(onClick = { viewModel.seekBy(10_000) }, modifier = Modifier.size(56.dp)) {
                Icon(
                    Icons.Rounded.Forward10,
                    contentDescription = "Forward 10 seconds",
                    tint = ControlTint,
                    modifier = Modifier.size(38.dp),
                )
            }
        }

        // ---------- bottom bar ----------
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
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
                    color = ControlTint.copy(alpha = 0.75f),
                )
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BottomBarIcon(Icons.Rounded.Lock, "Lock controls", onLock)
                BottomBarIcon(Icons.Rounded.VolumeUp, "Mute or unmute", viewModel::toggleMute)
                if (fullscreen) {
                    BottomBarIcon(Icons.Rounded.PictureInPictureAlt, "Picture in picture", onPip)
                }
                BottomBarIcon(Icons.Rounded.AspectRatio, "Change screen fit", onCycleScale)
                BottomBarIcon(Icons.Rounded.ScreenRotation, "Rotate screen", onRotate)
                BottomBarIcon(Icons.Rounded.Speed, "Playback speed", onSpeed)
                Spacer(Modifier.weight(1f))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    queue.upNext.take(8).forEachIndexed { offset, track ->
                        Artwork(
                            uri = track.artworkUri,
                            title = track.title,
                            modifier = Modifier
                                .size(width = 58.dp, height = 36.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .clickable(
                                    onClickLabel = "Play ${track.title}",
                                ) { viewModel.playQueueItem(queue.index + 1 + offset) },
                            corner = 9.dp,
                            isVideo = track.kind == MediaKind.Video,
                        )
                    }
                }
            }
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
private fun BottomBarIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(42.dp)) {
        Icon(
            icon,
            contentDescription = label,
            tint = ControlTint,
            modifier = Modifier.size(23.dp),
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
