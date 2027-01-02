package com.ahadu.player.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.Size
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext

object UiPerf {
    @Volatile var highQualityThumbnails: Boolean = false
    @Volatile var liteMode: Boolean = false
}

private val videoThumbnailCache = object : LruCache<String, Bitmap>(
    (Runtime.getRuntime().maxMemory() / 1024L / 12L).toInt().coerceAtLeast(768),
) {
    override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
}

@OptIn(ExperimentalCoroutinesApi::class)
private val thumbnailDispatcher = Dispatchers.IO.limitedParallelism(2)

/** Video frame preview for library rows, loaded off the main thread. */
@Composable
fun VideoThumbnail(uri: String, modifier: Modifier = Modifier, corner: Dp = 14.dp) {
    val context = LocalContext.current
    val highQuality = UiPerf.highQualityThumbnails
    val cacheKey = (if (highQuality) "hq:" else "lq:") + uri
    val bitmap by produceState<Bitmap?>(initialValue = videoThumbnailCache.get(cacheKey), cacheKey, uri, highQuality) {
        value = withContext(thumbnailDispatcher) { loadThumbnail(context, uri, highQuality) }
    }
    val fallbackBrush = androidx.compose.ui.graphics.Brush.linearGradient(
        listOf(
            MaterialTheme.colorScheme.surfaceContainerHighest,
            MaterialTheme.colorScheme.surfaceVariant,
        )
    )
    Box(
        modifier
            .clip(RoundedCornerShape(corner))
            .background(fallbackBrush),
        contentAlignment = Alignment.Center,
    ) {
        val frame = bitmap
        if (frame != null) {
            Image(
                bitmap = frame.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                Icons.Rounded.Movie,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun loadThumbnail(context: Context, uri: String, highQuality: Boolean): Bitmap? {
    val cacheKey = (if (highQuality) "hq:" else "lq:") + uri
    val size = if (highQuality) Size(320, 180) else Size(160, 90)
    return videoThumbnailCache.get(cacheKey) ?: runCatching {
        val parsed = Uri.parse(uri)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            context.contentResolver.loadThumbnail(parsed, size, null)
        } else {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, parsed)
                val frame = retriever.getFrameAtTime(1_000_000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (frame != null && !highQuality) {
                    Bitmap.createScaledBitmap(frame, 160, 90, true).also { if (it != frame) frame.recycle() }
                } else frame
            } finally {
                retriever.release()
            }
        }
    }.getOrNull()?.also { videoThumbnailCache.put(cacheKey, it) }
}
