package com.ahadu.player.ui.player

import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import com.ahadu.player.ui.TrackChoice
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.SubtitlesOff
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.HorizontalDivider
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.background
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.media3.common.Player
import com.ahadu.player.data.cleanTag
import com.ahadu.player.PlayerViewModel
import com.ahadu.player.data.Chapter
import com.ahadu.player.data.MediaKind
import com.ahadu.player.data.MediaTrack
import com.ahadu.player.ui.PlayerUiState
import com.ahadu.player.ui.QueueUiState
import com.ahadu.player.ui.components.Artwork
import com.ahadu.player.ui.components.ModernDropdownMenu
import com.ahadu.player.ui.components.PillChip
import com.ahadu.player.ui.components.VideoThumbnail
import androidx.compose.material.icons.rounded.Lyrics
import java.util.Locale
import com.ahadu.player.util.formatRemaining
import com.ahadu.player.util.formatSpeed
import com.ahadu.player.util.formatTime

private val ControlTint = Color.White

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun VideoControls(
    state: PlayerUiState,
    queue: QueueUiState,
    chapters: List<Chapter>,
    isFavorite: Boolean = false,
    onToggleFavorite: () -> Unit = {},
    fullscreen: Boolean,
    scale: VideoScale,
    muted: Boolean,
    deviceVideos: List<MediaTrack> = emptyList(),
    viewModel: PlayerViewModel,
    onBack: () -> Unit,
    onFullscreen: () -> Unit,
    onPip: () -> Unit,
    onSettings: () -> Unit,
    onEqualizer: () -> Unit = {},
    onQueue: () -> Unit,
    onSpeed: () -> Unit,
    onLock: () -> Unit,
    onCycleScale: () -> Unit,
    onShare: () -> Unit,
    onRotate: () -> Unit,
    onAddSubtitle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeTint = MaterialTheme.colorScheme.secondary
    val configuration = LocalConfiguration.current
    val compactLandscape = configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val captionsOn = state.trackChoices.captionsEnabled &&
        state.trackChoices.text.any { it.isSelected }
    val glass = Color.Black.copy(alpha = 0.38f)
    val glassShape = RoundedCornerShape(26.dp)

    // Springy entrance every time the controls appear.
    var entered by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { entered = true }
    val topOffset by animateDpAsState(if (entered) 0.dp else (-20).dp, label = "topOffset")
    val bottomOffset by animateDpAsState(if (entered) 0.dp else 28.dp, label = "bottomOffset")
    val centerScale by animateFloatAsState(if (entered) 1f else 0.88f, label = "centerScale")
    val centerAlpha by animateFloatAsState(if (entered) 1f else 0f, label = "centerAlpha")

    fun tick() = haptics.performHapticFeedback(
        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
    )
    var menuOpen by remember { mutableStateOf(false) }
    var subtitleOpen by remember { mutableStateOf(false) }
    var hint by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(hint) {
        if (hint != null) {
            kotlinx.coroutines.delay(500)
            hint = null
        }
    }
    fun feedback(@Suppress("UNUSED_PARAMETER") label: String) {
        tick()
    }

    var showRemaining by rememberSaveable { mutableStateOf(false) }

    Box(modifier.fillMaxSize()) {
        // Cinematic top & bottom scrims keep controls crisp over bright video.
        Box(
            Modifier
                .fillMaxWidth()
                .height(150.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.72f), Color.Black.copy(alpha = 0.28f), Color.Transparent))
                )
        )
        Box(
            Modifier
                .fillMaxWidth()
                .height(290.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.42f), Color.Black.copy(alpha = 0.84f)))
                )
        )

        // ---------- modern top bar ----------
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = topOffset)
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(glass)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), CircleShape),
            ) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Minimize player",
                    tint = ControlTint,
                    modifier = Modifier.size(28.dp),
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
            ) {
                Text(
                    text = state.title ?: "Ahadu Media Player",
                    style = MaterialTheme.typography.titleMedium,
                    color = ControlTint,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildList {
                    state.artist.cleanTag()?.let { add(it) }
                    if (state.isLive) add("LIVE")
                    if (state.speed != 1f) add(formatSpeed(state.speed))
                }.joinToString(" · ")
                if (meta.isNotEmpty()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.isLive) Color(0xFFFF6B6B) else ControlTint.copy(alpha = 0.72f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (state.speed != 1f) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                ) {
                    Text(
                        formatSpeed(state.speed),
                        style = MaterialTheme.typography.labelMedium,
                        color = ControlTint,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Box {
                IconButton(
                    onClick = { menuOpen = true },
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(glass)
                        .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape),
                ) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options", tint = ControlTint)
                }
                ModernDropdownMenu(
                    expanded = menuOpen,
                    onDismissRequest = { menuOpen = false },
                    containerColor = Color(0xFF1B1C22),
                ) {
                    PlayerMenuItem(Icons.Outlined.Tune, "Settings") {
                        menuOpen = false
                        onSettings()
                    }
                    PlayerMenuItem(Icons.Outlined.GraphicEq, "Equalizer") {
                        menuOpen = false
                        onEqualizer()
                    }
                    PlayerMenuItem(Icons.Rounded.PictureInPictureAlt, "Picture in picture") {
                        menuOpen = false
                        onPip()
                    }
                    PlayerMenuItem(Icons.AutoMirrored.Outlined.QueueMusic, "Playlist") {
                        menuOpen = false
                        onQueue()
                    }
                    PlayerMenuItem(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        if (isFavorite) "Remove from favorites" else "Add to favorites",
                    ) {
                        menuOpen = false
                        onToggleFavorite()
                    }
                    PlayerMenuItem(Icons.Rounded.Share, "Share") {
                        menuOpen = false
                        onShare()
                    }
                }
            }
        }

        // ---------- center transport: previous and play ----------
        Row(
            Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .offset(y = if (compactLandscape) (-28).dp else 0.dp)
                .graphicsLayer {
                    scaleX = centerScale
                    scaleY = centerScale
                    alpha = centerAlpha
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compactLandscape) 20.dp else 12.dp, Alignment.CenterHorizontally),
        ) {
            CircleControl(
                icon = Icons.Rounded.Replay10,
                label = "Back 10 seconds",
                size = 44.dp,
                onClick = { tick(); viewModel.seekBy(-10_000L) },
            )
            CircleControl(
                icon = Icons.Rounded.SkipPrevious,
                label = "Previous",
                onClick = { tick(); viewModel.previous() },
            )
            val playInteraction = remember { MutableInteractionSource() }
            val pressed by playInteraction.collectIsPressedAsState()
            val playScale by animateFloatAsState(
                targetValue = if (pressed) 0.9f else 1f,
                animationSpec = tween(60),
                label = "playScale",
            )
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .graphicsLayer {
                        scaleX = playScale
                        scaleY = playScale
                    },
                contentAlignment = Alignment.Center,
            ) {
                // Progress ring around the button, like modern players.
                val ringStart = MaterialTheme.colorScheme.primary
                val ringEnd = MaterialTheme.colorScheme.secondary
                Canvas(Modifier.matchParentSize()) {
                    val stroke = 3.dp.toPx()
                    val inset = stroke / 2
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = Color.White.copy(alpha = 0.18f),
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(stroke, cap = StrokeCap.Round),
                    )
                    if (state.progress > 0f) {
                        drawArc(
                            brush = Brush.linearGradient(listOf(ringStart, ringEnd)),
                            startAngle = -90f,
                            sweepAngle = 360f * state.progress,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .shadow(
                            elevation = 18.dp,
                            shape = CircleShape,
                            clip = false,
                            ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                            spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f),
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.secondary,
                                    MaterialTheme.colorScheme.tertiary,
                                )
                            )
                        )
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.20f), Color.Transparent)
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.30f), CircleShape)
                        .combinedClickable(
                            interactionSource = playInteraction,
                            indication = LocalIndication.current,
                            onClickLabel = if (state.isPlaying) "Pause" else "Play",
                            onLongClickLabel = if (state.speed > 1.5f) {
                                "Return to normal speed"
                            } else {
                                "Play at 2x speed"
                            },
                            onClick = { tick(); viewModel.playPause() },
                            onLongClick = {
                                haptics.performHapticFeedback(
                                    androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress
                                )
                                viewModel.setSpeed(if (state.speed > 1.5f) 1f else 2f)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (state.isPlaying) "Pause" else "Play",
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
            CircleControl(
                icon = Icons.Rounded.SkipNext,
                label = "Next",
                onClick = { tick(); viewModel.next() },
            )
            CircleControl(
                icon = Icons.Rounded.Forward10,
                label = "Forward 10 seconds",
                size = 44.dp,
                onClick = { tick(); viewModel.seekBy(10_000L) },
            )
        }

        if (subtitleOpen) {
            SubtitleDialog(
                choices = state.trackChoices.text,
                captionsEnabled = state.trackChoices.captionsEnabled,
                offsetMs = state.subtitleOffsetMs,
                onAdjustOffset = viewModel::adjustSubtitleOffset,
                onResetOffset = viewModel::resetSubtitleOffset,
                onSelect = viewModel::selectTextChoice,
                onAddFile = {
                    subtitleOpen = false
                    onAddSubtitle()
                },
                onDismiss = { subtitleOpen = false },
            )
        }

        // ---------- floating glass bottom panel ----------
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .offset(y = bottomOffset)
                .navigationBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = Color.Black.copy(alpha = 0.48f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                shadowElevation = 14.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    Modifier
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.White.copy(alpha = 0.06f), Color.Transparent)
                            )
                        )
                        .padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 6.dp),
                ) {
                    PlayerSeekBar(
                        positionMs = state.positionMs,
                        durationMs = state.durationMs,
                        bufferedMs = state.bufferedMs,
                        chapters = chapters,
                        enabled = state.durationMs > 0,
                        onDarkSurface = true,
                        onSeek = viewModel::seekTo,
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            formatTime(state.positionMs),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = ControlTint,
                        )
                        Text(
                            if (showRemaining && state.durationMs > 0) {
                                formatRemaining(state.positionMs, state.durationMs)
                            } else {
                                formatTime(state.durationMs)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            color = ControlTint.copy(alpha = 0.78f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { showRemaining = !showRemaining }
                                .padding(horizontal = 4.dp),
                        )
                    }

                    // The everyday actions, each with a haptic tick and a hint.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        LabeledGlassIcon(Icons.Rounded.LockOpen, "Lock") {
                            feedback("Controls locked")
                            onLock()
                        }
                        LabeledGlassIcon(
                            if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                            if (muted) "Unmute" else "Mute",
                        ) {
                            feedback(if (muted) "Sound on" else "Muted")
                            viewModel.toggleMute()
                        }
                        LabeledGlassIcon(
                            if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Outlined.RepeatOne else Icons.Outlined.Repeat,
                            "Repeat",
                            tint = if (state.repeatMode != Player.REPEAT_MODE_OFF) activeTint else ControlTint,
                        ) {
                            feedback(
                                when (state.repeatMode) {
                                    Player.REPEAT_MODE_OFF -> "Repeat all"
                                    Player.REPEAT_MODE_ALL -> "Repeat one"
                                    else -> "Repeat off"
                                }
                            )
                            viewModel.cycleRepeat()
                        }
                        LabeledGlassIcon(
                            Icons.Rounded.Speed,
                            "Speed",
                            tint = if (state.speed != 1f) activeTint else ControlTint,
                        ) {
                            tick()
                            onSpeed()
                        }
                        LabeledGlassIcon(
                            Icons.Rounded.Subtitles,
                            "Subtitles",
                            tint = if (captionsOn) activeTint else ControlTint,
                        ) {
                            tick()
                            subtitleOpen = true
                        }
                        LabeledGlassIcon(
                            Icons.Rounded.AspectRatio,
                            scale.label,
                            tint = if (scale == VideoScale.Fit) ControlTint else activeTint,
                        ) {
                            tick()
                            onCycleScale()
                        }
                        LabeledGlassIcon(Icons.Outlined.GraphicEq, "EQ") {
                            tick()
                            onEqualizer()
                        }
                        LabeledGlassIcon(Icons.Rounded.PictureInPictureAlt, "PiP") {
                            tick()
                            onPip()
                        }
                        LabeledGlassIcon(Icons.Rounded.ScreenRotation, "Rotate") {
                            tick()
                            onRotate()
                        }
                    }

                    // A real playlist when one exists, otherwise every video on the device.
                    val hasPlaylist = queue.items.size > 1
                    val railItems = if (hasPlaylist) queue.items else deviceVideos
                    val railIndex = if (hasPlaylist) queue.index else 0
                    if (railItems.isNotEmpty() && !compactLandscape) {
                        Text(
                            if (hasPlaylist) "Playlist · ${railIndex + 1}/${railItems.size}"
                            else "All videos · ${railItems.size}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ControlTint.copy(alpha = 0.65f),
                            modifier = Modifier.padding(top = 2.dp),
                        )
                        val railState = rememberLazyListState()
                        LaunchedEffect(railIndex) {
                            runCatching { railState.animateScrollToItem(railIndex) }
                        }
                        LazyRow(
                            state = railState,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 2.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            itemsIndexed(railItems, key = { _, track -> track.id }, contentType = { _, _ -> "rail_item" }) { index, track ->
                                val current = index == railIndex
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (current) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                    } else {
                                        Color.White.copy(alpha = 0.08f)
                                    },
                                    border = BorderStroke(
                                        if (current) 1.8.dp else 1.dp,
                                        if (current) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.White.copy(alpha = 0.14f)
                                        },
                                    ),
                                    onClick = {
                                        if (hasPlaylist) {
                                            viewModel.playQueueItem(index)
                                        } else {
                                            viewModel.playAll(railItems, index)
                                        }
                                    },
                                ) {
                                    Box(
                                        Modifier
                                            .width(96.dp)
                                            .height(56.dp),
                                    ) {
                                        if (track.kind == MediaKind.Video) {
                                            VideoThumbnail(
                                                uri = track.uri,
                                                modifier = Modifier.fillMaxSize(),
                                                corner = 13.dp,
                                            )
                                        } else {
                                            Artwork(
                                                uri = track.artworkUri,
                                                title = track.title,
                                                modifier = Modifier.fillMaxSize(),
                                                corner = 13.dp,
                                            )
                                        }
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        listOf(
                                                            Color.Transparent,
                                                            Color.Black.copy(alpha = 0.72f),
                                                        )
                                                    )
                                                )
                                        )
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(horizontal = 6.dp, vertical = 4.dp),
                                        )
                                        if (current) {
                                            Box(
                                                Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(4.dp)
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                    contentDescription = "Now playing",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(13.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoHelpDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        containerColor = Color(0xFF1B1C22),
        title = { Text("Tips & shortcuts", color = ControlTint) },
        text = {
            Column {
                HelpLine("Tap the video", "Show or hide the controls")
                HelpLine("Double-tap right / left", "Skip 10 seconds")
                HelpLine("Swipe on the right", "Change the volume")
                HelpLine("Swipe on the left", "Change the brightness")
                HelpLine("Hold the seek bar", "Scrub to any moment")
                HelpLine("⋮ menu", "Speed, repeat, chapters and more")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Got it") }
        },
    )
}

@Composable
private fun HelpLine(action: String, meaning: String) {
    Row(Modifier.padding(vertical = 4.dp)) {
        Text(
            action,
            style = MaterialTheme.typography.bodySmall,
            color = ControlTint,
            modifier = Modifier.width(150.dp),
        )
        Text(
            meaning,
            style = MaterialTheme.typography.bodySmall,
            color = ControlTint.copy(alpha = 0.7f),
        )
    }
}

/** A circular frosted button for the secondary transport actions. */
@Composable
private fun CircleControl(
    icon: ImageVector,
    label: String,
    size: androidx.compose.ui.unit.Dp = 52.dp,
    onClick: () -> Unit,
) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (pressed) 0.88f else 1f,
        animationSpec = tween(60),
        label = "circleScale",
    )
    Box(
        modifier = Modifier
            .size(size)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.38f))
            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClickLabel = label,
            ) {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = ControlTint,
            modifier = Modifier.size(if (size > 48.dp) 28.dp else 24.dp),
        )
    }
}

@Composable
private fun PlayerMenuItem(icon: ImageVector, label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, color = ControlTint) },
        leadingIcon = {
            Icon(icon, contentDescription = null, tint = ControlTint.copy(alpha = 0.9f))
        },
        onClick = onClick,
        colors = MenuDefaults.itemColors(
            textColor = ControlTint,
            leadingIconColor = ControlTint,
        ),
    )
}

@Composable
private fun LabeledGlassIcon(
    icon: ImageVector,
    label: String,
    tint: Color = ControlTint,
    onClick: () -> Unit,
) {
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (pressed) 0.88f else 1f,
        animationSpec = tween(60),
        label = "labelScale",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClickLabel = label,
            ) {
                haptics.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                onClick()
            }
            .padding(horizontal = 7.dp, vertical = 6.dp)
            .widthIn(min = 44.dp),
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp),
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = tint.copy(alpha = 0.8f),
            maxLines = 1,
        )
    }
}

@Composable
fun AudioTopBar(
    onBack: () -> Unit,
    onSettings: () -> Unit,
    onQueue: () -> Unit,
    muted: Boolean = false,
    onMute: () -> Unit = {},
    onLyrics: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tint = MaterialTheme.colorScheme.onBackground
    val colors = MaterialTheme.colorScheme
    val haptics = androidx.compose.ui.platform.LocalHapticFeedback.current
    fun tick() = haptics.performHapticFeedback(
        androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove
    )
    val glassButton = Modifier
        .size(42.dp)
        .clip(CircleShape)
        .background(colors.surfaceContainerHigh.copy(alpha = 0.52f))
        .border(1.dp, colors.outline.copy(alpha = 0.22f), CircleShape)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        IconButton(onClick = { tick(); onBack() }, modifier = glassButton) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Back", tint = tint)
        }
        Spacer(Modifier.weight(1f))
        if (onLyrics != null) {
            IconButton(onClick = { tick(); onLyrics() }, modifier = glassButton) {
                Icon(Icons.Rounded.Lyrics, contentDescription = "Lyrics", tint = tint)
            }
        }
        IconButton(onClick = { tick(); onMute() }, modifier = glassButton) {
            Icon(
                if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = if (muted) "Unmute" else "Mute",
                tint = tint,
            )
        }
        IconButton(onClick = { tick(); onQueue() }, modifier = glassButton) {
            Icon(Icons.AutoMirrored.Outlined.QueueMusic, contentDescription = "Playlist", tint = tint)
        }
        IconButton(onClick = { tick(); onSettings() }, modifier = glassButton) {
            Icon(Icons.Outlined.Tune, contentDescription = "Player settings", tint = tint)
        }
    }
}

/** Subtitle tracks plus timing offset controls and an "add file" entry. */
@Composable
private fun SubtitleDialog(
    choices: List<TrackChoice>,
    captionsEnabled: Boolean,
    offsetMs: Long,
    onAdjustOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    onSelect: (TrackChoice?) -> Unit,
    onAddFile: () -> Unit,
    onDismiss: () -> Unit,
) {
    val active = choices.firstOrNull { it.isSelected }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(28.dp),
        title = { Text("Subtitles") },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                SubtitleRow(
                    icon = Icons.Rounded.SubtitlesOff,
                    title = "Off",
                    subtitle = null,
                    selected = !(captionsEnabled && active != null),
                    onClick = { onSelect(null) },
                )
                choices.forEach { choice ->
                    SubtitleRow(
                        icon = Icons.Rounded.Subtitles,
                        title = choice.label,
                        subtitle = choice.language,
                        selected = captionsEnabled && choice.isSelected,
                        onClick = { onSelect(choice) },
                    )
                }
                if (choices.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Timing offset",
                            style = MaterialTheme.typography.labelLarge,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            String.format(Locale.US, "%+.1f s", offsetMs / 1000f),
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = if (offsetMs != 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PillChip(selected = false, onClick = { onAdjustOffset(-1_000L) }, label = { Text("-1s") })
                        PillChip(selected = false, onClick = { onAdjustOffset(-500L) }, label = { Text("-0.5s") })
                        PillChip(selected = offsetMs == 0L, onClick = onResetOffset, label = { Text("0s") })
                        PillChip(selected = false, onClick = { onAdjustOffset(500L) }, label = { Text("+0.5s") })
                        PillChip(selected = false, onClick = { onAdjustOffset(1_000L) }, label = { Text("+1s") })
                    }
                }
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                SubtitleRow(
                    icon = Icons.Rounded.Add,
                    title = "Add subtitle file",
                    subtitle = "SRT, VTT, TTML, ASS and more",
                    selected = false,
                    onClick = onAddFile,
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } },
    )
}

@Composable
private fun SubtitleRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (selected) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
        if (selected) {
            Icon(
                Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = colors.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
