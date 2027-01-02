package com.ahadu.player.ui.components

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import androidx.compose.ui.platform.LocalContext

/**
 * Album/movie art with a generated gradient fallback. The fallback is always
 * drawn underneath, so a missing, unreadable or blank image never leaves an
 * empty square.
 */
@Composable
fun Artwork(
    uri: String?,
    title: String,
    modifier: Modifier = Modifier,
    corner: Dp = 24.dp,
    isVideo: Boolean = false,
    contentDescription: String? = null,
) {
    val shape = RoundedCornerShape(corner)
    var showImage by remember(uri) { mutableStateOf(uri != null) }
    Box(
        modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.secondary,
                        MaterialTheme.colorScheme.tertiary,
                    )
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = if (isVideo) Icons.Rounded.Movie else Icons.Rounded.GraphicEq,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.92f),
                modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = initialsOf(title),
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        if (uri != null && showImage) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(uri)
                    .size(Size(256, 256))
                    .crossfade(false)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { result ->
                    // MediaStore can hand back a plain single-color bitmap for
                    // files without real cover art; treat that as no artwork.
                    if (isBlankImage(result.result.drawable)) showImage = false
                },
                onError = { showImage = false },
            )
        }
    }
}

/** True when an image has essentially no visual detail (a flat color). */
private fun isBlankImage(drawable: Drawable?): Boolean {
    val bitmap = (drawable as? BitmapDrawable)?.bitmap ?: return false
    if (bitmap.width == 0 || bitmap.height == 0) return true
    return runCatching {
        val tiny = Bitmap.createScaledBitmap(bitmap, 8, 8, true)
        val pixels = IntArray(64)
        tiny.getPixels(pixels, 0, 8, 0, 0, 8, 8)
        if (tiny !== bitmap) tiny.recycle()
        var minLum = 255
        var maxLum = 0
        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val lum = (r * 299 + g * 587 + b * 114) / 1000
            if (lum < minLum) minLum = lum
            if (lum > maxLum) maxLum = lum
        }
        maxLum - minLum < 12
    }.getOrDefault(false)
}

private fun initialsOf(title: String): String = title
    .split(' ')
    .filter { it.isNotBlank() }
    .take(2)
    .mapNotNull { it.firstOrNull()?.uppercaseChar() }
    .joinToString("")
    .ifEmpty { "♪" }
