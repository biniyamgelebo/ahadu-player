package com.ahadu.player.ui.player

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import android.graphics.Color as AndroidColor
import android.view.LayoutInflater
import android.util.TypedValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import androidx.media3.ui.R as Media3UiR
import com.ahadu.player.data.CaptionBackground
import com.ahadu.player.data.CaptionTextColor
import com.ahadu.player.data.PlayerSettings

enum class VideoScale(val label: String) {
    Fit("Fit"),
    Crop("Crop"),
    Fill("Fill"),
}

/**
 * Media3 PlayerView used only as the video surface and subtitle renderer; the
 * controls are our own Compose implementation.
 */
@UnstableApi
@Composable
fun VideoSurface(
    controller: MediaController?,
    settings: PlayerSettings,
    scale: VideoScale = VideoScale.Fit,
    zoom: Float = 1f,
    pan: Offset = Offset.Zero,
    modifier: Modifier = Modifier,
) {
    if (controller == null) {
        Box(modifier.fillMaxSize().background(Color.Black))
        return
    }
    AndroidView(
        factory = { context ->
            // TextureView participates in the Android View render tree, so the
            // parent Compose graphicsLayer reliably applies pinch zoom and pan.
            // SurfaceView uses a separate surface and may ignore those transforms.
            (LayoutInflater.from(context).inflate(
                com.ahadu.player.R.layout.player_video_surface,
                null,
                false,
            ) as PlayerView).apply {
                useController = false
                setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                setKeepContentOnPlayerReset(true)
            }
        },
        update = { view ->
            view.player = controller
            view.resizeMode = scale.toResizeMode()
            val subtitleView = (view.getTag(Media3UiR.id.exo_subtitles) as? SubtitleView)
                ?: view.findViewById<SubtitleView>(Media3UiR.id.exo_subtitles)?.also {
                    view.setTag(Media3UiR.id.exo_subtitles, it)
                }
            subtitleView?.apply {
                setApplyEmbeddedStyles(false)
                setApplyEmbeddedFontSizes(false)
                setFixedTextSize(TypedValue.COMPLEX_UNIT_SP, 18f * settings.captionScale)
                // Lift the captions off the bottom edge and the control bar.
                setBottomPaddingFraction(0.09f)
                setStyle(settings.toCaptionStyle())
            }
        },
        onRelease = { view -> view.player = null },
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer {
                val safeZoom = zoom.coerceIn(1f, 3f)
                scaleX = safeZoom
                scaleY = safeZoom
                val maxX = size.width * (safeZoom - 1f) / 2f
                val maxY = size.height * (safeZoom - 1f) / 2f
                translationX = pan.x.coerceIn(-maxX, maxX)
                translationY = pan.y.coerceIn(-maxY, maxY)
            },
    )
}

@androidx.annotation.OptIn(UnstableApi::class)
private fun VideoScale.toResizeMode(): Int = when (this) {
    VideoScale.Fit -> AspectRatioFrameLayout.RESIZE_MODE_FIT
    VideoScale.Crop -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
    VideoScale.Fill -> AspectRatioFrameLayout.RESIZE_MODE_FILL
}

@androidx.annotation.OptIn(UnstableApi::class)
fun PlayerSettings.toCaptionStyle(): CaptionStyleCompat {
    val textColor = when (captionTextColor) {
        CaptionTextColor.White -> AndroidColor.WHITE
        CaptionTextColor.Yellow -> AndroidColor.YELLOW
        CaptionTextColor.Cyan -> AndroidColor.CYAN
    }
    val backgroundColor = when (captionBackground) {
        CaptionBackground.None -> AndroidColor.TRANSPARENT
        // Soft near-black instead of pure black, so captions sit lightly on video.
        CaptionBackground.Solid -> AndroidColor.argb(205, 12, 12, 16)
        CaptionBackground.Translucent -> AndroidColor.argb(120, 12, 12, 16)
    }
    return CaptionStyleCompat(
        textColor,
        backgroundColor,
        AndroidColor.TRANSPARENT,
        CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
        AndroidColor.argb(220, 0, 0, 0),
        android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL),
    )
}
