package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.SongEntity
import com.example.ui.components.AlunSurfaceCard
import com.example.ui.components.SongRowItem
import com.example.ui.components.bouncyTap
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
  onAddToPlaylist: (SongEntity) -> Unit,
  onDeleteSong: (SongEntity) -> Unit,
  onSearchSpotifyCatalog: (String) -> Unit = {},
) {
  val tokens = LocalAlunTokens.current
  val strings = LocalAlunStrings.current
  val moodCategories =
    remember(allSongs) {
      allSongs.groupBy { it.genre }.entries.map { (genre, list) ->
        Triple(genre, list.size, list.firstOrNull()?.accentHex ?: 0xFFFA243C)
      }
    }

  LazyColumn(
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
        shape = RoundedCornerShape(if (tokens.isClassic) 14.dp else 22.dp),
        colors =
          OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = Color.Transparent,
          ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).testTag("search_input"),
      )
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
                      .bouncyTap { onQueryChange(genre) }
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
      item {
        Text(
          text = strings.searchResultsCount(results.size),
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 20.dp),
        )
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

      if (results.isEmpty()) {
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
        items(results, key = { "search_${it.id}" }) { song ->
          SongRowItem(
            song = song,
            isCurrent = currentSong?.id == song.id,
            isPlaying = isPlaying && currentSong?.id == song.id,
            onClick = { onPlaySong(song, results) },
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
