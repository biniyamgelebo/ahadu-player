package com.zemen.player.ui.player

import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.zemen.player.data.cleanTag
import com.zemen.player.PlayerViewModel
import com.zemen.player.data.Chapter
import com.zemen.player.ui.PlayerUiState
import com.zemen.player.util.formatRemaining
import com.zemen.player.util.formatSpeed
import com.zemen.player.util.formatTime

private val ControlTint = Color.White

@Composable
fun VideoControls(
    state: PlayerUiState,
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
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(160.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))
                )
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(220.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))
                )
        )

        // Top bar
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = ControlTint)
            }
            Column(Modifier.weight(1f).padding(horizontal = 4.dp)) {
                Text(
                    text = state.title ?: "Ahadu Media Player",
                    style = MaterialTheme.typography.titleMedium,
                    color = ControlTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state.artist.cleanTag() ?: state.album.cleanTag() ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = ControlTint.copy(alpha = 0.7f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onQueue) {
                Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = "Playlist", tint = ControlTint)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Outlined.Tune, contentDescription = "Player settings", tint = ControlTint)
            }
            if (fullscreen) {
                IconButton(onClick = onPip) {
                    Icon(Icons.Outlined.PictureInPictureAlt, contentDescription = "Picture in picture", tint = ControlTint)
                }
            }
            IconButton(onClick = onFullscreen) {
                Icon(
                    if (fullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                    contentDescription = if (fullscreen) "Exit fullscreen" else "Fullscreen",
                    tint = ControlTint,
                )
            }
        }

        // Center transport, in a translucent pill
        Surface(
            shape = RoundedCornerShape(50),
            color = Color.Black.copy(alpha = 0.30f),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 16.dp),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = viewModel::previous) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = ControlTint)
                }
                IconButton(onClick = { viewModel.seekBy(-10_000) }) {
                    Icon(Icons.Rounded.Replay10, contentDescription = "Back 10 seconds", tint = ControlTint)
                }
                Box(
                    modifier = Modifier
                        .padding(horizontal = 6.dp)
                        .size(68.dp)
                        .shadow(12.dp, CircleShape)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                            )
                        )
                        .clickable(
                            onClickLabel = if (state.isPlaying) "Pause" else "Play",
                            onClick = viewModel::playPause,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(36.dp),
                    )
                }
                IconButton(onClick = { viewModel.seekBy(10_000) }) {
                    Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10 seconds", tint = ControlTint)
                }
                IconButton(onClick = viewModel::next) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = ControlTint)
                }
            }
        }

        // Bottom bar
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color.Black.copy(alpha = 0.38f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Column(Modifier.padding(horizontal = 8.dp, vertical = 2.dp)) {
                PlayerSeekBar(
                    positionMs = state.positionMs,
                    durationMs = state.durationMs,
                    bufferedMs = state.bufferedMs,
                    chapters = chapters,
                    enabled = state.durationMs > 0,
                    onDarkSurface = true,
                    onSeek = viewModel::seekTo,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    LabeledControl(label = "Lock", onClick = onLock) {
                        Icon(
                            Icons.Outlined.Lock,
                            contentDescription = "Lock controls. Tap the lock pill or press Back to unlock.",
                            tint = ControlTint,
                        )
                    }
                    var showRemaining by remember { mutableStateOf(false) }
                    Text(
                        text = if (showRemaining) {
                            formatRemaining(state.positionMs, state.durationMs)
                        } else {
                            formatTime(state.positionMs)
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = ControlTint,
                        modifier = Modifier
                            .clickable(role = Role.Button, onClickLabel = "Toggle remaining time") {
                                showRemaining = !showRemaining
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Text(
                        text = "/ ${formatTime(state.durationMs)}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = ControlTint.copy(alpha = 0.6f),
                    )
                    Spacer(Modifier.width(4.dp))
                    LabeledControl(label = "Speed", onClick = onSpeed) {
                        Text(
                            formatSpeed(state.speed),
                            color = ControlTint,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    LabeledControl(label = "Repeat", onClick = viewModel::cycleRepeat) {
                        Icon(
                            imageVector = when (state.repeatMode) {
                                Player.REPEAT_MODE_ONE -> Icons.Outlined.RepeatOne
                                else -> Icons.Outlined.Repeat
                            },
                            contentDescription = when (state.repeatMode) {
                                Player.REPEAT_MODE_ONE -> "Repeat one"
                                Player.REPEAT_MODE_ALL -> "Repeat all"
                                else -> "Repeat off"
                            },
                            tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) activeTint else ControlTint,
                        )
                    }
                    LabeledControl(label = "Shuffle", onClick = viewModel::toggleShuffle) {
                        Icon(
                            Icons.Outlined.Shuffle,
                            contentDescription = if (state.shuffle) "Shuffle on" else "Shuffle off",
                            tint = if (state.shuffle) activeTint else ControlTint,
                        )
                    }
                    LabeledControl(label = "Captions", onClick = viewModel::toggleCaptions) {
                        Icon(
                            Icons.Outlined.Subtitles,
                            contentDescription = "Captions",
                            tint = if (state.trackChoices.captionsEnabled && state.trackChoices.text.any { it.isSelected }) activeTint else ControlTint,
                        )
                    }
                    if (chapters.isNotEmpty()) {
                        LabeledControl(
                            label = "Prev ch.",
                            onClick = {
                                val previous = chapters.lastOrNull { it.startMs < state.positionMs - 3_000 }
                                viewModel.seekTo(previous?.startMs ?: 0L)
                            },
                        ) {
                            Icon(Icons.Outlined.FastRewind, contentDescription = "Previous chapter", tint = ControlTint)
                        }
                        LabeledControl(
                            label = "Next ch.",
                            onClick = {
                                chapters.firstOrNull { it.startMs > state.positionMs + 500 }?.let {
                                    viewModel.seekTo(it.startMs)
                                }
                            },
                        ) {
                            Icon(Icons.Outlined.FastForward, contentDescription = "Next chapter", tint = ControlTint)
                        }
                    }
                    LabeledControl(label = "Screen fit", onClick = onCycleScale) {
                        Icon(
                            Icons.Outlined.AspectRatio,
                            contentDescription = "Change screen fit",
                            tint = ControlTint,
                        )
                    }
                    LabeledControl(label = "Rotate", onClick = onRotate) {
                        Icon(
                            Icons.Outlined.ScreenRotation,
                            contentDescription = "Rotate screen",
                            tint = ControlTint,
                        )
                    }
                    LabeledControl(label = "Share", onClick = onShare) {
                        Icon(Icons.Outlined.Share, contentDescription = "Share media", tint = ControlTint)
                    }
                }
            }
        }
    }
}

@Composable
fun AudioTopBar(
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onQueue) {
            Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = "Playlist")
        }
        IconButton(onClick = onSettings) {
            Icon(Icons.Outlined.Tune, contentDescription = "Player settings")
        }
    }
}

/** A small icon button with a caption underneath, for the control bars. */
@Composable
private fun LabeledControl(
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { content() }
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 9.sp,
            color = ControlTint.copy(alpha = 0.85f),
            maxLines = 1,
        )
    }
}
