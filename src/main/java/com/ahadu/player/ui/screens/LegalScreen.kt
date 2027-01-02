package com.ahadu.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush

enum class LegalDocument(val title: String, val subtitle: String) {
    Privacy("Privacy policy", "What stays on your phone and what goes online"),
    Terms("Terms of use", "The agreement for using Ahadu Media Player"),
}

/** In-app privacy policy and terms of use. */
@Composable
fun LegalScreen(
    document: LegalDocument,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val sections = when (document) {
        LegalDocument.Privacy -> privacySections
        LegalDocument.Terms -> termsSections
    }
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        SubScreenHeader(document.title, onBack, subtitle = document.subtitle)
        Text(
            "Last updated 29 December 2026",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        sections.forEach { section ->
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, glassBorderBrush()),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
            ) {
                Column(
                    Modifier
                        .background(glassSheenBrush())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        section.first,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                    )
                    Text(
                        section.second,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
    }
}

private val privacySections = listOf(
    "The short version" to
        "Ahadu Media Player is a local-first media player. It has no account, no ads, and no built-in analytics. The developer does not receive your media, playlists, or settings.",
    "What stays on your phone" to
        "Your settings, playlists, favorites, watch/listen history, resume positions, theme choices, and private-folder information are stored locally on your device. Private-folder PINs are stored only as a salted hash.",
    "Your media and files" to
        "Ahadu reads supported audio and video files on your device so you can browse and play them. When you choose, it can also move, copy, rename, or delete selected files. Your media is not uploaded to the developer.",
    "Permissions" to
        "Ahadu may ask for media/file access (to find and manage media), notifications, audio settings, and biometric unlock. Biometric unlock is handled by Android; Ahadu only receives the unlock result. Ahadu does not ask for location, contacts, camera, or microphone access.",
    "Internet use" to
        "Internet access is used only for optional features such as online themes and app update checks. Services you connect to may receive normal request data like your IP address. Local playback does not upload your media.",
    "Private folder" to
        "Files moved to Private are stored in Ahadu's app storage. Private is for hiding/organizing inside the app, not full encryption. If you uninstall the app, clear app data, or forget your PIN, private copies may be lost unless you unhide them first.",
    "Backup and restore" to
        "You can export and restore selected app data (such as playlists and settings) to a plain JSON file you choose. Keep backup files somewhere safe. Private media files and PIN hashes are not included in backups.",
    "Your control" to
        "You can unhide private files, clear app data in Android settings, or uninstall Ahadu at any time. Exported backup files you created will remain where you saved them.",
    "Contact" to
        "Questions about privacy: biniamgelebo@gmail.com",
)

private val termsSections = listOf(
    "Using Ahadu" to
        "Ahadu Media Player is a free Android media player. By using the app, you agree to these terms. If you do not agree, please stop using the app.",
    "Your media and responsibility" to
        "You are responsible for the media files you access and for making sure you have the right to use them. Ahadu does not provide or host media content.",
    "File management" to
        "Features like move, rename, delete, and private-folder actions affect real files on your device. Some actions may be permanent, so keep backups of important files.",
    "Private folder" to
        "The Private folder is a convenience feature inside the app, not full encryption. Uninstalling Ahadu, clearing app data, or forgetting your PIN can make private copies inaccessible or permanently lost.",
    "Online services" to
        "Optional online features (such as themes or update checks) may rely on third-party services with their own terms and availability. The developer is not responsible for third-party services.",
    "No warranty" to
        "To the extent allowed by law, Ahadu is provided “as is” without warranties. The developer is not responsible for data loss or other damages resulting from use of the app. Rights that cannot be waived by law still apply.",
    "Changes and updates" to
        "Features may change across app versions. These terms may also be updated when the app changes.",
    "Contact" to
        "Questions about these terms: biniamgelebo@gmail.com",
)
