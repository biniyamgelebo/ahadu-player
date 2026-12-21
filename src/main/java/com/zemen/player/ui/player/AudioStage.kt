package com.zemen.player.ui.player

import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.zemen.player.PlayerViewModel
import com.zemen.player.data.Chapter
import com.zemen.player.data.MediaKind
import com.zemen.player.ui.PlayerUiState
import com.zemen.player.ui.QueueUiState
import com.zemen.player.ui.components.Artwork
import com.zemen.player.ui.components.EqualizerBars
import com.zemen.player.util.formatSpeed
import com.zemen.player.util.formatTime

@Composable
fun AudioStage(
    state: PlayerUiState,
    queue: QueueUiState,
    chapters: List<Chapter>,
    viewModel: PlayerViewModel,
    onSpeed: () -> Unit,
    onQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        colors.primary.copy(alpha = 0.20f),
                        colors.background,
                        colors.background,
                    )
                )
            )
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp)
            .padding(top = 88.dp, bottom = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.74f)
                .aspectRatio(1f),
            contentAlignment = Alignment.Center,
        ) {
            // Soft accent glow behind the artwork
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(10.dp)
                    .background(
                        Brush.radialGradient(
                            listOf(colors.primary.copy(alpha = 0.22f), Color.Transparent)
                        )
                    )
            )
            Artwork(
                uri = state.artworkUri,
                title = state.title ?: "",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
                    .shadow(22.dp, RoundedCornerShape(30.dp), clip = false)
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.35f),
                        RoundedCornerShape(30.dp),
                    ),
                corner = 30.dp,
                isVideo = state.hasVideo,
            )
        }

        Spacer(Modifier.height(26.dp))
        Text(
            text = state.title ?: "Nothing playing",
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val subtitle = listOfNotNull(state.artist, state.album)
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() && !it.equals("<unknown>", true) && !it.equals("unknown artist", true) }
        if (subtitle != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(18.dp))
        if (state.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                strokeWidth = 2.dp,
                color = colors.primary,
            )
            Spacer(Modifier.height(8.dp))
        }
        EqualizerBars(
            playing = state.isPlaying,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
        )
        Spacer(Modifier.height(8.dp))

        PlayerSeekBar(
            positionMs = state.positionMs,
            durationMs = state.durationMs,
            bufferedMs = state.bufferedMs,
            chapters = chapters,
            enabled = state.durationMs > 0,
            onSeek = viewModel::seekTo,
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                formatTime(state.positionMs),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = colors.onSurfaceVariant,
            )
            Text(
                formatTime(state.durationMs),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = colors.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CaptionedControl(label = "Shuffle") {
                IconButton(onClick = viewModel::toggleShuffle) {
                                Icon(
                                    Icons.Rounded.Shuffle,
                                    contentDescription = if (state.shuffle) "Shuffle on" else "Shuffle off",
                                    tint = if (state.shuffle) colors.primary else colors.onSurfaceVariant,
                                )
                            }
            }
            CaptionedControl(label = "Previous") {
                IconButton(onClick = viewModel::previous) {
                                Icon(Icons.Outlined.SkipPrevious, contentDescription = "Previous", modifier = Modifier.size(32.dp))
                            }
            }
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .shadow(14.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(colors.primary, colors.secondary)))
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
                    modifier = Modifier.size(38.dp),
                )
            }
            CaptionedControl(label = "Next") {
                IconButton(onClick = viewModel::next) {
                                Icon(Icons.Outlined.SkipNext, contentDescription = "Next", modifier = Modifier.size(32.dp))
                            }
            }
            CaptionedControl(label = "Repeat") {
                IconButton(onClick = viewModel::cycleRepeat) {
                                Icon(
                                    imageVector = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                    contentDescription = when (state.repeatMode) {
                                        Player.REPEAT_MODE_ONE -> "Repeat one"
                                        Player.REPEAT_MODE_ALL -> "Repeat all"
                                        else -> "Repeat off"
                                    },
                                    tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) colors.primary else colors.onSurfaceVariant,
                                )
                            }
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val chipColors = AssistChipDefaults.assistChipColors(
                containerColor = colors.surface.copy(alpha = 0.75f),
                labelColor = colors.onSurface,
                leadingIconContentColor = colors.primary,
            )
            val chipBorder = AssistChipDefaults.assistChipBorder(
                enabled = true,
                borderColor = colors.outline.copy(alpha = 0.25f),
            )
            AssistChip(
                onClick = onSpeed,
                label = { Text(formatSpeed(state.speed)) },
                colors = chipColors,
                border = chipBorder,
            )
            AssistChip(
                onClick = onQueue,
                label = { Text("Playlist") },
                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                colors = chipColors,
                border = chipBorder,
            )
        }

        if (queue.upNext.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text("Up next", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                queue.upNext.take(4).forEachIndexed { offset, track ->
                    val index = queue.index + 1 + offset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = "Play ${track.title}") { viewModel.playQueueItem(index) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Artwork(
                            uri = track.artworkUri,
                            title = track.title,
                            modifier = Modifier.size(40.dp),
                            corner = 10.dp,
                            isVideo = track.kind == MediaKind.Video,
                        )
                        Spacer(Modifier.size(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                track.title,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                track.artist ?: track.album ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = colors.onSurfaceVariant)
                    }
                }
            }
            }
        }
    }
}

/** An icon button with a caption underneath, so each control is easy to learn. */
@Composable
private fun CaptionedControl(label: String, content: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        content()
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
