package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.remote.CatalogRegion
import com.example.data.remote.OnlineArtistUi
import com.example.data.remote.OnlineTrackUi
import com.example.data.remote.SpotifyArtistUi
import com.example.data.remote.SpotifyTrackUi
import com.example.player.LyricsParser
import com.example.ui.components.AlunSurfaceCard
import com.example.ui.components.CoverArtImage
import com.example.ui.components.bouncyTap
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens

private val SpotifyGreen = Color(0xFF1DB954)

private fun suggestionsForRegion(region: CatalogRegion): List<String> =
  when (region) {
    CatalogRegion.INDONESIA ->
      com.example.data.remote.IndonesianArtists.quickGenreAndArtistChips
    CatalogRegion.INTERNATIONAL ->
      listOf(
        "Global Hits",
        "US Pop",
        "UK Indie",
        "K-Pop",
        "J-Pop",
        "Latin Pop",
        "R&B",
        "Rock",
        "Hip-Hop",
        "Jazz",
        "Electronic",
        "Acoustic",
      )
    CatalogRegion.ALL_WORLD ->
      listOf(
        "Trending",
        "Pop Indonesia",
        "Hindia",
        "Raim Laode",
        "Enau",
        "Ari Lesmana",
        "Al Ghazali",
        "Tulus",
        "Gloria Jessica",
        "Nadhif Basalamah",
        ".Feast",
        "Bernadya",
        "Mahalini",
        "Global Hits",
        "Indie Indonesia",
        "K-Pop",
        "R&B",
        "Acoustic",
      )
  }

@Composable
fun SpotifyScreen(
  selectedRegion: CatalogRegion,
  onSelectRegion: (CatalogRegion) -> Unit,
  // Full-Length Open Catalog (3-6+ min tracks + artists)
  fullQuery: String,
  fullTracks: List<OnlineTrackUi>,
  fullArtists: List<OnlineArtistUi>,
  fullLoading: Boolean,
  fullLoadingMore: Boolean,
  fullHasMore: Boolean,
  fullError: String?,
  importingFullKey: String?,
  importedTitleArtistKeys: Set<String>,
  onFullQueryChange: (String) -> Unit,
  onSearchFull: (String) -> Unit,
  onLoadMoreFull: () -> Unit,
  onPreviewFullTrack: (OnlineTrackUi) -> Unit,
  onImportFullTrack: (OnlineTrackUi) -> Unit,
  // Spotify Full Catalog (100M+ Indonesian & Global Songs + 100M+ Artists)
  query: String,
  tracks: List<SpotifyTrackUi>,
  artists: List<SpotifyArtistUi>,
  isLoading: Boolean,
  isLoadingMore: Boolean = false,
  hasMore: Boolean = false,
  totalMatches: Int = 100_000_000,
  errorMessage: String?,
  isSignedIn: Boolean,
  userDisplayName: String?,
  isClientIdConfigured: Boolean,
  isYtMusicConnected: Boolean,
  importedSpotifyIds: Set<String>,
  importingId: String?,
  bottomPadding: Dp,
  onQueryChange: (String) -> Unit,
  onSearch: () -> Unit,
  onLoadMore: () -> Unit = {},
  onLoadSavedTracks: () -> Unit,
  onSignInClick: (customClientId: String?) -> Unit,
  onSignOutClick: () -> Unit,
  onOpenAccountMenu: () -> Unit,
  onPreviewTrack: (SpotifyTrackUi) -> Unit,
  onImportTrack: (SpotifyTrackUi) -> Unit,
) {
  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current
  val context = LocalContext.current
  val keyboard = LocalSoftwareKeyboardController.current
  var selectedSourceTab by remember { mutableIntStateOf(1) } // 0 = Full Songs, 1 = Spotify
  var showSpotifyConfigDialog by remember { mutableStateOf(false) }
  var spotifyClientIdInput by remember { mutableStateOf("") }

  val regionChips = remember(selectedRegion) { suggestionsForRegion(selectedRegion) }

  LaunchedEffect(selectedSourceTab) {
    when (selectedSourceTab) {
      0 -> if (fullTracks.isEmpty() && !fullLoading) onSearchFull(fullQuery)
      else ->
        if (tracks.isEmpty() && !isLoading) {
          if (isSignedIn) onLoadSavedTracks()
          else onSearch()
        }
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().statusBarsPadding(),
    contentPadding = PaddingValues(top = 14.dp, bottom = bottomPadding + 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings.exploreTitle,
            style = MaterialTheme.typography.displaySmall,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text =
              when (selectedSourceTab) {
                0 -> strings.exploreSubtitleFull
                else ->
                  if (isSignedIn) strings.exploreSubtitleSpotifyConnected(userDisplayName ?: "Spotify")
                  else strings.exploreSubtitleSpotifyGlobal
              },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        if (selectedSourceTab == 1 && isSignedIn) {
          IconButton(
            onClick = onSignOutClick,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("spotify_sign_out"),
          ) {
            Icon(
              imageVector = Icons.Filled.Logout,
              contentDescription = strings.accountDisconnect,
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Source Switch: Lagu Penuh vs Spotify
    item {
      val sources =
        listOf(
          strings.exploreTabFullSongs to Icons.Filled.GraphicEq,
          strings.exploreTabSpotify to Icons.Filled.CloudDownload,
        )
      SingleChoiceSegmentedButtonRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
      ) {
        sources.forEachIndexed { index, (label, icon) ->
          SegmentedButton(
            selected = selectedSourceTab == index,
            onClick = { selectedSourceTab = index },
            shape = SegmentedButtonDefaults.itemShape(index = index, count = sources.size),
            icon = { Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            modifier = Modifier.testTag("explore_source_$index"),
          )
        }
      }
    }

    // Region / Market Switch: Worldwide (All) / Indonesia / International
    item {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          val regions =
            listOf(
              CatalogRegion.ALL_WORLD to strings.regionAllWorld,
              CatalogRegion.INDONESIA to strings.regionIndonesia,
              CatalogRegion.INTERNATIONAL to strings.regionInternational,
            )
          regions.forEach { (region, label) ->
            FilterChip(
              selected = selectedRegion == region,
              onClick = { onSelectRegion(region) },
              leadingIcon = {
                Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp))
              },
              label = { Text(label, maxLines = 1) },
              modifier = Modifier.testTag("region_chip_${region.name.lowercase()}"),
            )
          }
        }
        Surface(
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = strings.catalogScaleBanner,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }
    }

    if (selectedSourceTab == 0) {
      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          regionChips.forEach { term ->
            FilterChip(
              selected = fullQuery.equals(term, ignoreCase = true),
              onClick = {
                onFullQueryChange(term)
                onSearchFull(term)
              },
              label = { Text(term) },
            )
          }
        }
      }

      item {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = fullQuery,
            onValueChange = onFullQueryChange,
            placeholder = { Text(strings.fullSearchPlaceholder) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
              if (fullQuery.isNotEmpty()) {
                IconButton(onClick = { onFullQueryChange("") }) {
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
                  onSearchFull(fullQuery)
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
            modifier = Modifier.weight(1f).testTag("full_search_input"),
          )
          FilledTonalButton(
            onClick = {
              keyboard?.hide()
              onSearchFull(fullQuery)
            },
            enabled = !fullLoading,
            modifier = Modifier.height(54.dp).testTag("full_search_button"),
          ) {
            Text(strings.searchAction)
          }
        }
      }

      if (fullLoading) {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
          }
        }
      } else if (!fullError.isNullOrBlank()) {
        item {
          AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = strings.fullLoadingErrorTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.error,
              )
              Text(
                text = fullError,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        if (fullArtists.isNotEmpty()) {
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
                items(fullArtists, key = { "full_art_${it.id}_${it.name}" }) { artist ->
                  ArtistTileCard(
                    name = artist.name,
                    subtitle = "@${artist.handle}",
                    imageUrl = artist.avatarUrl,
                    accentHex = 0xFFFA243C,
                    onClick = {
                      onFullQueryChange(artist.name)
                      onSearchFull(artist.name)
                    },
                  )
                }
              }
            }
          }
        }

        if (fullTracks.isEmpty()) {
          item {
            AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  Icons.Filled.GraphicEq,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(34.dp),
                )
                Text(text = strings.fullEmptyTitle, style = MaterialTheme.typography.titleMedium)
                Text(
                  text = strings.fullEmptyDesc,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(
                  onClick = {
                    val q = fullQuery.ifBlank { "Pop Indonesia" }
                    onQueryChange(q)
                    selectedSourceTab = 1
                    onSearch()
                  }
                ) {
                  Text(strings.exploreTabSpotify)
                }
              }
            }
          }
        } else {

        item {
          Text(
            text = "${strings.tracksHeader} (${fullTracks.size})",
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(horizontal = 20.dp),
          )
        }

        items(fullTracks, key = { it.externalKey }) { track ->
          val alreadyImported =
            importedTitleArtistKeys.contains("${track.title.lowercase()}|${track.artist.lowercase()}")
          val isImporting = importingFullKey == track.externalKey

          AlunSurfaceCard(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("full_track_${track.externalKey}"),
            onClick = { onPreviewFullTrack(track) },
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                CoverArtImage(
                  coverResName = null,
                  coverUri = track.coverUrl,
                  accentHex = 0xFFFA243C,
                  contentDescription = track.title,
                  cornerRadius = if (tokens.isClassic) 8.dp else 13.dp,
                  modifier = Modifier.size(58.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${track.artist} • ${track.genre}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${LyricsParser.formatTime(track.durationMs)} • ${strings.fullLengthBadge}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
                Surface(
                  color = MaterialTheme.colorScheme.primary,
                  shape = CircleShape,
                  modifier = Modifier.size(38.dp).bouncyTap { onPreviewFullTrack(track) },
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Filled.PlayArrow,
                      contentDescription = strings.playDesc,
                      tint = MaterialTheme.colorScheme.onPrimary,
                    )
                  }
                }
              }

              FilledTonalButton(
                onClick = { onImportFullTrack(track) },
                enabled = !isImporting && !alreadyImported,
                modifier = Modifier.fillMaxWidth().testTag("import_full_${track.externalKey}"),
              ) {
                if (isImporting) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                } else if (alreadyImported) {
                  Icon(
                    Icons.Filled.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                  )
                } else {
                  Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text =
                    when {
                      isImporting -> strings.savingFullSong
                      alreadyImported -> strings.savedInLibrary
                      else -> strings.saveFullSongToLibrary
                    },
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        if (fullHasMore) {
          item {
            Box(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
              contentAlignment = Alignment.Center,
            ) {
              FilledTonalButton(
                onClick = onLoadMoreFull,
                enabled = !fullLoadingMore,
                modifier = Modifier.fillMaxWidth().testTag("full_load_more"),
              ) {
                if (fullLoadingMore) {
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
    } else {
      // Spotify Catalog Tab (Indonesia + International 100M+ Songs & 100M+ Artists)
      item {
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          regionChips.forEach { term ->
            FilterChip(
              selected = query.equals(term, ignoreCase = true),
              onClick = {
                onQueryChange(term)
                onSearch()
              },
              label = { Text(term) },
            )
          }
        }
      }

      item {
        AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                  text =
                    if (isSignedIn) strings.spotifyCardConnectedTitle
                    else strings.spotifyCardGlobalTitle,
                  style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  text =
                    if (isSignedIn) strings.spotifyCardConnectedDesc
                    else strings.spotifyCardGlobalDesc,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Spacer(modifier = Modifier.width(10.dp))
              if (isSignedIn) {
                FilledTonalButton(
                  onClick = onLoadSavedTracks,
                  colors = ButtonDefaults.filledTonalButtonColors(containerColor = SpotifyGreen.copy(alpha = 0.2f)),
                  modifier = Modifier.testTag("spotify_load_saved"),
                ) {
                  Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(strings.spotifyLoadSavedBtn)
                }
              } else {
                Button(
                  onClick = {
                    if (isClientIdConfigured) onSignInClick(null)
                    else showSpotifyConfigDialog = true
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
                  modifier = Modifier.testTag("spotify_connect_button"),
                ) {
                  Icon(Icons.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(strings.spotifyConnectBtn)
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              OutlinedButton(
                onClick = onOpenAccountMenu,
                modifier = Modifier.weight(1f).testTag("explore_yt_music_account_button"),
              ) {
                Icon(
                  Icons.Filled.MusicNote,
                  contentDescription = null,
                  tint = Color(0xFFFF0033),
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = if (isYtMusicConnected) strings.ytConnectedLabel else strings.ytLoginLabel,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              OutlinedButton(
                onClick = {
                  val searchTarget = query.trim().ifBlank { "Pop Indonesia" }
                  context.startActivity(
                    Intent(
                      Intent.ACTION_VIEW,
                      Uri.parse("https://music.youtube.com/search?q=${Uri.encode(searchTarget)}"),
                    )
                  )
                },
              ) {
                Icon(
                  Icons.AutoMirrored.Filled.OpenInNew,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("YT Music")
              }
            }
          }
        }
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
            placeholder = { Text(strings.spotifySearchPlaceholder) },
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
                  onSearch()
                }
              ),
            shape = RoundedCornerShape(if (tokens.isClassic) 14.dp else 22.dp),
            colors =
              OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                focusedBorderColor = SpotifyGreen,
                unfocusedBorderColor = Color.Transparent,
              ),
            modifier = Modifier.weight(1f).testTag("spotify_search_input"),
          )
          FilledTonalButton(
            onClick = {
              keyboard?.hide()
              onSearch()
            },
            enabled = !isLoading,
            modifier = Modifier.height(54.dp).testTag("spotify_search_button"),
          ) {
            Text(strings.searchAction)
          }
        }
      }

      if (tracks.isNotEmpty() && !isLoading) {
        item {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val formattedTotal =
              if (totalMatches >= 1_000_000) "100.000.000+"
              else totalMatches.toString()
            Text(
              text = strings.spotifyStatsLine(tracks.size, formattedTotal),
              style = MaterialTheme.typography.labelMedium,
              color = SpotifyGreen,
            )
            OutlinedButton(
              onClick = {
                val randomPick = regionChips.random()
                onQueryChange(randomPick)
                onSearch()
              },
              modifier = Modifier.testTag("spotify_random_discover"),
            ) {
              Text(strings.shuffleGenreBtn)
            }
          }
        }
      }

      if (isLoading) {
        item {
          Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = SpotifyGreen)
          }
        }
      } else if (!errorMessage.isNullOrBlank()) {
        item {
          AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(20.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = strings.spotifyInfoErrorTitle,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.error,
              )
              Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else if (tracks.isEmpty()) {
        item {
          AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                Icons.Filled.MusicNote,
                contentDescription = null,
                tint = SpotifyGreen,
                modifier = Modifier.size(34.dp),
              )
              Text(text = strings.spotifyEmptyTitle, style = MaterialTheme.typography.titleMedium)
              Text(
                text = strings.spotifyEmptyDesc,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        if (artists.isNotEmpty()) {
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
                items(artists, key = { "sp_art_${it.id}_${it.name}" }) { artist ->
                  ArtistTileCard(
                    name = artist.name,
                    subtitle = artist.genre,
                    imageUrl = artist.imageUrl,
                    accentHex = 0xFF1DB954,
                    onClick = {
                      onQueryChange(artist.name)
                      onSearch()
                    },
                  )
                }
              }
            }
          }
        }

        items(tracks, key = { "sp_${it.id}" }) { track ->
          val isImported = importedSpotifyIds.contains(track.id)
          val isImporting = importingId == track.id
          val hasStream = !track.previewUrl.isNullOrBlank()

          AlunSurfaceCard(
            modifier =
              Modifier.fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("spotify_track_${track.id}"),
            onClick = { onPreviewTrack(track) },
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(12.dp),
              verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                CoverArtImage(
                  coverResName = null,
                  coverUri = track.coverUrl,
                  accentHex = 0xFF1DB954,
                  contentDescription = track.title,
                  cornerRadius = if (tokens.isClassic) 8.dp else 13.dp,
                  modifier = Modifier.size(58.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                  Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${track.artist} • ${track.album}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      if (hasStream) "${LyricsParser.formatTime(track.durationMs)} • ${strings.spotifyFullReadyBadge}"
                      else "${LyricsParser.formatTime(track.durationMs)} • ${strings.spotifyOpenExternalBadge}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SpotifyGreen,
                  )
                }
                Surface(
                  color = SpotifyGreen,
                  shape = CircleShape,
                  modifier = Modifier.size(38.dp).bouncyTap { onPreviewTrack(track) },
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = if (hasStream) Icons.Filled.PlayArrow else Icons.AutoMirrored.Filled.OpenInNew,
                      contentDescription = strings.playDesc,
                      tint = Color.Black,
                    )
                  }
                }
              }

              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                FilledTonalButton(
                  onClick = { onImportTrack(track) },
                  enabled = !isImporting && !isImported,
                  modifier = Modifier.weight(1f).testTag("import_spotify_${track.id}"),
                ) {
                  if (isImporting) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                  } else if (isImported) {
                    Icon(
                      Icons.Filled.CheckCircle,
                      contentDescription = null,
                      tint = SpotifyGreen,
                      modifier = Modifier.size(18.dp),
                    )
                  } else {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  }
                  Spacer(modifier = Modifier.width(6.dp))
                  Text(
                    text =
                      when {
                        isImporting -> strings.importingTrack
                        isImported -> strings.savedInLibrary
                        else -> strings.saveFullTrack
                      },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }

                if (!track.spotifyUrl.isNullOrBlank()) {
                  OutlinedButton(
                    onClick = {
                      val intent = Intent(Intent.ACTION_VIEW, Uri.parse(track.spotifyUrl))
                      context.startActivity(intent)
                    }
                  ) {
                    Icon(
                      Icons.AutoMirrored.Filled.OpenInNew,
                      contentDescription = null,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Spotify")
                  }
                }
              }
            }
          }
        }

        if (hasMore) {
          item {
            Box(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
              contentAlignment = Alignment.Center,
            ) {
              FilledTonalButton(
                onClick = onLoadMore,
                enabled = !isLoadingMore,
                colors = ButtonDefaults.filledTonalButtonColors(containerColor = SpotifyGreen.copy(alpha = 0.22f)),
                modifier = Modifier.fillMaxWidth().testTag("spotify_load_more"),
              ) {
                if (isLoadingMore) {
                  CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = SpotifyGreen)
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

  if (showSpotifyConfigDialog) {
    AlertDialog(
      onDismissRequest = { showSpotifyConfigDialog = false },
      title = { Text(strings.spotifyConfigTitle) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(
            text = strings.spotifyConfigDesc,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = spotifyClientIdInput,
            onValueChange = { spotifyClientIdInput = it },
            label = { Text(strings.spotifyClientIdLabel) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        Button(
          onClick = {
            val clean = spotifyClientIdInput.trim()
            if (clean.isNotBlank()) {
              showSpotifyConfigDialog = false
              onSignInClick(clean)
            }
          },
          enabled = spotifyClientIdInput.isNotBlank(),
        ) {
          Text(strings.spotifyContinueLogin)
        }
      },
      dismissButton = {
        TextButton(onClick = { showSpotifyConfigDialog = false }) { Text(strings.closeLabel) }
      },
    )
  }
}

@Composable
private fun ArtistTileCard(
  name: String,
  subtitle: String,
  imageUrl: String?,
  accentHex: Long,
  onClick: () -> Unit,
) {
  val initials =
    remember(name) {
      val words =
        name.trim().removePrefix(".").trim().split(Regex("\\s+")).filter { it.isNotBlank() }
      when {
        words.isEmpty() -> "AL"
        words.size == 1 -> words[0].take(2).uppercase()
        else -> "${words[0].first()}${words[1].first()}".uppercase()
      }
    }
  val huePalette =
    remember(name) {
      val presets =
        listOf(
          Color(0xFFE11D48) to Color(0xFFFB7185),
          Color(0xFF0284C7) to Color(0xFF38BDF8),
          Color(0xFF059669) to Color(0xFF34D399),
          Color(0xFF7C3AED) to Color(0xFFA78BFA),
          Color(0xFFD97706) to Color(0xFFFBBF24),
          Color(0xFFDB2777) to Color(0xFFF472B6),
        )
      val idx = kotlin.math.abs(name.hashCode()) % presets.size
      presets[idx]
    }

  Column(
    modifier =
      Modifier.width(104.dp)
        .minimumInteractiveComponentSize()
        .bouncyTap(onClick = onClick),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    if (!imageUrl.isNullOrBlank()) {
      CoverArtImage(
        coverResName = null,
        coverUri = imageUrl,
        accentHex = accentHex,
        contentDescription = name,
        cornerRadius = 46.dp,
        modifier = Modifier.size(88.dp).clip(CircleShape),
      )
    } else {
      Surface(
        color = Color.Transparent,
        shape = CircleShape,
        modifier =
          Modifier.size(88.dp)
            .clip(CircleShape),
      ) {
        Box(
          contentAlignment = Alignment.Center,
          modifier =
            Modifier.fillMaxSize()
              .clip(CircleShape),
        ) {
          androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
              brush =
                androidx.compose.ui.graphics.Brush.linearGradient(
                  colors = listOf(huePalette.first, huePalette.second)
                )
            )
          }
          Text(
            text = initials,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
          )
        }
      }
    }
    Text(
      text = name,
      style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
      color = MaterialTheme.colorScheme.onBackground,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    Text(
      text = subtitle,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurfaceVariant,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
