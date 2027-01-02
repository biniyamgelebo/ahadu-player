package com.ahadu.player.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.OnlineTheme
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush
import com.ahadu.player.ui.theme.parseHexColor

/** Downloads accent themes from the catalog published with the project. */
@Composable
fun ThemeStoreScreen(
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val store by viewModel.themeStore.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) { viewModel.loadOnlineThemes() }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        SubScreenHeader("Theme store", onBack, subtitle = "Download a fresh look")
        Text(
            "Themes are fetched securely from the project's online theme catalog. Your personal media library stays on your device.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))

        settings.customAccent?.let { applied ->
            val primary = parseHexColor(applied.primary) ?: colors.primary
            val secondary = parseHexColor(applied.secondary) ?: colors.secondary
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, glassBorderBrush()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier
                        .background(glassSheenBrush())
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(Brush.linearGradient(listOf(primary, secondary)))
                            .background(glassSheenBrush())
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(applied.name, style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Applied online theme",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary,
                        )
                    }
                    OutlinedButton(onClick = { viewModel.clearOnlineTheme() }) { Text("Remove") }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        when {
            store.loading -> Row(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = 36.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                Spacer(Modifier.width(12.dp))
                Text("Fetching themes…", style = MaterialTheme.typography.bodyMedium)
            }

            store.error != null -> Surface(
                shape = RoundedCornerShape(26.dp),
                color = colors.surfaceContainerLow.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, glassBorderBrush()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier
                        .background(glassSheenBrush())
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(34.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("Can't load themes right now", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Check your internet connection and try again.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = { viewModel.loadOnlineThemes(force = true) }) { Text("Retry") }
                }
            }

            store.themes.isEmpty() -> Text(
                "No themes published yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 24.dp),
            )

            else -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                store.themes.forEach { theme ->
                    ThemeCard(
                        theme = theme,
                        applied = settings.customAccent?.name == theme.name,
                        onApply = { viewModel.applyOnlineTheme(theme) },
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Surface(
            onClick = {
                runCatching {
                    context.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse("https://github.com/biniyamgelebo/ahadu-player"),
                        )
                    )
                }
            },
            shape = RoundedCornerShape(20.dp),
            color = colors.surfaceContainerLow.copy(alpha = 0.82f),
            border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                Modifier
                    .background(glassSheenBrush())
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Palette,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "Publish your own theme in the catalog on GitHub",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    Icons.Rounded.Download,
                    contentDescription = null,
                    tint = colors.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

@Composable
private fun ThemeCard(theme: OnlineTheme, applied: Boolean, onApply: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val primary = parseHexColor(theme.primary) ?: colors.primary
    val secondary = parseHexColor(theme.secondary) ?: colors.secondary
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (applied) colors.primary.copy(alpha = 0.10f) else colors.surfaceContainerLow.copy(alpha = 0.88f),
        border = BorderStroke(
            1.dp,
            if (applied) {
                androidx.compose.ui.graphics.SolidColor(colors.primary.copy(alpha = 0.35f))
            } else {
                glassBorderBrush()
            }
        ),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .background(glassSheenBrush())
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(17.dp))
                    .background(Brush.linearGradient(listOf(primary, secondary)))
                    .background(glassSheenBrush())
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(theme.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "by ${theme.author}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            if (applied) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Applied",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.primary,
                    )
                }
            } else {
                Button(onClick = onApply) { Text("Apply") }
            }
        }
    }
}
