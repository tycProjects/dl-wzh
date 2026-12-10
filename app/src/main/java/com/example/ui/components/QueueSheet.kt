package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.local.SongEntity
import com.example.player.LyricsParser
import com.example.player.QueueOps
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueSheet(
  queue: List<SongEntity>,
  currentSong: SongEntity?,
  isPlaying: Boolean,
  onPlaySong: (SongEntity) -> Unit,
  onMoveItem: (fromQueueIndex: Int, toQueueIndex: Int) -> Unit,
  onRemoveItem: (queueIndex: Int) -> Unit,
  onClearUpcoming: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val strings = LocalAlunStrings.current
  val tokens = LocalAlunTokens.current
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current

  val currentIndex = remember(queue, currentSong) {
    if (currentSong == null) -1 else queue.indexOfFirst { QueueOps.sameSong(it, currentSong) }
  }
  val upcomingIndices = remember(queue, currentIndex) {
    if (queue.isEmpty()) emptyList()
    else if (currentIndex >= 0) ((currentIndex + 1) until queue.size).toList()
    else queue.indices.toList()
  }

  var draggedQueueIndex by remember { mutableStateOf<Int?>(null) }
  var dragAccumulatedPx by remember { mutableFloatStateOf(0f) }
  val rowHeightPx = with(density) { 74.dp.toPx() }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier =
        Modifier.fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
          )
          Text(
            text = strings.queueTitle,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
        if (upcomingIndices.isNotEmpty()) {
          TextButton(
            onClick = onClearUpcoming,
            modifier = Modifier.testTag("queue_clear_upcoming_button"),
          ) {
            Text(strings.queueClearUpcoming)
          }
        }
      }

      if (currentSong != null) {
        Text(
          text = strings.queueNowPlaying,
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.primary,
        )
        AlunSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            CoverArtImage(
              coverResName = currentSong.coverResName,
              coverUri = currentSong.coverUri,
              accentHex = currentSong.accentHex,
              contentDescription = currentSong.title,
              cornerRadius = if (tokens.isClassic) 8.dp else 12.dp,
              modifier = Modifier.size(48.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = currentSong.title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = currentSong.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            AnimatedEqualizerBars(isPlaying = isPlaying, barColor = MaterialTheme.colorScheme.primary)
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = strings.queueUpNextCount(upcomingIndices.size),
          style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
          color = MaterialTheme.colorScheme.onSurface,
        )
        if (upcomingIndices.size > 1) {
          Text(
            text = strings.queueDragHint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (upcomingIndices.isEmpty()) {
        AlunSurfaceCard(modifier = Modifier.fillMaxWidth()) {
          Text(
            text = strings.queueEmptyUpNext,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(18.dp),
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).testTag("queue_upcoming_list"),
          contentPadding = PaddingValues(vertical = 4.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          itemsIndexed(
            items = upcomingIndices,
            key = { pos, qIdx ->
              val s = queue.getOrNull(qIdx)
              "q_${s?.id ?: 0L}_${s?.title ?: pos}_$qIdx"
            },
          ) { pos, queueIndex ->
            val song = queue.getOrNull(queueIndex) ?: return@itemsIndexed
            val isDragging = draggedQueueIndex == queueIndex
            val dragScale by animateFloatAsState(if (isDragging) 1.03f else 1f, label = "q_drag_scale")
            val minTargetQueueIdx = upcomingIndices.first()
            val maxTargetQueueIdx = upcomingIndices.last()

            Surface(
              color =
                if (isDragging) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              shape = RoundedCornerShape(16.dp),
              modifier =
                Modifier.fillMaxWidth()
                  .zIndex(if (isDragging) 2f else 0f)
                  .graphicsLayer {
                    scaleX = dragScale
                    scaleY = dragScale
                    translationY = if (isDragging) dragAccumulatedPx else 0f
                  }
                  .testTag("queue_item_$pos"),
            ) {
              Row(
                modifier =
                  Modifier.fillMaxWidth()
                    .bouncyTap(scaleDown = 0.98f) {
                      onPlaySong(song)
                    }
                    .padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Box(
                  modifier =
                    Modifier.minimumInteractiveComponentSize()
                      .pointerInput(queueIndex, minTargetQueueIdx, maxTargetQueueIdx) {
                        detectVerticalDragGestures(
                          onDragStart = {
                            draggedQueueIndex = queueIndex
                            dragAccumulatedPx = 0f
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                          },
                          onDragEnd = {
                            draggedQueueIndex = null
                            dragAccumulatedPx = 0f
                          },
                          onDragCancel = {
                            draggedQueueIndex = null
                            dragAccumulatedPx = 0f
                          },
                          onVerticalDrag = { _, dragAmount ->
                            val currentIdx = draggedQueueIndex ?: queueIndex
                            dragAccumulatedPx += dragAmount
                            if (dragAccumulatedPx > rowHeightPx * 0.6f && currentIdx < maxTargetQueueIdx) {
                              val nextIdx = currentIdx + 1
                              onMoveItem(currentIdx, nextIdx)
                              draggedQueueIndex = nextIdx
                              dragAccumulatedPx -= rowHeightPx
                              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            } else if (dragAccumulatedPx < -rowHeightPx * 0.6f && currentIdx > minTargetQueueIdx) {
                              val prevIdx = currentIdx - 1
                              onMoveItem(currentIdx, prevIdx)
                              draggedQueueIndex = prevIdx
                              dragAccumulatedPx += rowHeightPx
                              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                          },
                        )
                      },
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Filled.DragHandle,
                    contentDescription = strings.queueDragHint,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                CoverArtImage(
                  coverResName = song.coverResName,
                  coverUri = song.coverUri,
                  accentHex = song.accentHex,
                  contentDescription = song.title,
                  cornerRadius = 10.dp,
                  modifier = Modifier.size(44.dp),
                )

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${song.artist} • ${LyricsParser.formatTime(song.durationMs)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                if (pos > 0) {
                  IconButton(
                    onClick = { onMoveItem(queueIndex, queueIndex - 1) },
                    modifier = Modifier.size(36.dp).testTag("queue_up_$pos"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.KeyboardArrowUp,
                      contentDescription = strings.queueMoveUpDesc,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                if (pos < upcomingIndices.lastIndex) {
                  IconButton(
                    onClick = { onMoveItem(queueIndex, queueIndex + 1) },
                    modifier = Modifier.size(36.dp).testTag("queue_down_$pos"),
                  ) {
                    Icon(
                      imageVector = Icons.Filled.KeyboardArrowDown,
                      contentDescription = strings.queueMoveDownDesc,
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }
                IconButton(
                  onClick = { onRemoveItem(queueIndex) },
                  modifier = Modifier.size(36.dp).testTag("queue_remove_$pos"),
                ) {
                  Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = strings.queueRemoveDesc,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}
