package com.ahadu.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.MediaTrack
import com.ahadu.player.data.cleanTag
import com.ahadu.player.ui.components.Artwork
import com.ahadu.player.ui.components.VideoThumbnail

/**
 * Full playlist manager: save the current queue, create empty playlists,
 * rename, delete, reorder tracks, and add tracks from anywhere in the library.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedPlaylists(viewModel: PlayerViewModel, canSave: Boolean) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val deviceMedia by viewModel.deviceMedia.collectAsStateWithLifecycle()
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val privateIds by viewModel.privateIds.collectAsStateWithLifecycle()

    val visiblePlaylists = remember(playlists, privateIds) {
        playlists.mapValues { (_, tracks) -> tracks.filterNot { it.id in privateIds } }
    }

    val libraryTracks = remember(deviceMedia, localTracks, privateIds) {
        (deviceMedia.audio + deviceMedia.videos + localTracks)
            .distinctBy { it.id }
            .filterNot { it.id in privateIds }
    }

    var savingQueue by remember { mutableStateOf(false) }
    var creatingNew by remember { mutableStateOf(false) }
    var browsing by remember { mutableStateOf(false) }
    var editingPlaylist by remember { mutableStateOf<String?>(null) }
    var renamingPlaylist by remember { mutableStateOf<String?>(null) }
    var pickingForPlaylist by remember { mutableStateOf<String?>(null) }
    var deletingPlaylist by remember { mutableStateOf<String?>(null) }

    deletingPlaylist?.let { title ->
        AlertDialog(
            onDismissRequest = { deletingPlaylist = null },
            title = { Text("Delete playlist?") },
            text = { Text("\"$title\" will be deleted. Your media files stay on the phone.") },
            confirmButton = {
                TextButton(onClick = { viewModel.deletePlaylist(title); deletingPlaylist = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deletingPlaylist = null }) { Text("Cancel") } },
        )
    }
    var name by remember { mutableStateOf("") }

    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilledTonalButton(
            onClick = { name = ""; savingQueue = true },
            enabled = canSave,
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Save", style = MaterialTheme.typography.labelMedium)
        }
        FilledTonalButton(
            onClick = { browsing = true },
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("My playlists", style = MaterialTheme.typography.labelMedium)
        }
    }

    if (savingQueue) {
        AlertDialog(
            onDismissRequest = { savingQueue = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Save to playlist") },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(40) },
                        label = { Text("Playlist name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (name.trim() in playlists) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "This replaces the existing playlist with the same name.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.savePlaylist(name); savingQueue = false },
                    enabled = name.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { savingQueue = false }) { Text("Cancel") } },
        )
    }

    if (creatingNew) {
        AlertDialog(
            onDismissRequest = { creatingNew = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("New playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("Playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = name.trim()
                        viewModel.createPlaylist(target)
                        creatingNew = false
                        editingPlaylist = target
                    },
                    enabled = name.isNotBlank() && name.trim() !in playlists,
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { creatingNew = false }) { Text("Cancel") } },
        )
    }

    renamingPlaylist?.let { oldName ->
        AlertDialog(
            onDismissRequest = { renamingPlaylist = null },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Rename playlist") },
            text = {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(40) },
                    label = { Text("New name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val target = name.trim()
                        viewModel.renamePlaylist(oldName, target)
                        if (editingPlaylist == oldName) editingPlaylist = target
                        renamingPlaylist = null
                    },
                    enabled = name.isNotBlank() && name.trim() != oldName && name.trim() !in playlists,
                ) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { renamingPlaylist = null }) { Text("Cancel") } },
        )
    }

    if (browsing) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val colors = MaterialTheme.colorScheme
        ModalBottomSheet(
            onDismissRequest = { browsing = false; editingPlaylist = null },
            sheetState = sheetState,
            containerColor = colors.background,
            shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
            dragHandle = { BottomSheetDefaults.DragHandle(color = colors.outline.copy(alpha = 0.45f)) },
        ) {
            val activeName = editingPlaylist
            if (activeName == null) {
                // Playlist list
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("My playlists", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${playlists.size} saved · reorder, rename & add from library",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        FilledTonalButton(
                            onClick = { name = ""; creatingNew = true },
                            shape = RoundedCornerShape(50),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New")
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    if (playlists.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = colors.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(36.dp),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("No playlists yet", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Create a playlist or add songs from anywhere in your library.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(visiblePlaylists.entries.toList(), key = { it.key }) { (title, tracks) ->
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = colors.surface,
                                    border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.14f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { editingPlaylist = title },
                                ) {
                                    Row(
                                        Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Text(
                                                "${tracks.size} ${if (tracks.size == 1) "item" else "items"}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                viewModel.playPlaylist(title)
                                                browsing = false
                                            },
                                            enabled = tracks.isNotEmpty(),
                                        ) {
                                            Icon(
                                                Icons.Rounded.PlayArrow,
                                                contentDescription = "Play $title",
                                                tint = if (tracks.isNotEmpty()) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.35f),
                                            )
                                        }
                                        IconButton(onClick = { name = title; renamingPlaylist = title }) {
                                            Icon(
                                                Icons.Rounded.Edit,
                                                contentDescription = "Rename $title",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        IconButton(onClick = { deletingPlaylist = title }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete $title",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Playlist editor
                val tracks = visiblePlaylists[activeName].orEmpty()
                var selectionMode by remember(activeName) { mutableStateOf(false) }
                var selectedIndices by remember(activeName) { mutableStateOf(setOf<Int>()) }
                var draggingIndex by remember(activeName) { mutableStateOf<Int?>(null) }
                var dragOffset by remember(activeName) { mutableStateOf(0f) }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 24.dp),
                ) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { editingPlaylist = null }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to playlists")
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                activeName,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${tracks.size} ${if (tracks.size == 1) "item" else "items"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                        IconButton(onClick = { name = activeName; renamingPlaylist = activeName }) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Rename playlist")
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { viewModel.playPlaylist(activeName); browsing = false },
                            enabled = tracks.isNotEmpty() && !selectionMode,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play all")
                        }
                        FilledTonalButton(
                            onClick = { pickingForPlaylist = activeName },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedButton(
                            onClick = {
                                selectionMode = !selectionMode
                                selectedIndices = emptySet()
                            },
                            shape = RoundedCornerShape(50),
                        ) { Text(if (selectionMode) "Done" else "Select") }
                        if (selectionMode) {
                            OutlinedButton(
                                onClick = {
                                    selectedIndices = if (selectedIndices.size == tracks.size) emptySet() else tracks.indices.toSet()
                                },
                                shape = RoundedCornerShape(50),
                            ) { Text(if (selectedIndices.size == tracks.size) "Clear all" else "Select all") }
                            FilledTonalButton(
                                onClick = {
                                    selectedIndices.sortedDescending().forEach { idx ->
                                        viewModel.removeTrackFromPlaylist(activeName, idx)
                                    }
                                    selectedIndices = emptySet()
                                    selectionMode = false
                                },
                                enabled = selectedIndices.isNotEmpty(),
                                shape = RoundedCornerShape(50),
                            ) { Text("Remove (${selectedIndices.size})") }
                        } else {
                            Text(
                                "Tip: long-press and drag an item to reorder.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (tracks.isEmpty()) {
                        Text(
                            "This playlist is empty. Tap \"Add tracks\" to pick songs or videos from your library.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 20.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 380.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            itemsIndexed(tracks, key = { idx, t -> "$idx-${t.id}" }) { index, track ->
                                val isSelected = index in selectedIndices
                                val isDragging = draggingIndex == index
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = when {
                                        isDragging -> colors.primary.copy(alpha = 0.12f)
                                        isSelected -> colors.secondaryContainer.copy(alpha = 0.55f)
                                        else -> colors.surface
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .zIndex(if (isDragging) 1f else 0f)
                                        .graphicsLayer { translationY = if (isDragging) dragOffset else 0f }
                                        .pointerInput(activeName, index, tracks.size, selectionMode) {
                                            if (selectionMode) return@pointerInput
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = {
                                                    draggingIndex = index
                                                    dragOffset = 0f
                                                },
                                                onDragEnd = {
                                                    draggingIndex = null
                                                    dragOffset = 0f
                                                },
                                                onDragCancel = {
                                                    draggingIndex = null
                                                    dragOffset = 0f
                                                },
                                                onDrag = { change, dragAmount ->
                                                    change.consume()
                                                    val current = draggingIndex ?: return@detectDragGesturesAfterLongPress
                                                    dragOffset += dragAmount.y
                                                    val threshold = 72.dp.toPx()
                                                    val moved = (dragOffset / threshold).toInt()
                                                    if (moved != 0) {
                                                        val target = (current + moved).coerceIn(0, tracks.lastIndex)
                                                        if (target != current) {
                                                            viewModel.moveTrackInPlaylist(activeName, current, target)
                                                            draggingIndex = target
                                                            dragOffset -= (target - current) * threshold
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                        .clickable {
                                            if (selectionMode) {
                                                selectedIndices = if (isSelected) selectedIndices - index else selectedIndices + index
                                            } else {
                                                viewModel.playPlaylist(activeName, index)
                                                browsing = false
                                            }
                                        },
                                ) {
                                    Row(
                                        Modifier.padding(start = 10.dp, end = 2.dp, top = 6.dp, bottom = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (selectionMode) {
                                            Checkbox(
                                                checked = isSelected,
                                                onCheckedChange = {
                                                    selectedIndices = if (it) selectedIndices + index else selectedIndices - index
                                                },
                                            )
                                        }
                                        if (track.kind == MediaKind.Video) {
                                            VideoThumbnail(
                                                uri = track.uri,
                                                modifier = Modifier.size(width = 48.dp, height = 34.dp),
                                                corner = 8.dp,
                                            )
                                        } else {
                                            Artwork(
                                                uri = track.artworkUri,
                                                title = track.title,
                                                modifier = Modifier.size(38.dp),
                                                corner = 10.dp,
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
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
                                        if (!selectionMode) {
                                            IconButton(
                                                onClick = { viewModel.moveTrackInPlaylist(activeName, index, index - 1) },
                                                enabled = index > 0,
                                                modifier = Modifier.size(36.dp),
                                            ) {
                                                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = { viewModel.moveTrackInPlaylist(activeName, index, index + 1) },
                                                enabled = index < tracks.lastIndex,
                                                modifier = Modifier.size(36.dp),
                                            ) {
                                                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = { viewModel.removeTrackFromPlaylist(activeName, index) },
                                                modifier = Modifier.size(36.dp),
                                            ) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove", modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pickingForPlaylist?.let { targetPlaylist ->
        LibraryTrackPickerDialog(
            playlistName = targetPlaylist,
            tracks = libraryTracks,
            existingIds = visiblePlaylists[targetPlaylist].orEmpty().map { it.id }.toSet(),
            onAdd = { selected ->
                viewModel.addTracksToPlaylist(targetPlaylist, selected)
                pickingForPlaylist = null
            },
            onDismiss = { pickingForPlaylist = null },
        )
    }
}

@Composable
private fun LibraryTrackPickerDialog(
    playlistName: String,
    tracks: List<MediaTrack>,
    existingIds: Set<String>,
    onAdd: (List<MediaTrack>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    val filtered = remember(tracks, query) {
        tracks.filter {
            query.isBlank() ||
                it.title.contains(query, ignoreCase = true) ||
                it.artist?.contains(query, ignoreCase = true) == true ||
                it.album?.contains(query, ignoreCase = true) == true
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Add to \"$playlistName\"") },
        text = {
            Column(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Search library") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                if (filtered.isEmpty()) {
                    Text(
                        "No matching tracks found.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 300.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(filtered, key = { it.id }) { track ->
                            val alreadyIn = track.id in existingIds
                            val checked = alreadyIn || track.id in selectedIds
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !alreadyIn) {
                                        selectedIds = if (track.id in selectedIds) {
                                            selectedIds - track.id
                                        } else {
                                            selectedIds + track.id
                                        }
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    enabled = !alreadyIn,
                                    onCheckedChange = {
                                        if (!alreadyIn) {
                                            selectedIds = if (it) selectedIds + track.id else selectedIds - track.id
                                        }
                                    },
                                )
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        track.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        if (alreadyIn) "Already in playlist"
                                        else track.artist.cleanTag() ?: track.album.cleanTag() ?: (if (track.kind == MediaKind.Video) "Video" else "Audio"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(tracks.filter { it.id in selectedIds }) },
                enabled = selectedIds.isNotEmpty(),
            ) {
                Text(if (selectedIds.isEmpty()) "Add" else "Add (${selectedIds.size})")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Dialog invoked from any track menu in the library to add that item to a playlist. */
@Composable
fun AddToPlaylistDialog(
    track: MediaTrack,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val privateIds by viewModel.privateIds.collectAsStateWithLifecycle()
    val visiblePlaylists = remember(playlists, privateIds) {
        playlists.mapValues { (_, tracks) -> tracks.filterNot { it.id in privateIds } }
    }
    var newName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                "Add to playlist",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it.take(40) },
                        label = { Text("New playlist") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    FilledTonalButton(
                        onClick = {
                            viewModel.addTrackToPlaylist(newName.trim(), track)
                            onDismiss()
                        },
                        enabled = newName.isNotBlank(),
                        shape = RoundedCornerShape(50),
                    ) { Text("Add") }
                }
                if (playlists.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    LazyColumn(Modifier.heightIn(max = 220.dp)) {
                        items(visiblePlaylists.entries.toList(), key = { it.key }) { (title, tracks) ->
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        viewModel.addTrackToPlaylist(title, track)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                Text(
                                    "${tracks.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
