package com.ahadu.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** Base canvas with two soft radial color washes - the app's modern backdrop. */
@Composable
fun AppBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val primaryAlpha = if (dark) 0.22f else 0.12f
    val secondaryAlpha = if (dark) 0.14f else 0.10f

    Box(modifier.fillMaxSize().background(colors.background)) {
        if (!UiPerf.liteMode) {
            Canvas(Modifier.fillMaxSize()) {
                val topCenter = Offset(size.width * 0.9f, size.height * 0.02f)
                val middleCenter = Offset(size.width * 0.02f, size.height * 0.55f)
                val topRadius = size.width * 1.1f
                val middleRadius = size.width * 0.9f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.primary.copy(alpha = primaryAlpha), Color.Transparent),
                        center = topCenter,
                        radius = topRadius,
                    ),
                    radius = topRadius,
                    center = topCenter,
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(colors.secondary.copy(alpha = secondaryAlpha), Color.Transparent),
                        center = middleCenter,
                        radius = middleRadius,
                    ),
                    radius = middleRadius,
                    center = middleCenter,
                )
            }
        }
        // Transparent scaffolds and cards inherit their text/icon color from
        // here. Bind it to the active theme so dark mode never falls back to
        // Compose's light default content color.
        CompositionLocalProvider(LocalContentColor provides colors.onBackground) {
            content()
        }
    }
}
