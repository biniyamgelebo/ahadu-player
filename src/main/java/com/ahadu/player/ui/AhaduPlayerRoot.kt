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
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.PrivateMoveRequest
import com.ahadu.player.data.MediaKind
import com.ahadu.player.ui.components.AppBackground
import com.ahadu.player.ui.components.MiniPlayer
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

enum class Tab(val label: String, val icon: ImageVector) {
    Videos("Videos", Icons.Outlined.VideoLibrary),
    Music("Music", Icons.Outlined.LibraryMusic),
    Queue("Playlist", Icons.AutoMirrored.Outlined.QueueMusic),
    More("More", Icons.Outlined.Apps),
}

private enum class Overlay { Settings, Appearance, Equalizer, Private, ThemeStore, Privacy, Terms }

@Composable
fun AhaduPlayerRoot(viewModel: PlayerViewModel, inPip: Boolean = false) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(Tab.Videos) }
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    var overlay by rememberSaveable { mutableStateOf<Overlay?>(null) }
    val snackbar = remember { SnackbarHostState() }
    var privateMoveToken by remember { mutableStateOf<String?>(null) }
    var pendingPrivateMove by remember { mutableStateOf<PrivateMoveRequest?>(null) }
    val privateMoveLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        privateMoveToken?.let { token ->
            viewModel.completePrivateMove(token, result.resultCode == Activity.RESULT_OK)
        }
        privateMoveToken = null
    }

    LaunchedEffect(viewModel) {
        viewModel.privateMoveRequests.collect { request ->
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                viewModel.completePrivateMove(request.token, false)
                return@collect
            }
            pendingPrivateMove = request
        }
    }

    pendingPrivateMove?.let { request ->
        AlertDialog(
            onDismissRequest = {
                pendingPrivateMove = null
                viewModel.completePrivateMove(request.token, false)
            },
            title = { Text("Move file into Private?") },
            text = {
                Text(
                    "Ahadu has prepared a copy in its private storage. Uninstalling Ahadu deletes that copy forever. Android will next ask to remove the original from shared storage. " +
                        "Approve that system prompt to finish hiding the file; cancel it to leave the original in place. You can use Unhide to restore it later."
                )
            },
            confirmButton = {
                Button(onClick = {
                    pendingPrivateMove = null
                    privateMoveToken = request.token
                    runCatching {
                        val intentSender = MediaStore.createDeleteRequest(
                            context.contentResolver,
                            request.sourceUris,
                        ).intentSender
                        privateMoveLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
                    }.onFailure {
                        viewModel.completePrivateMove(request.token, false)
                        privateMoveToken = null
                    }
                }) { Text("Continue") }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingPrivateMove = null
                    viewModel.completePrivateMove(request.token, false)
                }) { Text("Cancel") }
            },
        )
    }

    LaunchedEffect(Unit) {
        viewModel.openPlayer.collect { playerOpen = true }
    }
    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            // Replace whatever is showing so feedback appears immediately,
            // and keep it on screen only briefly.
            snackbar.currentSnackbarData?.dismiss()
            launch { snackbar.showSnackbar(message, duration = SnackbarDuration.Indefinite) }
            launch {
                kotlinx.coroutines.delay(3000)
                snackbar.currentSnackbarData?.dismiss()
            }
        }
    }

    if (inPip) {
        PlayerScreen(viewModel = viewModel, state = state, queue = queue, inPip = true, onBack = {})
        return
    }

    if (playerOpen) {
        BackHandler { playerOpen = false }
        Box(Modifier.fillMaxSize()) {
            PlayerScreen(
                viewModel = viewModel,
                state = state,
                queue = queue,
                inPip = false,
                onBack = { playerOpen = false },
            )
            AhaduSnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
        return
    }

    overlay?.let { route ->
        BackHandler { overlay = null }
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
                    onBack = { overlay = null },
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
                    onBack = { overlay = null },
                    modifier = Modifier.fillMaxSize(),
                )
                Overlay.Terms -> LegalScreen(
                    document = LegalDocument.Terms,
                    onBack = { overlay = null },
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
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { AhaduSnackbarHost(snackbar) },
            bottomBar = {
                Column(Modifier.fillMaxWidth()) {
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
                transitionSpec = {
                    (fadeIn(tween(140)) + slideInHorizontally { it / 12 })
                        .togetherWith(fadeOut(tween(80)))
                },
                label = "tab",
            ) { target ->
                when (target) {
                    Tab.Videos -> VideoLibraryScreen(
                        viewModel = viewModel,
                        state = state,
                        modifier = Modifier.padding(padding),
                    )
                    Tab.Music -> MusicLibraryScreen(
                        viewModel = viewModel,
                        state = state,
                        modifier = Modifier.padding(padding),
                    )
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

@Composable
private fun FloatingNavBar(selected: Tab, onSelect: (Tab) -> Unit) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    Box(
        Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Tab.entries.forEach { tab ->
                    val active = tab == selected
                    val containerColor by animateColorAsState(
                        targetValue = if (active) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            Color.Transparent
                        },
                        animationSpec = tween(220),
                        label = "navContainer",
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (active) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(220),
                        label = "navContent",
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = containerColor,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(20.dp))
                            .selectable(
                                selected = active,
                                role = Role.Tab,
                                onClick = {
                                    haptics.performHapticFeedback(
                                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
                                    )
                                    onSelect(tab)
                                },
                            ),
                    ) {
                        Column(
                            Modifier.padding(vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val iconScale by androidx.compose.animation.core.animateFloatAsState(
                                targetValue = if (active) 1.1f else 1f,
                                animationSpec = androidx.compose.animation.core.tween(60),
                                label = "navIconScale",
                            )
                            Icon(
                                tab.icon,
                                contentDescription = tab.label,
                                tint = contentColor,
                                modifier = Modifier
                                    .size(22.dp)
                                    .scale(iconScale),
                            )
                            Text(
                                tab.label,
                                style = MaterialTheme.typography.labelSmall,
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
}

@Composable
private fun AhaduSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState, modifier) { data ->
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            shadowElevation = 8.dp,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Row(
                Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text(data.visuals.message, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
