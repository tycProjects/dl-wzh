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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SongEntity
import com.example.player.LyricLine
import com.example.player.LyricsParser
import com.example.ui.RepeatMode as PlayerRepeatMode
import com.example.ui.components.AmbientMeshBackground
import com.example.ui.components.CoverArtImage
import com.example.ui.components.HeartBurstButton
import com.example.ui.components.bouncyTap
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
) {
  BackHandler { onClose() }

  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current
  val haptic = LocalHapticFeedback.current
  var showLyricsMode by remember { mutableStateOf(false) }

  Box(modifier = Modifier.fillMaxSize()) {
    AmbientMeshBackground(
      accentColor = Color(song.accentHex),
      intense = true,
      modifier = Modifier.fillMaxSize(),
    )

    if (tokens.isGlass) {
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
            .graphicsLayer { alpha = if (tokens.isDark) 0.40f else 0.24f },
      )
      Box(
        modifier =
          Modifier.fillMaxSize()
            .background(
              MaterialTheme.colorScheme.background.copy(alpha = if (tokens.isDark) 0.45f else 0.55f)
            )
      )
    }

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

        IconButton(
          onClick = onEditSong,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("now_playing_edit_song"),
        ) {
          Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = strings.editSongLyricsDesc,
          )
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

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
                positionMs = positionMs,
                durationMs = durationMs,
                shuffleEnabled = shuffleEnabled,
                repeatMode = repeatMode,
                showLyricsMode = showLyricsMode,
                onToggleLyrics = { showLyricsMode = !showLyricsMode },
                onTogglePlayPause = onTogglePlayPause,
                onSeekTo = onSeekTo,
                onSkipNext = onSkipNext,
                onSkipPrevious = onSkipPrevious,
                onToggleShuffle = onToggleShuffle,
                onCycleRepeat = onCycleRepeat,
                onToggleFavorite = onToggleFavorite,
                onAddToPlaylist = onAddToPlaylist,
                showLyricsToggle = false,
              )
            }
            SyncedLyricsPanel(
              lyricLines = lyricLines,
              activeIndex = activeLyricIndex,
              onLineClick = { line ->
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onSeekTo(line.timestampMs)
              },
              onEditLyrics = onEditSong,
              modifier = Modifier.weight(1f).fillMaxHeight(),
            )
          }
        } else {
          Column(
            modifier = Modifier.fillMaxSize().widthIn(max = 520.dp).align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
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
                  onLineClick = { line ->
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSeekTo(line.timestampMs)
                  },
                  onEditLyrics = onEditSong,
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
              positionMs = positionMs,
              durationMs = durationMs,
              shuffleEnabled = shuffleEnabled,
              repeatMode = repeatMode,
              showLyricsMode = showLyricsMode,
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
              showLyricsToggle = true,
            )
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
private fun SyncedLyricsPanel(
  lyricLines: List<LyricLine>,
  activeIndex: Int,
  onLineClick: (LyricLine) -> Unit,
  onEditLyrics: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAlunStrings.current
  val listState = rememberLazyListState()

  LaunchedEffect(activeIndex) {
    if (activeIndex >= 0 && activeIndex < lyricLines.size) {
      listState.animateScrollToItem(index = maxOf(0, activeIndex - 1))
    }
  }

  if (lyricLines.isEmpty()) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = strings.noLyricsYet,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer,
          shape = RoundedCornerShape(50),
          modifier = Modifier.bouncyTap { onEditLyrics() },
        ) {
          Text(
            text = strings.addLyricsBtn,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          )
        }
      }
    }
  } else {
    LazyColumn(
      state = listState,
      modifier = modifier.testTag("lyrics_list"),
      contentPadding = PaddingValues(vertical = 24.dp, horizontal = 8.dp),
      verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
      itemsIndexed(lyricLines) { index, line ->
        val isActive = index == activeIndex
        val scale by
          animateFloatAsState(
            targetValue = if (isActive) 1.05f else 0.96f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
            label = "lyric_scale_$index",
          )
        val textColor by
          animateColorAsState(
            targetValue =
              if (isActive) MaterialTheme.colorScheme.onBackground
              else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.36f),
            animationSpec = tween(260),
            label = "lyric_color_$index",
          )

        Column(
          modifier =
            Modifier.fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .clickable { onLineClick(line) }
              .padding(horizontal = 10.dp, vertical = 6.dp)
              .graphicsLayer {
                scaleX = scale
                scaleY = scale
              }
        ) {
          Text(
            text = line.text,
            style =
              MaterialTheme.typography.headlineSmall.copy(
                fontSize = if (isActive) 24.sp else 20.sp,
                lineHeight = if (isActive) 31.sp else 27.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
              ),
            color = textColor,
          )
        }
      }
    }
  }
}

@Composable
private fun PlayerControlsPanel(
  song: SongEntity,
  isPlaying: Boolean,
  positionMs: Long,
  durationMs: Long,
  shuffleEnabled: Boolean,
  repeatMode: PlayerRepeatMode,
  showLyricsMode: Boolean,
  onToggleLyrics: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSkipNext: () -> Unit,
  onSkipPrevious: () -> Unit,
  onToggleShuffle: () -> Unit,
  onCycleRepeat: () -> Unit,
  onToggleFavorite: () -> Unit,
  onAddToPlaylist: () -> Unit,
  showLyricsToggle: Boolean,
) {
  val strings = LocalAlunStrings.current
  val haptic = LocalHapticFeedback.current
  val safeDuration = maxOf(1L, durationMs)
  var isDragging by remember { mutableStateOf(false) }
  var sliderValue by remember { mutableFloatStateOf(0f) }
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
        Text(
          text = "${song.artist} — ${song.album}",
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val totalDur = maxOf(durationMs, song.durationMs)
        val formattedDur = LyricsParser.formatTime(totalDur)
        Text(
          text =
            when {
              !song.spotifyUrl.isNullOrBlank() && song.audioUri.isNullOrBlank() ->
                strings.spotifyFullTime(formattedDur)
              else -> strings.fullTrackTime(formattedDur)
            },
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.primary,
        )
      }
      HeartBurstButton(isFavorite = song.isFavorite, onToggle = onToggleFavorite)
    }

    // Progress Slider + timestamps
    Column {
      Slider(
        value = if (isDragging) sliderValue else currentFrac,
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
          text = LyricsParser.formatTime(displayPosition),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = "-${LyricsParser.formatTime(maxOf(0L, safeDuration - displayPosition))}",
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
        if (!song.spotifyUrl.isNullOrBlank()) {
          val context = androidx.compose.ui.platform.LocalContext.current
          Surface(
            color = Color(0xFF1DB954).copy(alpha = 0.2f),
            shape = RoundedCornerShape(50),
            modifier =
              Modifier.bouncyTap {
                context.startActivity(
                  android.content.Intent(
                    android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse(song.spotifyUrl),
                  )
                )
              },
          ) {
            Text(
              text = strings.openInSpotifyBtn,
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFF1DB954),
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
          }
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
