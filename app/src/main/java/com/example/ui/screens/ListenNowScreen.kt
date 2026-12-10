package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.SongEntity
import com.example.data.remote.CatalogShelfUi
import com.example.data.remote.OnlineTrackUi
import com.example.player.AudioSourcePolicy
import com.example.player.LyricsParser
import com.example.ui.components.AlunSurfaceCard
import com.example.ui.components.AnimatedEqualizerBars
import com.example.ui.components.CatalogShelvesSection
import com.example.ui.components.CoverArtImage
import com.example.ui.components.SongRowItem
import com.example.ui.components.bouncyTap
import com.example.ui.theme.AlunCrimson
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens

private const val FILTER_KEY_ALL = "__ALL__"
private const val FILTER_KEY_FAVORITES = "__FAVORITES__"

@Composable
fun ListenNowScreen(
  songs: List<SongEntity>,
  recentlyPlayedSongs: List<SongEntity> = emptyList(),
  topTracks: List<SongEntity> = emptyList(),
  currentSong: SongEntity?,
  isPlaying: Boolean,
  isSignedIn: Boolean,
  isSpotifySignedIn: Boolean = false,
  isYtMusicConnected: Boolean = false,
  accountDisplayName: String?,
  accountPhotoUrl: String?,
  bottomPadding: Dp,
  onPlaySong: (SongEntity, List<SongEntity>) -> Unit,
  onToggleFavorite: (SongEntity) -> Unit,
  onEditSong: (SongEntity) -> Unit,
  onEditLyrics: (SongEntity) -> Unit = {},
  onAddSong: () -> Unit,
  onAddToPlaylist: (SongEntity) -> Unit,
  onDeleteSong: (SongEntity) -> Unit,
  onPlayNext: (SongEntity) -> Unit = {},
  onAddToQueue: (SongEntity) -> Unit = {},
  onShareSong: (SongEntity) -> Unit = {},
  onOpenSettings: () -> Unit,
  onOpenAccountMenu: () -> Unit,
  homeShelves: List<CatalogShelfUi> = emptyList(),
  homeShelvesLoading: Boolean = false,
  homeShelvesError: String? = null,
  onRefreshShelves: () -> Unit = {},
  onOpenShelf: (CatalogShelfUi) -> Unit = {},
  onPlayShelfTrack: (OnlineTrackUi, List<OnlineTrackUi>) -> Unit = { _, _ -> },
  onOpenArtist: (artistName: String, artistId: Long?, countryCode: String) -> Unit = { _, _, _ -> },
) {
  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current

  val genres =
    remember(songs) {
      listOf(FILTER_KEY_ALL, FILTER_KEY_FAVORITES) + songs.map { it.genre }.distinct()
    }
  var selectedFilter by remember { mutableStateOf(FILTER_KEY_ALL) }

  val filteredSongs =
    remember(songs, selectedFilter) {
      when (selectedFilter) {
        FILTER_KEY_ALL -> songs
        FILTER_KEY_FAVORITES -> songs.filter { it.isFavorite }
        else -> songs.filter { it.genre.equals(selectedFilter, ignoreCase = true) }
      }
    }

  val featuredSongs = remember(songs) { songs.take(8) }
  val recentsFeed =
    remember(recentlyPlayedSongs, songs) {
      (recentlyPlayedSongs + songs).distinctBy { it.id }.take(12)
    }
  val recentsColumns = remember(recentsFeed) { recentsFeed.chunked(4) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().statusBarsPadding(),
    contentPadding = PaddingValues(top = 10.dp, bottom = bottomPadding + 16.dp),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    // Editorial Top Header matching dark/light Apple Music inspired Alun style
    item {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            AlunWaveLogoMark(
              tint = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.size(width = 38.dp, height = 28.dp),
            )

            Surface(
              color = AlunCrimson,
              shape = RoundedCornerShape(50),
              modifier =
                Modifier.bouncyTap {
                    val mix = topTracks.ifEmpty { songs }
                    mix.firstOrNull()?.let { first -> onPlaySong(first, mix) }
                  }
                  .testTag("home_replay_pill"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "REPLAY'26",
                  style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.4.sp,
                  ),
                  color = Color.White,
                )
                Icon(
                  imageVector = Icons.Filled.PlayArrow,
                  contentDescription = strings.playDesc,
                  tint = Color.White,
                  modifier = Modifier.size(15.dp),
                )
              }
            }
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            IconButton(
              onClick = onAddSong,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("home_add_song_button"),
            ) {
              Box(
                modifier =
                  Modifier.size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.Add,
                  contentDescription = strings.addSongContentDesc,
                  tint = MaterialTheme.colorScheme.onBackground,
                  modifier = Modifier.size(19.dp),
                )
              }
            }

            IconButton(
              onClick = onOpenSettings,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("open_settings"),
            ) {
              Box(
                modifier =
                  Modifier.size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.09f)),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Filled.Settings,
                  contentDescription = strings.settingsContentDesc,
                  tint = MaterialTheme.colorScheme.onBackground,
                  modifier = Modifier.size(18.dp),
                )
              }
            }

            IconButton(
              onClick = onOpenAccountMenu,
              modifier = Modifier.minimumInteractiveComponentSize().testTag("open_account_menu"),
            ) {
              Box(
                modifier =
                  Modifier.size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.72f))
                    .border(
                      width = 1.dp,
                      color =
                        if (isSignedIn) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                        else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.24f),
                      shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
              ) {
                if (isSignedIn && !accountPhotoUrl.isNullOrBlank()) {
                  AsyncImage(
                    model = accountPhotoUrl,
                    contentDescription = strings.accountMenuContentDesc,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(34.dp).clip(CircleShape),
                  )
                } else {
                  Box(
                    modifier =
                      Modifier.size(34.dp)
                        .clip(CircleShape)
                        .background(
                          if (isSignedIn) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                          else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center,
                  ) {
                    Icon(
                      imageVector = if (isSignedIn) Icons.Filled.Person else Icons.Outlined.PersonOutline,
                      contentDescription = strings.accountMenuContentDesc,
                      tint = MaterialTheme.colorScheme.onBackground,
                      modifier = Modifier.size(19.dp),
                    )
                  }
                }
              }
            }
          }
        }

        val activeTags = buildList {
          if (isSignedIn) add(accountDisplayName ?: "Google")
          if (isSpotifySignedIn) add("Spotify")
          if (isYtMusicConnected) add("YT Music")
        }
        if (activeTags.isNotEmpty()) {
          Text(
            text = activeTags.joinToString(" • "),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // "Top Picks for You" Tall Portrait Editorial Cards
    if (featuredSongs.isNotEmpty()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            text = strings.topPicksTitle,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp),
          )
          LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.testTag("top_picks_row"),
          ) {
            items(featuredSongs, key = { "pick_${it.id}" }) { song ->
              val isPreviewClip =
                AudioSourcePolicy.isThirtySecondPreview(
                  audioUri = song.audioUri,
                  durationMs = song.durationMs,
                  genre = song.genre,
                )
              val effectiveDur =
                AudioSourcePolicy.resolveEffectiveDurationMs(
                  audioUri = song.audioUri,
                  catalogDurationMs = song.durationMs,
                )
              val formattedDur = LyricsParser.formatTime(effectiveDur)
              val overline =
                if (strings.language == AppLanguage.INDONESIAN) "Pilihan dari ${song.artist}"
                else "New from ${song.artist}"
              val subtitleMeta =
                if (isPreviewClip) "${song.album} • ${strings.preview30sBadge}"
                else "${song.album} • $formattedDur"

              val cardRadius = if (tokens.isClassic) 14.dp else 18.dp
              Box(
                modifier =
                  Modifier.width(224.dp)
                    .height(312.dp)
                    .clip(RoundedCornerShape(cardRadius))
                    .border(
                      width = 0.8.dp,
                      color = Color.White.copy(alpha = 0.14f),
                      shape = RoundedCornerShape(cardRadius),
                    )
                    .bouncyTap(scaleDown = 0.97f) { onPlaySong(song, songs) }
                    .testTag("top_pick_card_${song.id}"),
              ) {
                CoverArtImage(
                  coverResName = song.coverResName,
                  coverUri = song.coverUri,
                  accentHex = song.accentHex,
                  contentDescription = song.title,
                  cornerRadius = cardRadius,
                  modifier = Modifier.fillMaxSize(),
                )
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .background(
                        Brush.verticalGradient(
                          0.0f to Color.Transparent,
                          0.48f to Color.Transparent,
                          0.74f to Color.Black.copy(alpha = 0.48f),
                          1.0f to Color.Black.copy(alpha = 0.90f),
                        )
                      )
                )
                Column(
                  modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                  Text(
                    text = overline,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = Color.White.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                      Modifier.clip(RoundedCornerShape(6.dp))
                        .clickable { onOpenArtist(song.artist, null, "id") },
                  )
                  Text(
                    text = song.title,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = subtitleMeta,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }

    // "Recents" Multi-column Editorial Rows matching Apple Music layout
    item {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = strings.recentlyPlayedTitle,
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.padding(horizontal = 20.dp),
        )
        if (recentsColumns.isEmpty()) {
          AlunSurfaceCard(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("recently_played_empty"),
          ) {
            Text(
              text = strings.recentlyPlayedEmpty,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(16.dp),
            )
          }
        } else {
          LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            modifier = Modifier.testTag("recently_played_row"),
          ) {
            items(recentsColumns) { columnSongs ->
              Column(
                modifier = Modifier.width(296.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                columnSongs.forEach { song ->
                  RecentEditorialRow(
                    song = song,
                    isCurrent = currentSong?.id == song.id,
                    isPlaying = isPlaying && currentSong?.id == song.id,
                    onClick = { onPlaySong(song, recentsFeed) },
                    onPlayNext = { onPlayNext(song) },
                    onAddToQueue = { onAddToQueue(song) },
                    onShareSong = { onShareSong(song) },
                    onAddToPlaylist = { onAddToPlaylist(song) },
                    onEditLyrics = { onEditLyrics(song) },
                    onEdit = { onEditSong(song) },
                    onDelete = { onDeleteSong(song) },
                  )
                }
              }
            }
          }
        }
      }
    }

    // Top Tracks (Most Played Ranking, persisted locally even in Guest Mode)
    if (topTracks.isNotEmpty()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = strings.topTracksTitle,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp),
          )
          LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.testTag("top_tracks_row"),
          ) {
            items(topTracks.take(10).withIndex().toList(), key = { "top_${it.value.id}" }) { indexed ->
              val rank = indexed.index + 1
              val song = indexed.value
              AlunSurfaceCard(
                modifier = Modifier.width(220.dp).testTag("top_track_card_${song.id}"),
                onClick = { onPlaySong(song, topTracks) },
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Box(modifier = Modifier.size(56.dp)) {
                    CoverArtImage(
                      coverResName = song.coverResName,
                      coverUri = song.coverUri,
                      accentHex = song.accentHex,
                      contentDescription = song.title,
                      cornerRadius = if (tokens.isClassic) 8.dp else 12.dp,
                      modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                      color = Color.Black.copy(alpha = 0.72f),
                      shape = RoundedCornerShape(
                        bottomEnd = 10.dp,
                        topStart = if (tokens.isClassic) 8.dp else 12.dp,
                      ),
                      modifier = Modifier.align(Alignment.TopStart),
                    ) {
                      Text(
                        text = "#$rank",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                      )
                    }
                  }
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                      text = song.title,
                      style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = song.artist,
                      style = MaterialTheme.typography.bodySmall,
                      color = MaterialTheme.colorScheme.primary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier =
                        Modifier.clip(RoundedCornerShape(4.dp))
                          .clickable { onOpenArtist(song.artist, null, "id") },
                    )
                    Text(
                      text = strings.playCountBadge(song.playCount),
                      style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
            }
          }
        }
      }
    }

    // 8 Parallel Curated Multi-Section Shelves (Spotify & Apple Music style)
    item {
      CatalogShelvesSection(
        shelves = homeShelves,
        isLoading = homeShelvesLoading,
        errorMessage = homeShelvesError,
        currentSong = currentSong,
        onRefresh = onRefreshShelves,
        onOpenShelf = onOpenShelf,
        onPlayTrack = onPlayShelfTrack,
        onOpenArtist = onOpenArtist,
      )
    }

    // Filter Chips
    item {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        genres.forEach { key ->
          val chipLabel =
            when (key) {
              FILTER_KEY_ALL -> strings.filterAll
              FILTER_KEY_FAVORITES -> strings.filterFavorites
              else -> key
            }
          FilterChip(
            selected = selectedFilter == key,
            onClick = { selectedFilter = key },
            label = { Text(chipLabel) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primary,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
              ),
          )
        }
      }
    }

    // All / Filtered Songs
    item {
      Text(
        text =
          when (selectedFilter) {
            FILTER_KEY_ALL -> strings.allSongsCount(filteredSongs.size)
            FILTER_KEY_FAVORITES -> strings.categoryCount(strings.filterFavorites, filteredSongs.size)
            else -> strings.categoryCount(selectedFilter, filteredSongs.size)
          },
        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(horizontal = 20.dp),
      )
    }

    if (filteredSongs.isEmpty()) {
      item {
        AlunSurfaceCard(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          onClick = onAddSong,
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(strings.emptyCategoryTitle, style = MaterialTheme.typography.titleMedium)
            Text(
              strings.emptyCategorySubtitle,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(filteredSongs, key = { it.id }) { song ->
        AnimatedVisibility(visible = true, enter = fadeIn() + slideInVertically { it / 6 }) {
          SongRowItem(
            song = song,
            isCurrent = currentSong?.id == song.id,
            isPlaying = isPlaying && currentSong?.id == song.id,
            onClick = { onPlaySong(song, filteredSongs) },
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

@Composable
private fun AlunWaveLogoMark(
  tint: Color,
  modifier: Modifier = Modifier,
) {
  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val arcs =
      listOf(
        // Top, middle, bottom arcs graduating in span & stroke like the Wavely mark
        listOf(0.24f, 0.80f, 0.14f, 0.34f, 0.115f),
        listOf(0.14f, 0.88f, 0.40f, 0.64f, 0.140f),
        listOf(0.05f, 0.95f, 0.67f, 0.96f, 0.165f),
      )
    arcs.forEach { spec ->
      val xStart = w * spec[0]
      val xEnd = w * spec[1]
      val yEdge = h * spec[2]
      val yMid = h * spec[3]
      val strokeW = (h * spec[4]).coerceAtLeast(2.2.dp.toPx())
      val path =
        Path().apply {
          moveTo(xStart, yEdge)
          quadraticTo((xStart + xEnd) * 0.5f, yMid, xEnd, yEdge)
        }
      drawPath(
        path = path,
        color = tint,
        style = Stroke(width = strokeW, cap = StrokeCap.Round),
      )
    }
  }
}

@Composable
private fun RecentEditorialRow(
  song: SongEntity,
  isCurrent: Boolean,
  isPlaying: Boolean,
  onClick: () -> Unit,
  onPlayNext: () -> Unit,
  onAddToQueue: () -> Unit,
  onShareSong: () -> Unit,
  onAddToPlaylist: () -> Unit,
  onEditLyrics: () -> Unit = {},
  onEdit: () -> Unit,
  onDelete: () -> Unit,
) {
  val strings = LocalAlunStrings.current
  var menuExpanded by remember { mutableStateOf(false) }
  val isPreview =
    AudioSourcePolicy.isThirtySecondPreview(
      audioUri = song.audioUri,
      durationMs = song.durationMs,
      genre = song.genre,
    )

  Row(
    modifier =
      Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .bouncyTap(scaleDown = 0.98f, onClick = onClick)
        .padding(vertical = 2.dp)
        .testTag("recent_card_${song.id}"),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(modifier = Modifier.size(54.dp)) {
      CoverArtImage(
        coverResName = song.coverResName,
        coverUri = song.coverUri,
        accentHex = song.accentHex,
        contentDescription = song.title,
        cornerRadius = 8.dp,
        modifier = Modifier.fillMaxSize(),
      )
      if (isCurrent) {
        Box(
          modifier =
            Modifier.fillMaxSize()
              .clip(RoundedCornerShape(8.dp))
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
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      val subtitle =
        if (isPreview) "${song.artist} • ${strings.preview30sBadge}"
        else song.artist
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }

    Box {
      IconButton(
        onClick = { menuExpanded = true },
        modifier = Modifier.minimumInteractiveComponentSize().testTag("recent_menu_${song.id}"),
      ) {
        Icon(
          imageVector = Icons.Filled.MoreVert,
          contentDescription = song.title,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
        DropdownMenuItem(
          text = { Text(strings.playNextMenu) },
          leadingIcon = { Icon(Icons.AutoMirrored.Filled.PlaylistPlay, contentDescription = null) },
          onClick = {
            menuExpanded = false
            onPlayNext()
          },
        )
        DropdownMenuItem(
          text = { Text(strings.addToQueueMenu) },
          leadingIcon = { Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = null) },
          onClick = {
            menuExpanded = false
            onAddToQueue()
          },
        )
        DropdownMenuItem(
          text = { Text(strings.shareCardMenu) },
          leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
          onClick = {
            menuExpanded = false
            onShareSong()
          },
        )
        DropdownMenuItem(
          text = { Text(strings.addToPlaylistMenu) },
          leadingIcon = { Icon(Icons.Filled.PlaylistAdd, contentDescription = null) },
          onClick = {
            menuExpanded = false
            onAddToPlaylist()
          },
        )
        DropdownMenuItem(
          text = { Text(strings.playerTools.manualLyricsMenu) },
          leadingIcon = { Icon(Icons.Filled.Lyrics, contentDescription = null) },
          onClick = {
            menuExpanded = false
            onEditLyrics()
          },
        )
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
}
