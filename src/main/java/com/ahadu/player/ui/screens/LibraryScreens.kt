package com.ahadu.player.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.activity.compose.BackHandler
import com.ahadu.player.data.StorageAccess
import com.ahadu.player.ui.components.FolderDestination
import com.ahadu.player.ui.components.MoveToFolderSheet
import android.Manifest
import android.content.Context
import android.content.Intent
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.Lifecycle
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.activity.result.IntentSenderRequest
import android.provider.MediaStore
import android.net.Uri
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.MediaTrack
import com.ahadu.player.data.cleanTag
import com.ahadu.player.ui.PlayerUiState
import com.ahadu.player.ui.components.Artwork
import com.ahadu.player.ui.components.ModernDropdownMenu
import com.ahadu.player.ui.components.PillChip
import com.ahadu.player.ui.components.UiPerf
import com.ahadu.player.ui.components.VideoThumbnail
import com.ahadu.player.ui.theme.auroraBrush
import com.ahadu.player.ui.theme.auroraTriBrush
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush
import com.ahadu.player.util.formatTime

private enum class MediaSort(val label: String) {
    Date("Date added"),
    Name("Name"),
    Duration("Duration"),
}

private val MediaSort.comparator: Comparator<MediaTrack>
    get() = when (this) {
        MediaSort.Date -> compareByDescending { it.dateAddedMs ?: 0L }
        MediaSort.Name -> compareBy { it.title.lowercase() }
        MediaSort.Duration -> compareByDescending { it.durationMs ?: 0L }
    }

private class MediaAccess(val granted: Boolean, val onRequest: () -> Unit)

private class MusicAlbum(
    val name: String,
    val artworkUri: String?,
    val tracks: List<MediaTrack>,
)

private data class VideoLibraryContent(
    val videos: List<MediaTrack> = emptyList(),
    val folders: List<String> = emptyList(),
    val visible: List<MediaTrack> = emptyList(),
    val localIds: Set<String> = emptySet(),
    val loading: Boolean = true,
    val source: List<MediaTrack>? = null,
)

@Composable
private fun rememberMediaAccess(viewModel: PlayerViewModel): MediaAccess {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(false) }
    var checked by remember { mutableStateOf(false) }
    var previousGranted by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            granted = true
            viewModel.loadDeviceMedia()
        }
    }
    LaunchedEffect(Unit) {
        // Avoid a binder permission check during the very first composition frame.
        androidx.compose.runtime.withFrameNanos { }
        granted = hasMediaPermission(context)
        checked = true
    }
    LaunchedEffect(granted, checked) {
        if (!checked) return@LaunchedEffect
        if (granted) {
            // Let the first library frame render and settle before loading/scanning media.
            kotlinx.coroutines.delay(600)
            viewModel.loadDeviceMedia()
        } else if (previousGranted) {
            viewModel.onMediaAccessRevoked()
        }
        previousGranted = granted
    }
    // Picks up access granted from the system settings screen.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { granted = hasMediaPermission(context) }
    return MediaAccess(granted, onRequest = { launcher.launch(mediaPermissions()) })
}

// ---------------- Videos ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoLibraryScreen(
    viewModel: PlayerViewModel,
    currentMediaId: String?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    gridState: androidx.compose.foundation.lazy.grid.LazyGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState(),
) {
    val device by viewModel.deviceMedia.collectAsStateWithLifecycle()
    val deviceLoading by viewModel.deviceMediaLoading.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val privateIds by viewModel.privateIds.collectAsStateWithLifecycle()
    val pinHashState by viewModel.privatePinState.collectAsStateWithLifecycle()
    val pinHash = pinHashState.hash
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val access = rememberMediaAccess(viewModel)
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val importFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        viewModel.importLocalFiles(uris)
    }
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    @Suppress("StateFlowValueCalledInComposition")
    val sortName by remember(viewModel) {
        viewModel.settings.map { it.videoSort }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = viewModel.settings.value.videoSort)
    val sort = MediaSort.entries.firstOrNull { it.name.equals(sortName, true) } ?: MediaSort.Date

    val recent = remember(history, privateIds) { history.filter { it.kind == MediaKind.Video && it.id !in privateIds }.take(8) }

    var pendingDelete by remember { mutableStateOf<MediaTrack?>(null) }
    var pendingRename by remember { mutableStateOf<MediaTrack?>(null) }
    var pendingInfo by remember { mutableStateOf<MediaTrack?>(null) }
    var pendingPlaylistTrack by remember { mutableStateOf<MediaTrack?>(null) }
    var pendingPrivateTrack by remember { mutableStateOf<MediaTrack?>(null) }
    var pendingMoveTracks by remember { mutableStateOf<List<MediaTrack>?>(null) }
    var pendingFilePermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun runWithOptionalAllFilesAccess(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !StorageAccess.hasSilentFileAccess(context)) {
            pendingFilePermissionAction = action
        } else {
            action()
        }
    }
    var libraryContent by remember { mutableStateOf(VideoLibraryContent()) }
    LaunchedEffect(device.videos, localTracks, privateIds, favoriteIds, query, folder, favoritesOnly, sort) {
        if (query.isNotBlank()) delay(220)
        libraryContent = withContext(Dispatchers.Default) {
            val videos = (device.videos + localTracks.filter { it.kind != MediaKind.Audio })
                .distinctBy { canonicalMediaId(it.id) }
            val visible = videos
                .filterNot { it.id in privateIds }
                .filter { !favoritesOnly || it.id in favoriteIds }
                .filter { folder == null || it.folder == folder }
                .filter { it.matches(query) }
                .sortedWith(sort.comparator)
            VideoLibraryContent(
                videos = videos,
                folders = videos.filterNot { it.id in privateIds }
                    .mapNotNull { it.folder }.distinct().sorted(),
                visible = visible,
                localIds = localTracks.mapTo(HashSet()) { it.id },
                loading = false,
                source = device.videos,
            )
        }
    }
    val videos = libraryContent.videos
    val folders = libraryContent.folders
    val visible = libraryContent.visible
    val localIds = libraryContent.localIds

    var selection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    val selectedTracks = remember(visible, selection) { if (selection.isEmpty()) emptyList() else visible.filter { it.id in selection } }
    val bulkDeleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) viewModel.onTrackDeleted()
    }
    BackHandler(enabled = selection.isNotEmpty()) { selection = emptySet() }
    val performBulkDelete = {
        confirmBulkDelete = false
        val deleteTracks = selectedTracks
        val contentUris = deleteTracks.map { Uri.parse(it.uri) }.filter { it.scheme == "content" }
        val filesFailed = deleteTracks
            .map { Uri.parse(it.uri) }
            .filter { it.scheme != "content" }
            .count { !deleteMedia(context, it) }
        if (filesFailed > 0) viewModel.notifyDeleteFailed()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && contentUris.isNotEmpty() && !StorageAccess.hasSilentFileAccess(context)) {
            runCatching {
                bulkDeleteLauncher.launch(
                    IntentSenderRequest.Builder(
                        MediaStore.createDeleteRequest(context.contentResolver, contentUris).intentSender
                    ).build()
                )
            }.onFailure { viewModel.notifyDeleteFailed() }
        } else {
            val failed = contentUris.count { !deleteMedia(context, it) }
            if (failed < contentUris.size) viewModel.onTrackDeleted()
            if (failed > 0) viewModel.notifyDeleteFailed()
        }
        selection = emptySet()
    }
    if (confirmBulkDelete) {
        BulkDeleteDialog(
            count = selection.size,
            onConfirm = { performBulkDelete() },
            onDismiss = { confirmBulkDelete = false },
        )
    }

    TrackDeleteDialog(pendingDelete, viewModel) { pendingDelete = null }
    TrackRenameDialog(pendingRename, viewModel) { pendingRename = null }
    TrackInfoDialog(pendingInfo) { pendingInfo = null }
    pendingPlaylistTrack?.let { target ->
        AddToPlaylistDialog(track = target, viewModel = viewModel) { pendingPlaylistTrack = null }
    }
    pendingPrivateTrack?.let { target ->
        SetPinBeforeMoveDialog(
            track = target,
            onDismiss = { pendingPrivateTrack = null },
            onSave = { pin ->
                pendingPrivateTrack = null
                viewModel.setPinAndAddPrivate(pin, target)
            },
        )
    }
    pendingMoveTracks?.let { targets ->
        val destinations = buildDeviceFolderDestinations(
            allTracks = videos.filterNot { it.id in privateIds },
            movingTracks = targets,
            isVideo = true,
        )
        MoveToFolderSheet(
            title = "Move to folder",
            itemSummary = if (targets.size == 1) targets[0].title else "${targets.size} videos selected",
            destinations = destinations,
            allowCopy = true,
            defaultRootLabel = "Movies/",
            newFolderHint = "e.g. Trips, Clips, Movies",
            onConfirm = { destId, customName, copy ->
                val relPath = customName?.let { "Movies/$it/" } ?: destId ?: return@MoveToFolderSheet
                val display = customName ?: destinations.firstOrNull { it.id == destId }?.name ?: relPath.trimEnd('/')
                viewModel.transferMediaToFolder(targets, relPath, display, copy)
                pendingMoveTracks = null
                selection = emptySet()
            },
            onMoveToPrivate = if (targets.size == 1) {
                {
                    val first = targets[0]
                    if (pinHash == null) pendingPrivateTrack = first else viewModel.addPrivate(first)
                    selection = emptySet()
                }
            } else null,
            onDismiss = { pendingMoveTracks = null },
        )
    }
    pendingFilePermissionAction?.let { proceed ->
        AllFilesAccessDialog(
            onAllow = {
                pendingFilePermissionAction = null
                StorageAccess.openSilentAccessSettings(context)
            },
            onUseSystemPrompt = {
                pendingFilePermissionAction = null
                proceed()
            },
            onDismiss = { pendingFilePermissionAction = null },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = selection.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                SelectionBar(
                    count = selection.size,
                    onClose = { selection = emptySet() },
                    onSelectAll = { selection = visible.map { it.id }.toSet() },
                    onShare = { shareTracks(context, selectedTracks) },
                    onFavorite = {
                        val add = selectedTracks.any { it.id !in favoriteIds }
                        viewModel.setFavorites(selectedTracks, add)
                        selection = emptySet()
                    },
                    favoriteLabel = if (selectedTracks.isNotEmpty() && selectedTracks.all { it.id in favoriteIds }) "Remove" else "Favorite",
                    favoriteDescription = if (selectedTracks.isNotEmpty() && selectedTracks.all { it.id in favoriteIds }) "Remove selected items from favorites" else "Add selected items to favorites",
                    onMove = if (selectedTracks.any { canMoveMedia(it) }) ({ pendingMoveTracks = selectedTracks.filter { canMoveMedia(it) } }) else null,
                    onDelete = { confirmBulkDelete = true },
                )
            }
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(1),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Wordmark(subtitle = "${videos.size} videos")
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LibrarySearchField(
                    query = query,
                    onQueryChange = {
                        query = it
                        selection = emptySet()
                    },
                    placeholder = "Search videos",
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                SortMenu(sort = sort, onSort = { viewModel.setVideoSort(it.name.lowercase()) })
                Spacer(Modifier.width(4.dp))
                AddMediaButton(
                    onAddFiles = { importFiles.launch(arrayOf("video/*", "audio/*")) },
                )
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            MediaFilterRow(
                favoritesOnly = favoritesOnly,
                onFavoritesOnlyChange = {
                    favoritesOnly = it
                    selection = emptySet()
                },
                folders = folders,
                selectedFolder = folder,
                onFolderChange = {
                    folder = it
                    selection = emptySet()
                },
            )
        }


        if (recent.isNotEmpty() && query.isBlank() && folder == null && !favoritesOnly) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                RecentlyPlayed(
                    "Continue watching",
                    recent,
                    favoriteIds = favoriteIds,
                    onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
                    onPlay = viewModel::playNow,
                    onRemove = viewModel::removeFromHistory,
                    onClear = { viewModel.clearHistory(recent, "Continue watching") },
                )
            }
        }

        if (!access.granted) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                PermissionCard(onGrant = access.onRequest)
            }
        } else if (visible.isEmpty() && deviceLoading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LibraryLoadingHint("Scanning your videos…")
            }
        } else if (visible.isEmpty() && (libraryContent.loading || libraryContent.source !== device.videos)) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                LibraryLoadingHint("Preparing your videos…")
            }
        } else if (visible.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                val filtered = query.isNotBlank() || folder != null || favoritesOnly
                if (favoritesOnly && query.isBlank() && folder == null) {
                    EmptyHint(
                        icon = Icons.Rounded.FavoriteBorder,
                        title = "No favorite videos yet",
                        subtitle = "Save a video with the heart button to find it here.",
                        actionLabel = "Show all videos",
                        onAction = { favoritesOnly = false },
                    )
                } else if (filtered) {
                    EmptyHint(
                        icon = Icons.Rounded.SearchOff,
                        title = "No videos match",
                        subtitle = "Try a different search or clear the filters.",
                        actionLabel = "Clear filters",
                        onAction = {
                            query = ""
                            folder = null
                            favoritesOnly = false
                        },
                    )
                } else {
                    EmptyHint(
                        icon = Icons.Rounded.VideoLibrary,
                        title = "No videos yet",
                        subtitle = "Videos saved on this phone appear here automatically.",
                        actionLabel = "Refresh library",
                        onAction = viewModel::refreshDeviceMedia,
                    )
                }
            }
        } else {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ListHeader(label = "${visible.size} videos", icon = Icons.Rounded.VideoLibrary)
            }
            itemsIndexed(visible, key = { _, track -> track.id }, contentType = { _, _ -> "video_row" }) { index, track ->
                MusicRow(
                    track = track,
                    isCurrent = currentMediaId == track.id,
                    isPlaying = isPlaying && currentMediaId == track.id,
                    onPlay = { viewModel.playAll(visible, index) },
                    onAddToPlaylist = { pendingPlaylistTrack = track },
                    onPlayNext = { viewModel.playNext(track) },
                    onMakePrivate = {
                        if (pinHash == null) pendingPrivateTrack = track
                        else runWithOptionalAllFilesAccess { viewModel.addPrivate(track) }
                    },
                    onMoveToFolder = if (canMoveMedia(track)) {
                        { runWithOptionalAllFilesAccess { pendingMoveTracks = listOf(track) } }
                    } else null,
                    isFavorite = track.id in favoriteIds,
                    onToggleFavorite = {
                        viewModel.toggleFavorite(track)
                        selection = emptySet()
                    },
                    onRemove = if (track.id in localIds) {
                        { viewModel.removeLocalTrack(track.id) }
                    } else null,
                    onDelete = if (canDeleteFile(track)) {
                        { pendingDelete = track }
                    } else null,
                    onRename = { pendingRename = track },
                    onInfo = { pendingInfo = track },
                    selected = track.id in selection,
                    selectionMode = selection.isNotEmpty(),
                    onLongPress = {
                        selection = if (track.id in selection) selection - track.id else selection + track.id
                    },
                )
            }
        }
        }
    }
}

@Composable
private fun HeroCard(
    track: MediaTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    selected: Boolean,
    selectionMode: Boolean,
    onMakePrivate: () -> Unit,
    onMoveToFolder: (() -> Unit)? = null,
    onLongPress: () -> Unit,
    onPlay: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val heroShape = RoundedCornerShape(28.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .then(
                if (UiPerf.liteMode) {
                    Modifier
                } else {
                    Modifier.shadow(
                        elevation = 18.dp,
                        shape = heroShape,
                        clip = false,
                        ambientColor = colors.primary.copy(alpha = 0.42f),
                        spotColor = colors.primary.copy(alpha = 0.32f),
                    )
                }
            )
            .aspectRatio(16f / 9f)
            .clip(heroShape)
            .combinedClickable(
                onClickLabel = if (selectionMode) "Select ${track.title}" else "Play ${track.title}",
                onLongClickLabel = "Select ${track.title}",
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLongPress()
                },
                onClick = if (selectionMode) onLongPress else onPlay,
            )
    ) {
        if (track.isLive) {
            Artwork(
                uri = track.artworkUri,
                title = track.title,
                modifier = Modifier.fillMaxSize(),
                corner = 28.dp,
                isVideo = true,
            )
        } else {
            VideoThumbnail(
                uri = track.uri,
                modifier = Modifier.fillMaxSize(),
                corner = 28.dp,
            )
        }
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.5f to Color.Black.copy(alpha = 0.18f),
                        1f to Color.Black.copy(alpha = 0.88f),
                    )
                )
        )
        Box(
            Modifier
                .matchParentSize()
                .border(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.38f),
                            Color.White.copy(alpha = 0.05f),
                            colors.primary.copy(alpha = 0.35f),
                        )
                    ),
                    heroShape,
                )
        )
        if (selectionMode) {
            Badge(
                text = if (selected) "Selected" else "Hold to select",
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                highlighted = selected,
            )
        } else if (track.isLive) {
            Badge(
                text = "LIVE",
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                highlighted = true,
            )
        } else if (isCurrent) {
            Badge(
                text = if (isPlaying) "Playing" else "Paused",
                modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
                highlighted = true,
            )
        }
        Box(
            Modifier.align(Alignment.TopEnd).padding(6.dp),
        ) {
            IconButton(
                onClick = { menuOpen = true },
                modifier = Modifier.size(48.dp),
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.48f),
                    contentColor = Color.White,
                    modifier = Modifier.size(36.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = "More options for ${track.title}",
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            ModernDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") },
                    leadingIcon = {
                        Icon(
                            if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = null,
                        )
                    },
                    onClick = { menuOpen = false; onToggleFavorite() },
                )
                onMoveToFolder?.let { move ->
                    DropdownMenuItem(
                        text = { Text("Move to folder…") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null) },
                        onClick = { menuOpen = false; move() },
                    )
                }
                DropdownMenuItem(
                    text = { Text("Move to private") },
                    leadingIcon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null) },
                    onClick = { menuOpen = false; onMakePrivate() },
                )
            }
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            Column(
                Modifier
                    .weight(1f)
                    .padding(end = 12.dp),
            ) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(track.folder, track.durationMs?.let(::formatTime)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.82f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Box(
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(auroraBrush())
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun VideoCard(
    track: MediaTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onAddToPlaylist: () -> Unit = {},
    onPlayNext: () -> Unit,
    onMakePrivate: () -> Unit,
    onMoveToFolder: (() -> Unit)? = null,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onRemove: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onRename: () -> Unit = {},
    onInfo: () -> Unit = {},
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongPress: (() -> Unit)? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val videoColors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = when {
            selected -> videoColors.primary.copy(alpha = 0.15f)
            isCurrent -> videoColors.primary.copy(alpha = 0.10f)
            else -> videoColors.surfaceContainerLow.copy(alpha = 0.90f)
        },
        contentColor = videoColors.onSurface,
        border = BorderStroke(
            1.dp,
            if (selected || isCurrent) {
                androidx.compose.ui.graphics.SolidColor(videoColors.primary.copy(alpha = 0.35f))
            } else {
                glassBorderBrush()
            }
        ),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.combinedClickable(
                onClickLabel = "Play ${track.title}",
                onLongClickLabel = "Select ${track.title}",
                onLongClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (onLongPress != null) onLongPress() else menuOpen = true
                },
                onClick = { if (selectionMode) onLongPress?.invoke() else onPlay() },
            )
        ) {
            Box {
                if (track.isLive) {
                    Artwork(
                        uri = track.artworkUri,
                        title = track.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                        corner = 20.dp,
                        isVideo = true,
                    )
                } else {
                    VideoThumbnail(
                        uri = track.uri,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                        corner = 20.dp,
                    )
                }
                track.durationMs?.let { duration ->
                    Badge(
                        text = formatTime(duration),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                    )
                }
                if (track.isLive) {
                    Badge(
                        text = "LIVE",
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                        highlighted = true,
                    )
                } else if (isCurrent) {
                    Badge(
                        text = if (isPlaying) "Playing" else "Paused",
                        modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                        highlighted = true,
                    )
                }
                if (selected) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.32f),
                                RoundedCornerShape(20.dp),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(36.dp),
                        )
                    }
                }
                Row(
                    Modifier.align(Alignment.TopEnd).padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box {
                        IconButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.48f),
                                contentColor = Color.White,
                                modifier = Modifier.size(36.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.MoreVert,
                                        contentDescription = "More options for ${track.title}",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                        ModernDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Play now") },
                            leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                            onClick = { menuOpen = false; onPlay() },
                        )
                        DropdownMenuItem(
                            text = { Text("Add to playlist…") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                            onClick = { menuOpen = false; onAddToPlaylist() },
                        )
                        DropdownMenuItem(
                            text = { Text("Play next") },
                            leadingIcon = { Icon(Icons.Rounded.SkipNext, contentDescription = null) },
                            onClick = { menuOpen = false; onPlayNext() },
                        )
                        DropdownMenuItem(
                            text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") },
                            leadingIcon = {
                                Icon(
                                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = null,
                                )
                            },
                            onClick = { menuOpen = false; onToggleFavorite() },
                        )
                        HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                        onMoveToFolder?.let { move ->
                            DropdownMenuItem(
                                text = { Text("Move to folder…") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null) },
                                onClick = { menuOpen = false; move() },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Move to private") },
                            leadingIcon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null) },
                            onClick = { menuOpen = false; onMakePrivate() },
                        )
                        DropdownMenuItem(
                            text = { Text("Rename") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = { menuOpen = false; onRename() },
                        )
                        DropdownMenuItem(
                            text = { Text("File info") },
                            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                            onClick = { menuOpen = false; onInfo() },
                        )
                        DropdownMenuItem(
                            text = { Text("Share") },
                            leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                            onClick = { menuOpen = false; shareTrack(context, track) },
                        )
                        onRemove?.let { remove ->
                            DropdownMenuItem(
                                text = { Text("Remove from library") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                                onClick = { menuOpen = false; remove() },
                            )
                        }
                        onDelete?.let { delete ->
                            DropdownMenuItem(
                                text = { Text("Delete file") },
                                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                                onClick = { menuOpen = false; delete() },
                            )
                        }
                        }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    listOfNotNull(track.folder, track.durationMs?.let(::formatTime)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Badge(
    text: String,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
) {
    val badgeColors = MaterialTheme.colorScheme
    val content = Color.White
    val shape = RoundedCornerShape(50)
    Surface(
        shape = shape,
        color = if (highlighted) Color.Transparent else Color.Black.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, content.copy(alpha = if (highlighted) 0.35f else 0.20f)),
        modifier = modifier
            .then(
                if (highlighted) {
                    Modifier
                        .clip(shape)
                        .background(
                            Brush.linearGradient(listOf(badgeColors.primary, badgeColors.secondary)),
                            shape,
                        )
                } else {
                    Modifier
                }
            ),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            if (highlighted) {
                Box(
                    Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(content)
                )
                Spacer(Modifier.width(5.dp))
            }
            Text(
                text,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = content,
                letterSpacing = 0.25.sp,
                maxLines = 1,
            )
        }
    }
}

// ---------------- Music ----------------

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MusicLibraryScreen(
    viewModel: PlayerViewModel,
    currentMediaId: String?,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    listState: androidx.compose.foundation.lazy.LazyListState = androidx.compose.foundation.lazy.rememberLazyListState(),
) {
    val device by viewModel.deviceMedia.collectAsStateWithLifecycle()
    val deviceLoading by viewModel.deviceMediaLoading.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val privateIds by viewModel.privateIds.collectAsStateWithLifecycle()
    val pinHashState by viewModel.privatePinState.collectAsStateWithLifecycle()
    val pinHash = pinHashState.hash
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val access = rememberMediaAccess(viewModel)
    val localTracks by viewModel.localTracks.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val importFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        viewModel.importLocalFiles(uris)
    }
    var query by rememberSaveable { mutableStateOf("") }
    var searchOpen by rememberSaveable { mutableStateOf(false) }
    var folder by rememberSaveable { mutableStateOf<String?>(null) }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    @Suppress("StateFlowValueCalledInComposition")
    val sortName by remember(viewModel) {
        viewModel.settings.map { it.audioSort }.distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = viewModel.settings.value.audioSort)
    val sort = MediaSort.entries.firstOrNull { it.name.equals(sortName, true) } ?: MediaSort.Name

    val recent = remember(history, privateIds) { history.filter { it.kind != MediaKind.Video && it.id !in privateIds }.take(8) }

    var pendingDelete by remember { mutableStateOf<MediaTrack?>(null) }
    var pendingRename by remember { mutableStateOf<MediaTrack?>(null) }
    var pendingInfo by remember { mutableStateOf<MediaTrack?>(null) }
    var pendingPlaylistTrack by remember { mutableStateOf<MediaTrack?>(null) }
    var pendingPrivateTrack by remember { mutableStateOf<MediaTrack?>(null) }
    var pendingMoveTracks by remember { mutableStateOf<List<MediaTrack>?>(null) }
    var pendingFilePermissionAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun runWithOptionalAllFilesAccess(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && !StorageAccess.hasSilentFileAccess(context)) {
            pendingFilePermissionAction = action
        } else {
            action()
        }
    }
    val songs = remember(device.audio, localTracks) {
        (device.audio + localTracks.filter { it.kind != MediaKind.Video })
            .distinctBy { canonicalMediaId(it.id) }
            .distinctBy { it.uri }
    }
    val folders = remember(songs, privateIds) {
        songs.filterNot { it.id in privateIds }.mapNotNull { it.folder }.distinct().sorted()
    }
    // Filter and sort off the main thread; keep previous result while recomputing.
    var filteredSongs by remember { mutableStateOf<Pair<List<MediaTrack>, List<MediaTrack>>?>(null) }
    LaunchedEffect(songs, privateIds, favoriteIds, query, folder, favoritesOnly, sort) {
        if (query.isNotBlank()) delay(220)
        filteredSongs = songs to withContext(Dispatchers.Default) {
            songs
                .filterNot { it.id in privateIds }
                .filter { !favoritesOnly || it.id in favoriteIds }
                .filter { folder == null || it.folder == folder }
                .filter { it.matches(query) }
                .sortedWith(sort.comparator)
        }
    }
    val visible = filteredSongs?.second.orEmpty()
    val sortPending = filteredSongs?.first !== songs

    val localIds = remember(localTracks) { localTracks.mapTo(HashSet()) { it.id } }

    var selection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var confirmBulkDelete by remember { mutableStateOf(false) }
    val selectedTracks = remember(visible, selection) { if (selection.isEmpty()) emptyList() else visible.filter { it.id in selection } }
    val bulkDeleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) viewModel.onTrackDeleted()
    }
    BackHandler(enabled = selection.isNotEmpty()) { selection = emptySet() }
    val performBulkDelete = {
        confirmBulkDelete = false
        val contentUris = selectedTracks.map { Uri.parse(it.uri) }.filter { it.scheme == "content" }
        val filesFailed = selectedTracks
            .map { Uri.parse(it.uri) }
            .filter { it.scheme != "content" }
            .count { !deleteMedia(context, it) }
        if (filesFailed > 0) viewModel.notifyDeleteFailed()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && contentUris.isNotEmpty() && !StorageAccess.hasSilentFileAccess(context)) {
            runCatching {
                bulkDeleteLauncher.launch(
                    IntentSenderRequest.Builder(
                        MediaStore.createDeleteRequest(context.contentResolver, contentUris).intentSender
                    ).build()
                )
            }.onFailure { viewModel.notifyDeleteFailed() }
        } else {
            val failed = contentUris.count { !deleteMedia(context, it) }
            if (failed < contentUris.size) viewModel.onTrackDeleted()
            if (failed > 0) viewModel.notifyDeleteFailed()
        }
        selection = emptySet()
    }
    if (confirmBulkDelete) {
        BulkDeleteDialog(
            count = selection.size,
            onConfirm = { performBulkDelete() },
            onDismiss = { confirmBulkDelete = false },
        )
    }
    val albums = remember(visible) {
        visible.filter { !it.album.isNullOrBlank() }
            .groupBy { it.album }
            .map { (name, tracks) -> MusicAlbum(name ?: "", tracks.first().artworkUri, tracks) }
            .sortedBy { it.name.lowercase() }
    }

    TrackDeleteDialog(pendingDelete, viewModel) { pendingDelete = null }
    TrackRenameDialog(pendingRename, viewModel) { pendingRename = null }
    TrackInfoDialog(pendingInfo) { pendingInfo = null }
    pendingPlaylistTrack?.let { target ->
        AddToPlaylistDialog(track = target, viewModel = viewModel) { pendingPlaylistTrack = null }
    }
    pendingPrivateTrack?.let { target ->
        SetPinBeforeMoveDialog(
            track = target,
            onDismiss = { pendingPrivateTrack = null },
            onSave = { pin ->
                pendingPrivateTrack = null
                viewModel.setPinAndAddPrivate(pin, target)
            },
        )
    }
    pendingMoveTracks?.let { targets ->
        val destinations = buildDeviceFolderDestinations(
            allTracks = songs.filterNot { it.id in privateIds },
            movingTracks = targets,
            isVideo = false,
        )
        MoveToFolderSheet(
            title = "Move to folder",
            itemSummary = if (targets.size == 1) targets[0].title else "${targets.size} tracks selected",
            destinations = destinations,
            allowCopy = true,
            defaultRootLabel = "Music/",
            newFolderHint = "e.g. Chill, Favorites, Podcasts",
            onConfirm = { destId, customName, copy ->
                val relPath = customName?.let { "Music/$it/" } ?: destId ?: return@MoveToFolderSheet
                val display = customName ?: destinations.firstOrNull { it.id == destId }?.name ?: relPath.trimEnd('/')
                viewModel.transferMediaToFolder(targets, relPath, display, copy)
                pendingMoveTracks = null
                selection = emptySet()
            },
            onMoveToPrivate = if (targets.size == 1) {
                {
                    val first = targets[0]
                    if (pinHash == null) pendingPrivateTrack = first else viewModel.addPrivate(first)
                    selection = emptySet()
                }
            } else null,
            onDismiss = { pendingMoveTracks = null },
        )
    }
    pendingFilePermissionAction?.let { proceed ->
        AllFilesAccessDialog(
            onAllow = {
                pendingFilePermissionAction = null
                StorageAccess.openSilentAccessSettings(context)
            },
            onUseSystemPrompt = {
                pendingFilePermissionAction = null
                proceed()
            },
            onDismiss = { pendingFilePermissionAction = null },
        )
    }

    Column(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = selection.isNotEmpty(),
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Box(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                SelectionBar(
                    count = selection.size,
                    onClose = { selection = emptySet() },
                    onSelectAll = { selection = visible.map { it.id }.toSet() },
                    onShare = { shareTracks(context, selectedTracks) },
                    onFavorite = {
                        val add = selectedTracks.any { it.id !in favoriteIds }
                        viewModel.setFavorites(selectedTracks, add)
                        selection = emptySet()
                    },
                    favoriteLabel = if (selectedTracks.isNotEmpty() && selectedTracks.all { it.id in favoriteIds }) "Remove" else "Favorite",
                    favoriteDescription = if (selectedTracks.isNotEmpty() && selectedTracks.all { it.id in favoriteIds }) "Remove selected items from favorites" else "Add selected items to favorites",
                    onMove = if (selectedTracks.any { canMoveMedia(it) }) ({ pendingMoveTracks = selectedTracks.filter { canMoveMedia(it) } }) else null,
                    onDelete = { confirmBulkDelete = true },
                )
            }
        }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Wordmark(subtitle = "${songs.size} songs")
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LibrarySearchField(
                    query = query,
                    onQueryChange = {
                        query = it
                        selection = emptySet()
                    },
                    placeholder = "Search music",
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                SortMenu(sort = sort, onSort = { viewModel.setAudioSort(it.name.lowercase()) })
                Spacer(Modifier.width(4.dp))
                AddMediaButton(
                    onAddFiles = { importFiles.launch(arrayOf("video/*", "audio/*")) },
                )
            }
        }

        item {
            MediaFilterRow(
                favoritesOnly = favoritesOnly,
                onFavoritesOnlyChange = {
                    favoritesOnly = it
                    selection = emptySet()
                },
                folders = folders,
                selectedFolder = folder,
                onFolderChange = {
                    folder = it
                    selection = emptySet()
                },
            )
        }


        if (recent.isNotEmpty() && query.isBlank() && folder == null && !favoritesOnly) {
            item { RecentlyPlayed(
                "Recently played",
                recent,
                favoriteIds = favoriteIds,
                onToggleFavorite = { track -> viewModel.toggleFavorite(track) },
                onPlay = viewModel::playNow,
                onRemove = viewModel::removeFromHistory,
                onClear = { viewModel.clearHistory(recent, "Recently played") },
            ) }
        }

        if (!access.granted) {
            item { PermissionCard(onGrant = access.onRequest) }
        } else if (visible.isEmpty() && deviceLoading) {
            item { LibraryLoadingHint("Scanning your music…") }
        } else if (visible.isEmpty() && sortPending) {
            // The sorted list arrives within moments; avoid flashing a message.
        } else if (visible.isEmpty()) {
            item {
                val filtered = query.isNotBlank() || folder != null || favoritesOnly
                if (favoritesOnly && query.isBlank() && folder == null) {
                    EmptyHint(
                        icon = Icons.Rounded.FavoriteBorder,
                        title = "No favorite songs yet",
                        subtitle = "Save a song with the heart button to find it here.",
                        actionLabel = "Show all songs",
                        onAction = { favoritesOnly = false },
                    )
                } else if (filtered) {
                    EmptyHint(
                        icon = Icons.Rounded.SearchOff,
                        title = "No songs match",
                        subtitle = "Try a different search or clear the filters.",
                        actionLabel = "Clear filters",
                        onAction = {
                            query = ""
                            folder = null
                            favoritesOnly = false
                        },
                    )
                } else {
                    EmptyHint(
                        icon = Icons.Rounded.LibraryMusic,
                        title = "No music yet",
                        subtitle = "Songs stored on this phone appear here automatically.",
                        actionLabel = "Refresh library",
                        onAction = viewModel::refreshDeviceMedia,
                    )
                }
            }
        } else {
            if (albums.size > 1) {
                item {
                    SectionLabel(
                        title = "Albums",
                        icon = Icons.Rounded.Album,
                        modifier = Modifier.padding(top = 4.dp, bottom = 2.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(albums, key = { it.name }, contentType = { "album_card" }) { album ->
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                                border = BorderStroke(1.dp, glassBorderBrush(0.9f)),
                                modifier = Modifier
                                    .width(126.dp)
                                    .clickable(onClickLabel = "Play ${album.name}") {
                                        viewModel.playAll(album.tracks)
                                    },
                            ) {
                                Column(Modifier.padding(7.dp)) {
                                    Artwork(
                                        uri = album.artworkUri,
                                        title = album.name,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f),
                                        corner = 15.dp,
                                    )
                                    Spacer(Modifier.height(7.dp))
                                    Text(
                                        album.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${album.tracks.size} ${if (album.tracks.size == 1) "song" else "songs"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                }
                            }
                        }
                    }
                }
            }
            item {
                ListHeader(label = "${visible.size} songs", icon = Icons.Rounded.LibraryMusic)
            }
            itemsIndexed(visible, key = { _, track -> track.id }, contentType = { _, _ -> "music_row" }) { index, track ->
                MusicRow(
                    track = track,
                    isCurrent = currentMediaId == track.id,
                    isPlaying = isPlaying && currentMediaId == track.id,
                    onPlay = { viewModel.playAll(visible, index) },
                    onAddToPlaylist = { pendingPlaylistTrack = track },
                    onPlayNext = { viewModel.playNext(track) },
                    onMakePrivate = {
                        if (pinHash == null) pendingPrivateTrack = track
                        else runWithOptionalAllFilesAccess { viewModel.addPrivate(track) }
                    },
                    onMoveToFolder = if (canMoveMedia(track)) {
                        { runWithOptionalAllFilesAccess { pendingMoveTracks = listOf(track) } }
                    } else null,
                    isFavorite = track.id in favoriteIds,
                    onToggleFavorite = {
                        viewModel.toggleFavorite(track)
                        selection = emptySet()
                    },
                    onRemove = if (track.id in localIds) {
                        { viewModel.removeLocalTrack(track.id) }
                    } else null,
                    onDelete = if (canDeleteFile(track)) {
                        { pendingDelete = track }
                    } else null,
                    onRename = { pendingRename = track },
                    onInfo = { pendingInfo = track },
                    selected = track.id in selection,
                    selectionMode = selection.isNotEmpty(),
                    onLongPress = {
                        selection = if (track.id in selection) selection - track.id else selection + track.id
                    },
                )
            }
        }
        }
    }
}

@Composable
private fun MusicRow(
    track: MediaTrack,
    isCurrent: Boolean,
    isPlaying: Boolean,
    onPlay: () -> Unit,
    onAddToPlaylist: () -> Unit = {},
    onPlayNext: () -> Unit,
    onMakePrivate: () -> Unit,
    onMoveToFolder: (() -> Unit)? = null,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    onRemove: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    onRename: () -> Unit = {},
    onInfo: () -> Unit = {},
    selected: Boolean = false,
    selectionMode: Boolean = false,
    onLongPress: (() -> Unit)? = null,
) {
    var menuOpen by remember { mutableStateOf(false) }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val rowColors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = when {
            selected -> rowColors.primary.copy(alpha = 0.14f)
            isCurrent -> rowColors.primary.copy(alpha = 0.09f)
            else -> rowColors.surfaceContainerLow.copy(alpha = 0.88f)
        },
        border = BorderStroke(
            1.dp,
            if (selected || isCurrent) {
                androidx.compose.ui.graphics.SolidColor(rowColors.primary.copy(alpha = 0.38f))
            } else {
                glassBorderBrush(0.85f)
            }
        ),
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .combinedClickable(
                    onClickLabel = "Play ${track.title}",
                    onLongClickLabel = "Select ${track.title}",
                    onLongClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (onLongPress != null) onLongPress() else menuOpen = true
                    },
                    onClick = { if (selectionMode) onLongPress?.invoke() else onPlay() },
                )
                .padding(start = 10.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selectionMode) {
                Box(
                    Modifier
                        .size(24.dp)
                        .semantics {
                            contentDescription = if (selected) "Selected" else "Not selected"
                        }
                        .then(
                            if (selected) {
                                Modifier.background(
                                    Brush.linearGradient(
                                        listOf(rowColors.primary, rowColors.secondary)
                                    ),
                                    CircleShape,
                                )
                            } else {
                                Modifier.border(
                                    1.6.dp,
                                    rowColors.outline.copy(alpha = 0.55f),
                                    CircleShape,
                                )
                            }
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (selected) {
                        Icon(
                            Icons.Rounded.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
            }
            if (track.kind == MediaKind.Video) {
                VideoThumbnail(
                    uri = track.uri,
                    modifier = Modifier.size(width = 74.dp, height = 48.dp),
                    corner = 14.dp,
                )
            } else {
                Artwork(
                    uri = track.artworkUri,
                    title = track.title,
                    modifier = Modifier.size(52.dp),
                    corner = 15.dp,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    listOfNotNull(
                        track.artist.cleanTag(),
                        track.album.cleanTag()?.takeIf { it != track.artist.cleanTag() },
                        track.durationMs?.let(::formatTime),
                    ).joinToString(" · ").ifBlank { track.folder ?: "" },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (isCurrent) {
                Box(
                    Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary,
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                        contentDescription = "Now playing",
                        tint = Color.White,
                        modifier = Modifier.size(17.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "More options for ${track.title}",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                ModernDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text("Play now") },
                        leadingIcon = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                        onClick = { menuOpen = false; onPlay() },
                    )
                    DropdownMenuItem(
                        text = { Text("Add to playlist…") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                        onClick = { menuOpen = false; onAddToPlaylist() },
                    )
                    DropdownMenuItem(
                        text = { Text("Play next") },
                        leadingIcon = { Icon(Icons.Rounded.SkipNext, contentDescription = null) },
                        onClick = { menuOpen = false; onPlayNext() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isFavorite) "Remove from favorites" else "Add to favorites") },
                        leadingIcon = {
                            Icon(
                                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = null,
                            )
                        },
                        onClick = { menuOpen = false; onToggleFavorite() },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = 12.dp))
                    onMoveToFolder?.let { move ->
                        DropdownMenuItem(
                            text = { Text("Move to folder…") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, contentDescription = null) },
                            onClick = { menuOpen = false; move() },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Move to private") },
                        leadingIcon = { Icon(Icons.Rounded.VisibilityOff, contentDescription = null) },
                        onClick = { menuOpen = false; onMakePrivate() },
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = { menuOpen = false; onRename() },
                    )
                    DropdownMenuItem(
                        text = { Text("File info") },
                        leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                        onClick = { menuOpen = false; onInfo() },
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Rounded.Share, contentDescription = null) },
                        onClick = { menuOpen = false; shareTrack(context, track) },
                    )
                    onRemove?.let { remove ->
                        DropdownMenuItem(
                            text = { Text("Remove from library") },
                            leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                            onClick = { menuOpen = false; remove() },
                        )
                    }
                    onDelete?.let { delete ->
                        DropdownMenuItem(
                            text = { Text("Delete file") },
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                            onClick = { menuOpen = false; delete() },
                        )
                    }
                }
            }
        }
    }
}

// ---------------- shared ----------------

@Composable
private fun AddMediaButton(
    onAddFiles: () -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        GradientActionButton(
            onClick = { open = true },
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
        ModernDropdownMenu(
            expanded = open,
            onDismissRequest = { open = false },
        ) {
            DropdownMenuItem(
                text = { Text("Import files from device") },
                leadingIcon = { Icon(Icons.Rounded.VideoLibrary, contentDescription = null) },
                onClick = {
                    open = false
                    onAddFiles()
                },
            )
        }
    }
}


@Composable
private fun SetPinBeforeMoveDialog(
    track: MediaTrack,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var pin by remember(track.id) { mutableStateOf("") }
    var confirmPin by remember(track.id) { mutableStateOf("") }
    var error by remember(track.id) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Set a PIN to move this file") },
        text = {
            Column {
                Text(
                    "Create a 4–8 digit PIN for Private before moving ${track.title}. " +
                        "Uninstalling Ahadu or clearing its data deletes private copies.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
                    label = { Text("New PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirm PIN") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                error?.let { message ->
                    Text(
                        message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    error = when {
                        pin.length !in 4..8 -> "Use 4–8 digits"
                        pin != confirmPin -> "The PINs don't match"
                        else -> null
                    }
                    if (error == null) onSave(pin)
                },
            ) { Text("Save PIN and move") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TrackInfoDialog(track: MediaTrack?, onDismiss: () -> Unit) {
    if (track == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("File info") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoLine("Title", track.title)
                track.artist.cleanTag()?.let { InfoLine("Artist", it) }
                track.album?.let { InfoLine("Album", it) }
                track.folder?.let { InfoLine("Folder", it) }
                InfoLine("Type", track.mimeType ?: "Unknown")
                InfoLine("Duration", track.durationMs?.let(::formatTime) ?: "Unknown")
                InfoLine("Location", track.uri)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(74.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun TrackRenameDialog(
    track: MediaTrack?,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var pendingWrite by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val pending = pendingWrite
        pendingWrite = null
        if (result.resultCode == android.app.Activity.RESULT_OK && pending != null) {
            val (uri, name) = pending
            runCatching {
                context.contentResolver.update(
                    uri,
                    android.content.ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    },
                    null,
                    null,
                )
            }.onSuccess { viewModel.onTrackRenamed() }
                .onFailure { viewModel.notifyRenameFailed() }
        }
    }
    if (track == null) return
    var name by remember(track.id) { mutableStateOf(track.title) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Rename") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("File name") },
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = {
                val newName = name.trim()
                if (newName.isEmpty() || newName == track.title) {
                    onDismiss()
                    return@TextButton
                }
                val uri = Uri.parse(track.uri)
                if (StorageAccess.hasSilentFileAccess(context) && track.uri.startsWith("content://media/")) {
                    scope.launch {
                        if (StorageAccess.renameDirect(context, uri, withExtension(newName, track))) {
                            viewModel.onTrackRenamed()
                        } else {
                            viewModel.notifyRenameFailed()
                        }
                    }
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    track.uri.startsWith("content://media/")
                ) {
                    pendingWrite = uri to withExtension(newName, track)
                    runCatching {
                        launcher.launch(
                            IntentSenderRequest.Builder(
                                MediaStore.createWriteRequest(
                                    context.contentResolver,
                                    listOf(uri),
                                ).intentSender
                            ).build()
                        )
                    }.onFailure { viewModel.notifyRenameFailed() }
                } else if (track.uri.startsWith("content://media/")) {
                    val renamed = runCatching {
                        context.contentResolver.update(
                            uri,
                            android.content.ContentValues().apply {
                                put(MediaStore.MediaColumns.DISPLAY_NAME, withExtension(newName, track))
                                put(MediaStore.MediaColumns.TITLE, newName)
                            },
                            null,
                            null,
                        ) > 0
                    }.getOrDefault(false)
                    if (renamed) viewModel.onTrackRenamed() else viewModel.notifyRenameFailed()
                } else {
                    viewModel.renameLocalTrack(track, newName)
                }
                onDismiss()
            }) { Text("Rename") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

private fun withExtension(name: String, track: MediaTrack): String {
    val extension = track.restoreDisplayName?.substringAfterLast('.', "").orEmpty()
    return if (extension.isEmpty() || name.endsWith(".$extension", ignoreCase = true)) name
    else "$name.$extension"
}

/** True only when something was really removed. */
private fun deleteMedia(context: android.content.Context, uri: Uri): Boolean =
    if (StorageAccess.hasSilentFileAccess(context)) {
        StorageAccess.deleteDirect(context, uri)
    } else {
        runCatching {
            if (uri.scheme == "file") uri.path?.let { java.io.File(it).delete() } == true
            else context.contentResolver.delete(uri, null, null) > 0
        }.getOrDefault(false)
    }

private fun canDeleteFile(track: MediaTrack): Boolean =
    track.uri.startsWith("content://media/") || track.uri.startsWith("file://")

@Composable
private fun TrackDeleteDialog(
    track: MediaTrack?,
    viewModel: PlayerViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) viewModel.onTrackDeleted()
    }
    if (track == null) return
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Delete file?") },
        text = {
            Text("\"${track.title}\" will be removed from this phone. This can't be undone.")
        },
        confirmButton = {
            TextButton(onClick = {
                val uri = Uri.parse(track.uri)
                onDismiss()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uri.scheme == "content" && !StorageAccess.hasSilentFileAccess(context)) {
                    runCatching {
                        launcher.launch(
                            IntentSenderRequest.Builder(
                                MediaStore.createDeleteRequest(
                                    context.contentResolver,
                                    listOf(uri),
                                ).intentSender
                            ).build()
                        )
                    }.onFailure { viewModel.notifyDeleteFailed() }
                } else {
                    if (deleteMedia(context, uri)) viewModel.onTrackDeleted()
                    else viewModel.notifyDeleteFailed()
                }
            }) { Text("Delete") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------------- shared ----------------

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun RecentlyPlayed(
    title: String,
    tracks: List<MediaTrack>,
    favoriteIds: Set<String>,
    onToggleFavorite: (MediaTrack) -> Unit,
    onPlay: (MediaTrack) -> Unit,
    onRemove: (MediaTrack) -> Unit,
    onClear: () -> Unit,
) {
    var menuTrack by remember { mutableStateOf<MediaTrack?>(null) }
    val haptics = LocalHapticFeedback.current
    Column(Modifier.padding(top = 4.dp)) {
        SectionLabel(
            title = title,
            icon = Icons.Rounded.History,
            trailing = {
                TextButton(
                    onClick = onClear,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                ) { Text("Clear") }
            },
        )
        Spacer(Modifier.height(10.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tracks, key = { it.id }, contentType = { "recent_item" }) { track ->
                Box {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
                        modifier = Modifier.combinedClickable(
                            onClickLabel = "Play ${track.title}",
                            onLongClickLabel = "Options for ${track.title}",
                            onLongClick = {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                menuTrack = track
                            },
                            onClick = { onPlay(track) },
                        ),
                    ) {
                        Row(
                            Modifier.padding(5.dp).padding(end = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (track.kind == MediaKind.Video) {
                                VideoThumbnail(track.uri, Modifier.size(42.dp), corner = 13.dp)
                            } else {
                                Artwork(
                                    uri = track.artworkUri,
                                    title = track.title,
                                    modifier = Modifier.size(42.dp),
                                    corner = 13.dp,
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                track.title,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 140.dp),
                            )
                        }
                    }
                    ModernDropdownMenu(
                        expanded = menuTrack?.id == track.id,
                        onDismissRequest = { menuTrack = null },
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (track.id in favoriteIds) {
                                        "Remove from favorites"
                                    } else {
                                        "Add to favorites"
                                    }
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    if (track.id in favoriteIds) {
                                        Icons.Rounded.Favorite
                                    } else {
                                        Icons.Rounded.FavoriteBorder
                                    },
                                    contentDescription = null,
                                )
                            },
                            onClick = {
                                onToggleFavorite(track)
                                menuTrack = null
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Remove from $title") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Close, contentDescription = null)
                            },
                            onClick = {
                                onRemove(track)
                                menuTrack = null
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MediaFilterRow(
    favoritesOnly: Boolean,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    folders: List<String> = emptyList(),
    selectedFolder: String? = null,
    onFolderChange: (String?) -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = colors.surfaceContainerLow.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, glassBorderBrush()),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .background(glassSheenBrush())
                .padding(horizontal = 14.dp, vertical = 14.dp),
        ) {
                SectionLabel(
                    title = "Browse",
                    icon = Icons.Rounded.FilterList,
                    modifier = Modifier.padding(start = 2.dp, bottom = 12.dp),
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PillChip(
                        selected = !favoritesOnly && selectedFolder == null,
                        onClick = {
                            onFavoritesOnlyChange(false)
                            onFolderChange(null)
                        },
                        label = { Text("All") },
                    )
                    PillChip(
                        selected = favoritesOnly,
                        onClick = {
                            onFavoritesOnlyChange(true)
                            onFolderChange(null)
                        },
                        leadingIcon = if (favoritesOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        label = { Text("Favorites") },
                    )
                    if (folders.isNotEmpty()) {
                        Box(
                            Modifier
                                .padding(horizontal = 2.dp)
                                .size(width = 1.dp, height = 24.dp)
                                .background(colors.outline.copy(alpha = 0.20f))
                        )
                        folders.forEach { name ->
                            PillChip(
                                selected = selectedFolder == name,
                                onClick = {
                                    val next = if (selectedFolder == name) null else name
                                    onFolderChange(next)
                                    if (next != null) onFavoritesOnlyChange(false)
                                },
                                leadingIcon = Icons.Rounded.FolderOpen,
                                label = { Text(name) },
                            )
                        }
                    }
                }
            }
        }
    }

@Composable
fun LibrarySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
        leadingIcon = {
            Icon(
                Icons.Rounded.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(19.dp),
            )
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Clear search", modifier = Modifier.size(16.dp))
                }
            }
        } else {
            null
        },
        shape = RoundedCornerShape(18.dp),
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyMedium,
        colors = OutlinedTextFieldDefaults.colors(
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.86f),
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f),
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
            cursorColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = modifier.heightIn(min = 50.dp),
    )
}

@Composable
private fun SortMenu(sort: MediaSort, onSort: (MediaSort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Surface(
            onClick = { open = true },
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.86f),
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
            modifier = Modifier.size(50.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.AutoMirrored.Rounded.Sort,
                    contentDescription = "Sort by ${sort.label}",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
        ModernDropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            MediaSort.entries.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.label) },
                    leadingIcon = if (option == sort) {
                        { Icon(Icons.Rounded.Check, contentDescription = null) }
                    } else {
                        null
                    },
                    onClick = {
                        onSort(option)
                        open = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ListHeader(label: String, icon: ImageVector = Icons.Rounded.Tune) {
    SectionLabel(title = label, icon = icon)
}

@Composable
private fun LibraryLoadingHint(label: String) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, glassBorderBrush()),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .background(glassSheenBrush())
                .padding(horizontal = 18.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GradientIconTile(
                icon = Icons.Rounded.PlayArrow,
                size = 48.dp,
                corner = 16.dp,
                iconSize = 25.dp,
                filled = true,
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(2.dp))
                Text("Getting your media ready…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(10.dp))
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        }
    }
}

@Composable
private fun PermissionCard(onGrant: () -> Unit) {
    val context = LocalContext.current
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, glassBorderBrush()),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .background(glassSheenBrush())
                .padding(20.dp),
        ) {
            GradientIconTile(
                icon = Icons.Rounded.FolderOpen,
                size = 54.dp,
                corner = 18.dp,
                iconSize = 26.dp,
                filled = true,
            )
            Spacer(Modifier.height(14.dp))
            Text("Your media is waiting", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(
                "Allow access so Ahadu can list the videos and music already on this phone. Nothing leaves the device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            GradientActionButton(
                onClick = onGrant,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(vertical = 13.dp),
            ) {
                Text("Allow media access", fontWeight = FontWeight.SemiBold)
            }
            TextButton(
                onClick = {
                    context.startActivity(
                        Intent(
                            android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            android.net.Uri.fromParts("package", context.packageName, null),
                        )
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Nothing happens? Open app settings") }
        }
    }
}

@Composable
private fun EmptyHint(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, glassBorderBrush()),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .background(glassSheenBrush())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            GradientIconTile(
                icon = icon,
                size = 66.dp,
                corner = 24.dp,
                iconSize = 31.dp,
                filled = true,
            )
            Spacer(Modifier.height(16.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                GradientActionButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 11.dp),
                ) {
                    Text(actionLabel, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun MediaTrack.matches(query: String): Boolean {
    if (query.isBlank()) return true
    val needle = query.trim()
    return title.contains(needle, ignoreCase = true) ||
        artist?.contains(needle, ignoreCase = true) == true ||
        album?.contains(needle, ignoreCase = true) == true ||
        folder?.contains(needle, ignoreCase = true) == true
}

private fun mediaPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(
        Manifest.permission.READ_MEDIA_VIDEO,
        Manifest.permission.READ_MEDIA_AUDIO,
    )
    Build.VERSION.SDK_INT > Build.VERSION_CODES.Q -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
}

private fun hasMediaPermission(context: Context): Boolean = when {
    Build.VERSION.SDK_INT >= 34 ->
        context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
    Build.VERSION.SDK_INT >= 33 ->
        context.checkSelfPermission(Manifest.permission.READ_MEDIA_VIDEO) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.READ_MEDIA_AUDIO) == PackageManager.PERMISSION_GRANTED
    else ->
        context.checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
}

/** Opens the system share sheet for a media file or link. */
private fun shareTrack(context: Context, track: MediaTrack) {
    runCatching {
        val uri = Uri.parse(track.uri)
        val intent = if (uri.scheme == "content" || uri.scheme == "file") {
            Intent(Intent.ACTION_SEND).apply {
                type = track.mimeType
                    ?: if (track.kind == MediaKind.Audio) "audio/*" else "video/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, track.uri)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Share ${track.title}"))
    }
}

/** Contextual bar shown while items are selected, like other media apps. */
@Composable
private fun SelectionBar(
    count: Int,
    onClose: () -> Unit,
    onSelectAll: () -> Unit,
    onShare: () -> Unit,
    onFavorite: () -> Unit,
    favoriteLabel: String,
    favoriteDescription: String,
    onMove: (() -> Unit)? = null,
    onDelete: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = colors.surfaceContainerLow.copy(alpha = 0.95f),
        border = BorderStroke(1.dp, glassBorderBrush()),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier
                .background(glassSheenBrush())
                .padding(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.surfaceContainerHigh.copy(alpha = 0.8f))
                        .clickable(onClick = onClose),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Clear selection",
                        modifier = Modifier.size(19.dp),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(
                        "$count selected",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "Choose an action",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                Surface(
                    onClick = onSelectAll,
                    shape = CircleShape,
                    color = colors.primary.copy(alpha = 0.12f),
                ) {
                    Row(
                        Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            Icons.Rounded.SelectAll,
                            contentDescription = "Select all",
                            tint = colors.primary,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            "All",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SelectionActionButton(
                    label = "Share",
                    icon = Icons.Rounded.Share,
                    contentDescription = "Share selected",
                    tint = colors.primary,
                    onClick = onShare,
                    modifier = Modifier.weight(1f),
                )
                onMove?.let { move ->
                    SelectionActionButton(
                        label = "Move",
                        icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                        contentDescription = "Move selected",
                        tint = colors.primary,
                        onClick = move,
                        modifier = Modifier.weight(1f),
                    )
                }
                SelectionActionButton(
                    label = favoriteLabel,
                    icon = Icons.Rounded.FavoriteBorder,
                    contentDescription = favoriteDescription,
                    tint = colors.primary,
                    onClick = onFavorite,
                    modifier = Modifier.weight(1f),
                )
                SelectionActionButton(
                    label = "Delete",
                    icon = Icons.Rounded.Delete,
                    contentDescription = "Delete selected",
                    tint = colors.error,
                    onClick = onDelete,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

private fun canMoveMedia(track: MediaTrack): Boolean {
    val uri = Uri.parse(track.uri)
    return uri.scheme == "content" && uri.authority == "media"
}

/** Normalizes MediaStore primary-volume URIs so unhidden items never appear twice. */
private fun canonicalMediaId(id: String): String =
    id.replace("/external_primary/", "/external/")

private fun buildDeviceFolderDestinations(
    allTracks: List<MediaTrack>,
    movingTracks: List<MediaTrack>,
    isVideo: Boolean,
): List<FolderDestination> {
    val currentPaths = movingTracks.mapNotNull { it.restoreRelativePath?.trimEnd('/')?.plus("/") }.toSet()
    val byPath = linkedMapOf<String, MutableList<MediaTrack>>()
    allTracks.forEach { track ->
        val raw = track.restoreRelativePath ?: return@forEach
        val path = raw.trimEnd('/') + "/"
        byPath.getOrPut(path) { mutableListOf() }.add(track)
    }
    // Always include the standard primary root folder so users can easily organize there.
    val standardRoots = if (isVideo) listOf("Movies/", "DCIM/", "Download/") else listOf("Music/", "Podcasts/", "Download/")
    standardRoots.forEach { root -> byPath.putIfAbsent(root, mutableListOf()) }

    return byPath.entries
        .map { (path, items) ->
            val trimmed = path.trimEnd('/')
            val name = trimmed.substringAfterLast('/').ifBlank { trimmed }
            FolderDestination(
                id = path,
                name = name,
                subtitle = trimmed,
                count = items.size,
                isCurrent = currentPaths.size == 1 && path in currentPaths,
            )
        }
        .sortedWith(compareByDescending<FolderDestination> { it.count > 0 }.thenBy { it.name.lowercase() })
}

@Composable
private fun SelectionActionButton(
    label: String,
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(tint.copy(alpha = 0.10f))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.height(4.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 1,
        )
    }
}

@Composable
private fun BulkDeleteDialog(count: Int, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Delete $count file${if (count == 1) "" else "s"}?") },
        text = { Text("They will be removed from this phone. This can't be undone.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Delete") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AllFilesAccessDialog(
    onAllow: () -> Unit,
    onUseSystemPrompt: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Allow file access once") },
        text = {
            Text(
                "Grant media/file access once so Ahadu can move, rename, and delete media directly without asking permission for every file."
            )
        },
        confirmButton = {
            TextButton(onClick = onAllow) { Text("Allow once") }
        },
        dismissButton = {
            TextButton(onClick = onUseSystemPrompt) { Text("Ask per file") }
        },
    )
}

/** Shares several tracks at once through the system share sheet. */
private fun shareTracks(context: Context, tracks: List<MediaTrack>) {
    if (tracks.isEmpty()) return
    runCatching {
        val uris = tracks.map { Uri.parse(it.uri) }
        val files = uris.filter { it.scheme == "content" || it.scheme == "file" }
        val intent = if (files.isNotEmpty()) {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "*/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(files))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, tracks.joinToString("\n") { it.uri })
            }
        }
        context.startActivity(Intent.createChooser(intent, "Share ${tracks.size} items"))
    }
}
