package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SongEntity
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens

@Composable
fun MiniPlayerBar(
  song: SongEntity,
  isPlaying: Boolean,
  isBuffering: Boolean = false,
  positionMs: Long,
  durationMs: Long,
  sleepTimerRemainingMs: Long? = null,
  onTogglePlayPause: () -> Unit,
  onSkipNext: () -> Unit,
  onExpand: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current
  val haptic = LocalHapticFeedback.current
  val progress =
    if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f

  val artScale by
    animateFloatAsState(
      targetValue = if (isPlaying) 1.04f else 0.96f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
      label = "mini_art_scale",
    )

  AlunSurfaceCard(
    modifier = modifier.fillMaxWidth().testTag("mini_player_bar"),
    shape = RoundedCornerShape(if (tokens.isClassic) 14.dp else 22.dp),
    useBackdropBlur = true,
    onClick = onExpand,
  ) {
    Column {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        CoverArtImage(
          coverResName = song.coverResName,
          coverUri = song.coverUri,
          accentHex = song.accentHex,
          contentDescription = "Sampul ${song.title}",
          cornerRadius = if (tokens.isClassic) 8.dp else 12.dp,
          modifier =
            Modifier.size(46.dp).graphicsLayer {
              scaleX = artScale
              scaleY = artScale
            },
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
          Text(
            text = song.title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(verticalAlignment = Alignment.CenterVertically) {
            if (isPlaying) {
              AnimatedEqualizerBars(
                isPlaying = true,
                barColor = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 6.dp),
              )
            }
            Text(
              text = song.artist,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            if (sleepTimerRemainingMs != null && sleepTimerRemainingMs > 0L) {
              Spacer(modifier = Modifier.width(6.dp))
              Icon(
                imageVector = Icons.Filled.Bedtime,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(13.dp),
              )
              Spacer(modifier = Modifier.width(2.dp))
              Text(
                text = formatSleepCountdown(sleepTimerRemainingMs),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onTogglePlayPause()
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_play_pause_button"),
        ) {
          if (isBuffering) {
            CircularProgressIndicator(
              modifier = Modifier.size(22.dp),
              color = MaterialTheme.colorScheme.primary,
              strokeWidth = 2.5.dp,
            )
          } else {
            AnimatedContent(
              targetState = isPlaying,
              transitionSpec = { fadeIn() togetherWith fadeOut() },
              label = "mini_play_icon",
            ) { playing ->
              Icon(
                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playing) strings.pauseDesc else strings.playDesc,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(28.dp),
              )
            }
          }
        }
        IconButton(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onSkipNext()
          },
          modifier = Modifier.minimumInteractiveComponentSize().testTag("mini_next_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.SkipNext,
            contentDescription = strings.nextSongDesc,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(26.dp),
          )
        }
      }
      LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier.fillMaxWidth().height(2.5.dp).clip(RoundedCornerShape(50)),
        color = MaterialTheme.colorScheme.primary,
        trackColor = Color.Transparent,
        strokeCap = StrokeCap.Round,
      )
    }
  }
}
