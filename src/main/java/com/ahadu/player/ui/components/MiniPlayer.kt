package com.ahadu.player.ui.components

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahadu.player.data.cleanTag
import com.ahadu.player.ui.PlayerUiState
import com.ahadu.player.ui.theme.auroraBrush
import com.ahadu.player.ui.theme.auroraTriBrush
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush

@Composable
fun MiniPlayer(
    state: PlayerUiState,
    videoUri: String? = null,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.hasMedia || state.title.isNullOrBlank()) return
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val lite = UiPerf.liteMode
    val shape = RoundedCornerShape(26.dp)
    val glow = if (lite) {
        Modifier
    } else {
        Modifier.shadow(
            elevation = 14.dp,
            shape = shape,
            clip = false,
            ambientColor = colors.primary.copy(alpha = 0.23f),
            spotColor = colors.primary.copy(alpha = 0.18f),
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(glow)
            .clip(shape)
            .background(colors.surfaceContainerLow.copy(alpha = if (lite) 0.98f else 0.92f), shape)
            .then(if (lite) Modifier else Modifier.background(glassSheenBrush(), shape))
            .border(1.dp, glassBorderBrush(), shape),
    ) {
        // Slim gradient progress line along the top edge.
        Box(
            Modifier
                .fillMaxWidth()
                .height(3.dp)
                .background(colors.outline.copy(alpha = 0.22f))
        ) {
            Box(
                Modifier
                    .fillMaxWidth(state.progress.coerceIn(0f, 1f))
                    .fillMaxHeight()
                    .background(auroraTriBrush())
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = "Open player") {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpen()
                }
                .padding(start = 10.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, glassBorderBrush(0.8f), RoundedCornerShape(16.dp)),
            ) {
                if (state.hasVideo && !state.isLive && videoUri != null) {
                    VideoThumbnail(
                        uri = videoUri,
                        modifier = Modifier.size(48.dp),
                        corner = 16.dp,
                    )
                } else {
                    Artwork(
                        uri = state.artworkUri,
                        title = state.title ?: "",
                        modifier = Modifier.size(48.dp),
                        corner = 16.dp,
                        isVideo = state.hasVideo,
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = state.title ?: "Nothing playing",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = state.artist.cleanTag() ?: state.album.cleanTag() ?: "Now playing",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (state.isPlaying) {
                EqualizerBars(
                    playing = true,
                    barCount = 4,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .width(20.dp)
                        .height(16.dp),
                )
            }
            val playShape = CircleShape
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .then(
                        if (lite) {
                            Modifier
                        } else {
                            Modifier.shadow(
                                elevation = 8.dp,
                                shape = playShape,
                                clip = false,
                                ambientColor = colors.primary.copy(alpha = 0.39f),
                                spotColor = colors.primary.copy(alpha = 0.36f),
                            )
                        }
                    )
                    .clip(playShape)
                    .background(auroraBrush())
                    .clickable(role = Role.Button) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onPlayPause()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                    tint = colors.onPrimary,
                    modifier = Modifier.size(24.dp),
                )
            }
            IconButton(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onNext()
                }
            ) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = "Next",
                    tint = colors.onSurfaceVariant,
                )
            }
        }
    }
}
