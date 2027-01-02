package com.ahadu.player.ui.screens

import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.MediaTrack
import com.ahadu.player.ui.components.Artwork
import com.ahadu.player.ui.components.FolderDestination
import com.ahadu.player.ui.components.MoveToFolderSheet
import com.ahadu.player.ui.components.PillChip
import com.ahadu.player.ui.components.VideoThumbnail
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush

private enum class PrivateSort(val label: String) { Name("Name"), Newest("Newest"), Size("Size") }

private enum class PrivateDialog { Move, Rename, Delete, Details }

private const val PRIVATE_ROOT_ID = "__private_root__"

/** Modern folders, sorting, search, thumbnails and multi-select for private items. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PrivateFileManager(
    tracks: List<MediaTrack>,
    viewModel: PlayerViewModel,
    onUnhide: (List<MediaTrack>) -> Unit,
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val listMaxHeight = (configuration.screenHeightDp * 0.55f).dp
    val colors = MaterialTheme.colorScheme
    var folder by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(emptySet<String>()) }
    var sort by remember { mutableStateOf(PrivateSort.Name) }
    var query by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf<PrivateDialog?>(null) }
    var input by remember { mutableStateOf("") }

    var sizeById by remember(tracks) { mutableStateOf(emptyMap<String, Long>()) }
    LaunchedEffect(tracks) {
        sizeById = withContext(Dispatchers.IO) {
            tracks.associate { it.id to viewModel.privateFileSize(it) }
        }
    }

    val chosen = remember(tracks, selected) { tracks.filter { it.id in selected } }
    val tracksByFolder = remember(tracks) { tracks.groupBy { it.folder } }
    val folders = remember(tracksByFolder) {
        tracksByFolder.keys.filterNotNull().sortedBy { it.lowercase() }
    }
    val searching = query.isNotBlank()
    val shown = remember(tracks, query, folder, sort, sizeById) {
        tracks
            .filter { if (searching) it.title.contains(query.trim(), true) else it.folder == folder }
            .let { list ->
                when (sort) {
                    PrivateSort.Name -> list.sortedBy { it.title.lowercase() }
                    PrivateSort.Newest -> list.sortedByDescending { it.dateAddedMs ?: 0L }
                    PrivateSort.Size -> list.sortedByDescending { sizeById[it.id] ?: 0L }
                }
            }
    }

    BackHandler(enabled = selected.isNotEmpty() || folder != null) {
        if (selected.isNotEmpty()) selected = emptySet() else folder = null
    }

    fun toggle(id: String) {
        selected = if (id in selected) selected - id else selected + id
    }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {


        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PrivateSort.entries.forEach { option ->
                PillChip(
                    selected = sort == option,
                    onClick = { sort = option },
                    label = { Text(option.label, style = MaterialTheme.typography.labelMedium) },
                )
            }
            if (shown.isNotEmpty()) {
                val allSelected = shown.all { it.id in selected }
                PillChip(
                    selected = allSelected,
                    onClick = {
                        selected = if (allSelected) emptySet() else shown.map { it.id }.toSet()
                    },
                    leadingIcon = Icons.Rounded.SelectAll,
                    label = { Text(if (allSelected) "Clear" else "Select all", style = MaterialTheme.typography.labelMedium) },
                )
            }
        }

        AnimatedVisibility(visible = chosen.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.primary.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.34f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier
                        .background(glassSheenBrush())
                        .padding(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${chosen.size} selected",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.primary,
                            modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { selected = emptySet() }) {
                            Text("Clear")
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PrivateActionChip(Icons.AutoMirrored.Rounded.DriveFileMove, "Move") {
                            dialog = PrivateDialog.Move
                        }
                        PrivateActionChip(Icons.Rounded.Visibility, "Unhide") {
                            onUnhide(chosen)
                            selected = emptySet()
                        }
                        if (chosen.size == 1) {
                            PrivateActionChip(Icons.Rounded.DriveFileRenameOutline, "Rename") {
                                input = chosen[0].title
                                dialog = PrivateDialog.Rename
                            }
                            PrivateActionChip(Icons.Rounded.Info, "Details") {
                                dialog = PrivateDialog.Details
                            }
                        }
                        PrivateActionChip(Icons.Rounded.DeleteOutline, "Delete", destructive = true) {
                            dialog = PrivateDialog.Delete
                        }
                    }
                }
            }
        }

        if (!searching) {
            val current = folder
            if (current != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = colors.surfaceContainerLow.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, glassBorderBrush()),
                    onClick = { folder = null; selected = emptySet() },
                ) {
                    Row(
                        Modifier
                            .background(glassSheenBrush())
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Private",
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurfaceVariant,
                        )
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            current,
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.onSurface,
                        )
                    }
                }
            } else if (folders.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    folders.forEach { name ->
                        val items = tracksByFolder[name].orEmpty()
                        val totalBytes = items.sumOf { sizeById[it.id] ?: 0L }
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = colors.surfaceContainerLow.copy(alpha = 0.88f),
                            border = BorderStroke(1.dp, glassBorderBrush()),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(22.dp))
                                .combinedClickable(onClick = { folder = name; selected = emptySet() }),
                        ) {
                            Row(
                                Modifier
                                    .background(glassSheenBrush())
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.primary.copy(alpha = 0.16f))
                                        .border(1.dp, glassBorderBrush(0.6f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(name, style = MaterialTheme.typography.titleMedium)
                                    val sizeLabel = if (totalBytes > 0) " · ${Formatter.formatShortFileSize(context, totalBytes)}" else ""
                                    Text(
                                        "${items.size} ${if (items.size == 1) "item" else "items"}$sizeLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.onSurfaceVariant,
                                    )
                                }
                                Icon(
                                    Icons.Rounded.ChevronRight,
                                    contentDescription = null,
                                    tint = colors.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.heightIn(max = listMaxHeight),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(shown, key = { it.id }, contentType = { "private_track" }) { track ->
                val isSelected = track.id in selected
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (isSelected) colors.primary.copy(alpha = 0.12f) else colors.surfaceContainerLow.copy(alpha = 0.88f),
                    border = BorderStroke(
                        if (isSelected) 1.5.dp else 1.dp,
                        if (isSelected) {
                            androidx.compose.ui.graphics.SolidColor(colors.primary.copy(alpha = 0.5f))
                        } else {
                            glassBorderBrush(0.85f)
                        },
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .combinedClickable(
                            onClick = { if (selected.isEmpty()) viewModel.playNow(track) else toggle(track.id) },
                            onLongClick = { toggle(track.id) },
                        ),
                ) {
                    Row(
                        Modifier
                            .background(glassSheenBrush())
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (track.kind == MediaKind.Video) {
                            VideoThumbnail(
                                uri = track.uri,
                                modifier = Modifier.size(52.dp),
                                corner = 12.dp,
                            )
                        } else {
                            Artwork(
                                uri = track.artworkUri,
                                title = track.title,
                                modifier = Modifier.size(52.dp),
                                corner = 12.dp,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                track.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            val size = sizeById[track.id] ?: 0L
                            val subtitle = buildList {
                                add(if (track.kind == MediaKind.Audio) "Audio" else "Video")
                                if (size > 0) add(Formatter.formatShortFileSize(context, size))
                                if (searching && track.folder != null) add(track.folder)
                            }.joinToString(" · ")
                            Text(
                                subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { toggle(track.id) }) {
                            Icon(
                                if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (isSelected) "Deselect" else "Select",
                                tint = if (isSelected) colors.primary else colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }

    val open = dialog ?: return
    if (chosen.isEmpty()) return

    if (open == PrivateDialog.Move) {
        val currentFolder = chosen.map { it.folder }.distinct().singleOrNull()
        val destinations = buildList {
            add(
                FolderDestination(
                    id = PRIVATE_ROOT_ID,
                    name = "Private root",
                    subtitle = "Top level inside Private",
                    count = tracks.count { it.folder == null },
                    isCurrent = currentFolder == null && chosen.all { it.folder == null },
                )
            )
            folders.forEach { name ->
                val items = tracksByFolder[name].orEmpty()
                val total = items.sumOf { sizeById[it.id] ?: 0L }
                val sub = if (total > 0) "${items.size} items · ${Formatter.formatShortFileSize(context, total)}" else "${items.size} items"
                add(
                    FolderDestination(
                        id = name,
                        name = name,
                        subtitle = sub,
                        count = items.size,
                        isCurrent = currentFolder == name,
                    )
                )
            }
        }
        MoveToFolderSheet(
            title = "Move in Private",
            itemSummary = if (chosen.size == 1) chosen[0].title else "${chosen.size} items selected",
            destinations = destinations,
            allowCopy = false,
            newFolderHint = "e.g. Favorites, Work, Trips",
            onConfirm = { destId, customName, _ ->
                val target = when {
                    customName != null -> customName
                    destId == PRIVATE_ROOT_ID -> ""
                    else -> destId.orEmpty()
                }
                viewModel.movePrivateToFolder(chosen, target)
                dialog = null
                selected = emptySet()
            },
            onDismiss = { dialog = null },
        )
        return
    }

    AlertDialog(
        onDismissRequest = { dialog = null },
        shape = RoundedCornerShape(28.dp),
        containerColor = colors.surfaceContainerLow,
        title = {
            Text(
                when (open) {
                    PrivateDialog.Rename -> "Rename file"
                    PrivateDialog.Delete -> "Delete private file?"
                    PrivateDialog.Details -> "File details"
                    PrivateDialog.Move -> ""
                }
            )
        },
        text = {
            when (open) {
                PrivateDialog.Rename -> OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(),
                )
                PrivateDialog.Delete -> Text(
                    if (chosen.size == 1)
                        "This will remove the file from Private. If it's a private copy, it will be deleted permanently."
                    else
                        "${chosen.size} files will be removed from Private. Private copies will be deleted permanently."
                )
                PrivateDialog.Details -> {
                    val track = chosen[0]
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        DetailRow("Name", track.title)
                        DetailRow("Type", track.mimeType ?: "Unknown")
                        DetailRow("Size", Formatter.formatFileSize(context, sizeById[track.id] ?: 0L))
                        DetailRow("Folder", track.folder ?: "Private root")
                    }
                }
                PrivateDialog.Move -> Unit
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when (open) {
                    PrivateDialog.Rename -> viewModel.renamePrivate(chosen[0], input)
                    PrivateDialog.Delete -> viewModel.deletePrivateForever(chosen)
                    PrivateDialog.Details -> Unit
                    PrivateDialog.Move -> Unit
                }
                dialog = null
                selected = emptySet()
            }) {
                Text(
                    when (open) {
                        PrivateDialog.Delete -> "Delete"
                        PrivateDialog.Rename -> "Save"
                        else -> "OK"
                    },
                    color = if (open == PrivateDialog.Delete) colors.error else colors.primary,
                )
            }
        },
        dismissButton = {
            if (open != PrivateDialog.Details) {
                TextButton(onClick = { dialog = null }) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun PrivateActionChip(
    icon: ImageVector,
    label: String,
    destructive: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (destructive) colors.error else colors.onSurface
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (destructive) colors.error.copy(alpha = 0.14f) else colors.surfaceContainerHigh.copy(alpha = 0.78f),
        border = BorderStroke(
            1.dp,
            if (destructive) {
                androidx.compose.ui.graphics.SolidColor(colors.error.copy(alpha = 0.35f))
            } else {
                glassBorderBrush(0.85f)
            },
        ),
    ) {
        Row(
            Modifier
                .background(glassSheenBrush())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = tint)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(64.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
