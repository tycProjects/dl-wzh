package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistWithSongs
import com.example.data.local.SongEntity
import com.example.ui.components.AlunSurfaceCard
import com.example.ui.components.CoverArtImage
import com.example.ui.components.SongRowItem
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens

@Composable
fun LibraryScreen(
  songs: List<SongEntity>,
  favoriteSongs: List<SongEntity>,
  playlists: List<PlaylistWithSongs>,
  currentSong: SongEntity?,
  isPlaying: Boolean,
  bottomPadding: Dp,
  onPlaySong: (SongEntity, List<SongEntity>) -> Unit,
  onToggleFavorite: (SongEntity) -> Unit,
  onAddSong: () -> Unit,
  onEditSong: (SongEntity) -> Unit,
  onEditLyrics: (SongEntity) -> Unit = {},
  onDeleteSong: (SongEntity) -> Unit,
  onAddToPlaylist: (SongEntity) -> Unit,
  onCreatePlaylist: (String, String, String?) -> Unit,
  onRenamePlaylist: (PlaylistEntity, String, String) -> Unit,
  onDeletePlaylist: (Long) -> Unit,
  onRemoveSongFromPlaylist: (Long, Long) -> Unit,
  onImportLocalAudio: (Uri) -> Unit,
  onPlayNext: (SongEntity) -> Unit = {},
  onAddToQueue: (SongEntity) -> Unit = {},
  onShareSong: (SongEntity) -> Unit = {},
) {
  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current
  val context = LocalContext.current
  val localAudioLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        try {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        } catch (_: Exception) {
        }
        onImportLocalAudio(uri)
      }
    }
  var selectedTab by remember { mutableIntStateOf(0) }
  var openedPlaylistId by remember { mutableStateOf<Long?>(null) }
  var showPlaylistDialog by remember { mutableStateOf(false) }
  var editingPlaylist by remember { mutableStateOf<PlaylistEntity?>(null) }

  val openedPlaylist = remember(playlists, openedPlaylistId) {
    playlists.find { it.playlist.id == openedPlaylistId }
  }

  if (openedPlaylist != null) {
    BackHandler { openedPlaylistId = null }
    PlaylistDetailView(
      playlistWithSongs = openedPlaylist,
      currentSong = currentSong,
      isPlaying = isPlaying,
      bottomPadding = bottomPadding,
      onBack = { openedPlaylistId = null },
      onPlayAll = {
        if (openedPlaylist.songs.isNotEmpty()) {
          onPlaySong(openedPlaylist.songs.first(), openedPlaylist.songs)
        }
      },
      onPlaySong = { song -> onPlaySong(song, openedPlaylist.songs) },
      onToggleFavorite = onToggleFavorite,
      onEditSong = onEditSong,
      onEditLyrics = onEditLyrics,
      onDeleteSong = onDeleteSong,
      onAddToPlaylist = onAddToPlaylist,
      onRemoveFromPlaylist = { songId ->
        onRemoveSongFromPlaylist(openedPlaylist.playlist.id, songId)
      },
      onRename = {
        editingPlaylist = openedPlaylist.playlist
        showPlaylistDialog = true
      },
      onDeletePlaylist = {
        onDeletePlaylist(openedPlaylist.playlist.id)
        openedPlaylistId = null
      },
      onPlayNext = onPlayNext,
      onAddToQueue = onAddToQueue,
      onShareSong = onShareSong,
    )
  } else {
    LazyColumn(
      modifier = Modifier.fillMaxSize().statusBarsPadding(),
      contentPadding = PaddingValues(top = 14.dp, bottom = bottomPadding + 16.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column {
            Text(
              text = strings.libraryTitle,
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text = strings.libraryStats(songs.size, playlists.size),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          FilledTonalButton(
            onClick = {
              if (selectedTab == 1) {
                editingPlaylist = null
                showPlaylistDialog = true
              } else {
                onAddSong()
              }
            },
            modifier = Modifier.testTag("library_primary_add_button"),
          ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(if (selectedTab == 1) strings.libraryAddPlaylist else strings.libraryAddSong)
          }
        }
      }

      item {
        val tabs =
          listOf(
            strings.libraryTabSongs to Icons.Filled.LibraryMusic,
            strings.libraryTabPlaylists to Icons.Filled.QueueMusic,
            strings.libraryTabFavorites to Icons.Filled.Favorite,
          )
        SingleChoiceSegmentedButtonRow(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
        ) {
          tabs.forEachIndexed { index, (label, icon) ->
            SegmentedButton(
              selected = selectedTab == index,
              onClick = { selectedTab = index },
              shape = SegmentedButtonDefaults.itemShape(index = index, count = tabs.size),
              icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
              label = { Text(label, maxLines = 1) },
              modifier = Modifier.testTag("library_tab_$index"),
            )
          }
        }
      }

      when (selectedTab) {
        0 -> {
          item {
            AlunSurfaceCard(
              modifier =
                Modifier.fillMaxWidth()
                  .padding(horizontal = 20.dp)
                  .testTag("library_import_local_audio"),
              onClick = { localAudioLauncher.launch(arrayOf("audio/*")) },
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.AudioFile,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(28.dp),
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = strings.importLocalTitle,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = strings.importLocalDesc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                FilledTonalButton(
                  onClick = { localAudioLauncher.launch(arrayOf("audio/*")) },
                ) {
                  Text(strings.chooseFileBtn)
                }
              }
            }
          }
          if (songs.isEmpty()) {
            item {
              EmptyLibraryCard(
                message = strings.emptySongsMsg,
                actionLabel = strings.addNewSongBtn,
                onAction = onAddSong,
              )
            }
          } else {
            items(songs, key = { "lib_song_${it.id}" }) { song ->
              SongRowItem(
                song = song,
                isCurrent = currentSong?.id == song.id,
                isPlaying = isPlaying && currentSong?.id == song.id,
                onClick = { onPlaySong(song, songs) },
                onToggleFavorite = { onToggleFavorite(song) },
                onEdit = { onEditSong(song) },
                onEditLyrics = { onEditLyrics(song) },
                onAddToPlaylist = { onAddToPlaylist(song) },
                onDelete = { onDeleteSong(song) },
                onPlayNext = { onPlayNext(song) },
                onAddToQueue = { onAddToQueue(song) },
                onShareSong = { onShareSong(song) },
                modifier = Modifier.padding(horizontal = 10.dp),
              )
            }
          }
        }
        1 -> {
          if (playlists.isEmpty()) {
            item {
              EmptyLibraryCard(
                message = strings.emptyPlaylistsMsg,
                actionLabel = strings.createPlaylistBtn,
                onAction = {
                  editingPlaylist = null
                  showPlaylistDialog = true
                },
              )
            }
          } else {
            items(playlists, key = { "pl_${it.playlist.id}" }) { item ->
              AlunSurfaceCard(
                modifier =
                  Modifier.fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("playlist_card_${item.playlist.id}"),
                onClick = { openedPlaylistId = item.playlist.id },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  CoverArtImage(
                    coverResName = item.songs.firstOrNull()?.coverResName ?: item.playlist.coverResName,
                    coverUri = item.songs.firstOrNull()?.coverUri,
                    accentHex = item.songs.firstOrNull()?.accentHex ?: 0xFFFA243C,
                    contentDescription = item.playlist.name,
                    cornerRadius = if (tokens.isClassic) 10.dp else 14.dp,
                    modifier = Modifier.size(62.dp),
                  )
                  Spacer(modifier = Modifier.width(14.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = item.playlist.name,
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    if (item.playlist.description.isNotBlank()) {
                      Text(
                        text = item.playlist.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                    }
                    Text(
                      text = strings.playlistSongCount(item.songs.size),
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                  IconButton(
                    onClick = {
                      editingPlaylist = item.playlist
                      showPlaylistDialog = true
                    }
                  ) {
                    Icon(
                      Icons.Filled.Edit,
                      contentDescription = strings.editPlaylistTitle,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
              }
            }
          }
        }
        2 -> {
          if (favoriteSongs.isEmpty()) {
            item {
              EmptyLibraryCard(
                message = strings.emptyFavoritesMsg,
                actionLabel = strings.exploreSongsBtn,
                onAction = { selectedTab = 0 },
              )
            }
          } else {
            items(favoriteSongs, key = { "fav_song_${it.id}" }) { song ->
              SongRowItem(
                song = song,
                isCurrent = currentSong?.id == song.id,
                isPlaying = isPlaying && currentSong?.id == song.id,
                onClick = { onPlaySong(song, favoriteSongs) },
                onToggleFavorite = { onToggleFavorite(song) },
                onEdit = { onEditSong(song) },
                onEditLyrics = { onEditLyrics(song) },
                onAddToPlaylist = { onAddToPlaylist(song) },
                onDelete = { onDeleteSong(song) },
                onPlayNext = { onPlayNext(song) },
                onAddToQueue = { onAddToQueue(song) },
                onShareSong = { onShareSong(song) },
                modifier = Modifier.padding(horizontal = 10.dp),
              )
            }
          }
        }
      }
    }
  }

  if (showPlaylistDialog) {
    PlaylistEditorDialog(
      existing = editingPlaylist,
      onSave = { name, desc ->
        val target = editingPlaylist
        if (target == null) {
          onCreatePlaylist(name, desc, songs.firstOrNull()?.coverResName)
        } else {
          onRenamePlaylist(target, name, desc)
        }
        showPlaylistDialog = false
      },
      onDismiss = { showPlaylistDialog = false },
    )
  }
}

@Composable
private fun PlaylistDetailView(
  playlistWithSongs: PlaylistWithSongs,
  currentSong: SongEntity?,
  isPlaying: Boolean,
  bottomPadding: Dp,
  onBack: () -> Unit,
  onPlayAll: () -> Unit,
  onPlaySong: (SongEntity) -> Unit,
  onToggleFavorite: (SongEntity) -> Unit,
  onEditSong: (SongEntity) -> Unit,
  onEditLyrics: (SongEntity) -> Unit = {},
  onDeleteSong: (SongEntity) -> Unit,
  onAddToPlaylist: (SongEntity) -> Unit,
  onRemoveFromPlaylist: (Long) -> Unit,
  onRename: () -> Unit,
  onDeletePlaylist: () -> Unit,
  onPlayNext: (SongEntity) -> Unit,
  onAddToQueue: (SongEntity) -> Unit,
  onShareSong: (SongEntity) -> Unit,
) {
  val strings = LocalAlunStrings.current
  val playlist = playlistWithSongs.playlist
  val songs = playlistWithSongs.songs
  var confirmDelete by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().statusBarsPadding(),
    contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding + 16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onBack) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.backLabel)
        }
        Row {
          IconButton(onClick = onRename) {
            Icon(Icons.Filled.Edit, contentDescription = strings.editPlaylistTitle)
          }
          IconButton(onClick = { confirmDelete = true }) {
            Icon(
              Icons.Filled.DeleteOutline,
              contentDescription = strings.deleteLabel,
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    }

    item {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        CoverArtImage(
          coverResName = songs.firstOrNull()?.coverResName ?: playlist.coverResName,
          coverUri = songs.firstOrNull()?.coverUri,
          accentHex = songs.firstOrNull()?.accentHex ?: 0xFFFA243C,
          contentDescription = playlist.name,
          cornerRadius = 22.dp,
          modifier = Modifier.size(164.dp),
        )
        Text(
          text = playlist.name,
          style = MaterialTheme.typography.headlineMedium,
          color = MaterialTheme.colorScheme.onBackground,
        )
        if (playlist.description.isNotBlank()) {
          Text(
            text = playlist.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Button(
          onClick = onPlayAll,
          enabled = songs.isNotEmpty(),
          shape = RoundedCornerShape(50),
          modifier = Modifier.height(48.dp),
        ) {
          Icon(Icons.Filled.PlayArrow, contentDescription = null)
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings.playAllCount(songs.size))
        }
      }
    }

    items(songs, key = { "pl_song_${it.id}" }) { song ->
      SongRowItem(
        song = song,
        isCurrent = currentSong?.id == song.id,
        isPlaying = isPlaying && currentSong?.id == song.id,
        onClick = { onPlaySong(song) },
        onToggleFavorite = { onToggleFavorite(song) },
        onEdit = { onEditSong(song) },
        onEditLyrics = { onEditLyrics(song) },
        onAddToPlaylist = { onAddToPlaylist(song) },
        onDelete = { onDeleteSong(song) },
        onPlayNext = { onPlayNext(song) },
        onAddToQueue = { onAddToQueue(song) },
        onShareSong = { onShareSong(song) },
        onRemoveFromPlaylist = { onRemoveFromPlaylist(song.id) },
        modifier = Modifier.padding(horizontal = 10.dp),
      )
    }
  }

  if (confirmDelete) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text(strings.deletePlaylistTitle) },
      text = { Text(strings.deletePlaylistConfirm(playlist.name)) },
      confirmButton = {
        TextButton(
          onClick = {
            confirmDelete = false
            onDeletePlaylist()
          },
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
          Text(strings.deleteLabel)
        }
      },
      dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(strings.cancelLabel) } },
    )
  }
}

@Composable
private fun EmptyLibraryCard(message: String, actionLabel: String, onAction: () -> Unit) {
  AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      FilledTonalButton(onClick = onAction) { Text(actionLabel) }
    }
  }
}

@Composable
private fun PlaylistEditorDialog(
  existing: PlaylistEntity?,
  onSave: (String, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAlunStrings.current
  var name by remember(existing) { mutableStateOf(existing?.name ?: "") }
  var description by remember(existing) { mutableStateOf(existing?.description ?: "") }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) strings.newPlaylistTitle else strings.editPlaylistTitle) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text(strings.playlistNameLabel) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = description,
          onValueChange = { description = it },
          label = { Text(strings.playlistDescLabel) },
          maxLines = 3,
          modifier = Modifier.fillMaxWidth(),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = { if (name.isNotBlank()) onSave(name, description) },
        enabled = name.isNotBlank(),
      ) {
        Text(strings.saveLabel)
      }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancelLabel) } },
  )
}
