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
            "Last updated December 2026",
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
        "Ahadu Media Player has no account, no ads and no tracking. Your media, " +
        "playlists and settings stay on your phone.",
    "What is stored on your phone" to
        "Settings, playlist, resume positions, recently played items, imported file " +
        "references and the private-folder list are stored locally in app storage. " +
        "The private-folder PIN is stored only as a hash. Ahadu does not upload your " +
        "local library or app data.",
    "When the internet is used" to
        "The Theme store fetches public files from the project's " +
        "GitHub repository. IPTV playlists and live streams connect to the URLs you " +
        "choose; credentials embedded in those URLs are sent to their provider. " +
        "Prefer HTTPS because HTTP traffic is not encrypted. No usage analytics or " +
        "device identifiers are sent to Ahadu.",
    "Permissions" to
        "Ahadu asks for access to your video and audio files, internet (for themes, " +
        "user-added IPTV), local network access for IPTV sources on your network, notifications and foreground playback. It " +
        "does not use location, contacts, camera or microphone.",
    "Private folder" to
        "The private folder hides items inside the app only. The files remain on the " +
        "device and can be seen by other apps with storage access.",
    "Your control" to
        "You can clear saved data from Settings, or uninstall Ahadu, to remove " +
        "everything it stored. Questions: biniamgelebo@gmail.com",
)

private val termsSections = listOf(
    "Using Ahadu" to
        "Ahadu Media Player is a free media player for Android. You may use it for " +
        "personal playback of media on your device.",
    "Your media" to
        "You are responsible for the content you play and for having the rights to " +
        "it. Files deleted through the app are deleted permanently.",
    "Private folder" to
        "The private folder is a convenience, not encryption. Files stay readable by " +
        "other apps that have storage access.",
    "Online themes" to
        "Themes downloaded from the catalog are cosmetic and are provided as is. " +
        "Applying a theme changes colors only.",
    "No warranty" to
        "Ahadu is provided \"as is\", without warranty of any kind. Playback depends " +
        "on the codecs supported by your device.",
    "Changes" to
        "Features may change between versions. Continued use after an update means " +
        "you accept the updated terms.",
    "Contact" to
        "Questions about these terms: biniamgelebo@gmail.com",
)
