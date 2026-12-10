package com.example.ui.screens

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.SongEntity
import com.example.data.remote.CatalogShelfUi
import com.example.data.remote.ItunesMarket
import com.example.data.remote.ItunesSearchFilter
import com.example.data.remote.OnlineArtistUi
import com.example.data.remote.OnlineCatalogRepository
import com.example.data.remote.OnlineTrackUi
import com.example.ui.components.AlunSurfaceCard
import com.example.ui.components.CoverArtImage
import com.example.ui.components.OnlineCatalogTrackRow
import com.example.ui.components.SongRowItem
import com.example.ui.components.bouncyTap
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens

@Composable
fun SearchScreen(
  query: String,
  results: List<SongEntity>,
  allSongs: List<SongEntity>,
  currentSong: SongEntity?,
  isPlaying: Boolean,
  bottomPadding: Dp,
  onQueryChange: (String) -> Unit,
  onPlaySong: (SongEntity, List<SongEntity>) -> Unit,
  onToggleFavorite: (SongEntity) -> Unit,
  onEditSong: (SongEntity) -> Unit,
  onEditLyrics: (SongEntity) -> Unit = {},
  onAddToPlaylist: (SongEntity) -> Unit,
  onDeleteSong: (SongEntity) -> Unit,
  onSearchSpotifyCatalog: (String) -> Unit = {},
  onPlayNext: (SongEntity) -> Unit = {},
  onAddToQueue: (SongEntity) -> Unit = {},
  onShareSong: (SongEntity) -> Unit = {},
  liveMarket: ItunesMarket = ItunesMarket.INDONESIA,
  liveFilter: ItunesSearchFilter = ItunesSearchFilter.ALL,
  liveTracks: List<OnlineTrackUi> = emptyList(),
  liveArtists: List<OnlineArtistUi> = emptyList(),
  liveLoading: Boolean = false,
  liveLoadingMore: Boolean = false,
  liveHasMore: Boolean = false,
  liveError: String? = null,
  homeShelves: List<CatalogShelfUi> = emptyList(),
  importingFullKey: String? = null,
  importedTitleArtistKeys: Set<String> = emptySet(),
  onSelectMarket: (ItunesMarket) -> Unit = {},
  onSelectFilter: (ItunesSearchFilter) -> Unit = {},
  onSearchSubmit: (String) -> Unit = {},
  onLoadMoreLive: () -> Unit = {},
  onPlayLiveTrack: (OnlineTrackUi, List<OnlineTrackUi>) -> Unit = { _, _ -> },
  onSaveLiveTrack: (OnlineTrackUi) -> Unit = {},
  onOpenArtist: (artistName: String, artistId: Long?, countryCode: String) -> Unit = { _, _, _ -> },
) {
  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current
  val keyboard = LocalSoftwareKeyboardController.current
  val listState = rememberLazyListState()
  val isIndo = strings.language == AppLanguage.INDONESIAN

  val cleanQ = remember(query) { query.trim().lowercase() }
  val instantShelfMatches =
    remember(cleanQ, homeShelves, liveTracks) {
      if (cleanQ.length < 2) emptyList()
      else {
        val liveKeys = liveTracks.map { "${it.title.lowercase()}|${it.artist.lowercase()}" }.toSet()
        homeShelves
          .asSequence()
          .flatMap { it.tracks.asSequence() }
          .filter { t ->
            t.title.lowercase().contains(cleanQ) ||
              t.artist.lowercase().contains(cleanQ) ||
              t.album.lowercase().contains(cleanQ) ||
              t.genre.lowercase().contains(cleanQ)
          }
          .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
          .filter { !liveKeys.contains("${it.title.lowercase()}|${it.artist.lowercase()}") }
          .take(15)
          .toList()
      }
    }
  val displayOnlineTracks =
    remember(liveTracks, instantShelfMatches) {
      (liveTracks + instantShelfMatches).distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
    }

  val moodCategories =
    remember(allSongs) {
      allSongs.groupBy { it.genre }.entries.map { (genre, list) ->
        Triple(genre, list.size, list.firstOrNull()?.accentHex ?: 0xFFFA243C)
      }
    }

  val shouldAutoLoadMore by remember(liveTracks.size, liveHasMore, liveLoadingMore, query) {
    derivedStateOf {
      val info = listState.layoutInfo
      val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
      query.isNotBlank() &&
        liveHasMore &&
        !liveLoadingMore &&
        !liveLoading &&
        liveTracks.isNotEmpty() &&
        info.totalItemsCount > 0 &&
        lastVisible >= info.totalItemsCount - 5
    }
  }
  LaunchedEffect(shouldAutoLoadMore) {
    if (shouldAutoLoadMore) onLoadMoreLive()
  }

  LazyColumn(
    state = listState,
    modifier = Modifier.fillMaxSize().statusBarsPadding(),
    contentPadding = PaddingValues(top = 14.dp, bottom = bottomPadding + 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Text(
        text = strings.navSearch,
        style = MaterialTheme.typography.displaySmall,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(horizontal = 20.dp),
      )
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = query,
          onValueChange = onQueryChange,
          placeholder = { Text(strings.searchPlaceholder) },
          leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
          trailingIcon = {
            if (query.isNotEmpty()) {
              IconButton(onClick = { onQueryChange("") }) {
                Icon(Icons.Filled.Close, contentDescription = strings.clearLabel)
              }
            }
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions =
            KeyboardActions(
              onSearch = {
                keyboard?.hide()
                onSearchSubmit(query)
              }
            ),
          shape = RoundedCornerShape(if (tokens.isClassic) 14.dp else 22.dp),
          colors =
            OutlinedTextFieldDefaults.colors(
              focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
              focusedBorderColor = MaterialTheme.colorScheme.primary,
              unfocusedBorderColor = Color.Transparent,
            ),
          modifier = Modifier.weight(1f).testTag("search_input"),
        )
        FilledTonalButton(
          onClick = {
            keyboard?.hide()
            onSearchSubmit(query)
          },
          enabled = query.isNotBlank() && !liveLoading,
          modifier = Modifier.height(54.dp).testTag("search_submit_button"),
        ) {
          Text(strings.searchAction)
        }
      }
    }

    // Country market switcher (ID, US, KR, JP, GB) + Search Attribute Filter (All, Song, Artist, Album)
    item {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ItunesMarket.entries.forEach { market ->
            FilterChip(
              selected = liveMarket == market,
              onClick = { onSelectMarket(market) },
              leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(15.dp)) },
              label = { Text(if (isIndo) market.labelId else market.labelEn, maxLines = 1) },
              modifier = Modifier.testTag("search_market_${market.code}"),
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          ItunesSearchFilter.entries.forEach { filter ->
            val label =
              when (filter) {
                ItunesSearchFilter.ALL -> strings.playerTools.searchFilterAll
                ItunesSearchFilter.SONG -> strings.playerTools.searchFilterSong
                ItunesSearchFilter.ARTIST -> strings.playerTools.searchFilterArtist
                ItunesSearchFilter.ALBUM -> strings.playerTools.searchFilterAlbum
              }
            FilterChip(
              selected = liveFilter == filter,
              onClick = { onSelectFilter(filter) },
              label = { Text(label, maxLines = 1) },
              modifier = Modifier.testTag("search_filter_${filter.name.lowercase()}"),
            )
          }
        }
      }
    }

    // Popular search suggestions strip
    item {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = strings.playerTools.popularSearchesTitle,
          style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 20.dp),
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OnlineCatalogRepository.popularSearchSuggestions.forEach { suggestion ->
            FilterChip(
              selected = query.equals(suggestion, ignoreCase = true),
              onClick = {
                onQueryChange(suggestion)
                onSearchSubmit(suggestion)
              },
              label = { Text(suggestion, maxLines = 1) },
            )
          }
        }
      }
    }

    if (query.isBlank() && moodCategories.isNotEmpty()) {
      item {
        Text(
          text = strings.exploreMoodsTitle,
          style = MaterialTheme.typography.titleLarge,
          color = MaterialTheme.colorScheme.onBackground,
          modifier = Modifier.padding(horizontal = 20.dp),
        )
      }
      item {
        Column(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          moodCategories.chunked(2).forEach { pair ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              pair.forEach { (genre, count, hex) ->
                val color = Color(hex)
                Box(
                  modifier =
                    Modifier.weight(1f)
                      .height(86.dp)
                      .clip(RoundedCornerShape(tokens.cardCornerRadius))
                      .background(
                        Brush.linearGradient(
                          listOf(color.copy(alpha = 0.9f), color.copy(alpha = 0.45f))
                        )
                      )
                      .bouncyTap {
                        onQueryChange(genre)
                        onSearchSubmit(genre)
                      }
                      .padding(14.dp),
                  contentAlignment = Alignment.BottomStart,
                ) {
                  Column {
                    Text(
                      text = genre,
                      style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                      color = Color.White,
                    )
                    Text(
                      text = strings.moodSongCount(count),
                      style = MaterialTheme.typography.labelSmall,
                      color = Color.White.copy(alpha = 0.85f),
                    )
                  }
                }
              }
              if (pair.size == 1) {
                Box(modifier = Modifier.weight(1f))
              }
            }
          }
        }
      }
    } else {
      if (results.isNotEmpty()) {
        item {
          Text(
            text = "${strings.libraryTitle}: ${strings.searchResultsCount(results.size)}",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp),
          )
        }
        items(results.take(12), key = { "search_${it.id}" }) { song ->
          SongRowItem(
            song = song,
            isCurrent = currentSong?.id == song.id,
            isPlaying = isPlaying && currentSong?.id == song.id,
            onClick = { onPlaySong(song, results) },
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

      item {
        AlunSurfaceCard(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("search_jump_spotify"),
          onClick = { onSearchSpotifyCatalog(query.ifBlank { "Pop Indonesia" }) },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = strings.jumpSpotifyTitle(query),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = Color(0xFF1DB954),
              )
              Text(
                text = strings.jumpSpotifyDesc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      if (liveArtists.isNotEmpty()) {
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = strings.artistsHeader,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onBackground,
              modifier = Modifier.padding(horizontal = 20.dp),
            )
            LazyRow(
              contentPadding = PaddingValues(horizontal = 20.dp),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              items(liveArtists, key = { "live_art_${it.id}_${it.name}" }) { artist ->
                Column(
                  modifier =
                    Modifier.width(96.dp)
                      .clip(RoundedCornerShape(12.dp))
                      .bouncyTap {
                        onOpenArtist(artist.name, artist.itunesArtistId, liveMarket.code)
                      }
                      .padding(vertical = 4.dp),
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  if (!artist.avatarUrl.isNullOrBlank()) {
                    CoverArtImage(
                      coverResName = null,
                      coverUri = artist.avatarUrl,
                      accentHex = 0xFFFA243C,
                      contentDescription = artist.name,
                      cornerRadius = 40.dp,
                      modifier = Modifier.size(76.dp).clip(CircleShape),
                    )
                  } else {
                    Surface(
                      color = MaterialTheme.colorScheme.primaryContainer,
                      shape = CircleShape,
                      modifier = Modifier.size(76.dp),
                    ) {
                      Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Person, contentDescription = artist.name, modifier = Modifier.size(30.dp))
                      }
                    }
                  }
                  Text(
                    text = artist.name,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = strings.playerTools.liveGlobalCatalogTitle(displayOnlineTracks.size),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
          )
          if (liveLoading) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          }
        }
      }

      if (liveLoading && displayOnlineTracks.isEmpty()) {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
          }
        }
      } else if (!liveError.isNullOrBlank() && displayOnlineTracks.isEmpty()) {
        item {
          AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Text(
                text = liveError,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
              )
              FilledTonalButton(
                onClick = { onSearchSubmit(query) },
                modifier = Modifier.testTag("search_retry_button"),
              ) {
                Text(strings.playerTools.retryPlaybackBtn)
              }
            }
          }
        }
      } else if (!liveLoading && displayOnlineTracks.isEmpty() && results.isEmpty()) {
        item {
          AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(
              text = strings.searchNoLocalMatch(query),
              style = MaterialTheme.typography.bodyLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(24.dp),
            )
          }
        }
      } else {
        items(displayOnlineTracks, key = { "live_${it.externalKey}" }) { track ->
          OnlineCatalogTrackRow(
            track = track,
            isCurrent =
              currentSong != null &&
                ((currentSong.spotifyId != null && currentSong.spotifyId == track.externalKey) ||
                  (currentSong.title.equals(track.title, ignoreCase = true) &&
                    currentSong.artist.equals(track.artist, ignoreCase = true))),
            isImporting = importingFullKey == track.externalKey,
            alreadyImported =
              importedTitleArtistKeys.contains("${track.title.lowercase()}|${track.artist.lowercase()}"),
            onPlay = { onPlayLiveTrack(track, displayOnlineTracks) },
            onSave = { onSaveLiveTrack(track) },
            onOpenArtist = { onOpenArtist(track.artist, track.itunesArtistId, liveMarket.code) },
            modifier = Modifier.padding(horizontal = 20.dp),
          )
        }

        if (liveHasMore) {
          item {
            FilledTonalButton(
              onClick = onLoadMoreLive,
              enabled = !liveLoadingMore,
              modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp).testTag("live_search_load_more"),
            ) {
              if (liveLoadingMore) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.loadingMoreSongs)
              } else {
                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.loadMoreSpotifySongs)
              }
            }
          }
        }
      }
    }
  }
}
