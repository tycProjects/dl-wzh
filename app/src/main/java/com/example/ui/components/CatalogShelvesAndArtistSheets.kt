package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SongEntity
import com.example.data.remote.ArtistDetailUi
import com.example.data.remote.CatalogShelfUi
import com.example.data.remote.OnlineTrackUi
import com.example.player.AudioSourcePolicy
import com.example.player.LyricsParser
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens

@Composable
fun CatalogShelvesSection(
  shelves: List<CatalogShelfUi>,
  isLoading: Boolean,
  errorMessage: String?,
  currentSong: SongEntity?,
  onRefresh: () -> Unit,
  onOpenShelf: (CatalogShelfUi) -> Unit,
  onPlayTrack: (OnlineTrackUi, List<OnlineTrackUi>) -> Unit,
  onOpenArtist: (artistName: String, artistId: Long?, countryCode: String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(18.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = strings.playerTools.catalogShelvesHeader,
          style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
          color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
          text = strings.playerTools.catalogShelvesSubtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(
        onClick = onRefresh,
        enabled = !isLoading,
        modifier = Modifier.minimumInteractiveComponentSize().testTag("refresh_shelves_btn"),
      ) {
        Icon(
          imageVector = Icons.Filled.Refresh,
          contentDescription = strings.playerTools.radioRefreshDesc,
          tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    if (isLoading && shelves.isEmpty()) {
      AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.4.dp)
          Text(
            text = strings.playerTools.loadingShelvesLabel,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    } else if (shelves.isEmpty() && !errorMessage.isNullOrBlank()) {
      AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(16.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = onRefresh) {
            Text(strings.playerTools.retryPlaybackBtn)
          }
        }
      }
    } else {
      shelves.forEach { shelf ->
        Column(
          modifier = Modifier.fillMaxWidth().testTag("catalog_shelf_${shelf.id}"),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Text(
                  text = shelf.title,
                  style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                  color = MaterialTheme.colorScheme.onBackground,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Surface(
                  color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                  shape = RoundedCornerShape(6.dp),
                ) {
                  Text(
                    text = shelf.countryCode.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
              Text(
                text = "${shelf.subtitle} • ${shelf.tracks.size} lagu",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            TextButton(
              onClick = { onOpenShelf(shelf) },
              modifier = Modifier.minimumInteractiveComponentSize().testTag("see_all_${shelf.id}"),
            ) {
              Text(
                text = strings.playerTools.seeAllBtn,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
              )
              Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
            }
          }

          LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            items(shelf.tracks, key = { "shelf_${shelf.id}_${it.externalKey}" }) { track ->
              val isCurrent =
                currentSong != null &&
                  ((currentSong.spotifyId != null && currentSong.spotifyId == track.externalKey) ||
                    (currentSong.title.equals(track.title, ignoreCase = true) &&
                      currentSong.artist.equals(track.artist, ignoreCase = true)))
              val radius = if (tokens.isClassic) 10.dp else 16.dp
              val preferred = AudioSourcePolicy.selectPreferredAudioUrl(track.fullAudioUrl, track.previewUrl)
              val isPreview =
                !track.isFullLength ||
                  AudioSourcePolicy.isThirtySecondPreview(
                    audioUri = preferred,
                    durationMs = track.durationMs,
                    genre = track.genre,
                  )

              Column(
                modifier =
                  Modifier.width(148.dp)
                    .clip(RoundedCornerShape(radius))
                    .bouncyTap(scaleDown = 0.97f) { onPlayTrack(track, shelf.tracks) }
                    .padding(bottom = 4.dp)
                    .testTag("shelf_card_${shelf.id}_${track.externalKey}"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(modifier = Modifier.size(148.dp)) {
                  CoverArtImage(
                    coverResName = null,
                    coverUri = track.coverUrl,
                    accentHex = 0xFFFA243C,
                    contentDescription = track.title,
                    cornerRadius = radius,
                    modifier =
                      Modifier.fillMaxSize()
                        .border(
                          width = if (isCurrent) 2.dp else 0.7.dp,
                          color =
                            if (isCurrent) MaterialTheme.colorScheme.primary
                            else Color.White.copy(alpha = 0.14f),
                          shape = RoundedCornerShape(radius),
                        ),
                  )
                  Surface(
                    color =
                      if (isCurrent) MaterialTheme.colorScheme.primary
                      else Color.Black.copy(alpha = 0.65f),
                    shape = CircleShape,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp).size(30.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = strings.playDesc,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp),
                      )
                    }
                  }
                  if (isPreview) {
                    Surface(
                      color = Color.Black.copy(alpha = 0.70f),
                      shape = RoundedCornerShape(6.dp),
                      modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
                    ) {
                      Text(
                        text = strings.playerTools.preview30sBadge,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                      )
                    }
                  }
                }
                Text(
                  text = track.title,
                  style =
                    MaterialTheme.typography.titleSmall.copy(
                      fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
                    ),
                  color =
                    if (isCurrent) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onBackground,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = track.artist,
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.90f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier =
                    Modifier.clip(RoundedCornerShape(6.dp))
                      .clickable {
                        onOpenArtist(track.artist, track.itunesArtistId, shelf.countryCode)
                      }
                      .padding(vertical = 2.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShelfDetailSheet(
  shelf: CatalogShelfUi,
  currentSong: SongEntity?,
  importingFullKey: String?,
  importedTitleArtistKeys: Set<String>,
  onPlayTrack: (OnlineTrackUi, List<OnlineTrackUi>) -> Unit,
  onShuffleShelf: (List<OnlineTrackUi>) -> Unit,
  onSaveTrack: (OnlineTrackUi) -> Unit,
  onLoadMore: () -> Unit,
  onOpenArtist: (artistName: String, artistId: Long?, countryCode: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAlunStrings.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val listState = rememberLazyListState()

  val shouldLoadMore by remember(shelf.tracks.size, shelf.hasMore, shelf.isLoadingMore) {
    derivedStateOf {
      val info = listState.layoutInfo
      val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
      shelf.hasMore && !shelf.isLoadingMore && info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 5
    }
  }
  LaunchedEffect(shouldLoadMore) {
    if (shouldLoadMore) onLoadMore()
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.fillMaxHeight(0.94f),
  ) {
    Column(
      modifier = Modifier.fillMaxSize().padding(bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = shelf.title,
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = RoundedCornerShape(6.dp),
            ) {
              Text(
                text = shelf.countryCode.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
              )
            }
          }
          Text(
            text = "${shelf.subtitle} • ${shelf.tracks.size} lagu",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
          Icon(Icons.Filled.Close, contentDescription = strings.closeLabel)
        }
      }

      if (shelf.tracks.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Button(
            onClick = { onPlayTrack(shelf.tracks.first(), shelf.tracks) },
            modifier = Modifier.weight(1f).testTag("shelf_play_all"),
          ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.playerTools.playAllBtn)
          }
          FilledTonalButton(
            onClick = { onShuffleShelf(shelf.tracks) },
            modifier = Modifier.weight(1f).testTag("shelf_shuffle_all"),
          ) {
            Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.playerTools.shuffleBtn)
          }
        }
      }

      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(shelf.tracks, key = { "shelf_detail_${it.externalKey}" }) { track ->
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
            onPlay = { onPlayTrack(track, shelf.tracks) },
            onSave = { onSaveTrack(track) },
            onOpenArtist = { onOpenArtist(track.artist, track.itunesArtistId, shelf.countryCode) },
          )
        }

        if (shelf.hasMore) {
          item {
            FilledTonalButton(
              onClick = onLoadMore,
              enabled = !shelf.isLoadingMore,
              modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp).testTag("shelf_load_more"),
            ) {
              if (shelf.isLoadingMore) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.loadingFullSongs)
              } else {
                Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.loadMoreFullSongs)
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistDetailSheet(
  detail: ArtistDetailUi,
  currentSong: SongEntity?,
  importingFullKey: String?,
  importedTitleArtistKeys: Set<String>,
  onPlayTrack: (OnlineTrackUi, List<OnlineTrackUi>) -> Unit,
  onShuffleArtist: (List<OnlineTrackUi>) -> Unit,
  onSaveTrack: (OnlineTrackUi) -> Unit,
  onSelectRelatedArtist: (artistName: String, artistId: Long?) -> Unit,
  onSearchAlbum: (albumTitle: String, artistName: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val strings = LocalAlunStrings.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    modifier = Modifier.fillMaxHeight(0.94f),
  ) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          if (!detail.avatarUrl.isNullOrBlank()) {
            CoverArtImage(
              coverResName = null,
              coverUri = detail.avatarUrl,
              accentHex = 0xFFFA243C,
              contentDescription = detail.artistName,
              cornerRadius = 52.dp,
              modifier = Modifier.size(88.dp),
            )
          } else {
            Surface(
              color = MaterialTheme.colorScheme.primaryContainer,
              shape = CircleShape,
              modifier = Modifier.size(88.dp),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Filled.Person,
                  contentDescription = detail.artistName,
                  tint = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.size(40.dp),
                )
              }
            }
          }

          Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = detail.artistName,
              style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${detail.genre} • ${detail.popularTracks.size} lagu • ${detail.albums.size} album",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
            Icon(Icons.Filled.Close, contentDescription = strings.closeLabel)
          }
        }
      }

      if (detail.popularTracks.isNotEmpty()) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Button(
              onClick = { onPlayTrack(detail.popularTracks.first(), detail.popularTracks) },
              modifier = Modifier.weight(1f).testTag("artist_play_all"),
            ) {
              Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(strings.playerTools.playAllBtn)
            }
            OutlinedButton(
              onClick = { onShuffleArtist(detail.popularTracks) },
              modifier = Modifier.weight(1f).testTag("artist_shuffle"),
            ) {
              Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(strings.playerTools.shuffleBtn)
            }
          }
        }
      }

      if (detail.isLoading) {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
          }
        }
      } else if (!detail.errorMessage.isNullOrBlank() && detail.popularTracks.isEmpty()) {
        item {
          AlunSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = detail.errorMessage,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.error,
              modifier = Modifier.padding(16.dp),
            )
          }
        }
      } else {
        if (detail.albums.isNotEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                text = strings.playerTools.artistAlbumsTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(detail.albums, key = { "art_alb_${it.id}_${it.title}" }) { album ->
                  Column(
                    modifier =
                      Modifier.width(132.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .bouncyTap(scaleDown = 0.96f) {
                          onSearchAlbum(album.title, detail.artistName)
                        },
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Box(modifier = Modifier.size(132.dp)) {
                      if (!album.coverUrl.isNullOrBlank()) {
                        CoverArtImage(
                          coverResName = null,
                          coverUri = album.coverUrl,
                          accentHex = 0xFFFA243C,
                          contentDescription = album.title,
                          cornerRadius = 14.dp,
                          modifier = Modifier.fillMaxSize(),
                        )
                      } else {
                        Surface(
                          color = MaterialTheme.colorScheme.surfaceVariant,
                          shape = RoundedCornerShape(14.dp),
                          modifier = Modifier.fillMaxSize(),
                        ) {
                          Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Album, contentDescription = null, modifier = Modifier.size(36.dp))
                          }
                        }
                      }
                    }
                    Text(
                      text = album.title,
                      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text =
                        if (album.trackCount > 0) "${album.releaseYear} • ${album.trackCount} lagu"
                        else album.releaseYear,
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                      maxLines = 1,
                    )
                  }
                }
              }
            }
          }
        }

        if (detail.popularTracks.isNotEmpty()) {
          item {
            Text(
              text = "${strings.playerTools.artistPopularSongsTitle} (${detail.popularTracks.size})",
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          items(detail.popularTracks, key = { "art_song_${it.externalKey}" }) { track ->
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
              onPlay = { onPlayTrack(track, detail.popularTracks) },
              onSave = { onSaveTrack(track) },
              onOpenArtist = null,
            )
          }
        }

        if (detail.relatedArtists.isNotEmpty()) {
          item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Text(
                text = strings.playerTools.artistRelatedTitle,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
              )
              LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(detail.relatedArtists, key = { "rel_${it.id}_${it.name}" }) { related ->
                  AlunSurfaceCard(
                    modifier = Modifier.width(134.dp),
                    onClick = { onSelectRelatedArtist(related.name, related.itunesArtistId) },
                  ) {
                    Column(
                      modifier = Modifier.fillMaxWidth().padding(12.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      if (!related.avatarUrl.isNullOrBlank()) {
                        CoverArtImage(
                          coverResName = null,
                          coverUri = related.avatarUrl,
                          accentHex = 0xFFFA243C,
                          contentDescription = related.name,
                          cornerRadius = 32.dp,
                          modifier = Modifier.size(64.dp),
                        )
                      } else {
                        Surface(
                          color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                          shape = CircleShape,
                          modifier = Modifier.size(64.dp),
                        ) {
                          Box(contentAlignment = Alignment.Center) {
                            Icon(
                              imageVector = Icons.Filled.Person,
                              contentDescription = related.name,
                              tint = MaterialTheme.colorScheme.primary,
                              modifier = Modifier.size(28.dp),
                            )
                          }
                        }
                      }
                      Text(
                        text = related.name,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = related.handle,
                        style = MaterialTheme.typography.labelSmall,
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
        }
      }
    }
  }
}

@Composable
fun OnlineCatalogTrackRow(
  track: OnlineTrackUi,
  isCurrent: Boolean,
  isImporting: Boolean,
  alreadyImported: Boolean,
  onPlay: () -> Unit,
  onSave: () -> Unit,
  onOpenArtist: (() -> Unit)?,
  modifier: Modifier = Modifier,
) {
  val strings = LocalAlunStrings.current
  val tokens = LocalAlunTokens.current
  val preferredAudio = AudioSourcePolicy.selectPreferredAudioUrl(track.fullAudioUrl, track.previewUrl)
  val isPreview =
    !track.isFullLength ||
      AudioSourcePolicy.isThirtySecondPreview(
        audioUri = preferredAudio,
        durationMs = track.durationMs,
        genre = track.genre,
      )
  val effectiveDur =
    AudioSourcePolicy.resolveEffectiveDurationMs(
      audioUri = preferredAudio,
      catalogDurationMs = track.durationMs,
      isExplicitPreview = isPreview,
    )

  AlunSurfaceCard(
    modifier = modifier.fillMaxWidth(),
    onClick = onPlay,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      CoverArtImage(
        coverResName = null,
        coverUri = track.coverUrl,
        accentHex = 0xFFFA243C,
        contentDescription = track.title,
        cornerRadius = if (tokens.isClassic) 8.dp else 12.dp,
        modifier = Modifier.size(56.dp),
      )

      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = track.title,
          style =
            MaterialTheme.typography.titleSmall.copy(
              fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold
            ),
          color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${track.artist} • ${track.album}",
          style = MaterialTheme.typography.bodySmall,
          color =
            if (onOpenArtist != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.90f)
            else MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier =
            if (onOpenArtist != null) {
              Modifier.clip(RoundedCornerShape(4.dp)).clickable(onClick = onOpenArtist)
            } else {
              Modifier
            },
        )
        Text(
          text =
            if (isPreview) "${LyricsParser.formatTime(effectiveDur)} • ${strings.playerTools.preview30sBadge}"
            else "${LyricsParser.formatTime(effectiveDur)} • ${strings.fullLengthBadge}",
          style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
          color =
            if (isPreview) MaterialTheme.colorScheme.tertiary
            else Color(0xFF1DB954),
        )
      }

      IconButton(
        onClick = onSave,
        enabled = !isImporting && !alreadyImported,
        modifier = Modifier.minimumInteractiveComponentSize(),
      ) {
        when {
          isImporting -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
          alreadyImported ->
            Icon(
              imageVector = Icons.Filled.CheckCircle,
              contentDescription = strings.savedInLibrary,
              tint = MaterialTheme.colorScheme.primary,
            )
          else ->
            Icon(
              imageVector = Icons.Filled.Add,
              contentDescription = strings.saveFullTrack,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
      }

      Surface(
        color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
        shape = CircleShape,
        modifier = Modifier.size(36.dp).bouncyTap { onPlay() },
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Filled.PlayArrow,
            contentDescription = strings.playDesc,
            tint =
              if (isCurrent) MaterialTheme.colorScheme.onPrimary
              else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(20.dp),
          )
        }
      }
    }
  }
}
