package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SongEntity
import com.example.player.LyricsParser
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens

@Composable
fun SongRowItem(
  song: SongEntity,
  isCurrent: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onToggleFavorite: () -> Unit,
  onEdit: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
  onPlayNext: (() -> Unit)? = null,
  onAddToQueue: (() -> Unit)? = null,
  onShareSong: (() -> Unit)? = null,
  onEditLyrics: (() -> Unit)? = null,
  onRemoveFromPlaylist: (() -> Unit)? = null,
) {
  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current
  var menuExpanded by remember { mutableStateOf(false) }

  Column(modifier = modifier.fillMaxWidth()) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .clip(RoundedCornerShape(if (tokens.isClassic) 12.dp else 18.dp))
          .background(
            if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = if (tokens.isDark) 0.16f else 0.10f)
            else Color.Transparent
          )
          .bouncyTap(scaleDown = 0.98f, onClick = onClick)
          .padding(horizontal = 10.dp, vertical = 8.dp)
          .testTag("song_row_${song.id}"),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(modifier = Modifier.size(54.dp)) {
        CoverArtImage(
          coverResName = song.coverResName,
          coverUri = song.coverUri,
          accentHex = song.accentHex,
          contentDescription = song.title,
          cornerRadius = if (tokens.isClassic) 8.dp else 13.dp,
          modifier = Modifier.fillMaxSize(),
        )
        if (isCurrent) {
          Box(
            modifier =
              Modifier.fillMaxSize()
                .clip(RoundedCornerShape(if (tokens.isClassic) 8.dp else 13.dp))
                .background(Color.Black.copy(alpha = 0.45f)),
            contentAlignment = Alignment.Center,
          ) {
            AnimatedEqualizerBars(isPlaying = isPlaying, barColor = Color.White)
          }
        }
      }

      Spacer(modifier = Modifier.width(12.dp))

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = song.title,
          style =
            MaterialTheme.typography.titleMedium.copy(
              fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
            ),
          color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${song.artist} • ${song.genre}",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      val isPreviewClip =
        com.example.player.AudioSourcePolicy.isThirtySecondPreview(
          audioUri = song.audioUri,
          durationMs = song.durationMs,
          genre = song.genre,
        )
      val displayDur =
        com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
          audioUri = song.audioUri,
          catalogDurationMs = song.durationMs,
        )
      Column(
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.padding(end = 2.dp),
      ) {
        Text(
          text = LyricsParser.formatTime(displayDur),
          style = MaterialTheme.typography.labelSmall,
          color =
            if (!isPreviewClip && displayDur >= 60_000L) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (isPreviewClip) {
          androidx.compose.material3.Surface(
            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.85f),
            shape = RoundedCornerShape(6.dp),
          ) {
            Text(
              text = strings.preview30sBadge,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            )
          }
        }
      }

      HeartBurstButton(
        isFavorite = song.isFavorite,
        onToggle = onToggleFavorite,
      )

      Box {
        IconButton(
          onClick = { menuExpanded = true },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("song_menu_${song.id}"),
        ) {
          Icon(
            imageVector = Icons.Filled.MoreVert,
            contentDescription = song.title,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
          if (onPlayNext != null) {
            DropdownMenuItem(
              text = { Text(strings.playNextMenu) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onPlayNext()
              },
            )
          }
          if (onAddToQueue != null) {
            DropdownMenuItem(
              text = { Text(strings.addToQueueMenu) },
              leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onAddToQueue()
              },
            )
          }
          if (onShareSong != null) {
            DropdownMenuItem(
              text = { Text(strings.shareCardMenu) },
              leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onShareSong()
              },
            )
          }
          DropdownMenuItem(
            text = { Text(strings.addToPlaylistMenu) },
            leadingIcon = { Icon(Icons.Filled.PlaylistAdd, contentDescription = null) },
            onClick = {
              menuExpanded = false
              onAddToPlaylist()
            },
          )
          if (onEditLyrics != null) {
            DropdownMenuItem(
              text = { Text(strings.playerTools.manualLyricsMenu) },
              leadingIcon = { Icon(Icons.Filled.Lyrics, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onEditLyrics()
              },
            )
          }
          if (song.isUserCreated) {
            DropdownMenuItem(
              text = { Text(strings.editSongMenu) },
              leadingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onEdit()
              },
            )
          }
          if (onRemoveFromPlaylist != null) {
            DropdownMenuItem(
              text = { Text(strings.removeFromPlaylistMenu) },
              leadingIcon = { Icon(Icons.Filled.RemoveCircleOutline, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onRemoveFromPlaylist()
              },
            )
          }
          DropdownMenuItem(
            text = { Text(strings.deleteFromLibraryMenu, color = MaterialTheme.colorScheme.error) },
            leadingIcon = {
              Icon(
                Icons.Filled.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
              )
            },
            onClick = {
              menuExpanded = false
              onDelete()
            },
          )
        }
      }
    }

    if (tokens.isClassic) {
      HorizontalDivider(
        modifier = Modifier.padding(start = 76.dp, end = 12.dp),
        thickness = 0.5.dp,
        color = tokens.dividerColor,
      )
    }
  }
}
