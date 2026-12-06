package com.example.ui.components

import android.content.Intent
import android.media.MediaMetadataRetriever
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.SongEntity
import com.example.player.LyricsParser
import com.example.ui.theme.LocalAlunStrings

private data class BuiltInAudioPreset(val label: String, val resName: String, val durationMs: Long)

private val builtInAudioPresets =
  listOf(
    BuiltInAudioPreset("Midnight Bloom", "track_midnight_bloom", 22857L),
    BuiltInAudioPreset("Senja Akustik", "track_senja_akustik", 20870L),
    BuiltInAudioPreset("Hujan Neon", "track_neon_hujan", 24615L),
    BuiltInAudioPreset("Piringan Emas", "track_classic_vinyl", 21818L),
    BuiltInAudioPreset("Embun Pagi", "track_embun_pagi", 24000L),
  )

private val curatedCovers =
  listOf(
    "img_cover_midnight_bloom",
    "img_cover_senja_akustik",
    "img_cover_neon_hujan",
    "img_cover_classic_vinyl",
  )

private val accentSwatches =
  listOf(0xFFFA243C, 0xFFE84C88, 0xFFF28B44, 0xFF38BDF8, 0xFF8B5CF6, 0xFFD4A24C)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackEditorSheet(
  existingSong: SongEntity?,
  currentPositionMs: Long,
  onSave: (SongEntity) -> Unit,
  onDelete: ((SongEntity) -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val strings = LocalAlunStrings.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var title by remember(existingSong) { mutableStateOf(existingSong?.title ?: "") }
  var artist by remember(existingSong) { mutableStateOf(existingSong?.artist ?: "") }
  var album by remember(existingSong) { mutableStateOf(existingSong?.album ?: "Alun Studio") }
  var genre by remember(existingSong) { mutableStateOf(existingSong?.genre ?: "Indie Pop") }
  var lyrics by remember(existingSong) { mutableStateOf(existingSong?.lyrics ?: "") }
  var audioResName by remember(existingSong) {
    mutableStateOf(existingSong?.audioResName ?: builtInAudioPresets.first().resName)
  }
  var audioUri by remember(existingSong) { mutableStateOf(existingSong?.audioUri) }
  var durationMs by remember(existingSong) {
    mutableLongStateOf(existingSong?.durationMs ?: builtInAudioPresets.first().durationMs)
  }
  var coverResName by remember(existingSong) {
    mutableStateOf(existingSong?.coverResName ?: curatedCovers.first())
  }
  var coverUri by remember(existingSong) { mutableStateOf(existingSong?.coverUri) }
  var accentHex by remember(existingSong) {
    mutableLongStateOf(existingSong?.accentHex ?: accentSwatches.first())
  }
  var showDeleteConfirm by remember { mutableStateOf(false) }

  val audioPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        try {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        } catch (_: Exception) {
        }
        audioUri = uri.toString()
        audioResName = ""

        var fallbackName: String? = null
        try {
          context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
              val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              if (idx >= 0) {
                fallbackName = cursor.getString(idx)?.substringBeforeLast('.')?.trim()
              }
            }
          }
        } catch (_: Exception) {
        }

        val retriever = MediaMetadataRetriever()
        try {
          retriever.setDataSource(context, uri)
          val metaTitle =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()?.takeIf { it.isNotBlank() }
          val metaArtist =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim()?.takeIf { it.isNotBlank() }
          val metaAlbum =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim()?.takeIf { it.isNotBlank() }
          val metaGenre =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.trim()?.takeIf { it.isNotBlank() }
          val metaDuration =
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
              ?.takeIf { it > 0L }

          if (title.isBlank()) title = metaTitle ?: fallbackName ?: ""
          if (artist.isBlank()) artist = metaArtist ?: "Artis Lokal"
          if ((album.isBlank() || album == "Alun Studio") && !metaAlbum.isNullOrBlank()) {
            album = metaAlbum
          }
          if ((genre.isBlank() || genre == "Indie Pop") && !metaGenre.isNullOrBlank()) {
            genre = metaGenre
          }
          durationMs = metaDuration ?: 0L
        } catch (_: Exception) {
          if (title.isBlank() && !fallbackName.isNullOrBlank()) title = fallbackName!!
          durationMs = 0L
        } finally {
          try {
            retriever.release()
          } catch (_: Exception) {
          }
        }
      }
    }

  val photoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        try {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        } catch (_: Exception) {
        }
        coverUri = uri.toString()
      }
    }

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
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (existingSong == null) strings.trackEditorNewTitle else strings.trackEditorEditTitle,
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (existingSong != null && onDelete != null) {
          TextButton(
            onClick = { showDeleteConfirm = true },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier.testTag("delete_song_button"),
          ) {
            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.deleteLabel)
          }
        }
      }

      // Cover Preview & Photo Picker
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        CoverArtImage(
          coverResName = coverResName,
          coverUri = coverUri,
          accentHex = accentHex,
          contentDescription = strings.pickCoverPhotoBtn,
          modifier = Modifier.size(76.dp),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = {
              photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            modifier = Modifier.testTag("pick_cover_button"),
          ) {
            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.pickCoverPhotoBtn)
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            curatedCovers.forEach { res ->
              val selected = coverUri == null && coverResName == res
              Box(
                modifier =
                  Modifier.size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .border(
                      width = if (selected) 2.dp else 0.dp,
                      color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                      shape = RoundedCornerShape(8.dp),
                    )
                    .bouncyTap {
                      coverUri = null
                      coverResName = res
                    }
              ) {
                CoverArtImage(
                  coverResName = res,
                  coverUri = null,
                  accentHex = accentHex,
                  contentDescription = res,
                  cornerRadius = 8.dp,
                  modifier = Modifier.size(32.dp),
                )
              }
            }
          }
        }
      }

      // Accent swatch picker
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Text(strings.accentLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        accentSwatches.forEach { hex ->
          val selected = accentHex == hex
          Box(
            modifier =
              Modifier.size(28.dp)
                .clip(CircleShape)
                .background(Color(hex))
                .border(
                  width = if (selected) 2.5.dp else 0.dp,
                  color = MaterialTheme.colorScheme.onSurface,
                  shape = CircleShape,
                )
                .bouncyTap { accentHex = hex },
            contentAlignment = Alignment.Center,
          ) {
            if (selected) {
              Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
          }
        }
      }

      OutlinedTextField(
        value = title,
        onValueChange = { title = it },
        label = { Text(strings.songTitleRequired) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("song_title_input"),
      )

      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = artist,
          onValueChange = { artist = it },
          label = { Text(strings.artistRequired) },
          singleLine = true,
          modifier = Modifier.weight(1f).testTag("song_artist_input"),
        )
        OutlinedTextField(
          value = genre,
          onValueChange = { genre = it },
          label = { Text(strings.genreLabel) },
          singleLine = true,
          modifier = Modifier.weight(0.8f),
        )
      }

      OutlinedTextField(
        value = album,
        onValueChange = { album = it },
        label = { Text(strings.albumLabel) },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )

      // Audio Source Picker
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = strings.audioSourceLabel,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          TextButton(
            onClick = { audioPickerLauncher.launch(arrayOf("audio/*")) },
            modifier = Modifier.testTag("pick_audio_file_button"),
          ) {
            Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
              when {
                audioUri != null && durationMs > 0L ->
                  "${strings.audioFileSelected} (${LyricsParser.formatTime(durationMs)})"
                audioUri != null -> strings.audioFileSelected
                else -> strings.chooseAudioFile
              }
            )
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          builtInAudioPresets.forEach { preset ->
            val selected = audioUri == null && audioResName == preset.resName
            FilterChip(
              selected = selected,
              onClick = {
                audioUri = null
                audioResName = preset.resName
                durationMs = preset.durationMs
              },
              label = { Text(preset.label) },
            )
          }
        }
      }

      // Lyrics Input with LRC helper
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = strings.lyricsInputHint,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TextButton(
            onClick = {
              val tag = LyricsParser.formatLrcTag(currentPositionMs)
              lyrics = if (lyrics.isBlank()) "$tag " else "$lyrics\n$tag "
            }
          ) {
            Icon(Icons.Filled.Lyrics, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(strings.addTimestampBtn)
          }
        }
        OutlinedTextField(
          value = lyrics,
          onValueChange = { lyrics = it },
          placeholder = { Text(strings.lyricsPlaceholder) },
          minLines = 4,
          maxLines = 7,
          modifier = Modifier.fillMaxWidth().testTag("song_lyrics_input"),
        )
      }

      Button(
        onClick = {
          val cleanTitle = title.trim()
          val cleanArtist = artist.trim()
          if (cleanTitle.isNotEmpty() && cleanArtist.isNotEmpty()) {
            onSave(
              SongEntity(
                id = existingSong?.id ?: 0L,
                title = cleanTitle,
                artist = cleanArtist,
                album = album.trim().ifEmpty { "Single" },
                genre = genre.trim().ifEmpty { "Pop" },
                durationMs = durationMs,
                audioResName = audioResName.ifBlank { null },
                audioUri = audioUri,
                coverResName = if (coverUri == null) coverResName else existingSong?.coverResName,
                coverUri = coverUri,
                accentHex = accentHex,
                lyrics = lyrics.trim(),
                isFavorite = existingSong?.isFavorite ?: false,
                playCount = existingSong?.playCount ?: 0,
                createdAt = existingSong?.createdAt ?: System.currentTimeMillis(),
              )
            )
            onDismiss()
          }
        },
        enabled = title.isNotBlank() && artist.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("save_song_button"),
        shape = RoundedCornerShape(16.dp),
      ) {
        Text(
          text = if (existingSong == null) strings.saveToDbBtn else strings.updateSongBtn,
          style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        )
      }
    }
  }

  if (showDeleteConfirm && existingSong != null && onDelete != null) {
    AlertDialog(
      onDismissRequest = { showDeleteConfirm = false },
      title = { Text(strings.deleteSongDialogTitle) },
      text = { Text(strings.deleteSongDialogMsg(existingSong.title)) },
      confirmButton = {
        TextButton(
          onClick = {
            showDeleteConfirm = false
            onDelete(existingSong)
            onDismiss()
          },
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
          Text(strings.deleteLabel)
        }
      },
      dismissButton = {
        TextButton(onClick = { showDeleteConfirm = false }) { Text(strings.cancelLabel) }
      },
    )
  }
}
