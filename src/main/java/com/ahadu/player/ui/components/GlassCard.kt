package com.ahadu.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ahadu.player.ui.theme.accentPanelBrush
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush

/**
 * Frosted "aurora glass" panel used across the app: translucent theme surface,
 * soft top-light sheen, gradient hairline edge and an optional accent wash.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    accent: Boolean = false,
    glow: Boolean = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val base: Brush = if (accent) {
        accentPanelBrush()
    } else {
        Brush.linearGradient(listOf(colors.surfaceContainerLow, colors.surfaceContainerLow))
    }
    val borderBrush = if (accent) {
        Brush.linearGradient(
            listOf(
                colors.primary.copy(alpha = 0.55f),
                colors.secondary.copy(alpha = 0.30f),
                colors.primary.copy(alpha = 0.18f),
            )
        )
    } else {
        glassBorderBrush()
    }
    val shaded = if (glow) {
        Modifier.shadow(
            elevation = 14.dp,
            shape = shape,
            clip = false,
            ambientColor = colors.primary.copy(alpha = 0.55f),
            spotColor = colors.primary.copy(alpha = 0.45f),
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .then(shaded)
            .clip(shape)
            .background(base, shape)
            .background(glassSheenBrush(), shape)
            .border(1.dp, borderBrush, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        role = Role.Button,
                        onClickLabel = onClickLabel,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            )
            .padding(contentPadding),
        content = content,
    )
}
