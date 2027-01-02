package com.ahadu.player.ui.screens

import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.ahadu.player.data.cleanTag
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.MediaTrack
import com.ahadu.player.ui.QueueUiState
import com.ahadu.player.ui.components.Artwork
import com.ahadu.player.ui.components.ModernDropdownMenu
import com.ahadu.player.ui.components.PillChip
import com.ahadu.player.ui.components.VideoThumbnail
import com.ahadu.player.ui.theme.auroraTriBrush
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush

@Composable
fun QueueScreen(
    viewModel: PlayerViewModel,
    queue: QueueUiState,
    modifier: Modifier = Modifier,
    onBrowseVideos: () -> Unit = {},
    onBrowseMusic: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lastCleared by viewModel.lastClearedQueue.collectAsStateWithLifecycle()
    val undoDepth by viewModel.undoDepth.collectAsStateWithLifecycle()
    val redoDepth by viewModel.redoDepth.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    val visible = remember(queue.items, query) {
        queue.items.withIndex()
            .filter { (_, track) ->
                query.isBlank() ||
                    track.title.contains(query, ignoreCase = true) ||
                    track.artist?.contains(query, ignoreCase = true) == true ||
                    track.album?.contains(query, ignoreCase = true) == true
            }
            .map { it.index to it.value }
    }

    val repeatLabel = when (state.repeatMode) {
        Player.REPEAT_MODE_ONE -> "Repeat one"
        Player.REPEAT_MODE_ALL -> "Repeat all"
        else -> "Repeat off"
    }

    Column(modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        Spacer(Modifier.height(16.dp))
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = colors.surfaceContainerLow.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, glassBorderBrush()),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colors.primary.copy(alpha = 0.26f),
                                colors.secondary.copy(alpha = 0.12f),
                                colors.surfaceContainerLow.copy(alpha = 0f),
                            )
                        )
                    )
                    .background(glassSheenBrush())
                    .padding(horizontal = 16.dp, vertical = 15.dp),
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GradientIconTile(
                            Icons.AutoMirrored.Rounded.QueueMusic,
                            size = 46.dp,
                            corner = 15.dp,
                            iconSize = 23.dp,
                        )
                        Spacer(Modifier.width(13.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Playlist",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                            )
                            Text(
                                "${queue.items.size} items · saved for next time",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = colors.primary.copy(alpha = 0.13f),
                        ) {
                            Text(
                                "${queue.items.size}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.10f))
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SavedPlaylists(viewModel, canSave = queue.items.isNotEmpty())
                        PillChip(
                            selected = undoDepth > 0,
                            onClick = viewModel::undoQueue,
                            leadingIcon = Icons.AutoMirrored.Rounded.Undo,
                            label = { Text("Undo") },
                        )
                        PillChip(
                            selected = redoDepth > 0,
                            onClick = viewModel::redoQueue,
                            leadingIcon = Icons.AutoMirrored.Rounded.Redo,
                            label = { Text("Redo") },
                        )
                    }

                    queue.current?.let { current ->
                        Spacer(Modifier.height(14.dp))
                        HorizontalDivider(color = colors.outline.copy(alpha = 0.10f))
                        Spacer(Modifier.height(12.dp))
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary,
                                            MaterialTheme.colorScheme.secondary,
                                            MaterialTheme.colorScheme.tertiary,
                                        )
                                    )
                                )
                                .background(glassSheenBrush())
                                .padding(14.dp),
                        ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (current.kind == MediaKind.Video) {
                            VideoThumbnail(
                                uri = current.uri,
                                modifier = Modifier.size(width = 88.dp, height = 56.dp),
                                corner = 14.dp,
                            )
                        } else {
                            Artwork(
                                uri = current.artworkUri,
                                title = current.title,
                                modifier = Modifier.size(56.dp),
                                corner = 16.dp,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Now playing",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f),
                            )
                            Text(
                                current.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                current.artist.cleanTag() ?: current.album.cleanTag() ?: current.folder ?: "",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.82f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            onClick = viewModel::playPause,
                            shape = RoundedCornerShape(50),
                            color = Color.White,
                            contentColor = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(46.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (state.isPlaying) "Pause" else "Play",
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.28f))
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(state.progress.coerceIn(0f, 1f))
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White)
                        )
                    }
                }
                    }
                }
            }
        }

        if (lastCleared != null) {
            Surface(
                color = colors.primary.copy(alpha = 0.10f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.18f)),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            ) {
                Row(
                    Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Playlist cleared",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = viewModel::undoClearQueue) { Text("Undo") }
                }
            }
        }

        if (queue.items.isEmpty()) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                GradientIconTile(
                    Icons.AutoMirrored.Rounded.QueueMusic,
                    size = 76.dp,
                    corner = 27.dp,
                    iconSize = 36.dp,
                    filled = true,
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "Your playlist is empty",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    "Play something from your library and it will show up here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradientActionButton(
                        onClick = onBrowseVideos,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Browse videos", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    }
                    Surface(
                        onClick = onBrowseMusic,
                        shape = RoundedCornerShape(16.dp),
                        color = colors.surfaceContainerLow.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, glassBorderBrush()),
                    ) {
                        Row(
                            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.LibraryMusic, contentDescription = null, modifier = Modifier.size(18.dp), tint = colors.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Browse music",
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                color = colors.onSurface,
                            )
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (searchOpen || query.isNotBlank()) {
                    LibrarySearchField(
                        query = query,
                        onQueryChange = { query = it },
                        placeholder = "Search playlist",
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { searchOpen = false; query = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close search")
                    }
                } else {
                    Text(
                        if (query.isBlank()) {
                            "${queue.items.size} in playlist"
                        } else {
                            "${visible.size} of ${queue.items.size} in playlist"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    Surface(
                        onClick = { searchOpen = true },
                        shape = RoundedCornerShape(15.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
                        modifier = Modifier.size(42.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Search, contentDescription = "Search", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                TextButton(onClick = viewModel::clearQueue) { Text("Clear all") }
            }

            if (visible.isEmpty()) {
                Text(
                    "No matches for \"$query\"",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
            ) {
                items(visible, key = { "${it.first}-${it.second.id}" }, contentType = { "queue_row" }) { (index, track) ->
                    QueueRow(
                        index = index,
                        track = track,
                        isCurrent = index == queue.index,
                        canMoveUp = index > 0,
                        canMoveDown = index < queue.items.lastIndex,
                        onPlay = { viewModel.playQueueItem(index) },
                        onMoveUp = { viewModel.moveQueueItem(index, index - 1) },
                        onMoveDown = { viewModel.moveQueueItem(index, index + 1) },
                        onRemove = { viewModel.removeQueueItem(index) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QueueRow(
    index: Int,
    track: MediaTrack,
    isCurrent: Boolean,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onPlay: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current

    val rowColors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (isCurrent) {
            rowColors.primary.copy(alpha = 0.10f)
        } else {
            rowColors.surfaceContainerLow.copy(alpha = 0.88f)
        },
        border = BorderStroke(
            1.dp,
            if (isCurrent) {
                androidx.compose.ui.graphics.SolidColor(rowColors.primary.copy(alpha = 0.38f))
            } else {
                glassBorderBrush(0.85f)
            }
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .combinedClickable(
                    onClickLabel = "Play ${track.title}",
                    onLongClickLabel = "Options for ${track.title}",
                    onClick = onPlay,
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        menuOpen = true
                    },
                )
                .padding(start = 10.dp, top = 9.dp, bottom = 9.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (isCurrent) {
                            Modifier.background(
                                Brush.linearGradient(
                                    listOf(rowColors.primary, rowColors.secondary, rowColors.tertiary)
                                )
                            )
                        } else {
                            Modifier.background(rowColors.surfaceContainerHigh.copy(alpha = 0.72f))
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = if (isCurrent) Color.White else rowColors.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(10.dp))
            if (track.kind == MediaKind.Video) {
                VideoThumbnail(
                    uri = track.uri,
                    modifier = Modifier.size(width = 68.dp, height = 44.dp),
                    corner = 13.dp,
                )
            } else {
                Artwork(
                    uri = track.artworkUri,
                    title = track.title,
                    modifier = Modifier.size(46.dp),
                    corner = 14.dp,
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrent) {
                        androidx.compose.ui.text.font.FontWeight.SemiBold
                    } else {
                        androidx.compose.ui.text.font.FontWeight.Medium
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    track.artist.cleanTag() ?: track.album.cleanTag() ?: track.folder ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrent) rowColors.primary.copy(alpha = 0.85f) else rowColors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isCurrent) {
                Box(
                    Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(auroraTriBrush()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = "Now playing",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options for ${track.title}")
                }
                ModernDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Play now") },
                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                        onClick = { menuOpen = false; onPlay() },
                    )
                    DropdownMenuItem(
                        text = { Text("Move up") },
                        enabled = canMoveUp,
                        onClick = { menuOpen = false; onMoveUp() },
                    )
                    DropdownMenuItem(
                        text = { Text("Move down") },
                        enabled = canMoveDown,
                        onClick = { menuOpen = false; onMoveDown() },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                    DropdownMenuItem(
                        text = { Text("Remove from playlist") },
                        onClick = { menuOpen = false; onRemove() },
                    )
                }
            }
        }
    }
}
