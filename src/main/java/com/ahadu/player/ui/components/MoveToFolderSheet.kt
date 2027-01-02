package com.ahadu.player.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ahadu.player.ui.theme.glassBorderBrush
import com.ahadu.player.ui.theme.glassSheenBrush

data class FolderDestination(
    val id: String,
    val name: String,
    val subtitle: String,
    val count: Int = 0,
    val isCurrent: Boolean = false,
)

/**
 * Modern folder picker modal sheet matching standard file manager workflows:
 * choose Move vs Copy (when enabled), select an existing folder or create a new
 * one inline, and optionally jump directly to the Private vault.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MoveToFolderSheet(
    title: String,
    itemSummary: String,
    destinations: List<FolderDestination>,
    allowCopy: Boolean,
    defaultRootLabel: String? = null,
    newFolderHint: String = "Folder name",
    onConfirm: (destinationId: String?, customFolderName: String?, copy: Boolean) -> Unit,
    onMoveToPrivate: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val colors = MaterialTheme.colorScheme
    var copyMode by remember { mutableStateOf(false) }
    var selectedId by remember {
        mutableStateOf(
            destinations.firstOrNull { !it.isCurrent }?.id
        )
    }
    var creatingNew by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    val cleanNewName = newFolderName.trim().replace('/', '_').replace('\\', '_')
    val canConfirm = when {
        creatingNew -> cleanNewName.isNotEmpty()
        selectedId != null -> true
        else -> false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = colors.surfaceContainerLow,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.primary.copy(alpha = 0.16f))
                        .background(glassSheenBrush()),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (copyMode) Icons.Rounded.ContentCopy else Icons.AutoMirrored.Rounded.DriveFileMove,
                        contentDescription = null,
                        tint = colors.primary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (copyMode) "Copy to folder" else title,
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        itemSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (allowCopy) {
                Spacer(Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surfaceContainerHigh.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, glassBorderBrush(0.85f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        ModeSegment(
                            label = "Move",
                            icon = Icons.AutoMirrored.Rounded.DriveFileMove,
                            selected = !copyMode,
                            modifier = Modifier.weight(1f),
                            onClick = { copyMode = false },
                        )
                        ModeSegment(
                            label = "Copy",
                            icon = Icons.Rounded.ContentCopy,
                            selected = copyMode,
                            modifier = Modifier.weight(1f),
                            onClick = { copyMode = true },
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            // Inline new folder creator
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (creatingNew) colors.primary.copy(alpha = 0.10f) else colors.surfaceContainerLow.copy(alpha = 0.86f),
                border = if (creatingNew) {
                    BorderStroke(1.dp, androidx.compose.ui.graphics.SolidColor(colors.primary.copy(alpha = 0.45f)))
                } else {
                    BorderStroke(1.dp, glassBorderBrush())
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        creatingNew = !creatingNew
                        if (creatingNew) selectedId = null
                    },
            ) {
                Column(
                    Modifier
                        .background(glassSheenBrush())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(colors.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.CreateNewFolder,
                                contentDescription = null,
                                tint = colors.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("New folder", style = MaterialTheme.typography.titleSmall)
                            Text(
                                defaultRootLabel?.let { "Create inside $it" } ?: "Create a new folder label",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                    AnimatedVisibility(visible = creatingNew) {
                        Column {
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = newFolderName,
                                onValueChange = { newFolderName = it },
                                singleLine = true,
                                placeholder = { Text(newFolderHint) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            }

            if (destinations.isNotEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    "Folders",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(destinations, key = { it.id }) { folder ->
                        val disabled = folder.isCurrent && !copyMode
                        val selected = !creatingNew && selectedId == folder.id
                        FolderOptionRow(
                            folder = folder,
                            selected = selected,
                            disabled = disabled,
                            onClick = {
                                if (!disabled) {
                                    creatingNew = false
                                    selectedId = folder.id
                                }
                            },
                        )
                    }
                }
            }

            if (onMoveToPrivate != null && !copyMode) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider(color = colors.outlineVariant.copy(alpha = 0.5f))
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = colors.surfaceContainerLow.copy(alpha = 0.86f),
                    border = BorderStroke(1.dp, glassBorderBrush()),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            onDismiss()
                            onMoveToPrivate()
                        },
                ) {
                    Row(
                        Modifier
                            .background(glassSheenBrush())
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF59E0B).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = Color(0xFFF59E0B),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Private folder", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Hide in PIN-protected app storage",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        if (creatingNew) onConfirm(null, cleanNewName, copyMode)
                        else onConfirm(selectedId, null, copyMode)
                    },
                    enabled = canConfirm,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp),
                ) {
                    Text(if (copyMode) "Copy here" else "Move here")
                }
            }
        }
    }
}

@Composable
private fun ModeSegment(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = if (selected) colors.surfaceContainerLowest else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, glassBorderBrush(0.7f)) else null,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            Modifier.padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) colors.primary else colors.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) colors.onSurface else colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun FolderOptionRow(
    folder: FolderDestination,
    selected: Boolean,
    disabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val alpha = if (disabled) 0.45f else 1f
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = when {
            selected -> colors.primary.copy(alpha = 0.12f)
            else -> colors.surfaceContainerLow.copy(alpha = 0.82f)
        },
        border = if (selected) {
            BorderStroke(1.5.dp, androidx.compose.ui.graphics.SolidColor(colors.primary))
        } else {
            BorderStroke(1.dp, glassBorderBrush(0.85f))
        },
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !disabled, onClick = onClick),
    ) {
        Row(
            Modifier
                .background(glassSheenBrush())
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) colors.primary.copy(alpha = 0.18f)
                        else colors.surfaceContainerHighest
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (selected) Icons.Rounded.FolderOpen else Icons.Rounded.Folder,
                    contentDescription = null,
                    tint = (if (selected) colors.primary else colors.onSurfaceVariant).copy(alpha = alpha),
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    folder.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = colors.onSurface.copy(alpha = alpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    if (disabled) "Current folder" else folder.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant.copy(alpha = alpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (folder.count > 0 && !selected) {
                Surface(
                    shape = CircleShape,
                    color = colors.surfaceContainerHighest,
                ) {
                    Text(
                        "${folder.count}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant.copy(alpha = alpha),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            if (selected) {
                Icon(
                    Icons.Rounded.CheckCircle,
                    contentDescription = "Selected",
                    tint = colors.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}
