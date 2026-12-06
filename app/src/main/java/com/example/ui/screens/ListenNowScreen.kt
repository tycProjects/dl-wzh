package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.PersonOutline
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.SongEntity
import com.example.ui.components.AlunSurfaceCard
import com.example.ui.components.CoverArtImage
import com.example.ui.components.SongRowItem
import com.example.ui.components.bouncyTap
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens
import kotlin.math.absoluteValue

private const val FILTER_KEY_ALL = "__ALL__"
private const val FILTER_KEY_FAVORITES = "__FAVORITES__"

@Composable
fun ListenNowScreen(
  songs: List<SongEntity>,
  currentSong: SongEntity?,
  isPlaying: Boolean,
  isSignedIn: Boolean,
  isSpotifySignedIn: Boolean = false,
  isYtMusicConnected: Boolean = false,
  accountDisplayName: String?,
  accountPhotoUrl: String?,
  bottomPadding: androidx.compose.ui.unit.Dp,
  onPlaySong: (SongEntity, List<SongEntity>) -> Unit,
  onToggleFavorite: (SongEntity) -> Unit,
  onEditSong: (SongEntity) -> Unit,
  onAddSong: () -> Unit,
  onAddToPlaylist: (SongEntity) -> Unit,
  onDeleteSong: (SongEntity) -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAccountMenu: () -> Unit,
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

  val featuredSongs = remember(songs) { songs.take(4) }

  LazyColumn(
    modifier = Modifier.fillMaxSize().statusBarsPadding(),
    contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding + 16.dp),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    // Clean Editorial Header (Theme & Design Style moved to Settings)
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Alun",
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(50),
            ) {
              Text(
                text = "BETA",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
              )
            }
          }
          val serviceTags = buildList {
            if (isSignedIn) add(accountDisplayName ?: "Google")
            if (isSpotifySignedIn) add("Spotify")
            if (isYtMusicConnected) add("YT Music")
          }
          val accountLabel =
            if (serviceTags.isNotEmpty()) serviceTags.joinToString(" • ")
            else strings.guestShortLabel
          Text(
            text = accountLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          IconButton(
            onClick = onOpenAccountMenu,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("open_account_menu"),
          ) {
            if (isSignedIn && !accountPhotoUrl.isNullOrBlank()) {
              AsyncImage(
                model = accountPhotoUrl,
                contentDescription = strings.accountMenuContentDesc,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(28.dp).clip(CircleShape),
              )
            } else {
              Icon(
                imageVector =
                  if (isSignedIn) Icons.Filled.Person else Icons.Outlined.PersonOutline,
                contentDescription = strings.accountMenuContentDesc,
                tint =
                  if (isSignedIn) MaterialTheme.colorScheme.primary
                  else MaterialTheme.colorScheme.onBackground,
              )
            }
          }
          IconButton(
            onClick = onOpenSettings,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("open_settings"),
          ) {
            Icon(
              imageVector = Icons.Filled.Settings,
              contentDescription = strings.settingsContentDesc,
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
          Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = CircleShape,
            modifier = Modifier.size(38.dp).bouncyTap(onClick = onAddSong).testTag("home_add_song_button"),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = strings.addSongContentDesc,
                tint = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
        }
      }
    }

    // Featured Hero Carousel
    if (featuredSongs.isNotEmpty()) {
      item {
        val pagerState = rememberPagerState(pageCount = { featuredSongs.size })
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = strings.topPicksTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp),
          )
          HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 20.dp),
            pageSpacing = 14.dp,
            modifier = Modifier.fillMaxWidth(),
          ) { page ->
            val song = featuredSongs[page]
            val pageOffset =
              ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
            val scale = 1f - (pageOffset * 0.05f).coerceIn(0f, 0.08f)

            AlunSurfaceCard(
              modifier =
                Modifier.fillMaxWidth()
                  .height(216.dp)
                  .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                  },
              onClick = { onPlaySong(song, songs) },
            ) {
              Box(modifier = Modifier.fillMaxSize()) {
                CoverArtImage(
                  coverResName = song.coverResName,
                  coverUri = song.coverUri,
                  accentHex = song.accentHex,
                  contentDescription = song.title,
                  cornerRadius = tokens.cardCornerRadius,
                  modifier = Modifier.fillMaxSize(),
                )
                Box(
                  modifier =
                    Modifier.fillMaxSize()
                      .background(
                        Brush.verticalGradient(
                          colors =
                            listOf(
                              Color.Transparent,
                              Color.Black.copy(alpha = 0.28f),
                              Color.Black.copy(alpha = 0.84f),
                            )
                        )
                      )
                )
                Row(
                  modifier = Modifier.fillMaxSize().padding(18.dp),
                  verticalAlignment = Alignment.Bottom,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                      color = Color(song.accentHex).copy(alpha = 0.88f),
                      shape = RoundedCornerShape(50),
                    ) {
                      Text(
                        text = song.genre.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                      )
                    }
                    Text(
                      text = song.title,
                      style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                      color = Color.White,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${song.artist} • ${song.album}",
                      style = MaterialTheme.typography.bodyMedium,
                      color = Color.White.copy(alpha = 0.85f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                  Spacer(modifier = Modifier.width(12.dp))
                  Surface(
                    color = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = strings.playDesc,
                        tint = Color.Black,
                        modifier = Modifier.size(28.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }

    // Recent / Quick Picks Horizontal Cards
    if (songs.size > 1) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = strings.recentlyPlayedTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp),
          )
          LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            items(songs.sortedByDescending { it.playCount }.take(6), key = { "recent_${it.id}" }) { song ->
              Column(
                modifier =
                  Modifier.width(134.dp)
                    .bouncyTap { onPlaySong(song, songs) }
                    .testTag("recent_card_${song.id}"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                CoverArtImage(
                  coverResName = song.coverResName,
                  coverUri = song.coverUri,
                  accentHex = song.accentHex,
                  contentDescription = song.title,
                  cornerRadius = if (tokens.isClassic) 12.dp else 18.dp,
                  modifier = Modifier.size(134.dp),
                )
                Text(
                  text = song.title,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onBackground,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = song.artist,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }
      }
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
        style = MaterialTheme.typography.titleLarge,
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
            onAddToPlaylist = { onAddToPlaylist(song) },
            onDelete = { onDeleteSong(song) },
            modifier = Modifier.padding(horizontal = 10.dp),
          )
        }
      }
    }
  }
}
