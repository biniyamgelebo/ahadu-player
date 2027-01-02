package com.ahadu.player.ui.player

import com.ahadu.player.data.cleanTag
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.Chapter
import com.ahadu.player.data.MediaKind
import com.ahadu.player.ui.PlayerUiState
import com.ahadu.player.ui.QueueUiState
import com.ahadu.player.ui.components.Artwork
import com.ahadu.player.ui.components.EqualizerBars
import com.ahadu.player.ui.components.FavoriteIconButton
import com.ahadu.player.ui.components.rememberReducedMotion
import com.ahadu.player.ui.theme.auroraBrush
import com.ahadu.player.ui.theme.auroraTriBrush
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush
import com.ahadu.player.ui.theme.rememberArtworkPalette
import com.ahadu.player.util.formatSpeed
import com.ahadu.player.util.formatTime

@Composable
fun AudioStage(
    state: PlayerUiState,
    queue: QueueUiState,
    chapters: List<Chapter>,
    viewModel: PlayerViewModel,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onSpeed: () -> Unit,
    onQueue: () -> Unit,
    onLyrics: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        // Dark hero header behind the top bar and artwork, fading into the page.
        val headerHeight = 88.dp + (maxWidth - 48.dp) * 0.74f + 150.dp
        // Living background: colors from the album art, slowly breathing.
        val (artA, artB) = rememberArtworkPalette(state.artworkUri)
        val reducedMotion = rememberReducedMotion()
        // Animate the artwork tint only during active playback. Paused screens
        // and reduced-motion mode remain static to save battery and frame work.
        val phaseState = remember { Animatable(0.35f) }
        LaunchedEffect(state.isPlaying, reducedMotion) {
            if (!state.isPlaying || reducedMotion) {
                phaseState.snapTo(0.35f)
            } else {
                while (true) {
                    phaseState.animateTo(1f, tween(8000, easing = LinearEasing))
                    phaseState.animateTo(0f, tween(8000, easing = LinearEasing))
                }
            }
        }
        val phase = phaseState.value
        val shift = if (reducedMotion) 0.35f else phase
        // Follow the theme: pastel tints on light, rich dark tones on dark.
        val darkTheme = colors.background.luminance() < 0.5f
        val topColor = lerp(
            artA.toned(if (darkTheme) 0.62f else 0.80f, darkTheme),
            artB.toned(if (darkTheme) 0.62f else 0.80f, darkTheme),
            shift,
        )
        val midColor = lerp(
            artB.toned(if (darkTheme) 0.5f else 0.88f, darkTheme),
            artA.toned(if (darkTheme) 0.5f else 0.88f, darkTheme),
            shift,
        )
        val headerFraction = (headerHeight / maxHeight).coerceIn(0.25f, 0.95f)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to topColor,
                    headerFraction * 0.55f to midColor,
                    headerFraction to colors.background,
                    1f to colors.background,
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
                            listOf(artA.copy(alpha = 0.40f), Color.Transparent)
                        )
                    )
            )
            Artwork(
                uri = state.artworkUri,
                title = state.title ?: "",
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp)
                    .shadow(if (darkTheme) 22.dp else 10.dp, RoundedCornerShape(30.dp), clip = false)
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.35f),
                        RoundedCornerShape(30.dp),
                    ),
                corner = 30.dp,
                isVideo = state.hasVideo,
            )
        }

        Spacer(Modifier.height(22.dp))
        val statusLabel = when {
            state.isLoading -> "Loading"
            state.isPlaying -> "Playing"
            else -> "Paused"
        }
        Surface(
            shape = RoundedCornerShape(50),
            color = colors.surfaceContainerLow.copy(alpha = 0.72f),
            border = BorderStroke(1.dp, glassBorderBrush(0.8f)),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Box(
                    Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.isPlaying) colors.primary
                            else colors.onSurfaceVariant.copy(alpha = 0.55f)
                        )
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    statusLabel.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.sp,
                    color = if (state.isPlaying) colors.primary else colors.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = state.title ?: "Nothing playing",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val subtitle = state.artist.cleanTag() ?: state.album.cleanTag()
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.titleSmall,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (state.hasMedia) {
            Spacer(Modifier.height(10.dp))
            FavoriteIconButton(
                isFavorite = isFavorite,
                itemLabel = state.title ?: "current track",
                onClick = onToggleFavorite,
            )
        }

        Spacer(Modifier.height(14.dp))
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
                .height(42.dp),
        )
        Spacer(Modifier.height(10.dp))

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

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TonalControl(
                icon = Icons.Rounded.Shuffle,
                label = if (state.shuffle) "Shuffle on" else "Shuffle off",
                active = state.shuffle,
                onClick = viewModel::toggleShuffle,
            )
            AudioSkipButton(Icons.Rounded.SkipPrevious, "Previous", viewModel::previous)
            Box(
                modifier = Modifier
                    .size(82.dp)
                    .shadow(
                        elevation = 20.dp,
                        shape = CircleShape,
                        clip = false,
                        ambientColor = colors.primary.copy(alpha = 0.65f),
                        spotColor = colors.primary.copy(alpha = 0.55f),
                    )
                    .clip(CircleShape)
                    .background(auroraTriBrush())
                    .background(glassSheenBrush())
                    .border(1.dp, Color.White.copy(alpha = 0.32f), CircleShape)
                    .clickable(
                        onClickLabel = if (state.isPlaying) "Pause" else "Play",
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            viewModel.playPause()
                        },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp),
                )
            }
            AudioSkipButton(Icons.Rounded.SkipNext, "Next", viewModel::next)
            TonalControl(
                icon = if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                label = when (state.repeatMode) {
                    Player.REPEAT_MODE_ONE -> "Repeat one"
                    Player.REPEAT_MODE_ALL -> "Repeat all"
                    else -> "Repeat off"
                },
                active = state.repeatMode != Player.REPEAT_MODE_OFF,
                onClick = viewModel::cycleRepeat,
            )
        }

        Spacer(Modifier.height(18.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PillButton(
                label = formatSpeed(state.speed),
                icon = Icons.Rounded.Speed,
                onClick = onSpeed,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            PillButton(
                label = "Lyrics",
                icon = Icons.Rounded.Lyrics,
                onClick = onLyrics,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            PillButton(
                label = "Playlist",
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                onClick = onQueue,
                modifier = Modifier.weight(1f),
            )
        }

        if (queue.upNext.isNotEmpty()) {
            Spacer(Modifier.height(24.dp))
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, glassBorderBrush()),
                modifier = Modifier.fillMaxWidth(),
            ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(glassSheenBrush())
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            ) {
                Text("Up next", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                queue.upNext.take(4).forEachIndexed { offset, track ->
                    val index = queue.index + 1 + offset
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClickLabel = "Play ${track.title}") {
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                viewModel.playQueueItem(index)
                            }
                            .padding(vertical = 9.dp),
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
                                track.artist.cleanTag() ?: track.album.cleanTag() ?: "",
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
}

/** A compact tonal button used for secondary transport controls. */
@Composable
private fun TonalControl(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
        FilledIconButton(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
            modifier = Modifier.size(46.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = if (active) {
                    colors.primary.copy(alpha = 0.18f)
                } else {
                    colors.surfaceContainerHigh.copy(alpha = 0.72f)
                },
                contentColor = if (active) colors.primary else colors.onSurfaceVariant,
            ),
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(22.dp))
        }
        Text(
            label.substringBefore(' '),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** A wide pill button for the secondary actions under the transport. */
@Composable
private fun PillButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = RoundedCornerShape(50),
        color = colors.surfaceContainerLow.copy(alpha = 0.86f),
        border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
        modifier = modifier.height(46.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .background(glassSheenBrush()),
        ) {
            Icon(icon, contentDescription = null, tint = colors.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Blends a color toward white or black so text stays readable in both themes. */
private fun Color.toned(amount: Float, dark: Boolean): Color =
    lerp(this, if (dark) Color.Black else Color.White, amount.coerceIn(0f, 1f))

/** Round skip button that matches the main play button. */
@Composable
private fun AudioSkipButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        shape = CircleShape,
        color = colors.surfaceContainerHigh.copy(alpha = 0.78f),
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
        modifier = Modifier.size(50.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(30.dp))
        }
    }
}
