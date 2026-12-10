package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.SongEntity
import com.example.share.ShareCardGenerator
import com.example.ui.theme.LocalAlunStrings
import kotlinx.coroutines.launch

@Composable
fun ShareCardDialog(
  song: SongEntity,
  onError: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val strings = LocalAlunStrings.current
  val scope = rememberCoroutineScope()

  var cardBitmap by remember(song.id, song.title, song.artist, song.coverUri) {
    mutableStateOf<Bitmap?>(null)
  }
  var isSharing by remember { mutableStateOf(false) }

  LaunchedEffect(song.id, song.title, song.artist, song.coverUri, strings.shareCardBadge) {
    cardBitmap =
      runCatching {
        ShareCardGenerator.generateShareCardBitmap(
          context = context,
          song = song,
          badgeLabel = strings.shareCardBadge,
        )
      }.getOrNull()
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surface,
      tonalElevation = 6.dp,
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = strings.shareCardTitle,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Filled.Close, contentDescription = strings.closeLabel)
          }
        }

        Box(
          modifier =
            Modifier.fillMaxWidth(0.84f)
              .aspectRatio(1080f / 1350f)
              .clip(RoundedCornerShape(22.dp)),
          contentAlignment = Alignment.Center,
        ) {
          val bmp = cardBitmap
          if (bmp != null) {
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = "${song.title} - ${song.artist}",
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize().testTag("share_card_preview_image"),
            )
          } else {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
              Text(
                text = strings.shareCardGenerating,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }

        Button(
          onClick = {
            val bmp = cardBitmap ?: return@Button
            isSharing = true
            scope.launch {
              try {
                val uri = ShareCardGenerator.saveShareCardToCache(context, bmp, song.title)
                ShareCardGenerator.launchShareIntent(
                  context = context,
                  imageUri = uri,
                  song = song,
                  chooserTitle = strings.shareCardChooserTitle,
                )
              } catch (_: Exception) {
                onError(strings.shareCardErrorMsg)
              } finally {
                isSharing = false
              }
            }
          },
          enabled = cardBitmap != null && !isSharing,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().height(50.dp).testTag("share_card_send_button"),
        ) {
          if (isSharing) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              color = MaterialTheme.colorScheme.onPrimary,
              strokeWidth = 2.dp,
            )
          } else {
            Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          }
          Spacer(modifier = Modifier.width(8.dp))
          Text(strings.shareCardActionBtn)
        }
      }
    }
  }
}
