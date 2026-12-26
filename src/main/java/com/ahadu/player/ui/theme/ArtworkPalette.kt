package com.ahadu.player.ui.theme

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

/**
 * Two accent colors taken from the artwork, used for the living player
 * background. Falls back to the theme accents when there is no artwork.
 * The image is decoded small and nothing leaves the device.
 */
@Composable
fun rememberArtworkPalette(uri: String?): Pair<Color, Color> {
    val fallback = MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.secondary
    val context = LocalContext.current
    val palette by produceState(initialValue = fallback, key1 = uri) {
        value = fallback
        if (uri.isNullOrBlank()) return@produceState
        value = withContext(Dispatchers.IO) { extractPalette(context, uri) } ?: fallback
    }
    return palette
}

private fun extractPalette(context: android.content.Context, uriString: String): Pair<Color, Color>? =
    runCatching {
        val uri = Uri.parse(uriString)
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, boundsOptions)
        }
        val origWidth = boundsOptions.outWidth
        val origHeight = boundsOptions.outHeight
        if (origWidth <= 0 || origHeight <= 0) return null

        var sampleSize = 1
        val target = 64
        while (origWidth / (sampleSize * 2) >= target && origHeight / (sampleSize * 2) >= target) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = context.contentResolver.openInputStream(uri)?.use { input ->
            BitmapFactory.decodeStream(input, null, decodeOptions)
        } ?: return null

        val small = Bitmap.createScaledBitmap(bitmap, 32, 32, true)
        if (small !== bitmap) bitmap.recycle()
        val pixels = IntArray(32 * 32)
        small.getPixels(pixels, 0, 32, 0, 0, 32, 32)
        small.recycle()

        // Quantize and weight by saturation so covers with a strong accent win.
        val buckets = HashMap<Int, Int>()
        for (pixel in pixels) {
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < 200) continue
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val hi = max(r, max(g, b))
            val lo = min(r, min(g, b))
            if (hi < 40 || lo > 235) continue
            val key = ((r / 24) shl 16) or ((g / 24) shl 8) or (b / 24)
            buckets[key] = (buckets[key] ?: 0) + 4 + (hi - lo)
        }
        if (buckets.isEmpty()) return null

        fun colorOf(key: Int): Color = Color(
            ((key shr 16) and 0xFF) * 24 + 12,
            ((key shr 8) and 0xFF) * 24 + 12,
            (key and 0xFF) * 24 + 12,
        )

        val ranked = buckets.entries.sortedByDescending { it.value }.map { colorOf(it.key) }
        val first = ranked.first()
        val second = ranked.drop(1).firstOrNull { distance(it, first) > 70f }
            ?: shiftHue(first, 32f)
        first to second
    }.getOrNull()

/** Euclidean RGB distance, 0..441. */
private fun distance(a: Color, b: Color): Float {
    val dr = (a.red - b.red) * 255
    val dg = (a.green - b.green) * 255
    val db = (a.blue - b.blue) * 255
    return kotlin.math.sqrt(dr * dr + dg * dg + db * db)
}

private fun shiftHue(color: Color, degrees: Float): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color.toArgb(), hsv)
    hsv[0] = (hsv[0] + degrees) % 360f
    return Color(android.graphics.Color.HSVToColor(hsv))
}
