package com.zemen.player.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zemen.player.PlayerViewModel

/** Save the current queue under a name, and load or delete saved ones. */
@Composable
fun SavedPlaylists(viewModel: PlayerViewModel, canSave: Boolean) {
    val playlists by viewModel.playlists.collectAsStateWithLifecycle()
    var saving by remember { mutableStateOf(false) }
    var browsing by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }

    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { name = ""; saving = true }, enabled = canSave) { Text("Save playlist") }
        OutlinedButton(onClick = { browsing = true }) { Text("My playlists (${playlists.size})") }
    }

    if (saving) {
        AlertDialog(
            onDismissRequest = { saving = false },
            title = { Text("Save playlist") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it.take(40) }, label = { Text("Name") }, singleLine = true)
                    if (name.trim() in playlists) Text("This replaces the playlist with the same name.")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.savePlaylist(name); saving = false },
                    enabled = name.isNotBlank(),
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { saving = false }) { Text("Cancel") } },
        )
    }

    if (browsing) {
        AlertDialog(
            onDismissRequest = { browsing = false },
            title = { Text("My playlists") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    if (playlists.isEmpty()) Text("No saved playlists yet.")
                    playlists.forEach { (title, tracks) ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = { viewModel.playPlaylist(title); browsing = false },
                                modifier = Modifier.weight(1f),
                            ) { Text("$title (${tracks.size})") }
                            TextButton(onClick = { viewModel.deletePlaylist(title) }) { Text("Delete") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { browsing = false }) { Text("Close") } },
        )
    }
}
