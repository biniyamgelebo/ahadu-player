package com.ahadu.player.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/**
 * 2027 "aurora" backdrop: deep tinted canvas, layered radial color washes,
 * a faint dot lattice for depth and a soft top-light sweep.
 */
@Composable
fun AppBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val primaryAlpha = if (dark) 0.18f else 0.09f
    val secondaryAlpha = if (dark) 0.10f else 0.05f
    val tertiaryAlpha = if (dark) 0.08f else 0.035f

    Box(modifier.fillMaxSize().background(colors.background)) {
        if (!UiPerf.liteMode) {
            Canvas(Modifier.fillMaxSize()) {
                // Subtle vertical tonal drift so the canvas never feels flat.
                drawRect(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to if (dark) Color(0xFF0C0E1C) else Color(0xFFF0EDFC),
                        1f to Color.Transparent,
                    )
                )
                // Top-right primary aurora bloom.
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = primaryAlpha),
                            colors.primary.copy(alpha = primaryAlpha * 0.35f),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.94f, size.height * 0.03f),
                        radius = size.width * 1.15f,
                    )
                )
                // Left-middle secondary wash.
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(
                            colors.secondary.copy(alpha = secondaryAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * -0.04f, size.height * 0.52f),
                        radius = size.width * 1.0f,
                    )
                )
                // Bottom-right tertiary glow.
                drawRect(
                    Brush.radialGradient(
                        colors = listOf(
                            colors.tertiary.copy(alpha = tertiaryAlpha),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.88f, size.height * 0.94f),
                        radius = size.width * 0.95f,
                    )
                )
                // Faint dot lattice for a tactile, print-like texture.
                val spacing = 28.dp.toPx()
                val dotRadius = 0.75.dp.toPx()
                val dotColor = if (dark) Color.White.copy(alpha = 0.03f) else colors.onBackground.copy(alpha = 0.022f)
                var y = spacing
                while (y < size.height * 0.78f) {
                    var x = spacing
                    while (x < size.width) {
                        drawCircle(dotColor, dotRadius, Offset(x, y))
                        x += spacing
                    }
                    y += spacing
                }
                // Soft light sweep from the top edge.
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (dark) 0.025f else 0.16f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = size.height * 0.16f,
                    )
                )
            }
        } else {
            // Lite mode: one lightweight wash, no lattice or extra layers.
            Canvas(Modifier.fillMaxSize()) {
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(
                            colors.primary.copy(alpha = if (dark) 0.12f else 0.08f),
                            Color.Transparent,
                        ),
                        endY = size.height * 0.42f,
                    )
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
