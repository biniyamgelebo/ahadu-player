package com.ahadu.player.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.provider.MediaStore
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.PrivateMoveRequest
import com.ahadu.player.data.MediaKind
import com.ahadu.player.ui.components.AppBackground
import com.ahadu.player.ui.components.MiniPlayer
import com.ahadu.player.ui.theme.auroraBrush
import com.ahadu.player.ui.theme.auroraTriBrush
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush
import com.ahadu.player.ui.player.PlayerScreen
import com.ahadu.player.ui.screens.EqualizerScreen
import com.ahadu.player.ui.screens.MoreScreen
import com.ahadu.player.ui.screens.MusicLibraryScreen
import com.ahadu.player.ui.screens.PrivateScreen
import com.ahadu.player.ui.screens.QueueScreen
import com.ahadu.player.ui.screens.LegalDocument
import com.ahadu.player.ui.screens.LegalScreen
import com.ahadu.player.ui.screens.SettingsScreen
import com.ahadu.player.ui.screens.ThemeStoreScreen
import com.ahadu.player.ui.screens.VideoLibraryScreen

enum class Tab(val label: String, val icon: ImageVector, val activeIcon: ImageVector) {
    Videos("Videos", Icons.Outlined.VideoLibrary, Icons.Rounded.VideoLibrary),
    Music("Music", Icons.Outlined.LibraryMusic, Icons.Rounded.LibraryMusic),
    Queue("Playlist", Icons.AutoMirrored.Outlined.QueueMusic, Icons.AutoMirrored.Rounded.QueueMusic),
    More("More", Icons.Outlined.Apps, Icons.Rounded.Apps),
}

private enum class Overlay { Settings, Appearance, Equalizer, Private, ThemeStore, Privacy, Terms }

@Composable
fun AhaduPlayerRoot(viewModel: PlayerViewModel, inPip: Boolean = false) {
    val context = LocalContext.current
    var uiReady by remember { mutableStateOf(false) }
    val queue by viewModel.queue.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(Tab.Videos) }
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    var overlay by rememberSaveable { mutableStateOf<Overlay?>(null) }
    var reopenPlayerAfterOverlay by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val videoGridState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val musicListState = androidx.compose.foundation.lazy.rememberLazyListState()

    LaunchedEffect(Unit) {
        // Mount heavy tab content after the shell has rendered.
        kotlinx.coroutines.delay(0)
        uiReady = true
    }

    var privateMoveToken by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingPrivateMove by viewModel.privateMoveRequest.collectAsStateWithLifecycle()
    val privateMoveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        privateMoveToken?.let { token ->
            viewModel.completePrivateMove(token, result.resultCode == Activity.RESULT_OK)
        }
        privateMoveToken = null
    }

    var transferToken by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingTransfer by viewModel.mediaTransferRequest.collectAsStateWithLifecycle()
    val transferLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        transferToken?.let { token ->
            viewModel.completeMediaTransfer(token, result.resultCode == Activity.RESULT_OK)
        }
        transferToken = null
    }
    LaunchedEffect(pendingTransfer?.token) {
        val request = pendingTransfer ?: return@LaunchedEffect
        if (transferToken == request.token) return@LaunchedEffect
        transferToken = request.token
        viewModel.dismissMediaTransferPrompt(request.token)
        runCatching {
            val sender = request.intentSender ?: error("Missing permission request sender")
            transferLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }.onFailure {
            viewModel.completeMediaTransfer(request.token, false)
            transferToken = null
        }
    }



    // Start the platform operation directly from the user-requested Move action.
    // On Android 12+ with MANAGE_MEDIA enabled, Android performs the delete request
    // without showing a confirmation sheet. Without that special access, Android
    // itself displays its required system confirmation.
    LaunchedEffect(pendingPrivateMove?.token) {
        val request = pendingPrivateMove ?: return@LaunchedEffect
        if (privateMoveToken == request.token) return@LaunchedEffect
        privateMoveToken = request.token
        viewModel.dismissPrivateMovePrompt(request.token)
        runCatching {
            val intentSender = request.intentSender ?: run {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    MediaStore.createDeleteRequest(context.contentResolver, request.sourceUris).intentSender
                } else {
                    error("Android could not create a media-delete permission request")
                }
            }
            privateMoveLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
        }.onFailure {
            viewModel.completePrivateMove(request.token, false)
            privateMoveToken = null
        }
    }

    LaunchedEffect(Unit) {
        // Defer playback service connection so first frame/library UI renders faster.
        kotlinx.coroutines.delay(1800)
        viewModel.initializePlaybackController()
    }
    LaunchedEffect(Unit) {
        viewModel.openPlayer.collect { playerOpen = true }
    }
    LaunchedEffect(Unit) {
        var snackbarJob: kotlinx.coroutines.Job? = null
        viewModel.messages.collect { message ->
            snackbarJob?.cancel()
            snackbar.currentSnackbarData?.dismiss()
            snackbarJob = launch {
                val showJob = launch { snackbar.showSnackbar(message, duration = SnackbarDuration.Indefinite) }
                kotlinx.coroutines.delay(3000)
                showJob.cancel()
                snackbar.currentSnackbarData?.dismiss()
            }
        }
    }

    val appSettings by viewModel.settings.collectAsStateWithLifecycle()
    LaunchedEffect(appSettings.highQualityThumbnails, appSettings.liteMode) {
        com.ahadu.player.ui.components.UiPerf.highQualityThumbnails = appSettings.highQualityThumbnails
        com.ahadu.player.ui.components.UiPerf.liteMode = appSettings.liteMode
    }

    if (inPip) {
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        androidx.compose.runtime.CompositionLocalProvider(com.ahadu.player.ui.components.LocalLiteMode provides appSettings.liteMode) {
            PlayerScreen(viewModel = viewModel, state = state, queue = queue, inPip = true, onBack = {})
        }
        return
    }

    if (playerOpen) {
        val state by viewModel.uiState.collectAsStateWithLifecycle()
        BackHandler { playerOpen = false }
        androidx.compose.runtime.CompositionLocalProvider(com.ahadu.player.ui.components.LocalLiteMode provides appSettings.liteMode) {
            Box(Modifier.fillMaxSize()) {
                PlayerScreen(
                    viewModel = viewModel,
                    state = state,
                    queue = queue,
                    inPip = false,
                    onBack = { playerOpen = false },
                    onOpenEqualizer = {
                        reopenPlayerAfterOverlay = true
                        playerOpen = false
                        overlay = Overlay.Equalizer
                    },
                )
                AhaduSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
        }
        return
    }

    overlay?.let { route ->
        val closeOverlay = {
            val reopenPlayer = reopenPlayerAfterOverlay && route == Overlay.Equalizer
            overlay = null
            reopenPlayerAfterOverlay = false
            if (reopenPlayer) playerOpen = true
        }
        BackHandler { closeOverlay() }
        AppBackground {
            Box(Modifier.fillMaxSize()) {
            when (route) {
                Overlay.Appearance -> SettingsScreen(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize(),
                    onBack = { overlay = null },
                    appearanceOnly = true,
                    onOpenThemeStore = { overlay = Overlay.ThemeStore },
                )
                Overlay.Settings -> SettingsScreen(
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxSize(),
                    onBack = { overlay = null },
                    onOpenThemeStore = { overlay = Overlay.ThemeStore },
                    onOpenPrivacy = { overlay = Overlay.Privacy },
                    onOpenTerms = { overlay = Overlay.Terms },
                )
                Overlay.Equalizer -> EqualizerScreen(
                    viewModel = viewModel,
                    onBack = { closeOverlay() },
                    modifier = Modifier.fillMaxSize(),
                )
                Overlay.Private -> PrivateScreen(
                    viewModel = viewModel,
                    onBack = { overlay = null },
                    modifier = Modifier.fillMaxSize(),
                )
                Overlay.ThemeStore -> ThemeStoreScreen(
                    viewModel = viewModel,
                    onBack = { overlay = null },
                    modifier = Modifier.fillMaxSize(),
                )
                Overlay.Privacy -> LegalScreen(
                    document = LegalDocument.Privacy,
                    onBack = { overlay = Overlay.Settings },
                    modifier = Modifier.fillMaxSize(),
                )
                Overlay.Terms -> LegalScreen(
                    document = LegalDocument.Terms,
                    onBack = { overlay = Overlay.Settings },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            AhaduSnackbarHost(
                snackbar,
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding(),
            )
            }
        }
        return
    }

    AppBackground {
        Box(Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { AhaduSnackbarHost(snackbar) },
            bottomBar = {
                Column(Modifier.fillMaxWidth()) {
                    val state by viewModel.uiState.collectAsStateWithLifecycle()
                    val hiddenIds by viewModel.privateIds.collectAsStateWithLifecycle()
                    if (state.mediaId !in hiddenIds) MiniPlayer(
                        state = state,
                        videoUri = queue.current
                            ?.takeIf { it.kind == MediaKind.Video }
                            ?.uri,
                        onOpen = { playerOpen = true },
                        onPlayPause = viewModel::playPause,
                        onNext = viewModel::next,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    FloatingNavBar(selected = tab, onSelect = { tab = it })
                }
            },
        ) { padding ->
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(tween(0)).togetherWith(fadeOut(tween(0))) },
                label = "tab",
            ) { target ->
                when (target) {
                    Tab.Videos -> {
                        if (!uiReady) {
                            Box(Modifier.fillMaxSize().padding(padding))
                        } else {
                            @Suppress("StateFlowValueCalledInComposition")
                            val mediaId by remember(viewModel) {
                                viewModel.uiState.map { it.mediaId }.distinctUntilChanged()
                            }.collectAsStateWithLifecycle(initialValue = viewModel.uiState.value.mediaId)
                            @Suppress("StateFlowValueCalledInComposition")
                            val isPlaying by remember(viewModel) {
                                viewModel.uiState.map { it.isPlaying }.distinctUntilChanged()
                            }.collectAsStateWithLifecycle(initialValue = viewModel.uiState.value.isPlaying)
                            VideoLibraryScreen(
                                viewModel = viewModel,
                                currentMediaId = mediaId,
                                isPlaying = isPlaying,
                                modifier = Modifier.padding(padding),
                                gridState = videoGridState,
                            )
                        }
                    }
                    Tab.Music -> {
                        if (!uiReady) {
                            Box(Modifier.fillMaxSize().padding(padding))
                        } else {
                            @Suppress("StateFlowValueCalledInComposition")
                            val mediaId by remember(viewModel) {
                                viewModel.uiState.map { it.mediaId }.distinctUntilChanged()
                            }.collectAsStateWithLifecycle(initialValue = viewModel.uiState.value.mediaId)
                            @Suppress("StateFlowValueCalledInComposition")
                            val isPlaying by remember(viewModel) {
                                viewModel.uiState.map { it.isPlaying }.distinctUntilChanged()
                            }.collectAsStateWithLifecycle(initialValue = viewModel.uiState.value.isPlaying)
                            MusicLibraryScreen(
                                viewModel = viewModel,
                                currentMediaId = mediaId,
                                isPlaying = isPlaying,
                                modifier = Modifier.padding(padding),
                                listState = musicListState,
                            )
                        }
                    }
                    Tab.Queue -> QueueScreen(
                        viewModel = viewModel,
                        queue = queue,
                        onBrowseVideos = { tab = Tab.Videos },
                        onBrowseMusic = { tab = Tab.Music },
                        modifier = Modifier.padding(padding),
                    )
                    Tab.More -> MoreScreen(
                        viewModel = viewModel,
                        onOpenSettings = { overlay = Overlay.Settings },
                        onOpenAppearance = { overlay = Overlay.Appearance },
                        onOpenEqualizer = { overlay = Overlay.Equalizer },
                        onOpenPrivate = { overlay = Overlay.Private },
                        modifier = Modifier.padding(padding),
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun FloatingNavBar(selected: Tab, onSelect: (Tab) -> Unit) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val colors = MaterialTheme.colorScheme
    val dockShape = RoundedCornerShape(30.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 18.dp,
                    shape = dockShape,
                    clip = false,
                    ambientColor = colors.primary.copy(alpha = 0.38f),
                    spotColor = colors.primary.copy(alpha = 0.30f),
                )
                .clip(dockShape)
                .background(colors.surfaceContainerLow.copy(alpha = 0.92f))
                .background(glassSheenBrush())
                .border(1.dp, glassBorderBrush(), dockShape)
                .padding(6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Tab.entries.forEach { tab ->
                val active = tab == selected
                val activeFraction by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (active) 1f else 0f,
                    animationSpec = tween(220),
                    label = "navActive",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (active) {
                        Color.White
                    } else {
                        colors.onSurfaceVariant
                    },
                    animationSpec = tween(220),
                    label = "navContent",
                )
                val iconScale by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (active) 1.06f else 1f,
                    animationSpec = tween(120),
                    label = "navIconScale",
                )
                val itemShape = RoundedCornerShape(24.dp)
                val navBrush = auroraBrush()
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(itemShape)
                        .drawBehind {
                            if (activeFraction > 0f) {
                                drawRect(brush = navBrush, alpha = activeFraction)
                            }
                        }
                        .selectable(
                            selected = active,
                            role = Role.Tab,
                            onClick = {
                                haptics.performHapticFeedback(
                                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                                )
                                onSelect(tab)
                            },
                        )
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(
                            if (active) tab.activeIcon else tab.icon,
                            contentDescription = tab.label,
                            tint = contentColor,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                        Text(
                            tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                            color = contentColor,
                            maxLines = 1,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AhaduSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(20.dp)
    SnackbarHost(hostState, modifier) { data ->
        Row(
            Modifier
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = colors.primary.copy(alpha = 0.35f),
                    spotColor = colors.primary.copy(alpha = 0.30f),
                )
                .clip(shape)
                .background(colors.inverseSurface)
                .background(glassSheenBrush())
                .border(1.dp, glassBorderBrush(), shape)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = colors.inversePrimary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(10.dp))
            Text(
                data.visuals.message,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.inverseOnSurface,
            )
        }
    }
}
