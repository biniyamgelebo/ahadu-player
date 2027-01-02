package com.ahadu.player.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

/** True when the active color scheme is the deep-ink dark theme. */
@Composable
fun isDarkTheme(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Hairline glass edge: bright at the top-left, dissolving into the theme outline. */
@Composable
fun glassBorderBrush(strength: Float = 1f): Brush {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < 0.5f
    val top = if (dark) Color.White.copy(alpha = 0.18f * strength) else Color.White.copy(alpha = 0.85f * strength)
    val mid = if (dark) colors.outline.copy(alpha = 0.45f * strength) else colors.outline.copy(alpha = 0.72f * strength)
    val tail = if (dark) colors.primary.copy(alpha = 0.22f * strength) else colors.primary.copy(alpha = 0.24f * strength)
    return Brush.linearGradient(listOf(top, mid, tail))
}

/** Subtle top-light sheen laid over glass surfaces. */
@Composable
fun glassSheenBrush(): Brush {
    val dark = isDarkTheme()
    return Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (dark) 0.045f else 0.26f),
            Color.White.copy(alpha = if (dark) 0.01f else 0.05f),
            Color.Transparent,
        )
    )
}

/** Translucent tinted panel for highlighted / accent cards. */
@Composable
fun accentPanelBrush(): Brush {
    val colors = MaterialTheme.colorScheme
    val dark = isDarkTheme()
    return Brush.linearGradient(
        listOf(
            colors.primary.copy(alpha = if (dark) 0.22f else 0.10f),
            colors.secondary.copy(alpha = if (dark) 0.08f else 0.05f),
            colors.surfaceContainerLow,
        )
    )
}

/** Vivid primary → secondary gradient. */
@Composable
fun auroraBrush(): Brush = Brush.linearGradient(
    listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
)

/** Full three-stop gradient for progress bars, visualizers and hero accents. */
@Composable
fun auroraTriBrush(): Brush = Brush.linearGradient(
    listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.tertiary,
    )
)
