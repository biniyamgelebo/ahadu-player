package com.zemen.player.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Compact heart artwork with a larger accessible touch target. */
@Composable
fun FavoriteIconButton(
    isFavorite: Boolean,
    itemLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    darkSurface: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val actionLabel = if (isFavorite) {
        "Remove $itemLabel from favorites"
    } else {
        "Add $itemLabel to favorites"
    }
    Box(
        modifier = modifier
            .size(48.dp)
            .semantics { contentDescription = actionLabel }
            .clickable(role = Role.Button, onClickLabel = actionLabel, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = when {
                darkSurface && isFavorite -> Color(0xFFE84767)
                darkSurface -> Color.Black.copy(alpha = 0.52f)
                isFavorite -> colors.primary.copy(alpha = 0.14f)
                else -> colors.surfaceVariant.copy(alpha = 0.72f)
            },
            contentColor = when {
                darkSurface -> Color.White
                isFavorite -> colors.primary
                else -> colors.onSurfaceVariant
            },
            border = if (darkSurface) {
                BorderStroke(1.dp, Color.White.copy(alpha = if (isFavorite) 0.7f else 0.28f))
            } else null,
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
