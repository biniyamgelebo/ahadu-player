package com.ahadu.player.ui.player

import com.ahadu.player.util.formatSpeed

import com.ahadu.player.ui.components.PillChip

import androidx.compose.material3.AlertDialog

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.horizontalScroll

import android.content.pm.ActivityInfo
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import com.ahadu.player.MainActivity
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.ui.PlayerError
import com.ahadu.player.ui.PlayerUiState
import com.ahadu.player.ui.QueueUiState
import com.ahadu.player.ui.components.findActivity
import com.ahadu.player.ui.components.rememberReducedMotion
import kotlinx.coroutines.delay

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    viewModel: PlayerViewModel,
    state: PlayerUiState,
    queue: QueueUiState,
    inPip: Boolean,
    onBack: () -> Unit,
    onOpenEqualizer: () -> Unit = {},
) {
    val controller by viewModel.controller.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val currentTrack = queue.current
    val currentIsFavorite = currentTrack?.id?.let { it in favoriteIds } == true
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val configuration = androidx.compose.ui.platform.LocalConfiguration.current
    val reducedMotion = rememberReducedMotion()

    val chrome = rememberSaveable(saver = PlayerChromeState.Saver) { PlayerChromeState() }
    val locked = chrome.locked
    var fullscreen by rememberSaveable { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var speedOpen by remember { mutableStateOf(false) }
    var lyricsOpen by remember { mutableStateOf(false) }
    var lockHint by remember { mutableStateOf(false) }
    val muted by viewModel.muted.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val deviceMedia by viewModel.deviceMedia.collectAsStateWithLifecycle()
    var queueOpen by remember { mutableStateOf(false) }
    var videoScale by rememberSaveable { mutableStateOf(VideoScale.Fit) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var videoPan by remember { mutableStateOf(Offset.Zero) }
    LaunchedEffect(state.mediaId, configuration.orientation) {
        zoom = 1f
        videoPan = Offset.Zero
    }
    LaunchedEffect(configuration.orientation, state.hasVideo) {
        if (state.hasVideo) {
            fullscreen = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
            chrome.interact()
        }
    }
    val focusRequester = remember { FocusRequester() }
    val isTv = remember(context) {
        context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK)
    }

    val subtitlePicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION,
                )
            }
            viewModel.addSubtitleFile(uri)
        }
    }

    val lyricsPicker = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.attachLyricsFile(uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.initializePlaybackController()
    }

    val showControls = chrome.controlsVisible || !state.isPlaying
    val chapters = queue.current?.chapters.orEmpty()

    fun interact() = chrome.interact()

    LaunchedEffect(
        state.hasVideo,
        chrome.controlsVisible,
        state.isPlaying,
        chrome.interaction,
        settingsOpen,
        queueOpen,
        speedOpen,
        lyricsOpen,
    ) {
        if (state.hasVideo && chrome.controlsVisible && state.isPlaying &&
            !settingsOpen && !queueOpen && !speedOpen && !lyricsOpen
        ) {
            delay(5_000)
            chrome.hideControls()
        }
    }

    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    LaunchedEffect(lockHint) {
        if (lockHint) {
            delay(900)
            lockHint = false
        }
    }

    DisposableEffect(Unit) {
        viewModel.setPlayerVisible(true)
        onDispose { viewModel.setPlayerVisible(false) }
    }

    DisposableEffect(state.isPlaying, state.hasVideo) {
        val window = activity?.window
        val keepScreenOnFlag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        val wasAlreadyKeepingScreenOn = window?.let {
            (it.attributes.flags and keepScreenOnFlag) != 0
        } == true
        val thisEffectAddedFlag = state.isPlaying && state.hasVideo && !wasAlreadyKeepingScreenOn
        if (state.isPlaying && state.hasVideo) window?.addFlags(keepScreenOnFlag)
        onDispose {
            if (thisEffectAddedFlag) window?.clearFlags(keepScreenOnFlag)
        }
    }

    DisposableEffect(fullscreen) {
        val window = activity?.window
        if (window != null) {
            val insets = WindowCompat.getInsetsController(window, window.decorView)
            if (fullscreen) {
                insets.hide(WindowInsetsCompat.Type.systemBars())
                insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                insets.show(WindowInsetsCompat.Type.systemBars())
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        onDispose {
            if (fullscreen && window != null) {
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
                activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }

    if (state.hasVideo && locked) {
        // Only the on-screen key unlocks, as requested.
        BackHandler { }
    } else if (state.hasVideo && chrome.controlsVisible && state.isPlaying && !inPip) {
        // Back hides the video controls first; a second Back leaves the player.
        BackHandler { chrome.hideControls() }
    } else if (state.hasVideo && fullscreen) {
        BackHandler { fullscreen = false }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onKeyEvent { event ->
                if (locked) return@onKeyEvent false
                if (isTv) {
                    val arrow = event.key == Key.DirectionLeft || event.key == Key.DirectionRight ||
                        event.key == Key.DirectionUp || event.key == Key.DirectionDown
                    // With controls on screen, the arrows move between buttons.
                    if (arrow && (!state.hasVideo || chrome.controlsVisible)) {
                        interact()
                        return@onKeyEvent false
                    }
                    if (event.key == Key.DirectionCenter && !chrome.controlsVisible) {
                        interact()
                        chrome.toggle()
                        return@onKeyEvent true
                    }
                }
                val consumed = handlePlayerKey(
                    event = event,
                    viewModel = viewModel,
                    onToggleFullscreen = { fullscreen = !fullscreen },
                )
                if (consumed) interact()
                consumed
            },
    ) {
        if (state.hasVideo) {
            VideoSurface(
                controller = controller,
                settings = settings,
                scale = videoScale,
                zoom = zoom,
                pan = videoPan,
            )
            VideoGestureLayer(
                enabled = !inPip && !locked,
                onToggleControls = { chrome.toggle() },
                onDoubleTapSeek = viewModel::seekBy,
                onVolumeStep = viewModel::adjustVolume,
                onZoom = { factor ->
                    val next = (zoom * factor).coerceIn(1f, 3f)
                    zoom = next
                    if (next <= 1.001f) videoPan = Offset.Zero
                },
                onPan = { delta -> if (zoom > 1f) videoPan += delta },
                onInteract = ::interact,
                zoom = zoom,
            )
            if (zoom > 1.001f && !chrome.controlsVisible && !inPip && !locked) {
                Surface(
                    onClick = {
                        zoom = 1f
                        videoPan = Offset.Zero
                        interact()
                    },
                    color = Color.Black.copy(alpha = 0.68f),
                    contentColor = Color.White,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 48.dp),
                ) {
                    Text(
                        text = String.format(java.util.Locale.US, "Zoom %.1f× · tap to reset", zoom),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        } else {
            AudioStage(
                state = state,
                queue = queue,
                chapters = chapters,
                viewModel = viewModel,
                isFavorite = currentIsFavorite,
                onToggleFavorite = { currentTrack?.let(viewModel::toggleFavorite) },
                onSpeed = { speedOpen = true },
                onQueue = { queueOpen = true },
                onLyrics = { lyricsOpen = true },
            )
        }

        if (state.isLoading && !inPip && state.hasVideo) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                color = Color.White,
            )
        }

        if (!inPip && locked) {
            // A single key button: tapping it is the only way to unlock.
            Surface(
                onClick = {
                    chrome.unlock()
                    settingsOpen = false
                    queueOpen = false
                    speedOpen = false
                    lockHint = true
                },
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.72f),
                contentColor = Color.White,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 24.dp)
                    .size(52.dp)
                    .semantics { contentDescription = "Controls locked. Tap the key to unlock." },
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
        if (lockHint) {
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier.align(Alignment.Center),
            ) {
                Text(
                    "Unlocked",
                    color = Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                )
            }
        }

        if (!inPip && !locked) {
            if (state.hasVideo) {
                AnimatedVisibility(
                    visible = showControls,
                    enter = fadeIn(tween(if (reducedMotion) 0 else 180)),
                    exit = fadeOut(tween(if (reducedMotion) 0 else 180)),
                ) {
                    VideoControls(
                        state = state,
                        queue = queue,
                        chapters = chapters,
                        isFavorite = currentIsFavorite,
                        onToggleFavorite = { currentTrack?.let(viewModel::toggleFavorite) },
                        fullscreen = fullscreen,
                        scale = videoScale,
                        muted = muted,
                        deviceVideos = deviceMedia.videos,
                        viewModel = viewModel,
                        onBack = onBack,
                        onFullscreen = { fullscreen = !fullscreen },
                        onPip = { (activity as? MainActivity)?.enterPip() },
                        onSettings = { settingsOpen = true },
                        onEqualizer = onOpenEqualizer,
                        onQueue = { queueOpen = true },
                        onSpeed = { speedOpen = true },
                        onLock = {
                            chrome.lock()
                            settingsOpen = false
                            queueOpen = false
                        },
                        onCycleScale = {
                            val entries = VideoScale.entries
                            videoScale = entries[(videoScale.ordinal + 1) % entries.size]
                            zoom = 1f
                            videoPan = Offset.Zero
                        },
                        onRotate = {
                            val activity = context.findActivity() ?: return@VideoControls
                            val landscape = activity.resources.configuration.orientation ==
                                android.content.res.Configuration.ORIENTATION_LANDSCAPE
                            activity.requestedOrientation = if (landscape) {
                                ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                        },
                        onAddSubtitle = {
                            subtitlePicker.launch(
                                arrayOf("text/*", "application/x-subrip", "application/ttml+xml", "application/octet-stream")
                            )
                        },
                        onShare = {
                            queue.current?.let shareTrack@{ track ->
                                val scheme = android.net.Uri.parse(track.uri).scheme
                                if (scheme != "content") {
                                    // Stream links may hold a password, and private files stay private.
                                    android.widget.Toast.makeText(
                                        context,
                                        "This item can't be shared",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                    return@shareTrack
                                }
                                val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                    type = track.mimeType ?: "*/*"
                                    putExtra(
                                        android.content.Intent.EXTRA_STREAM,
                                        android.net.Uri.parse(track.uri),
                                    )
                                    addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                }
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent.createChooser(share, "Share media")
                                    )
                                }
                            }
                        },
                    )
                }
            } else {
                // Audio stays visible at all times so Back, Queue and Settings are
                // always one tap away while a song plays.
                AudioTopBar(
                    onBack = onBack,
                    onSettings = { settingsOpen = true },
                    onQueue = { queueOpen = true },
                    muted = muted,
                    onMute = viewModel::toggleMute,
                    onLyrics = { lyricsOpen = true },
                )
            }
        }

        state.error?.let { error ->
            if (!inPip) {
                ErrorCard(
                    error = error,
                    onRetry = viewModel::retry,
                    onSkip = viewModel::next,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                )
            }
        }

        if (settingsOpen) {
            PlayerSettingsSheet(
                state = state,
                viewModel = viewModel,
                videoScale = videoScale,
                onVideoScale = {
                    videoScale = it
                    zoom = 1f
                    videoPan = Offset.Zero
                },
                onAddSubtitle = {
                    subtitlePicker.launch(arrayOf("text/*", "application/x-subrip", "application/ttml+xml", "application/octet-stream"))
                },
                onDismiss = { settingsOpen = false },
                chapters = chapters,
                onOpenEqualizer = {
                    settingsOpen = false
                    onOpenEqualizer()
                },
            )
        }
        if (queueOpen) {
            QueueSheet(queue = queue, viewModel = viewModel, onDismiss = { queueOpen = false })
        }
        if (speedOpen) {
            SpeedPickerDialog(
                speed = state.speed,
                onSpeed = viewModel::setSpeed,
                onDismiss = { speedOpen = false },
            )
        }
        if (lyricsOpen) {
            LyricsSheet(
                title = state.title ?: "Now playing",
                lyricsState = lyricsState,
                positionMs = state.positionMs,
                onSeek = viewModel::seekTo,
                onPickFile = {
                    lyricsPicker.launch(arrayOf("text/*", "application/octet-stream"))
                },
                onRemove = viewModel::clearLyricsForCurrentTrack,
                onDismiss = { lyricsOpen = false },
            )
        }
    }
}

/** Quick speed selector, so the speed button doesn't open all the settings. */
@Composable
private fun SpeedPickerDialog(
    speed: Float,
    onSpeed: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(30.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        title = { Text("Playback speed", fontWeight = androidx.compose.ui.text.font.FontWeight.Bold) },
        text = {
            Column {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                ) {
                    listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f).forEach { preset ->
                        PillChip(
                            selected = kotlin.math.abs(speed - preset) < 0.001f,
                            onClick = { onSpeed(preset) },
                            label = { Text(formatSpeed(preset)) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "Changes immediately while you listen.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

private fun handlePlayerKey(
    event: KeyEvent,
    viewModel: PlayerViewModel,
    onToggleFullscreen: () -> Unit,
): Boolean {
    if (event.type != KeyEventType.KeyDown) return false
    return when (event.key) {
        Key.Spacebar, Key.MediaPlayPause -> {
            viewModel.playPause()
            true
        }
        Key.MediaNext -> {
            viewModel.next()
            true
        }
        Key.MediaPrevious -> {
            viewModel.previous()
            true
        }
        Key.DirectionLeft -> {
            viewModel.seekBy(if (event.isShiftPressed) -30_000 else -10_000)
            true
        }
        Key.DirectionRight -> {
            viewModel.seekBy(if (event.isShiftPressed) 30_000 else 10_000)
            true
        }
        Key.DirectionUp -> {
            viewModel.adjustVolume(1)
            true
        }
        Key.DirectionDown -> {
            viewModel.adjustVolume(-1)
            true
        }
        Key.F -> {
            onToggleFullscreen()
            true
        }
        Key.M -> {
            viewModel.toggleMute()
            true
        }
        Key.C -> {
            viewModel.toggleCaptions()
            true
        }
        Key.J -> {
            viewModel.seekBy(-10_000)
            true
        }
        Key.K -> {
            viewModel.playPause()
            true
        }
        Key.L -> {
            viewModel.seekBy(10_000)
            true
        }
        Key.S -> {
            viewModel.cycleSpeed()
            true
        }
        else -> {
            val code = event.utf16CodePoint
            if (code in '0'.code..'9'.code) {
                viewModel.seekToPercent((code - '0'.code) / 10f)
                true
            } else {
                false
            }
        }
    }
}

@Composable
private fun ErrorCard(
    error: PlayerError,
    onRetry: () -> Unit,
    onSkip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RoundedCornerShape(24.dp),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.error.copy(alpha = 0.25f),
        ),
        modifier = modifier,
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                "Playback problem",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                error.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
            )
            error.codeName?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.7f),
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onSkip) { Text("Skip") }
                TextButton(onClick = onRetry) { Text("Retry") }
            }
        }
    }
}
