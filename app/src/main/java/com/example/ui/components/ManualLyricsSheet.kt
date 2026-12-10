package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SongEntity
import com.example.player.LyricsParser
import com.example.ui.theme.LocalAlunStrings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualLyricsSheet(
  song: SongEntity,
  currentPositionMs: Long,
  onSaveLyrics: (SongEntity, String) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAlunStrings.current
  val clipboard = LocalClipboardManager.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var lyricsText by remember(song.id, song.title, song.lyrics) { mutableStateOf(song.lyrics) }

  val parsedPreview =
    remember(lyricsText, song.durationMs) {
      LyricsParser.parse(lyricsText, maxOf(song.durationMs, 180_000L))
    }
  val isSyncedPreview = remember(parsedPreview) { LyricsParser.isSyncedLyrics(parsedPreview) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .navigationBarsPadding()
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        CoverArtImage(
          coverResName = song.coverResName,
          coverUri = song.coverUri,
          accentHex = song.accentHex,
          contentDescription = song.title,
          cornerRadius = 12.dp,
          modifier = Modifier.size(54.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = strings.playerTools.manualLyricsTitle,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "${song.title} • ${song.artist}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      Text(
        text = strings.playerTools.manualLyricsSubtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (parsedPreview.isNotEmpty()) {
        Surface(
          color =
            if (isSyncedPreview) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
            else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
          shape = RoundedCornerShape(50),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Lyrics,
              contentDescription = null,
              tint =
                if (isSyncedPreview) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text =
                if (isSyncedPreview) strings.playerTools.lyricsModeSyncedCount(parsedPreview.size)
                else strings.playerTools.lyricsModePlainCount(parsedPreview.size),
              style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
              color =
                if (isSyncedPreview) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = {
            val clipText = clipboard.getText()?.text
            if (!clipText.isNullOrBlank()) {
              lyricsText = clipText
            }
          },
          modifier = Modifier.testTag("manual_lyrics_paste_btn"),
        ) {
          Icon(Icons.Filled.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings.playerTools.pasteFromClipboardBtn)
        }
        OutlinedButton(
          onClick = {
            val tag = LyricsParser.formatLrcTag(currentPositionMs)
            lyricsText = if (lyricsText.isBlank()) "$tag " else "$lyricsText\n$tag "
          },
          modifier = Modifier.testTag("manual_lyrics_stamp_btn"),
        ) {
          Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(modifier = Modifier.width(6.dp))
          Text(strings.addTimestampBtn)
        }
        Spacer(modifier = Modifier.weight(1f))
        if (lyricsText.isNotEmpty()) {
          TextButton(onClick = { lyricsText = "" }) {
            Text(strings.clearLabel)
          }
        }
      }

      OutlinedTextField(
        value = lyricsText,
        onValueChange = { lyricsText = it },
        placeholder = { Text(strings.lyricsPlaceholder) },
        minLines = 7,
        maxLines = 12,
        modifier = Modifier.fillMaxWidth().testTag("manual_lyrics_input"),
      )

      Button(
        onClick = {
          onSaveLyrics(song, lyricsText.trim())
          onDismiss()
        },
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("manual_lyrics_save_btn"),
        shape = RoundedCornerShape(16.dp),
      ) {
        Text(
          text = strings.playerTools.saveLyricsBtn,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        )
      }
    }
  }
}
