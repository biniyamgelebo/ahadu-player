package com.ahadu.player.ui.screens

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
            "Last updated 26 December 2026",
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        sections.forEach { section ->
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
            ) {
                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(section.first, style = MaterialTheme.typography.titleMedium)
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
        "Ahadu Media Player has no account, ads or analytics of its own. The developer does not receive your media, playlists or settings.",
    "Stored on your phone" to
        "Settings, playlists, favorites, history, resume positions, IPTV sources (including any login details in their addresses) and private-folder information. The PIN is stored only as a salted hash.",
    "Your media files" to
        "Ahadu reads video and audio files to list and play them. It moves, renames or deletes files when you ask it to. It does not upload them to the developer.",
    "Permissions" to
        "Access to media or all files (to play and manage them), media management, network and local network access, notifications, background playback, audio settings and biometric unlock. Android handles your fingerprint or face; Ahadu only learns whether unlock succeeded. Ahadu does not ask for location, contacts, camera or microphone access.",
    "When the internet is used" to
        "Themes are fetched from GitHub or jsDelivr, and update checks go to GitHub. IPTV playlists, streams and channel images come from the addresses you add. These services receive your IP address and the requested address. HTTP connections are not encrypted.",
    "Casting" to
        "Casting uses Google's Cast software, and Google's privacy policy applies to it. To cast a file on your phone, Ahadu makes it available to the TV over your local network without HTTPS encryption.",
    "Private folder" to
        "Files you move to Private are stored in Ahadu's own app storage, away from other apps on a normal device. They are not encrypted by Ahadu. Some private items, such as streams or files added from another app, keep their original source.",
    "Backups" to
        "You can export selected data to a file you choose, with optional password encryption. The PIN hash and private media files are not included. Android automatic backup is turned off.",
    "Deleting your data" to
        "Uninstalling Ahadu or clearing its data in Android settings removes what it stored, including private copies. Unhide private files first if you want to keep them. Exported backups and files elsewhere on your phone remain.",
    "Changes and contact" to
        "This policy may be updated with new versions of the app. Questions: biniamgelebo@gmail.com",
)

private val termsSections = listOf(
    "Using Ahadu" to
        "Ahadu Media Player is a free media player for Android. By using it you agree to these terms. If you do not agree, stop using the app.",
    "Your content" to
        "You are responsible for the files, streams and playlists you play, and for having the right to use them. Ahadu does not provide any TV channels or media content.",
    "Managing files" to
        "Moving, renaming and deleting act on your real files. Deletion may be permanent, so keep backups of anything important.",
    "Private folder" to
        "Private is not encryption. Uninstalling Ahadu or clearing its data permanently deletes private copies. If you forget your PIN, you may lose access to them.",
    "Third-party services" to
        "IPTV providers, casting, GitHub and jsDelivr are run by others, under their own terms. The developer is not responsible for their content or availability.",
    "No warranty" to
        "To the extent the law allows, Ahadu is provided as is, without warranty, and the developer is not liable for lost data or other damage from using it. Your legal rights that cannot be waived still apply.",
    "Changes" to
        "Features and terms may change. Continuing to use Ahadu after an update means you accept the updated terms.",
    "Contact" to
        "Questions about these terms: biniamgelebo@gmail.com",
)
