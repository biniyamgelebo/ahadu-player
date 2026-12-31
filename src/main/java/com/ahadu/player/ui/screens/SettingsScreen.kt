package com.ahadu.player.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.BuildConfig
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.Accent
import com.ahadu.player.data.BackupPayload
import com.ahadu.player.data.CaptionBackground
import com.ahadu.player.data.CaptionTextColor
import com.ahadu.player.data.ThemeMode
import com.ahadu.player.playback.PlaybackAnalytics
import com.ahadu.player.ui.components.GradientSlider
import com.ahadu.player.ui.theme.accentColors
import com.ahadu.player.util.formatSpeed
import kotlin.math.roundToInt

private enum class SettingsDialog { Theme, Speed, TextColor, Background, PrivateAutoLock, ScanFolders }

private enum class SettingsConfirm { ClearPositions, ResetStats }

@Composable
fun SettingsScreen(
    viewModel: PlayerViewModel,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    appearanceOnly: Boolean = false,
    onOpenThemeStore: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenTerms: () -> Unit = {},
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val counters by PlaybackAnalytics.counters.collectAsStateWithLifecycle()
    var dialog by remember { mutableStateOf<SettingsDialog?>(null) }
    var confirm by remember { mutableStateOf<SettingsConfirm?>(null) }
    var pendingBackup by remember { mutableStateOf<BackupPayload?>(null) }
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current

    var exportPassword by remember { mutableStateOf("") }
    var askExportPassword by remember { mutableStateOf(false) }
    var lockedBackup by remember { mutableStateOf<Uri?>(null) }
    var importPassword by remember { mutableStateOf("") }
    val damaged by viewModel.damagedData.collectAsStateWithLifecycle()
    val damagedLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri -> if (uri != null) viewModel.exportDamagedData(uri) }
    val exportBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri, exportPassword)
        exportPassword = ""
    }
    val importBackupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.readBackup(uri, null, { lockedBackup = uri }) { payload -> pendingBackup = payload }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Pinned header keeps status bar icons crisp while scrolling.
        Box(
            Modifier
                .fillMaxWidth()
                .background(colors.background.copy(alpha = 0.94f))
                .padding(horizontal = 20.dp),
        ) {
            if (onBack != null) {
                SubScreenHeader(
                    if (appearanceOnly) "Look & feel" else "Settings",
                    onBack,
                    subtitle = if (appearanceOnly) "Theme, colors & accents" else "Personalize your player",
                )
            } else {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(top = 12.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Settings",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            "Personalize your player",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(colors.primary, colors.secondary))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = colors.outline.copy(alpha = 0.08f))

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {

        // ---------- Appearance ----------
        SettingsCard("Appearance", Icons.Rounded.Palette) {
            SettingRow(
                icon = Icons.Rounded.DarkMode,
                title = "Theme",
                subtitle = "Choose how Ahadu looks",
                value = settings.themeMode.friendlyLabel,
                onClick = { dialog = SettingsDialog.Theme },
            )
            RowDivider()
            Column(Modifier.padding(vertical = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingIcon(Icons.Rounded.Palette)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Accent color", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            "Highlights, controls and sliders",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Accent.entries.chunked(4).forEach { rowAccents ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowAccents.forEach { accent ->
                                val selected = accent == settings.accent
                                val (primary, secondary) = accentColors(accent)
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .selectable(
                                            selected = selected,
                                            role = Role.RadioButton,
                                            onClick = { viewModel.setAccent(accent) },
                                        )
                                        .padding(vertical = 4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Box(
                                        Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = 2.dp,
                                                color = if (selected) colors.primary else colors.outline.copy(alpha = 0.22f),
                                                shape = CircleShape,
                                            )
                                            .padding(3.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(primary, secondary)))
                                            .semantics { contentDescription = "${accent.label} accent" },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (selected) {
                                            Icon(
                                                Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(19.dp),
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        accent.label,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        ),
                                        color = if (selected) colors.primary else colors.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            RowDivider()
            SwitchRow(
                icon = Icons.Rounded.Wallpaper,
                title = "Use system colors",
                description = "Match your wallpaper (Android 12+).",
                checked = settings.dynamicColor,
                onCheckedChange = viewModel::setDynamicColor,
            )
            RowDivider()
            SettingRow(
                icon = Icons.Rounded.Download,
                title = "Theme store",
                subtitle = "Download accent themes online",
                value = settings.customAccent?.name,
                onClick = onOpenThemeStore,
            )
        }

        if (appearanceOnly) return@Column

        // ---------- Playback ----------
        SettingsCard("Playback", Icons.Rounded.PlayCircle) {
            SwitchRow(
                icon = Icons.Rounded.History,
                title = "Resume where you left off",
                description = "Continue from your last position in each file.",
                checked = settings.resumeEnabled,
                onCheckedChange = viewModel::setResumeEnabled,
            )
            RowDivider()
            SwitchRow(
                icon = Icons.Rounded.SkipNext,
                title = "Play the next item",
                description = "Keep going through your playlist automatically.",
                checked = settings.autoplayNext,
                onCheckedChange = viewModel::setAutoplayNext,
            )
            RowDivider()
            SettingRow(
                icon = Icons.Rounded.Speed,
                title = "Default speed",
                subtitle = "Starting speed for new playback",
                value = formatSpeed(settings.defaultSpeed),
                onClick = { dialog = SettingsDialog.Speed },
            )
            RowDivider()
            SettingRow(
                icon = Icons.Rounded.RestartAlt,
                title = "Clear saved positions",
                subtitle = "Forget every resume point",
                onClick = { confirm = SettingsConfirm.ClearPositions },
            )
            RowDivider()
            SwitchRow(
                icon = Icons.Rounded.Bolt,
                title = "Lite mode",
                description = "Reduce animations and visual effects for smoother performance on slower phones.",
                checked = settings.liteMode,
                onCheckedChange = viewModel::setLiteMode,
            )
            RowDivider()
            SwitchRow(
                icon = Icons.Rounded.HighQuality,
                title = "High quality thumbnails",
                description = "Show sharper video thumbnails (turn off to save memory on slower phones).",
                checked = settings.highQualityThumbnails,
                onCheckedChange = viewModel::setHighQualityThumbnails,
            )
            RowDivider()
            SwitchRow(
                icon = Icons.Rounded.FolderOpen,
                title = "Scan all folders",
                description = "Include media from every folder on your device.",
                checked = settings.scanAllFolders,
                onCheckedChange = viewModel::setScanAllFolders,
            )
            if (!settings.scanAllFolders) {
                RowDivider()
                SettingRow(
                    icon = Icons.Rounded.Folder,
                    title = "Folders to scan",
                    subtitle = "Choose which folders appear in your library",
                    value = if (settings.includedScanFolders.isEmpty()) "None" else "${settings.includedScanFolders.size} selected",
                    onClick = { dialog = SettingsDialog.ScanFolders },
                )
            }
            RowDivider()
            SettingRow(
                icon = Icons.Rounded.Lock,
                title = "Private auto-lock",
                subtitle = "Lock Private after a set time",
                value = when (settings.privateAutoLockMinutes) {
                    0 -> "Off"
                    1 -> "1 minute"
                    else -> "${settings.privateAutoLockMinutes} minutes"
                },
                onClick = { dialog = SettingsDialog.PrivateAutoLock },
            )
        }

        // ---------- Subtitles ----------
        SettingsCard("Subtitles", Icons.Rounded.Subtitles) {
            var scale by remember(settings.captionScale) { mutableFloatStateOf(settings.captionScale) }
            Column(Modifier.padding(top = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SettingIcon(Icons.Rounded.FormatSize)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Text size", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                        Text(
                            "Scale captions and external subtitles",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    ValuePill("${(scale * 100).roundToInt()}%")
                }
                Spacer(Modifier.height(4.dp))
                GradientSlider(
                    value = scale,
                    onValueChange = { scale = it },
                    valueRange = 0.75f..2f,
                    onValueChangeFinished = { viewModel.setCaptionScale(scale) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(38.dp),
                    trackHeight = 6.dp,
                    contentDescription = "Subtitle text size",
                )
                Spacer(Modifier.height(4.dp))
            }

            // Live caption preview
            val previewTextColor = when (settings.captionTextColor) {
                CaptionTextColor.White -> Color.White
                CaptionTextColor.Yellow -> Color(0xFFFFFF00)
                CaptionTextColor.Cyan -> Color(0xFF00FFFF)
            }
            val previewBackground = when (settings.captionBackground) {
                CaptionBackground.None -> Color.Transparent
                CaptionBackground.Solid -> Color.Black
                CaptionBackground.Translucent -> Color.Black.copy(alpha = 0.66f)
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (colors.background.luminance() < 0.5f) {
                            Brush.verticalGradient(listOf(Color(0xFF1A1E2E), Color(0xFF090A10)))
                        } else {
                            Brush.verticalGradient(listOf(colors.surfaceVariant, colors.surface))
                        }
                    )
                    .border(1.dp, colors.outline.copy(alpha = 0.10f), RoundedCornerShape(20.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Subtitles look like this",
                    color = previewTextColor,
                    fontSize = (17 * scale).sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .padding(horizontal = 14.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(previewBackground)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
            Spacer(Modifier.height(10.dp))
            RowDivider()
            SettingRow(
                icon = Icons.Rounded.FormatColorText,
                title = "Text color",
                value = settings.captionTextColor.friendlyLabel,
                onClick = { dialog = SettingsDialog.TextColor },
            )
            RowDivider()
            SettingRow(
                icon = Icons.Rounded.Contrast,
                title = "Background",
                value = settings.captionBackground.friendlyLabel,
                onClick = { dialog = SettingsDialog.Background },
            )
        }

        // ---------- Library & backup ----------
        SettingsCard("Library & backup", Icons.Rounded.Backup) {
            SettingRow(
                icon = Icons.Rounded.Backup,
                title = "Back up playlists & favorites",
                subtitle = "Save ${playlists.size} playlists and ${favoriteIds.size} favorites to a file",
                onClick = { exportPassword = ""; askExportPassword = true },
            )
            if (damaged != null) {
                RowDivider()
                SettingRow(
                    icon = Icons.Rounded.BugReport,
                    title = "Save unreadable data",
                    subtitle = "Export saved data the app could not read",
                    onClick = { damagedLauncher.launch("ahadu-recovery.txt") },
                )
            }
            RowDivider()
            SettingRow(
                icon = Icons.Rounded.Restore,
                title = "Restore from backup",
                subtitle = "Merge or replace using a saved backup file",
                onClick = {
                    importBackupLauncher.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
                },
            )
        }

        // ---------- About ----------
        SettingsCard("About", Icons.Rounded.Info) {
            SettingRow(
                icon = Icons.Rounded.PlayCircle,
                title = "Ahadu Media Player",
                subtitle = "Media player for Android",
                value = BuildConfig.VERSION_NAME,
            )
            RowDivider()
            SettingRow(
                icon = Icons.Rounded.Refresh,
                title = "Check for updates",
                subtitle = "Look for a newer release",
                onClick = { viewModel.checkForUpdate() },
            )
            RowDivider()
            SettingRow(
                icon = Icons.Rounded.Email,
                title = "Report an issue",
                subtitle = "Email the developer",
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(
                                Intent.ACTION_SENDTO,
                                Uri.parse(
                                    "mailto:biniamgelebo@gmail.com" +
                                        "?subject=" + Uri.encode("Ahadu Media Player feedback")
                                ),
                            )
                        )
                    }
                },
            )
            RowDivider()
            SettingRow(
                icon = Icons.Rounded.Shield,
                title = "Privacy policy",
                subtitle = "What stays on your phone",
                onClick = onOpenPrivacy,
            )
            RowDivider()
            SettingRow(
                icon = Icons.Rounded.Description,
                title = "Terms of use",
                subtitle = "The agreement for using Ahadu",
                onClick = onOpenTerms,
            )
        }

        Spacer(Modifier.height(16.dp))
        DeveloperFooter()
        Spacer(Modifier.height(10.dp))
        Text(
            "No account, no ads. Internet is used for online themes and update checks. Made with care for the Ahadu project.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant.copy(alpha = 0.85f),
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
        )
        Spacer(Modifier.height(28.dp))
        }
    }

    when (dialog) {
        SettingsDialog.Theme -> ChoiceDialog(
            title = "Theme",
            options = ThemeMode.entries.map { it to it.friendlyLabel },
            selected = settings.themeMode,
            onSelect = viewModel::setThemeMode,
            onDismiss = { dialog = null },
        )
        SettingsDialog.Speed -> ChoiceDialog(
            title = "Default speed",
            options = listOf(0.5f, 1f, 1.25f, 1.5f, 2f).map { it to formatSpeed(it) },
            selected = settings.defaultSpeed,
            onSelect = viewModel::setDefaultSpeed,
            onDismiss = { dialog = null },
        )
        SettingsDialog.TextColor -> ChoiceDialog(
            title = "Subtitle text color",
            options = CaptionTextColor.entries.map { it to it.friendlyLabel },
            selected = settings.captionTextColor,
            onSelect = viewModel::setCaptionTextColor,
            onDismiss = { dialog = null },
        )
        SettingsDialog.Background -> ChoiceDialog(
            title = "Subtitle background",
            options = CaptionBackground.entries.map { it to it.friendlyLabel },
            selected = settings.captionBackground,
            onSelect = viewModel::setCaptionBackground,
            onDismiss = { dialog = null },
        )
        SettingsDialog.PrivateAutoLock -> ChoiceDialog(
            title = "Private auto-lock",
            options = listOf(0, 1, 5, 15, 30, 60).map { minutes ->
                minutes to when (minutes) {
                    0 -> "Off"
                    1 -> "After 1 minute"
                    else -> "After $minutes minutes"
                }
            },
            selected = settings.privateAutoLockMinutes,
            onSelect = viewModel::setPrivateAutoLockMinutes,
            onDismiss = { dialog = null },
        )
        SettingsDialog.ScanFolders -> {
            val folders = remember { viewModel.availableScanFolders() }
            var selected by remember(settings.includedScanFolders) { mutableStateOf(settings.includedScanFolders) }
            AlertDialog(
                onDismissRequest = { dialog = null },
                containerColor = colors.surface,
                shape = RoundedCornerShape(28.dp),
                title = { Text("Folders to scan", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
                text = {
                    if (folders.isEmpty()) {
                        Text("No folders found yet. Open the library once so the app can scan your media.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        androidx.compose.foundation.lazy.LazyColumn(Modifier.fillMaxWidth()) {
                            folders.forEach { folder ->
                                item {
                                    val checked = folder in selected
                                    Row(
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { selected = if (checked) selected - folder else selected + folder }
                                            .padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        androidx.compose.material3.Checkbox(checked = checked, onCheckedChange = { isChecked -> selected = if (isChecked) selected + folder else selected - folder })
                                        Spacer(Modifier.width(8.dp))
                                        Text(folder, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { viewModel.setIncludedScanFolders(selected); dialog = null }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
            )
        }
        null -> Unit
    }

    confirm?.let { action ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    when (action) {
                        SettingsConfirm.ClearPositions -> "Clear saved positions?"
                        SettingsConfirm.ResetStats -> "Reset playback stats?"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            },
            text = {
                Text(
                    when (action) {
                        SettingsConfirm.ClearPositions -> "Every file will start from the beginning again."
                        SettingsConfirm.ResetStats -> "Playback stat counters will be cleared."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    when (action) {
                        SettingsConfirm.ClearPositions -> viewModel.clearResumePositions()
                        SettingsConfirm.ResetStats -> PlaybackAnalytics.reset()
                    }
                    confirm = null
                }) { Text("Confirm") }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text("Cancel") }
            },
        )
    }

    if (askExportPassword) {
        AlertDialog(
            onDismissRequest = { askExportPassword = false },
            containerColor = colors.surface,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Protect the backup?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = exportPassword,
                    onValueChange = { exportPassword = it },
                    singleLine = true,
                    label = { Text("Password (optional)") },
                    supportingText = { Text("Leave blank for an unprotected file; use at least 8 characters to encrypt it.") },
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp),
                )
            },
            confirmButton = {
                TextButton(
                    enabled = exportPassword.isEmpty() || exportPassword.length >= 8,
                    onClick = {
                        askExportPassword = false
                        exportBackupLauncher.launch("ahadu-backup-${java.time.LocalDate.now()}.json")
                    },
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { askExportPassword = false }) { Text("Cancel") } },
        )
    }

    lockedBackup?.let { uri ->
        AlertDialog(
            onDismissRequest = { lockedBackup = null; importPassword = "" },
            containerColor = colors.surface,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Backup password", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = importPassword,
                    onValueChange = { importPassword = it },
                    singleLine = true,
                    label = { Text("Password") },
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.readBackup(uri, importPassword, {}) { payload ->
                        pendingBackup = payload
                        lockedBackup = null
                        importPassword = ""
                    }
                }) { Text("Open") }
            },
            dismissButton = {
                TextButton(onClick = { lockedBackup = null; importPassword = "" }) { Text("Cancel") }
            },
        )
    }

    pendingBackup?.let { backup ->
        AlertDialog(
            onDismissRequest = { pendingBackup = null },
            containerColor = colors.surface,
            shape = RoundedCornerShape(28.dp),
            title = { Text("Restore backup?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Found ${backup.playlists.size} playlists (${backup.playlistTrackCount} items) and ${backup.favoriteIds.size} favorites. " +
                        "Merge keeps what you already have; Replace overwrites them."
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        viewModel.applyBackup(backup, replace = true)
                        pendingBackup = null
                    }) { Text("Replace") }
                    TextButton(onClick = {
                        viewModel.applyBackup(backup, replace = false)
                        pendingBackup = null
                    }) { Text("Merge") }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingBackup = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(top = 18.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, bottom = 8.dp)
                .height(28.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(
                                colors.primary.copy(alpha = 0.24f),
                                colors.secondary.copy(alpha = 0.14f),
                            )
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    icon,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                title.uppercase(),
                style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.2.sp),
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
            )
        }
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = colors.surfaceContainerLow.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, colors.outline.copy(alpha = 0.10f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp), content = content)
        }
    }
}

@Composable
private fun RowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 50.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.12f),
    )
}

@Composable
private fun SettingIcon(icon: ImageVector) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        colors.primary.copy(alpha = 0.24f),
                        colors.secondary.copy(alpha = 0.14f),
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun ValuePill(value: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
        modifier = Modifier.widthIn(max = 132.dp),
    ) {
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    value: String? = null,
    onClick: (() -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingIcon(icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        value?.let {
            Spacer(Modifier.width(8.dp))
            ValuePill(it)
        }
        if (onClick != null) {
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SettingIcon(icon)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                description,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = colors.primary,
                checkedBorderColor = Color.Transparent,
                uncheckedThumbColor = colors.onSurfaceVariant,
                uncheckedTrackColor = colors.surfaceVariant,
                uncheckedBorderColor = colors.outline.copy(alpha = 0.4f),
            ),
        )
    }
}

@Composable
private fun DeveloperFooter() {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = colors.surfaceContainerLow.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.16f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = 0.22f),
                            colors.secondary.copy(alpha = 0.10f),
                            colors.surfaceContainerLow.copy(alpha = 0f),
                        )
                    )
                ),
        ) {
            Row(
                Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(colors.primary, colors.secondary))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "BG",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Biniyam Gelebo",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = colors.primary.copy(alpha = 0.14f),
                        ) {
                            Text(
                                "Developer",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "biniamgelebo@gmail.com",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> ChoiceDialog(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surface,
        title = { Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                options.forEach { (value, label) ->
                    val isSelected = value == selected
                    val rowColor by animateColorAsState(
                        targetValue = if (isSelected) {
                            colors.primary.copy(alpha = 0.12f)
                        } else {
                            colors.surfaceVariant.copy(alpha = 0.35f)
                        },
                        label = "choiceRow",
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(rowColor)
                            .selectable(
                                selected = isSelected,
                                role = Role.RadioButton,
                            ) {
                                onSelect(value)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            label,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) colors.primary else colors.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(
                            Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) colors.primary else Color.Transparent)
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) Color.Transparent else colors.outline.copy(alpha = 0.6f),
                                    shape = CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
        shape = RoundedCornerShape(30.dp),
    )
}

private val ThemeMode.friendlyLabel: String
    get() = when (this) {
        ThemeMode.System -> "System"
        ThemeMode.Light -> "Light"
        ThemeMode.Dark -> "Dark"
    }

private val CaptionTextColor.friendlyLabel: String
    get() = when (this) {
        CaptionTextColor.White -> "White"
        CaptionTextColor.Yellow -> "Yellow"
        CaptionTextColor.Cyan -> "Blue"
    }

private val CaptionBackground.friendlyLabel: String
    get() = when (this) {
        CaptionBackground.None -> "No background"
        CaptionBackground.Solid -> "Solid black"
        CaptionBackground.Translucent -> "Soft black"
    }
