package com.ahadu.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush

/** Soft gradient tile used for section icons across library, queue and playlist surfaces. */
@Composable
internal fun GradientIconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    corner: Dp = 13.dp,
    iconSize: Dp = 20.dp,
    filled: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(corner)
    val glow = if (filled && !com.ahadu.player.ui.components.UiPerf.liteMode) {
        Modifier.shadow(
            elevation = 10.dp,
            shape = shape,
            clip = false,
            ambientColor = colors.primary.copy(alpha = 0.36f),
            spotColor = colors.primary.copy(alpha = 0.29f),
        )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .size(size)
            .then(glow)
            .clip(shape)
            .background(
                if (filled) {
                    Brush.linearGradient(listOf(colors.primary, colors.secondary, colors.tertiary))
                } else {
                    Brush.linearGradient(
                        listOf(
                            colors.primary.copy(alpha = 0.26f),
                            colors.secondary.copy(alpha = 0.14f),
                        )
                    )
                }
            )
            .then(
                if (filled) {
                    Modifier
                } else {
                    Modifier.border(1.dp, glassBorderBrush(0.7f), shape)
                }
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = if (filled) Color.White else colors.primary,
            modifier = Modifier.size(iconSize),
        )
    }
}

/** Compact uppercase section eyebrow with a gradient badge, matching Settings/Equalizer. */
@Composable
internal fun SectionLabel(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(22.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.primary.copy(alpha = 0.24f),
                            colors.secondary.copy(alpha = 0.14f),
                        )
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                icon ?: Icons.Rounded.Tune,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(13.dp),
            )
        }
        Spacer(Modifier.width(7.dp))
        Text(
            title.uppercase(),
            style = MaterialTheme.typography.labelMedium.copy(letterSpacing = 1.1.sp),
            fontWeight = FontWeight.SemiBold,
            color = colors.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        trailing?.invoke()
    }
}

/** Primary-to-secondary gradient action button used for prominent library actions. */
@Composable
internal fun GradientActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(50),
    contentPadding: PaddingValues = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (enabled) 1f else 0.38f
    val glow = if (enabled && !com.ahadu.player.ui.components.UiPerf.liteMode) {
        Modifier.shadow(
            elevation = 12.dp,
            shape = shape,
            clip = false,
            ambientColor = colors.primary.copy(alpha = 0.36f),
            spotColor = colors.primary.copy(alpha = 0.29f),
        )
    } else {
        Modifier
    }
    CompositionLocalProvider(
        LocalContentColor provides Color.White.copy(alpha = if (enabled) 1f else 0.82f)
    ) {
        Box(
            modifier = modifier
                .then(glow)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(
                            colors.primary.copy(alpha = alpha),
                            colors.secondary.copy(alpha = alpha),
                        )
                    ),
                    shape,
                )
                .background(glassSheenBrush(), shape)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .padding(contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                content = content,
            )
        }
    }
}
