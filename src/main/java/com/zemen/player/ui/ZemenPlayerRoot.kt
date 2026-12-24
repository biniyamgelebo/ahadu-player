package com.zemen.player.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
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
import androidx.compose.material.icons.outlined.QueueMusic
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
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.zemen.player.PlayerViewModel
import com.zemen.player.data.MediaKind
import com.zemen.player.ui.components.AppBackground
import com.zemen.player.ui.components.MiniPlayer
import com.zemen.player.ui.player.PlayerScreen
import com.zemen.player.ui.screens.EqualizerScreen
import com.zemen.player.ui.screens.MoreScreen
import com.zemen.player.ui.screens.MusicLibraryScreen
import com.zemen.player.ui.screens.PrivateScreen
import com.zemen.player.ui.screens.QueueScreen
import com.zemen.player.ui.screens.LegalDocument
import com.zemen.player.ui.screens.LegalScreen
import com.zemen.player.ui.screens.SettingsScreen
import com.zemen.player.ui.screens.ThemeStoreScreen
import com.zemen.player.ui.screens.VideoLibraryScreen

enum class Tab(val label: String, val icon: ImageVector) {
    Videos("Videos", Icons.Outlined.VideoLibrary),
    Music("Music", Icons.Outlined.LibraryMusic),
    Queue("Playlist", Icons.Outlined.QueueMusic),
    More("More", Icons.Outlined.Apps),
}

private enum class Overlay { Settings, Appearance, Equalizer, Private, ThemeStore, Privacy, Terms }

@Composable
fun ZemenPlayerRoot(viewModel: PlayerViewModel, inPip: Boolean = false) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val queue by viewModel.queue.collectAsStateWithLifecycle()

    var tab by rememberSaveable { mutableStateOf(Tab.Videos) }
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    var overlay by rememberSaveable { mutableStateOf<Overlay?>(null) }
    val snackbar = remember { SnackbarHostState() }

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
                kotlinx.coroutines.delay(1100)
                snackbar.currentSnackbarData?.dismiss()
            }
        }
    }

    // ---- one-tap update prompt (auto-check + background download happen in the ViewModel) ----
    val update by viewModel.updateState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val installLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            viewModel.consumeUpdateApk()
            viewModel.dismissUpdateCheck()
        } else {
            viewModel.notifyUpdateInstallFailure()
        }
    }
    val updateApk = update.apk
    if (!inPip && updateApk != null) {
        val canInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
        UpdateReadyDialog(
            versionName = update.release?.versionName.orEmpty(),
            notes = update.release?.notes.orEmpty(),
            canInstall = canInstall,
            onInstall = {
                if (!canInstall) {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                Uri.parse("package:${context.packageName}"),
                            )
                        )
                    }
                } else {
                    runCatching {
                        val uri = FileProvider.getUriForFile(
                            context,
                            "${context.packageName}.updates",
                            updateApk,
                        )
                        installLauncher.launch(
                            Intent(Intent.ACTION_INSTALL_PACKAGE)
                                .setDataAndType(uri, "application/vnd.android.package-archive")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                .putExtra(Intent.EXTRA_RETURN_RESULT, true)
                        )
                    }.onFailure { viewModel.notifyUpdateInstallFailure() }
                }
            },
            onLater = { viewModel.dismissUpdateCheck() },
        )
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
                    MiniPlayer(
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

/** Modern, privacy-first prompt shown once an update APK is downloaded. */
@Composable
private fun UpdateReadyDialog(
    versionName: String,
    notes: String,
    canInstall: Boolean,
    onInstall: () -> Unit,
    onLater: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Dialog(onDismissRequest = onLater) {
        Surface(
            shape = RoundedCornerShape(30.dp),
            color = colors.surface,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(colors.primary, colors.secondary)
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(28.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text("A new version is ready", style = MaterialTheme.typography.titleLarge)
                if (versionName.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Surface(shape = RoundedCornerShape(50), color = colors.primary.copy(alpha = 0.12f)) {
                        Text(
                            "Version $versionName",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "It takes a moment to install and keeps all your settings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (notes.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        notes,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Official release over HTTPS · no personal data sent",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onInstall,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (canInstall) "Install now" else "Allow & install")
                }
                TextButton(onClick = onLater) { Text("Later") }
            }
        }
    }
}

/** Rounded, icon-led snackbar used for all in-app feedback. */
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
