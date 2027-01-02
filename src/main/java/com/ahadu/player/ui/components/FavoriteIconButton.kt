package com.ahadu.player.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ahadu.player.ui.theme.auroraBrush
import com.ahadu.player.ui.theme.glassBorderBrush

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
        val shape = CircleShape
        val contentTint = when {
            darkSurface -> Color.White
            isFavorite -> colors.onPrimary
            else -> colors.onSurfaceVariant
        }
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(shape)
                .then(
                    when {
                        isFavorite -> Modifier.background(auroraBrush(), shape)
                        darkSurface -> Modifier
                            .background(Color.Black.copy(alpha = 0.52f), shape)
                            .border(1.dp, Color.White.copy(alpha = 0.28f), shape)
                        else -> Modifier
                            .background(colors.surfaceContainerHigh.copy(alpha = 0.78f), shape)
                            .border(1.dp, glassBorderBrush(0.8f), shape)
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                contentDescription = null,
                tint = contentTint,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
