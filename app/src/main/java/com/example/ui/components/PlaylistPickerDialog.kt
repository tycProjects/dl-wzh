package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.data.local.PlaylistWithSongs
import com.example.data.local.SongEntity
import com.example.ui.theme.LocalAlunStrings

@Composable
fun PlaylistPickerDialog(
  song: SongEntity,
  playlists: List<PlaylistWithSongs>,
  onAddToPlaylist: (Long, Long) -> Unit,
  onCreatePlaylist: (String, String, String?) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAlunStrings.current
  var showCreateForm by remember { mutableStateOf(false) }
  var newName by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(strings.playlistPickerTitle) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "${song.title} • ${song.artist}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        if (playlists.isEmpty() && !showCreateForm) {
          Text(strings.playlistPickerEmpty)
        }
        playlists.forEach { item ->
          val alreadyIn = item.songs.any { it.id == song.id }
          Row(
            modifier =
              Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .bouncyTap(enabled = !alreadyIn) {
                  onAddToPlaylist(item.playlist.id, song.id)
                  onDismiss()
                }
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Filled.PlaylistAdd,
              contentDescription = null,
              tint =
                if (alreadyIn) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(22.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text(item.playlist.name, style = MaterialTheme.typography.titleSmall)
              Text(
                text =
                  if (alreadyIn) strings.alreadyInPlaylist
                  else strings.playlistSongCount(item.songs.size),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
        if (showCreateForm) {
          OutlinedTextField(
            value = newName,
            onValueChange = { newName = it },
            label = { Text(strings.newPlaylistField) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        } else {
          TextButton(onClick = { showCreateForm = true }) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.createNewPlaylistBtn)
          }
        }
      }
    },
    confirmButton = {
      if (showCreateForm) {
        TextButton(
          onClick = {
            if (newName.isNotBlank()) {
              onCreatePlaylist(newName, "Wavely Collection", song.coverResName)
              showCreateForm = false
              newName = ""
            }
          }
        ) {
          Text(strings.createBtn)
        }
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.closeLabel) } },
  )
}
