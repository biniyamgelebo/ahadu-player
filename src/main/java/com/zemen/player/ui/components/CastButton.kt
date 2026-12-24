package com.zemen.player.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.DrawableCompat
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory

/**
 * Chromecast button wrapping Android's [MediaRouteButton] for Compose.
 * Only renders when Google Play Services / Cast framework is available.
 */
@Composable
fun CastButton(
    available: Boolean,
    tint: Color = Color.White,
    modifier: Modifier = Modifier,
) {
    if (!available) return
    AndroidView(
        factory = { context ->
            MediaRouteButton(context).apply {
                runCatching { CastButtonFactory.setUpMediaRouteButton(context, this) }
            }
        },
        update = { button ->
            val drawable = button.background
            if (drawable != null) {
                DrawableCompat.setTint(drawable, tint.toArgb())
            }
        },
        modifier = modifier.size(40.dp),
    )
}
