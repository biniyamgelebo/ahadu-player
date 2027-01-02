package com.ahadu.player.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ahadu.player.ui.theme.glassBorderBrush

/**
 * Fully rounded glass chip used everywhere instead of the rectangular Material chip.
 * Mirrors the parameter names of Material3's FilterChip so call sites stay terse.
 */
@Composable
fun PillChip(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: ImageVector? = null,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    val lite = UiPerf.liteMode
    val selectedGlow = if (selected && !lite) {
        Modifier.shadow(
            elevation = 8.dp,
            shape = shape,
            clip = false,
            ambientColor = colors.primary.copy(alpha = 0.55f),
            spotColor = colors.primary.copy(alpha = 0.45f),
        )
    } else {
        Modifier
    }
    Surface(
        shape = shape,
        color = if (selected) Color.Transparent else colors.surfaceContainerLow.copy(alpha = 0.82f),
        contentColor = when {
            selected -> Color.White
            else -> colors.onSurfaceVariant
        },
        modifier = modifier
            .alpha(if (enabled) 1f else 0.5f)
            .then(selectedGlow)
            .clip(shape)
            .then(
                if (selected) {
                    Modifier
                        .background(
                            Brush.linearGradient(listOf(colors.primary, colors.secondary)),
                            shape,
                        )
                } else {
                    Modifier.border(1.dp, glassBorderBrush(0.85f), shape)
                }
            )
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.Tab,
                onClick = onClick,
            ),
    ) {
        Row(
            Modifier.padding(horizontal = 15.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                Icon(leadingIcon, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(6.dp))
            }
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.material3.LocalTextStyle provides MaterialTheme.typography.labelMedium.copy(
                    fontWeight = if (selected) {
                        FontWeight.Bold
                    } else {
                        FontWeight.Medium
                    }
                )
            ) {
                label()
            }
        }
    }
}
