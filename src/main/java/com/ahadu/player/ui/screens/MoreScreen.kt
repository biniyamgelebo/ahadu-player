package com.ahadu.player.ui.screens

import androidx.compose.ui.text.ExperimentalTextApi
import android.content.Intent
import android.net.Uri

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.PlayArrow
import com.ahadu.player.BuildConfig
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.playback.PlaybackAnalytics
import com.ahadu.player.playback.PlaybackCounters
import com.ahadu.player.ui.theme.auroraTriBrush
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush
import kotlinx.coroutines.launch

@Composable
fun MoreScreen(
    viewModel: PlayerViewModel,
    onOpenSettings: () -> Unit,
    onOpenAppearance: () -> Unit = {},
    onOpenEqualizer: () -> Unit,
    onOpenPrivate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val counters by PlaybackAnalytics.counters.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val privateIds by viewModel.privateIds.collectAsStateWithLifecycle()
    var showFormats by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showConverter by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
    ) {
        Spacer(Modifier.height(16.dp))
        Wordmark(subtitle = "Tools for your media")
        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard(
                title = "Look & feel",
                subtitle = if (settings.dynamicColor) {
                    "System colors"
                } else {
                    settings.themeMode.name.lowercase().replaceFirstChar { it.uppercase() }
                },
                icon = Icons.Rounded.Palette,
                colors = listOf(Color(0xFF34D399), Color(0xFF0EA5A5)),
                modifier = Modifier.weight(1f),
                onClick = onOpenAppearance,
            )
            FeatureCard(
                title = "Equalizer",
                subtitle = if (settings.eqEnabled) "On · bass to treble" else "Off · bass to treble",
                icon = Icons.Rounded.Equalizer,
                colors = listOf(Color(0xFFFB923C), Color(0xFFF43F5E)),
                modifier = Modifier.weight(1f),
                onClick = onOpenEqualizer,
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            FeatureCard(
                title = "Private",
                subtitle = "${privateIds.size} hidden",
                icon = Icons.Rounded.VisibilityOff,
                colors = listOf(Color(0xFFFBBF24), Color(0xFFF59E0B)),
                modifier = Modifier.weight(1f),
                onClick = onOpenPrivate,
            )
            FeatureCard(
                title = "Video to audio",
                subtitle = "Extract audio from video",
                icon = Icons.Rounded.Movie,
                colors = listOf(Color(0xFF8B5CF6), Color(0xFF3B82F6)),
                modifier = Modifier.weight(1f),
                onClick = { showConverter = true },
            )
        }

        Spacer(Modifier.height(24.dp))
        SectionLabel("Explore", icon = Icons.Rounded.Insights)
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.9f),
            border = BorderStroke(1.dp, glassBorderBrush()),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                Modifier
                    .background(glassSheenBrush())
                    .padding(horizontal = 14.dp, vertical = 4.dp),
            ) {
                MoreRow(Icons.Rounded.Settings, "Settings", "Theme, playback, subtitles", onOpenSettings)
                MoreRow(Icons.Rounded.Movie, "Supported media", "Formats this player can open") { showFormats = true }
                MoreRow(Icons.Rounded.Info, "About Ahadu Media Player", "Version ${BuildConfig.VERSION_NAME}") { showAbout = true }
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (showFormats) {
        AlertDialog(
            onDismissRequest = { showFormats = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Supported media") },
            text = {
                Column {
                    MediaLine("Videos", "MP4, MOV, WebM, MKV, TS and more")
                    MediaLine("Music", "MP3, M4A, OGG, Opus, FLAC, WAV, ALAC and more")
                    MediaLine("Subtitles", "VTT, SRT, TTML, ASS/SSA")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Some files need a decoder your phone may not have.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = { TextButton(onClick = { showFormats = false }) { Text("Close") } },
        )
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }

    if (showConverter) {
        VideoToAudioDialog(
            viewModel = viewModel,
            onDismiss = { showConverter = false },
        )
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val context = LocalContext.current
    val email = "biniamgelebo@gmail.com"
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.surfaceContainerHigh,
        shape = RoundedCornerShape(30.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(17.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFF59E0B), Color(0xFFF97316))
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Ahadu Media Player", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Version ${BuildConfig.VERSION_NAME} · Media player",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "A modern video and music player for Android. No account, no ads. Internet is used for online themes and update checks.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = colors.surfaceContainerLow.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, com.ahadu.player.ui.theme.glassBorderBrush()),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        Modifier
                            .background(com.ahadu.player.ui.theme.glassSheenBrush())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.linearGradient(
                                            listOf(Color(0xFFF59E0B), Color(0xFFF97316))
                                        )
                                    ),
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
                                Text(
                                    "Biniyam Gelebo",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    "Developer",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.primary,
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = colors.primary.copy(alpha = 0.12f),
                            ) {
                                Text(
                                    "Creator",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.primary,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                        HorizontalDivider(color = colors.outline.copy(alpha = 0.12f))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClickLabel = "Email $email") {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")).apply {
                                                putExtra(Intent.EXTRA_SUBJECT, "Ahadu Media Player feedback")
                                            }
                                        )
                                    }
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(colors.primary.copy(alpha = 0.12f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.Email,
                                    contentDescription = null,
                                    tint = colors.primary,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    "Email",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onSurfaceVariant,
                                )
                                Text(
                                    email,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "Write an email",
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                Text(
                    "Thank you for using Ahadu Media Player.",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun VideoToAudioDialog(
    viewModel: com.ahadu.player.PlayerViewModel,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val device by viewModel.deviceMedia.collectAsStateWithLifecycle()
    var query by remember { mutableStateOf("") }
    val videos = remember(device.videos, query) {
        val q = query.trim()
        if (q.isBlank()) device.videos else device.videos.filter { it.title.contains(q, true) }
    }
    var converting by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var pendingVideo by remember { mutableStateOf<com.ahadu.player.data.MediaTrack?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()

    androidx.compose.material3.AlertDialog(
        onDismissRequest = { if (converting == null) onDismiss() },
        shape = RoundedCornerShape(28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column {
                    Text("Video to audio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Text("Create an audio file from your video", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        text = {
            Column {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text("Audio is saved as M4A in Music/AhaduConverter.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                    }
                }

                if (converting != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Converting ${converting}…", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
                message?.let {
                    Spacer(Modifier.height(10.dp))
                    Surface(shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f), modifier = Modifier.fillMaxWidth()) {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(12.dp))
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search videos") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(10.dp))
                Text("Select a video", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                if (videos.isEmpty()) {
                    Text("No videos found.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    androidx.compose.foundation.lazy.LazyColumn(modifier = Modifier.height(280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        videos.take(60).forEach { v ->
                            item {
                                Surface(
                                    onClick = {
                                        if (converting != null) return@Surface
                                        pendingVideo = v
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.08f)),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Rounded.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(v.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            val d = v.durationMs ?: 0L
                                            val mins = d / 60000
                                            val secs = (d / 1000) % 60
                                            Text(if (d > 0) "%d:%02d".format(mins, secs) else "Video file", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)) {
                                            Text("Convert", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss, enabled = converting == null) { Text("Close") } },
    )

    pendingVideo?.let { v ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { if (converting == null) pendingVideo = null },
            shape = RoundedCornerShape(28.dp),
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Column {
                    Text("Choose audio format", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text(v.title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = {
                            val video = v
                            pendingVideo = null
                            converting = video.title
                            message = null
                            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                val result = extractAudio(context, video.uri, video.title, "m4a")
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    converting = null
                                    message = result
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("M4A", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("Fast and recommended", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("Best", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Surface(
                        onClick = {
                            val video = v
                            pendingVideo = null
                            converting = video.title
                            message = null
                            scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                                val result = extractAudio(context, video.uri, video.title, "wav")
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    converting = null
                                    message = result
                                }
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.10f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text("WAV", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text("Compatible, larger file", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { pendingVideo = null }) { Text("Cancel") } },
        )
    }
}

private fun extractAudioToM4a(context: android.content.Context, videoUri: String, title: String): String {
    return extractAudio(context, videoUri, title, "m4a")
}

private fun extractAudio(context: android.content.Context, videoUri: String, title: String, formatChoice: String): String {
    return runCatching {
        val resolver = context.contentResolver
        val inputUri = android.net.Uri.parse(videoUri)
        val extractor = android.media.MediaExtractor()
        extractor.setDataSource(context, inputUri, null)
        var audioIndex = -1
        var format: android.media.MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
            val f = extractor.getTrackFormat(i)
            val mime = f.getString(android.media.MediaFormat.KEY_MIME) ?: ""
            if (mime.startsWith("audio/")) { audioIndex = i; format = f; break }
        }
        if (audioIndex < 0 || format == null) {
            extractor.release()
            return "No audio track found in this video."
        }
        extractor.selectTrack(audioIndex)
        val safeBase = title.replace(Regex("[\\/:*?\"<>|]"), "_").trim().ifBlank { "audio" }
        val isWav = formatChoice == "wav"
        val ext = if (isWav) "wav" else "m4a"
        val mimeOut = if (isWav) "audio/wav" else "audio/mp4"
        val safeName = "$safeBase.$ext"
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Audio.Media.DISPLAY_NAME, safeName)
            put(android.provider.MediaStore.Audio.Media.MIME_TYPE, mimeOut)
            if (android.os.Build.VERSION.SDK_INT >= 29) {
                put(android.provider.MediaStore.Audio.Media.RELATIVE_PATH, "Music/AhaduConverter")
                put(android.provider.MediaStore.Audio.Media.IS_PENDING, 1)
            }
        }
        val outUri = resolver.insert(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values)
            ?: run { extractor.release(); return "Couldn't create output file." }
        resolver.openFileDescriptor(outUri, "w")?.use { pfd ->
            if (isWav) {
                writeWavFromAudioTrack(extractor, format, pfd.fileDescriptor)
            } else {
                val muxer = android.media.MediaMuxer(pfd.fileDescriptor, android.media.MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
                val dstTrack = muxer.addTrack(format)
                muxer.start()
                val buffer = java.nio.ByteBuffer.allocate(1024 * 1024)
                val info = android.media.MediaCodec.BufferInfo()
                while (true) {
                    info.offset = 0
                    info.size = extractor.readSampleData(buffer, 0)
                    if (info.size < 0) break
                    info.presentationTimeUs = extractor.sampleTime
                    val flags = extractor.sampleFlags
                    info.flags = if ((flags and android.media.MediaExtractor.SAMPLE_FLAG_SYNC) != 0) android.media.MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
                    muxer.writeSampleData(dstTrack, buffer, info)
                    extractor.advance()
                }
                muxer.stop()
                muxer.release()
            }
        } ?: run { extractor.release(); return "Couldn't open output file." }
        extractor.release()
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            values.clear(); values.put(android.provider.MediaStore.Audio.Media.IS_PENDING, 0)
            resolver.update(outUri, values, null, null)
        }
        "Saved: Music/AhaduConverter/$safeName"
    }.getOrElse { "Couldn't convert: ${it.message ?: "unknown error"}" }
}

private fun writeWavFromAudioTrack(extractor: android.media.MediaExtractor, format: android.media.MediaFormat, fd: java.io.FileDescriptor) {
    val mime = format.getString(android.media.MediaFormat.KEY_MIME) ?: error("Missing audio mime")
    val codec = android.media.MediaCodec.createDecoderByType(mime)
    codec.configure(format, null, null, 0)
    codec.start()
    val out = java.io.FileOutputStream(fd).channel
    // write placeholder WAV header (44 bytes)
    out.write(java.nio.ByteBuffer.allocate(44))
    var totalPcmBytes = 0L
    var sampleRate = format.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE)
    var channels = if (format.containsKey(android.media.MediaFormat.KEY_CHANNEL_COUNT)) format.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT) else 2
    val info = android.media.MediaCodec.BufferInfo()
    var sawInputEos = false
    var sawOutputEos = false
    while (!sawOutputEos) {
        if (!sawInputEos) {
            val inIndex = codec.dequeueInputBuffer(10000)
            if (inIndex >= 0) {
                val inputBuffer = codec.getInputBuffer(inIndex)!!
                val size = extractor.readSampleData(inputBuffer, 0)
                if (size < 0) {
                    codec.queueInputBuffer(inIndex, 0, 0, 0L, android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                    sawInputEos = true
                } else {
                    codec.queueInputBuffer(inIndex, 0, size, extractor.sampleTime, 0)
                    extractor.advance()
                }
            }
        }
        val outIndex = codec.dequeueOutputBuffer(info, 10000)
        when {
            outIndex >= 0 -> {
                val outBuf = codec.getOutputBuffer(outIndex)!!
                if (info.size > 0) {
                    val chunk = java.nio.ByteBuffer.allocate(info.size)
                    outBuf.position(info.offset)
                    outBuf.limit(info.offset + info.size)
                    chunk.put(outBuf)
                    chunk.flip()
                    while (chunk.hasRemaining()) out.write(chunk)
                    totalPcmBytes += info.size
                }
                codec.releaseOutputBuffer(outIndex, false)
                if ((info.flags and android.media.MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) sawOutputEos = true
            }
            outIndex == android.media.MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                val outFormat = codec.outputFormat
                sampleRate = if (outFormat.containsKey(android.media.MediaFormat.KEY_SAMPLE_RATE)) outFormat.getInteger(android.media.MediaFormat.KEY_SAMPLE_RATE) else sampleRate
                channels = if (outFormat.containsKey(android.media.MediaFormat.KEY_CHANNEL_COUNT)) outFormat.getInteger(android.media.MediaFormat.KEY_CHANNEL_COUNT) else channels
            }
        }
    }
    codec.stop(); codec.release()
    // write WAV header
    val byteRate = sampleRate * channels * 16 / 8
    val header = java.nio.ByteBuffer.allocate(44).order(java.nio.ByteOrder.LITTLE_ENDIAN)
    header.put("RIFF".toByteArray())
    header.putInt((36 + totalPcmBytes).toInt())
    header.put("WAVE".toByteArray())
    header.put("fmt ".toByteArray())
    header.putInt(16)
    header.putShort(1) // PCM
    header.putShort(channels.toShort())
    header.putInt(sampleRate)
    header.putInt(byteRate)
    header.putShort((channels * 16 / 8).toShort())
    header.putShort(16)
    header.put("data".toByteArray())
    header.putInt(totalPcmBytes.toInt())
    header.flip()
    out.position(0)
    out.write(header)
    out.force(false)
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun StatsDialog(
    counters: PlaybackCounters,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    var confirmReset by remember { mutableStateOf(false) }
    val hasData = counters != PlaybackCounters()
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val secondaryMetrics = listOf(
        Triple("Loading pauses", counters.rebuffers, Color(0xFFF59E0B)),
        Triple("Seeks", counters.seeks, colors.primary),
        Triple("Skipped frames", counters.droppedFrames, Color(0xFF06B6D4)),
        Triple("Quality switches", counters.bitrateSwitches, Color(0xFF8B5CF6)),
        Triple("Errors", counters.errors, colors.error),
    )

    androidx.compose.material3.ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = colors.surfaceContainerHigh,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(listOf(Color(0xFF8B5CF6), Color(0xFF3B82F6)))
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.Insights,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("Playback stats", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Private · stored on this device only",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
                if (hasData) {
                    TextButton(onClick = { confirmReset = true }) {
                        Text("Reset", color = colors.error)
                    }
                }
            }

            // Hero total plays spotlight card
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.primary.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, colors.primary.copy(alpha = 0.24f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "TOTAL PLAYS",
                            style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp),
                            color = colors.primary,
                        )
                        Text(
                            "${counters.plays}",
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.onSurface,
                        )
                        Text(
                            if (counters.errors == 0 && counters.plays > 0) "Smooth playback with zero errors"
                            else if (counters.plays == 0) "Start watching or listening to track insights"
                            else "${counters.errors} playback error${if (counters.errors == 1) "" else "s"} recorded",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(colors.primary, colors.secondary))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }
            }

            // Metric tiles grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                secondaryMetrics.chunked(2).forEach { rowItems ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEach { (label, value, accent) ->
                            StatTile(label, value, accent, Modifier.weight(1f))
                        }
                        if (rowItems.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }

            androidx.compose.material3.Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Text("Done")
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            shape = RoundedCornerShape(28.dp),
            title = { Text("Reset playback stats?") },
            text = { Text("The playback stat counters will be emptied.") },
            confirmButton = {
                TextButton(onClick = { onReset(); confirmReset = false }) {
                    Text("Reset", color = colors.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StatTile(label: String, value: Int, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.9f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.08f)),
        modifier = modifier,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .width(4.dp)
                    .height(28.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = if (value > 0) 1f else 0.35f))
            )
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    "$value",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (value > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

private val String.statLabel: String
    get() = when (this) {
        "play" -> "Played"
        "pause" -> "Paused"
        "buffer" -> "Loading"
        "seek" -> "Skipped"
        "error" -> "Error"
        "completed" -> "Finished"
        else -> replaceFirstChar { it.uppercase() }
    }

@Composable
private fun MediaLine(label: String, value: String) {
    Row(Modifier.padding(vertical = 3.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.width(82.dp),
        )
        Text(
            value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
@OptIn(ExperimentalTextApi::class)
fun Wordmark(subtitle: String? = null, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Ahadu",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.8).sp,
                    brush = auroraTriBrush(),
                ),
            )
            Box(
                Modifier
                    .padding(start = 9.dp, top = 6.dp)
                    .size(28.dp)
                    .then(
                        if (com.ahadu.player.ui.components.UiPerf.liteMode) {
                            Modifier
                        } else {
                            Modifier.shadow(
                                elevation = 10.dp,
                                shape = RoundedCornerShape(10.dp),
                                clip = false,
                                ambientColor = colors.primary.copy(alpha = 0.7f),
                                spotColor = colors.primary.copy(alpha = 0.6f),
                            )
                        }
                    )
                    .clip(RoundedCornerShape(10.dp))
                    .background(auroraTriBrush())
                    .background(glassSheenBrush()),
                contentAlignment = Alignment.Center,
            ) {
                // Mini version of the app mark: ring + play.
                androidx.compose.foundation.Canvas(Modifier.size(17.dp)) {
                    val stroke = 1.6.dp.toPx()
                    drawCircle(
                        color = Color.White,
                        radius = size.minDimension / 2 - stroke / 2,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(stroke),
                    )
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(size.width * 0.38f, size.height * 0.28f)
                        lineTo(size.width * 0.74f, size.height * 0.5f)
                        lineTo(size.width * 0.38f, size.height * 0.72f)
                        close()
                    }
                    drawPath(path, Color.White)
                }
            }
        }
        subtitle?.let {
            Text(
                it.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.5.sp),
                fontWeight = FontWeight.SemiBold,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
    }
}

@Composable
fun SubScreenHeader(title: String, onBack: () -> Unit, subtitle: String? = null) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 10.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = colors.surfaceContainerLow.copy(alpha = 0.88f),
            border = BorderStroke(1.dp, glassBorderBrush()),
            modifier = Modifier.size(44.dp),
        ) {
            Box(
                Modifier.background(glassSheenBrush()),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = colors.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun FeatureCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    colors: List<Color>,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val lite = com.ahadu.player.ui.components.UiPerf.liteMode
    val glow = if (lite) {
        Modifier
    } else {
        Modifier.shadow(
            elevation = 12.dp,
            shape = shape,
            clip = false,
            ambientColor = colors.first().copy(alpha = 0.55f),
            spotColor = colors.first().copy(alpha = 0.45f),
        )
    }
    Box(
        modifier
            .height(116.dp)
            .then(glow)
            .clip(shape)
            .background(Brush.linearGradient(colors), shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.20f), Color.Transparent, Color.Black.copy(alpha = 0.10f))
                ),
                shape,
            )
            .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
    ) {
        Column {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier
                .align(Alignment.BottomEnd)
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun MoreRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)?,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GradientIconTile(icon, size = 40.dp, corner = 13.dp, iconSize = 20.dp)
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onClick != null) {
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
            )
        }
    }
}
