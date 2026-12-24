package com.zemen.player.ui.components

import android.view.ContextThemeWrapper
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.framework.CastButtonFactory

/**
 * Chromecast button wrapping Android's [MediaRouteButton] for Compose.
 * Wraps the context in an AppCompat theme so [MediaRouteButton]'s internal
 * contrast check always sees an opaque background color instead of crashing
 * under a non-AppCompat Material3 activity theme.
 */
@Composable
fun CastButton(
    available: Boolean,
    tint: Color = Color.White,
    modifier: Modifier = Modifier,
) {
    if (!available) return
    val useDarkIcons = tint.luminance() < 0.5f
    AndroidView(
        factory = { context ->
            val themeRes = if (useDarkIcons) {
                com.zemen.player.R.style.Theme_ZemenPlayer_CastLight
            } else {
                com.zemen.player.R.style.Theme_ZemenPlayer_CastDark
            }
            val themedContext = ContextThemeWrapper(context, themeRes)
            runCatching {
                MediaRouteButton(themedContext).apply {
                    CastButtonFactory.setUpMediaRouteButton(themedContext, this)
                }
            }.getOrElse {
                android.view.View(context).apply { visibility = android.view.View.GONE }
            }
        },
        modifier = modifier.size(40.dp),
    )
}
