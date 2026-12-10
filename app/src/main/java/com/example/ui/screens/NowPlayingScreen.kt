package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.os.Build
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SongEntity
import com.example.player.LyricLine
import com.example.player.LyricsParser
import com.example.ui.RepeatMode as PlayerRepeatMode
import com.example.ui.components.AlunSurfaceCard
import com.example.ui.components.AmbientMeshBackground
import com.example.ui.components.CoverArtImage
import com.example.ui.components.HeartBurstButton
import com.example.ui.components.bouncyTap
import com.example.ui.components.formatSleepCountdown
import com.example.ui.theme.LocalAlunBackdropLayer
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens

@Composable
fun NowPlayingScreen(
  song: SongEntity,
  isPlaying: Boolean,
  positionMs: Long,
  durationMs: Long,
  shuffleEnabled: Boolean,
  repeatMode: PlayerRepeatMode,
  lyricLines: List<LyricLine>,
  activeLyricIndex: Int,
  isBuffering: Boolean = false,
  playbackError: String? = null,
  sleepTimerRemainingMs: Long? = null,
  sleepTimerEndOfTrack: Boolean = false,
  queueCount: Int = 0,
  onClose: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onToggleFavorite: () -> Unit,
  onEditSong: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenQueue: () -> Unit = {},
  onOpenSleepTimer: () -> Unit = {},
  onShareSong: () -> Unit = {},
  onRetryPlayback: () -> Unit = {},
  onDismissPlaybackError: () -> Unit = {},
  onOpenArtist: (String) -> Unit = {},
  lyricsRefreshing: Boolean = false,
  onEditManualLyrics: () -> Unit = {},
  onRefreshLyrics: () -> Unit = {},
) {
  BackHandler { onClose() }

  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current
  val haptic = LocalHapticFeedback.current
  var showLyricsMode by remember { mutableStateOf(false) }
  val nowPlayingBackdropLayer = rememberGraphicsLayer()

  Box(modifier = Modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier.fillMaxSize().then(
          if (tokens.isGlass) {
            Modifier.drawWithContent {
              nowPlayingBackdropLayer.record { this@drawWithContent.drawContent() }
              drawLayer(nowPlayingBackdropLayer)
            }
          } else {
            Modifier
          }
        )
    ) {
      AmbientMeshBackground(
        accentColor = Color(song.accentHex),
        intense = true,
        modifier = Modifier.fillMaxSize(),
      )

      if (tokens.isGlass && tokens.gradientBackgroundEnabled) {
        CoverArtImage(
          coverResName = song.coverResName,
          coverUri = song.coverUri,
          accentHex = song.accentHex,
          contentDescription = "",
          cornerRadius = 0.dp,
          modifier =
            Modifier.fillMaxSize()
              .then(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && tokens.glassBlurRadius > 0.dp) {
                  Modifier.blur(
                    radius = tokens.glassBlurRadius * 1.6f,
                    edgeTreatment = BlurredEdgeTreatment.Rectangle,
                  )
                } else {
                  Modifier
                }
              )
              .graphicsLayer { alpha = if (tokens.isDark) 0.44f else 0.28f },
        )
        Box(
          modifier =
            Modifier.fillMaxSize()
              .background(
                MaterialTheme.colorScheme.background.copy(alpha = if (tokens.isDark) 0.42f else 0.50f)
              )
        )
      }
    }

    CompositionLocalProvider(LocalAlunBackdropLayer provides if (tokens.isGlass) nowPlayingBackdropLayer else null) {
    Column(
      modifier =
        Modifier.fillMaxSize()
          .statusBarsPadding()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      // Top Handle & Clean Action Bar
      Box(
        modifier =
          Modifier.width(42.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(50))
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.28f))
      )
      Spacer(modifier = Modifier.height(8.dp))
      val isSleepActive = (sleepTimerRemainingMs != null && sleepTimerRemainingMs > 0L) || sleepTimerEndOfTrack
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onClose,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("close_now_playing"),
        ) {
          Icon(
            imageVector = Icons.Filled.KeyboardArrowDown,
            contentDescription = strings.closePlayerDesc,
            modifier = Modifier.size(30.dp),
          )
        }

        if (isSleepActive) {
          Surface(
            color = MaterialTheme.colorScheme.primaryContainer,
            shape = RoundedCornerShape(50),
            modifier = Modifier.bouncyTap { onOpenSleepTimer() }.testTag("now_playing_sleep_pill"),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = Icons.Filled.Bedtime,
                contentDescription = strings.sleepTimerTitle,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(14.dp),
              )
              Text(
                text =
                  if (sleepTimerRemainingMs != null && sleepTimerRemainingMs > 0L) {
                    formatSleepCountdown(sleepTimerRemainingMs)
                  } else {
                    strings.sleepTimerEndOfTrackTitle
                  },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onShareSong,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_share"),
          ) {
            Icon(
              imageVector = Icons.Filled.Share,
              contentDescription = strings.shareCardTitle,
            )
          }
          IconButton(
            onClick = onOpenSleepTimer,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_sleep_timer"),
          ) {
            Icon(
              imageVector = Icons.Filled.Bedtime,
              contentDescription = strings.sleepTimerTitle,
              tint =
                if (isSleepActive) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
            )
          }
          if (song.isUserCreated) {
            IconButton(
              onClick = onEditSong,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_edit_song"),
            ) {
              Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = strings.editSongLyricsDesc,
              )
            }
          } else {
            Box(
              modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_locked_song"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = strings.playerTools.readOnlyCatalogSongLabel,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      if (!playbackError.isNullOrBlank()) {
        PlaybackErrorBanner(
          message = playbackError,
          onRetry = onRetryPlayback,
          onDismiss = onDismissPlaybackError,
        )
        Spacer(modifier = Modifier.height(8.dp))
      }

      BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
        val isWide = maxWidth >= 680.dp
        if (isWide) {
          Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(
              modifier = Modifier.weight(1f).widthIn(max = 440.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              AnimatedArtworkPanel(
                song = song,
                isPlaying = isPlaying,
                isClassic = tokens.isClassic,
                modifier = Modifier.weight(1f, fill = false),
              )
              Spacer(modifier = Modifier.height(18.dp))
              PlayerControlsPanel(
                song = song,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                positionMs = positionMs,
                durationMs = durationMs,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                showLyricsMode = showLyricsMode,
                queueCount = queueCount,
                onToggleLyrics = { showLyricsMode = !showLyricsMode },
                onTogglePlayPause = onTogglePlayPause,
                onSeekTo = onSeekTo,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = onAddToPlaylist,
                onOpenQueue = onOpenQueue,
                onOpenArtist = onOpenArtist,
                showLyricsToggle = false,
              )
            }
            SyncedLyricsPanel(
              lyricLines = lyricLines,
              activeIndex = activeLyricIndex,
              lyricsRefreshing = lyricsRefreshing,
              onLineClick = { line ->
                if (line.hasExplicitTimestamp) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onSeekTo(line.timestampMs)
                }
              },
              onEditLyrics = onEditManualLyrics,
              onRefreshLyrics = onRefreshLyrics,
              modifier = Modifier.weight(1f).fillMaxHeight(),
            )
          }
        } else {
          Column(
            modifier = Modifier.fillMaxSize().widthIn(max = 520.dp).align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            // Compact Sampul / Lirik tab pill switcher
            NowPlayingViewTabs(
              showLyricsMode = showLyricsMode,
              onSelectLyricsMode = { target ->
                if (showLyricsMode != target) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  showLyricsMode = target
                }
              },
            )
            Spacer(modifier = Modifier.height(10.dp))

            AnimatedContent(
              targetState = showLyricsMode,
              transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(220)) },
              modifier = Modifier.weight(1f).fillMaxWidth(),
              label = "artwork_lyrics_switch",
            ) { lyricsVisible ->
              if (lyricsVisible) {
                SyncedLyricsPanel(
                  lyricLines = lyricLines,
                  activeIndex = activeLyricIndex,
                  lyricsRefreshing = lyricsRefreshing,
                  onLineClick = { line ->
                    if (line.hasExplicitTimestamp) {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      onSeekTo(line.timestampMs)
                    }
                  },
                  onEditLyrics = onEditManualLyrics,
                  onRefreshLyrics = onRefreshLyrics,
                  modifier = Modifier.fillMaxSize(),
                )
              } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                  AnimatedArtworkPanel(
                    song = song,
                    isPlaying = isPlaying,
                    isClassic = tokens.isClassic,
                  )
                }
              }
            }

            Spacer(modifier = Modifier.height(14.dp))

            PlayerControlsPanel(
              song = song,
              isPlaying = isPlaying,
              isBuffering = isBuffering,
              positionMs = positionMs,
              durationMs = durationMs,
              shuffleEnabled = shuffleEnabled,
              repeatMode = repeatMode,
              showLyricsMode = showLyricsMode,
              queueCount = queueCount,
              onToggleLyrics = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showLyricsMode = !showLyricsMode
              },
              onTogglePlayPause = onTogglePlayPause,
              onSeekTo = onSeekTo,
              onSkipNext = onSkipNext,
              onSkipPrevious = onSkipPrevious,
              onToggleShuffle = onToggleShuffle,
              onCycleRepeat = onCycleRepeat,
              onToggleFavorite = onToggleFavorite,
              onAddToPlaylist = onAddToPlaylist,
              onOpenQueue = onOpenQueue,
              onOpenArtist = onOpenArtist,
              showLyricsToggle = true,
            )
          }
        }
      }
    }
    }
  }
}

@Composable
private fun AnimatedArtworkPanel(
  song: SongEntity,
  isPlaying: Boolean,
  isClassic: Boolean,
  modifier: Modifier = Modifier,
) {
  val artScale by
    animateFloatAsState(
      targetValue = if (isPlaying) 1.0f else 0.88f,
      animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
      label = "now_playing_art_scale",
    )

  val infiniteTransition = rememberInfiniteTransition(label = "vinyl_spin")
  val vinylRotation by
    infiniteTransition.animateFloat(
      initialValue = 0f,
      targetValue = 360f,
      animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
      label = "vinyl_angle",
    )

  Box(
    modifier = modifier.fillMaxWidth(0.84f).aspectRatio(1f),
    contentAlignment = Alignment.Center,
  ) {
    if (isClassic) {
      Canvas(
        modifier =
          Modifier.fillMaxSize(0.88f)
            .offset(x = if (isPlaying) 32.dp else 12.dp)
            .graphicsLayer { rotationZ = if (isPlaying) vinylRotation else 0f }
      ) {
        val r = size.minDimension / 2f
        drawCircle(color = Color(0xFF16161A), radius = r)
        drawCircle(color = Color(0xFF2B2B33), radius = r * 0.78f, style = Stroke(width = 1.5.dp.toPx()))
        drawCircle(color = Color(0xFF2B2B33), radius = r * 0.58f, style = Stroke(width = 1.5.dp.toPx()))
        drawCircle(color = Color(song.accentHex), radius = r * 0.28f)
        drawCircle(color = Color.Black, radius = r * 0.08f)
        drawLine(
          color = Color.White.copy(alpha = 0.22f),
          start = Offset(center.x, center.y - r * 0.85f),
          end = Offset(center.x, center.y - r * 0.4f),
          strokeWidth = 2.dp.toPx(),
        )
      }
    }

    CoverArtImage(
      coverResName = song.coverResName,
      coverUri = song.coverUri,
      accentHex = song.accentHex,
      contentDescription = "Sampul ${song.title}",
      cornerRadius = if (isClassic) 18.dp else 28.dp,
      modifier =
        Modifier.fillMaxSize()
          .graphicsLayer {
            scaleX = artScale
            scaleY = artScale
          }
          .shadow(
            elevation = if (isPlaying) 24.dp else 10.dp,
            shape = RoundedCornerShape(if (isClassic) 18.dp else 28.dp),
            ambientColor = Color(song.accentHex),
            spotColor = Color(song.accentHex),
          ),
    )
  }
}

@Composable
private fun NowPlayingViewTabs(
  showLyricsMode: Boolean,
  onSelectLyricsMode: (Boolean) -> Unit,
) {
  val strings = LocalAlunStrings.current
  AlunSurfaceCard(
    shape = RoundedCornerShape(50),
    useBackdropBlur = true,
    modifier = Modifier.wrapContentWidth(),
  ) {
    Row(
      modifier = Modifier.padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      val tabs = listOf(false to strings.lyricsTabCover, true to strings.lyricsTabLyrics)
      tabs.forEach { (isLyrics, label) ->
        val selected = showLyricsMode == isLyrics
        Surface(
          color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
          shape = RoundedCornerShape(50),
          modifier =
            Modifier.bouncyTap { onSelectLyricsMode(isLyrics) }
              .testTag(if (isLyrics) "now_playing_tab_lyrics" else "now_playing_tab_cover"),
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun PlaybackErrorBanner(
  message: String,
  onRetry: () -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAlunStrings.current
  AlunSurfaceCard(
    shape = RoundedCornerShape(18.dp),
    useBackdropBlur = true,
    modifier = Modifier.fillMaxWidth().testTag("now_playing_error_banner"),
  ) {
    Row(
      modifier =
        Modifier.fillMaxWidth()
          .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f))
          .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = Icons.Filled.ErrorOutline,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onErrorContainer,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      Surface(
        color = MaterialTheme.colorScheme.primary,
        shape = RoundedCornerShape(50),
        modifier = Modifier.bouncyTap { onRetry() }.testTag("now_playing_retry_button"),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(14.dp),
          )
          Text(
            text = strings.retryPlaybackBtn,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onPrimary,
          )
        }
      }
      IconButton(
        onClick = onDismiss,
        modifier = Modifier.size(28.dp),
      ) {
        Icon(
          imageVector = Icons.Filled.Close,
          contentDescription = strings.closeLabel,
          tint = MaterialTheme.colorScheme.onErrorContainer,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun SyncedLyricsPanel(
  lyricLines: List<LyricLine>,
  activeIndex: Int,
  lyricsRefreshing: Boolean = false,
  onLineClick: (LyricLine) -> Unit,
  onEditLyrics: () -> Unit,
  onRefreshLyrics: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val strings = LocalAlunStrings.current
  val tokens = LocalAlunTokens.current
  val listState = rememberLazyListState()
  val isSynced = remember(lyricLines) { LyricsParser.isSyncedLyrics(lyricLines) }

  LaunchedEffect(activeIndex, isSynced, lyricLines.size) {
    if (isSynced && activeIndex in lyricLines.indices) {
      listState.animateScrollToItem(index = maxOf(0, activeIndex - 1))
    }
  }

  AlunSurfaceCard(
    shape = RoundedCornerShape(26.dp),
    useBackdropBlur = true,
    modifier = modifier,
  ) {
    if (lyricLines.isEmpty()) {
      Box(
        modifier = Modifier.fillMaxSize().padding(24.dp).testTag("lyrics_empty_state"),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Icon(
            imageVector = Icons.Filled.Lyrics,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.size(40.dp),
          )
          Text(
            text = if (lyricsRefreshing) strings.playerTools.searchingLyricsLabel else strings.noLyricsYet,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
          )
          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(50),
              modifier = Modifier.bouncyTap { onEditLyrics() }.testTag("lyrics_manual_input_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Edit,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(16.dp),
                )
                Text(
                  text = strings.playerTools.manualLyricsMenu,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
            Surface(
              color = MaterialTheme.colorScheme.secondaryContainer,
              shape = RoundedCornerShape(50),
              modifier =
                Modifier.bouncyTap(enabled = !lyricsRefreshing) { onRefreshLyrics() }
                  .testTag("lyrics_refresh_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                if (lyricsRefreshing) {
                  CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                  )
                } else {
                  Icon(
                    imageVector = Icons.Filled.Refresh,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(16.dp),
                  )
                }
                Text(
                  text = strings.playerTools.refreshLyricsBtn,
                  style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSecondaryContainer,
                )
              }
            }
          }
        }
      }
    } else {
      Column(modifier = Modifier.fillMaxSize()) {
        // Frosted Header Bar showing Synced vs Full Plain Text status + Manual Edit / Refresh actions
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
          ) {
            Surface(
              color =
                if (isSynced) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
              shape = RoundedCornerShape(50),
            ) {
              Text(
                text = if (isSynced) strings.lyricsSyncedBadge else strings.lyricsFullTextBadge,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color =
                  if (isSynced) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
              )
            }
            if (isSynced) {
              Text(
                text = strings.lyricsTapToSeekHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Surface(
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
              shape = RoundedCornerShape(50),
              modifier = Modifier.bouncyTap { onEditLyrics() }.testTag("lyrics_manual_edit_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Filled.Edit,
                  contentDescription = strings.playerTools.manualLyricsMenu,
                  tint = MaterialTheme.colorScheme.onSurface,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = strings.addLyricsBtn,
                  style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
            IconButton(
              onClick = onRefreshLyrics,
              enabled = !lyricsRefreshing,
              modifier = Modifier.size(34.dp).testTag("lyrics_refresh_button"),
            ) {
              if (lyricsRefreshing) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
              } else {
                Icon(
                  imageVector = Icons.Filled.Refresh,
                  contentDescription = strings.playerTools.refreshLyricsBtn,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }

        LazyColumn(
          state = listState,
          modifier = Modifier.weight(1f).fillMaxWidth().testTag("lyrics_list"),
          contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 28.dp),
          verticalArrangement = Arrangement.spacedBy(if (isSynced) 14.dp else 12.dp),
        ) {
          itemsIndexed(lyricLines) { index, line ->
            val isActive = isSynced && index == activeIndex
            val scale by
              animateFloatAsState(
                targetValue =
                  when {
                    !isSynced -> 1f
                    isActive -> 1.03f
                    else -> 0.97f
                  },
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "lyric_scale_$index",
              )
            val textColor by
              animateColorAsState(
                targetValue =
                  when {
                    !isSynced -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f)
                    isActive -> MaterialTheme.colorScheme.onBackground
                    else -> MaterialTheme.colorScheme.onBackground.copy(alpha = 0.42f)
                  },
                animationSpec = tween(260),
                label = "lyric_color_$index",
              )
            val lineHighlight =
              if (isActive) {
                if (tokens.isGlass) Color.White.copy(alpha = if (tokens.isDark) 0.12f else 0.36f)
                else MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
              } else {
                Color.Transparent
              }

            Column(
              modifier =
                Modifier.fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(lineHighlight)
                  .then(
                    if (isSynced && line.hasExplicitTimestamp) {
                      Modifier.clickable { onLineClick(line) }
                    } else {
                      Modifier
                    }
                  )
                  .padding(horizontal = 12.dp, vertical = if (isSynced) 8.dp else 4.dp)
                  .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                  }
            ) {
              if (isSynced && line.hasExplicitTimestamp) {
                Text(
                  text = LyricsParser.formatTime(line.timestampMs),
                  style = MaterialTheme.typography.labelSmall,
                  color =
                    if (isActive) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                )
              }
              Text(
                text = line.text,
                style =
                  MaterialTheme.typography.headlineSmall.copy(
                    fontSize =
                      when {
                        !isSynced -> 19.sp
                        isActive -> 23.sp
                        else -> 19.sp
                      },
                    lineHeight =
                      when {
                        !isSynced -> 28.sp
                        isActive -> 30.sp
                        else -> 26.sp
                      },
                    fontWeight =
                      when {
                        !isSynced -> FontWeight.Medium
                        isActive -> FontWeight.Bold
                        else -> FontWeight.SemiBold
                      },
                  ),
                color = textColor,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PlayerControlsPanel(
  song: SongEntity,
  isPlaying: Boolean,
  isBuffering: Boolean,
  positionMs: Long,
  durationMs: Long,
  shuffleEnabled: Boolean,
  repeatMode: PlayerRepeatMode,
  showLyricsMode: Boolean,
  queueCount: Int,
  onToggleLyrics: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onToggleFavorite: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onOpenQueue: () -> Unit,
  onOpenArtist: (String) -> Unit = {},
  showLyricsToggle: Boolean,
) {
  val strings = LocalAlunStrings.current
  val haptic = LocalHapticFeedback.current
  val isLiveRadio = song.genre == "Radio" && song.durationMs == 0L
  val safeDuration = maxOf(1L, durationMs)
  var isDragging by remember(song.id, song.title) { mutableStateOf(false) }
  var sliderValue by remember(song.id, song.title) { mutableFloatStateOf(0f) }
  val displayPosition = if (isDragging) (sliderValue * safeDuration).toLong() else positionMs
  val currentFrac = (displayPosition.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    // Title + Artist + Favorite
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = song.title,
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onBackground,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Row(
          modifier =
            Modifier.clip(RoundedCornerShape(8.dp))
              .clickable { onOpenArtist(song.artist) }
              .padding(vertical = 2.dp)
              .testTag("now_playing_artist_button"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = "${song.artist} — ${song.album}",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
          )
          Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = strings.playerTools.tapArtistForDetailsHint,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
        }
        val isLiveRadio = song.genre == "Radio" && song.durationMs == 0L
        val totalDur =
          if (durationMs > 0L) durationMs
          else com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(song.audioUri, song.durationMs)
        val isPreviewClip =
          com.example.player.AudioSourcePolicy.isThirtySecondPreview(
            audioUri = song.audioUri,
            durationMs = totalDur,
            genre = song.genre,
          )
        val formattedDur = LyricsParser.formatTime(totalDur)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text =
              when {
                isLiveRadio -> "LIVE RADIO"
                isPreviewClip -> strings.preview30sTime(formattedDur)
                else -> strings.fullTrackTime(formattedDur)
              },
            style = MaterialTheme.typography.labelSmall,
            color =
              if (isPreviewClip) MaterialTheme.colorScheme.tertiary
              else MaterialTheme.colorScheme.primary,
          )
          if (isBuffering) {
            CircularProgressIndicator(
              modifier = Modifier.size(12.dp),
              strokeWidth = 1.6.dp,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = strings.loadingAudioLabel,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
      HeartBurstButton(isFavorite = song.isFavorite, onToggle = onToggleFavorite)
    }

    // Progress Slider + timestamps
    Column {
      Slider(
        value = if (isDragging) sliderValue else currentFrac,
        enabled = !isLiveRadio,
        onValueChange = {
          isDragging = true
          sliderValue = it
        },
        onValueChangeFinished = {
          onSeekTo((sliderValue * safeDuration).toLong())
          isDragging = false
        },
        colors =
          SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.onBackground,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.18f),
          ),
        modifier = Modifier.fillMaxWidth().testTag("now_playing_slider"),
      )
      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(
          text = if (song.genre == "Radio" && song.durationMs == 0L) "LIVE" else LyricsParser.formatTime(displayPosition),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text =
            if (song.genre == "Radio" && song.durationMs == 0L) "24/7"
            else "-${LyricsParser.formatTime(maxOf(0L, safeDuration - displayPosition))}",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Main Transport Controls
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      IconButton(onClick = onToggleShuffle, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(
          imageVector = Icons.Filled.Shuffle,
          contentDescription = strings.shuffleDesc,
          tint =
            if (shuffleEnabled) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      IconButton(
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSkipPrevious()
        },
        modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_prev"),
      ) {
        Icon(
          imageVector = Icons.Filled.SkipPrevious,
          contentDescription = strings.prevSongDesc,
          modifier = Modifier.size(38.dp),
        )
      }

      Surface(
        color = MaterialTheme.colorScheme.primary,
        shape = CircleShape,
        modifier =
          Modifier.size(72.dp)
            .bouncyTap(scaleDown = 0.9f) { onTogglePlayPause() }
            .testTag("now_playing_play_pause"),
      ) {
        Box(contentAlignment = Alignment.Center) {
          AnimatedContent(
            targetState = isPlaying,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(180)) },
            label = "np_play_icon",
          ) { playing ->
            Icon(
              imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
              contentDescription = if (playing) strings.pauseDesc else strings.playDesc,
              tint = MaterialTheme.colorScheme.onPrimary,
              modifier = Modifier.size(38.dp),
            )
          }
        }
      }

      IconButton(
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          onSkipNext()
        },
        modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_next"),
      ) {
        Icon(
          imageVector = Icons.Filled.SkipNext,
          contentDescription = strings.nextSongDesc,
          modifier = Modifier.size(38.dp),
        )
      }

      IconButton(onClick = onCycleRepeat, modifier = Modifier.minimumInteractiveComponentSize()) {
        Icon(
          imageVector =
            if (repeatMode == PlayerRepeatMode.ONE) Icons.Filled.RepeatOne
            else Icons.Filled.Repeat,
          contentDescription = strings.repeatDesc,
          tint =
            if (repeatMode != PlayerRepeatMode.OFF) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    // Bottom Utility Row: Lyrics Toggle & Playlist
    Row(
      modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (showLyricsToggle) {
        Surface(
          color =
            if (showLyricsMode) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          shape = RoundedCornerShape(50),
          modifier = Modifier.bouncyTap { onToggleLyrics() }.testTag("toggle_lyrics_button"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Filled.Lyrics,
              contentDescription = null,
              tint =
                if (showLyricsMode) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = if (showLyricsMode) strings.hideLyricsBtn else strings.showLyricsBtn,
              style = MaterialTheme.typography.labelMedium,
              color =
                if (showLyricsMode) MaterialTheme.colorScheme.onPrimary
                else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      } else {
        Spacer(modifier = Modifier.width(1.dp))
      }

      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilledTonalIconButton(
          onClick = onOpenQueue,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_queue_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
            contentDescription = strings.queueTitle,
          )
        }
        if (song.id > 0L) {
          FilledTonalIconButton(
            onClick = onAddToPlaylist,
            modifier = Modifier.minimumInteractiveComponentSize(),
          ) {
            Icon(Icons.Filled.PlaylistAdd, contentDescription = strings.addToPlaylistDesc)
          }
        }
      }
    }
  }
}
