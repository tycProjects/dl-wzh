package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.local.SongEntity
import com.example.data.remote.CatalogRegion
import com.example.data.remote.RadioStationUi
import com.example.ui.components.AlunSurfaceCard
import com.example.ui.components.AnimatedEqualizerBars
import com.example.ui.components.CoverArtImage
import com.example.ui.components.bouncyTap
import com.example.ui.theme.LocalAlunStrings
import com.example.ui.theme.LocalAlunTokens

@Composable
fun RadioScreen(
  selectedRegion: CatalogRegion,
  stations: List<RadioStationUi>,
  isLoading: Boolean,
  errorMessage: String?,
  currentSong: SongEntity?,
  isPlaying: Boolean,
  bottomPadding: Dp,
  onSelectRegion: (CatalogRegion) -> Unit,
  onLoadStations: (Boolean) -> Unit,
  onPlayStation: (RadioStationUi) -> Unit,
  onTogglePlayPause: () -> Unit,
) {
  val strings = LocalAlunStrings.current
  val tokens = LocalAlunTokens.current

  LaunchedEffect(Unit) {
    if (stations.isEmpty()) {
      onLoadStations(false)
    }
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize().statusBarsPadding(),
    contentPadding = PaddingValues(top = 12.dp, bottom = bottomPadding),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = strings.radioTitle,
            style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text = strings.radioSubtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = { onLoadStations(true) },
          enabled = !isLoading,
          modifier = Modifier.minimumInteractiveComponentSize().testTag("radio_refresh_button"),
        ) {
          Icon(
            imageVector = Icons.Filled.Refresh,
            contentDescription = strings.radioRefreshDesc,
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        listOf(
          CatalogRegion.ALL_WORLD to strings.regionAllWorld,
          CatalogRegion.INDONESIA to strings.regionIndonesia,
          CatalogRegion.INTERNATIONAL to strings.regionInternational,
        ).forEach { (region, label) ->
          FilterChip(
            selected = selectedRegion == region,
            onClick = {
              onSelectRegion(region)
              onLoadStations(true)
            },
            label = { Text(label) },
          )
        }
      }
    }

    if (isLoading) {
      item {
        Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
      }
    } else if (!errorMessage.isNullOrBlank() && stations.isEmpty()) {
      item {
        AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Text(
              text = strings.radioTitle,
              style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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
    } else if (stations.isEmpty()) {
      item {
        AlunSurfaceCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
          Box(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = strings.radioEmptyMsg,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    } else {
      items(stations, key = { it.id + "_" + it.streamUrl }) { station ->
        val isActiveStation = currentSong?.audioUri == station.streamUrl
        AlunSurfaceCard(
          modifier =
            Modifier.fillMaxWidth()
              .padding(horizontal = 20.dp)
              .testTag("radio_station_${station.id}"),
          onClick = {
            if (isActiveStation) onTogglePlayPause()
            else onPlayStation(station)
          },
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            if (!station.artworkUrl.isNullOrBlank()) {
              CoverArtImage(
                coverResName = null,
                coverUri = station.artworkUrl,
                accentHex = 0xFFFA243C,
                contentDescription = station.name,
                cornerRadius = if (tokens.isClassic) 8.dp else 14.dp,
                modifier = Modifier.size(56.dp),
              )
            } else {
              Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(if (tokens.isClassic) 8.dp else 14.dp),
                modifier = Modifier.size(56.dp),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Filled.Sensors,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp),
                  )
                }
              }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (isActiveStation && isPlaying) {
                  AnimatedEqualizerBars(isPlaying = true, barColor = MaterialTheme.colorScheme.primary)
                }
                Text(
                  text = station.name,
                  style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                  color = if (isActiveStation) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = "${station.genre} • ${station.country}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Surface(
                  color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                  shape = RoundedCornerShape(50),
                ) {
                  Text(
                    text = strings.radioLiveBadge,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                  )
                }
                Text(
                  text = "${station.bitrateKbps} kbps",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Surface(
              color =
                if (isActiveStation) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.primaryContainer,
              shape = CircleShape,
              modifier =
                Modifier.size(40.dp).bouncyTap {
                  if (isActiveStation) onTogglePlayPause()
                  else onPlayStation(station)
                },
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector =
                    if (isActiveStation && isPlaying) Icons.Filled.Pause
                    else Icons.Filled.PlayArrow,
                  contentDescription =
                    if (isActiveStation && isPlaying) strings.pauseDesc
                    else strings.playDesc,
                  tint =
                    if (isActiveStation) Color.White
                    else MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }
        }
      }
    }
  }
}
