package com.example.data.remote

import android.content.Context
import android.net.Uri
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

class OnlineCatalogRepository(private val appContext: Context? = null) {
  private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

  private val okHttp =
    OkHttpClient.Builder()
      .connectTimeout(12, TimeUnit.SECONDS)
      .readTimeout(15, TimeUnit.SECONDS)
      .retryOnConnectionFailure(true)
      .addInterceptor { chain ->
        val req =
          chain
            .request()
            .newBuilder()
            .header("Accept", "application/json")
            .header("User-Agent", "AlunMusic/1.0 (Android)")
            .build()
        chain.proceed(req)
      }
      .build()

  private val audiusApi: AudiusCatalogApi =
    Retrofit.Builder()
      .baseUrl("https://api.audius.co/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(AudiusCatalogApi::class.java)

  private val lrcLibApi: LrcLibApi =
    Retrofit.Builder()
      .baseUrl("https://lrclib.net/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(LrcLibApi::class.java)

  @Volatile private var cachedAudiusHost: String? = null

  private val blockedNonVocalTerms =
    listOf(
      "karaoke",
      "instrumental",
      "8-bit",
      "lullaby",
      "tribute",
      "ringtone",
      "backing track",
      "piano version",
      "music box",
      "minus one",
    )

  private fun isLikelyVocalTrack(query: String, title: String, artist: String, album: String): Boolean {
    val qLower = query.lowercase()
    val combined = "${title.lowercase()} ${artist.lowercase()} ${album.lowercase()}"
    return blockedNonVocalTerms.none { bad -> !qLower.contains(bad) && combined.contains(bad) }
  }

  private suspend fun resolveAudiusHost(): String {
    cachedAudiusHost?.let { return it }
    return try {
      val nodes = audiusApi.getDiscoveryNodes().data
      val picked =
        nodes.firstOrNull { it.startsWith("https://") }?.trimEnd('/')
          ?: "https://discoveryprovider.audius.co"
      cachedAudiusHost = picked
      picked
    } catch (_: Exception) {
      "https://discoveryprovider.audius.co"
    }
  }

  private fun mapAudiusTracks(
    host: String,
    cleanQuery: String,
    dtos: List<AudiusTrackDto>,
  ): List<OnlineTrackUi> =
    dtos.mapNotNull { dto ->
      val id = dto.id.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      val title = dto.title?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      val artist = dto.user?.name?.takeIf { it.isNotBlank() } ?: "Artis Indie"
      val durationSec = dto.durationSeconds ?: 0
      if (dto.isStreamable == false || durationSec < 60) return@mapNotNull null
      if (!isLikelyVocalTrack(cleanQuery, title, artist, "")) return@mapNotNull null
      val rawCover = dto.artwork?.large ?: dto.artwork?.medium ?: dto.artwork?.small
      val safeCover = rawCover?.takeIf { CloudNetworkGuard.isSafeHttpUrl(it) }
      val streamUrl = "$host/v1/tracks/$id/stream?app_name=AlunMusic"
      if (!CloudNetworkGuard.isSafeHttpUrl(streamUrl)) return@mapNotNull null
      OnlineTrackUi(
        externalKey = "audius:$id",
        title = title,
        artist = artist,
        album = dto.genre?.takeIf { it.isNotBlank() } ?: "Single Penuh",
        genre = dto.genre?.takeIf { it.isNotBlank() } ?: "Lagu Penuh",
        durationMs = durationSec * 1000L,
        coverUrl = safeCover,
        previewUrl = streamUrl,
        sourceLabel = "Lagu Penuh",
        isFullLength = true,
      )
    }

  private fun mapAudiusArtists(dtos: List<AudiusUserDto>): List<OnlineArtistUi> =
    dtos.mapNotNull { dto ->
      val id = dto.id?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      val name = dto.name?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      val rawAvatar = dto.profilePicture?.large ?: dto.profilePicture?.medium ?: dto.profilePicture?.small
      OnlineArtistUi(
        id = id,
        name = name,
        handle = dto.handle?.takeIf { it.isNotBlank() } ?: name.lowercase().replace(" ", ""),
        followerCount = dto.followerCount ?: 0,
        trackCount = dto.trackCount ?: 0,
        avatarUrl = rawAvatar?.takeIf { CloudNetworkGuard.isSafeHttpUrl(it) },
      )
    }

  suspend fun searchFullLengthTracks(
    query: String,
    offset: Int = 0,
    limit: Int = 50,
  ): Result<List<OnlineTrackUi>> =
    searchFullLengthTracksPaged(query = query, region = CatalogRegion.ALL_WORLD, offset = offset, limit = limit)
      .map { it.tracks }

  suspend fun searchFullLengthTracksPaged(
    query: String,
    region: CatalogRegion = CatalogRegion.ALL_WORLD,
    offset: Int = 0,
    limit: Int = 50,
  ): Result<OnlinePagedResult> =
    withContext(Dispatchers.IO) {
      CloudNetworkGuard.safeRestCall(context = appContext) {
        val host = resolveAudiusHost()
        val rawClean = query.trim()
        val clean = IndonesianArtists.normalizeSearchTerm(rawClean)
        val isGenericDiscovery =
          clean.isBlank() ||
            clean.equals("Trending", ignoreCase = true) ||
            clean.equals("Viral 2025", ignoreCase = true) ||
            clean.equals("Global Hits", ignoreCase = true) ||
            clean.equals("Pop Indonesia", ignoreCase = true) ||
            clean.equals("Indie Indonesia", ignoreCase = true)

        val effectiveQueries: List<String> =
          when {
            clean.isBlank() ||
              clean.equals("Trending", ignoreCase = true) ||
              clean.equals("Viral 2025", ignoreCase = true) ||
              clean.equals("Global Hits", ignoreCase = true) ->
              when (region) {
                CatalogRegion.INDONESIA -> listOf("Indonesia", "Pop Indonesia", "Indie Indonesia", "Dangdut")
                CatalogRegion.INTERNATIONAL -> listOf("Trending", "Pop", "R&B")
                CatalogRegion.ALL_WORLD -> listOf("Trending", "Indonesia", "Pop")
              }
            region == CatalogRegion.INDONESIA && !clean.contains("indonesia", ignoreCase = true) ->
              listOf(clean, "$clean Indonesia")
            else -> listOf(clean)
          }

        coroutineScope {
          val trackCalls =
            effectiveQueries.map { q ->
              async {
                runCatching {
                  if (q.equals("Trending", ignoreCase = true)) {
                    audiusApi.trendingTracks("$host/v1/tracks/trending?limit=$limit&offset=$offset&app_name=AlunMusic")
                      .data
                  } else {
                    audiusApi.searchTracks(
                      "$host/v1/tracks/search?query=${Uri.encode(q)}&limit=$limit&offset=$offset&app_name=AlunMusic"
                    ).data
                  }
                }.getOrDefault(emptyList())
              }
            }

          val artistQuery =
            when {
              clean.isNotBlank() && !clean.equals("Trending", ignoreCase = true) -> clean
              region == CatalogRegion.INDONESIA -> "Indonesia"
              else -> "Pop"
            }
          val artistCall =
            async {
              if (offset == 0) {
                runCatching {
                  audiusApi.searchUsers(
                    "$host/v1/users/search?query=${Uri.encode(artistQuery)}&limit=20&app_name=AlunMusic"
                  ).data
                }.getOrDefault(emptyList())
              } else {
                emptyList()
              }
            }

          val allRawDtos = trackCalls.awaitAll().flatten()
          var mappedTracks =
            mapAudiusTracks(host, clean, allRawDtos)
              .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }

          if (mappedTracks.isEmpty() && offset == 0 && isGenericDiscovery) {
            val fallback =
              audiusApi.trendingTracks(
                "$host/v1/tracks/trending?limit=$limit&offset=0&app_name=AlunMusic"
              )
            mappedTracks = mapAudiusTracks(host, "", fallback.data)
          }

          val apiArtists = mapAudiusArtists(artistCall.await())
          val derivedTrackArtists =
            allRawDtos
              .mapNotNull { it.user }
              .distinctBy { it.name?.lowercase() }
              .mapIndexedNotNull { idx, u ->
                val n = u.name?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                OnlineArtistUi(
                  id = u.id?.takeIf { it.isNotBlank() } ?: "artist_${n.hashCode()}_$idx",
                  name = n,
                  handle = u.handle ?: n.lowercase().replace(" ", ""),
                  followerCount = u.followerCount ?: 0,
                  trackCount = u.trackCount ?: 1,
                  avatarUrl = u.profilePicture?.large ?: u.profilePicture?.medium ?: u.profilePicture?.small,
                )
              }

          val regionalIndonesianArtists = IndonesianArtists.matchingOnlineArtists(clean, region)
          val combinedArtists =
            (regionalIndonesianArtists + apiArtists + derivedTrackArtists)
              .distinctBy { it.name.lowercase().removePrefix(".") }
              .take(40)

          OnlinePagedResult(
            tracks = mappedTracks,
            artists = combinedArtists,
            hasMore = allRawDtos.size >= limit / 2 && mappedTracks.isNotEmpty(),
            nextOffset = offset + (allRawDtos.size / effectiveQueries.size.coerceAtLeast(1)).coerceAtLeast(1),
          )
        }
      }.onFailure { err ->
        if (err is CancellationException) throw err
        cachedAudiusHost = null
      }
    }

  private suspend fun searchLrcLibCatalog(
    cleanQuery: String,
    region: CatalogRegion,
  ): List<SpotifyTrackUi> = coroutineScope {
    val queries =
      when {
        cleanQuery.isBlank() ||
          cleanQuery.equals("Pop Indonesia", ignoreCase = true) ||
          cleanQuery.equals("Trending", ignoreCase = true) ||
          cleanQuery.equals("Pop", ignoreCase = true) ->
          when (region) {
            CatalogRegion.INDONESIA ->
              listOf("Hindia", "Raim Laode", "Enau", "Ari Lesmana", "Al Ghazali", "Tulus", "Gloria Jessica", "Nadhif Basalamah", "Feast")
            CatalogRegion.ALL_WORLD ->
              listOf("Hindia", "Raim Laode", "Tulus", "Nadhif Basalamah", "Feast")
            CatalogRegion.INTERNATIONAL ->
              listOf("The Weeknd", "Taylor Swift", "Bruno Mars")
          }
        cleanQuery.equals("Indie Indonesia", ignoreCase = true) ->
          listOf("Hindia", "Feast", "Enau", "Ari Lesmana", "Fourtwnty", "Nadin Amizah")
        else -> listOf(cleanQuery)
      }

    val rawItems =
      queries
        .map { q ->
          async {
            runCatching { lrcLibApi.searchLyrics(q) }.getOrDefault(emptyList())
          }
        }
        .awaitAll()
        .flatten()

    rawItems
      .asSequence()
      .filter { item ->
        val title = item.trackName?.trim().orEmpty()
        val artist = item.artistName?.trim().orEmpty()
        val durSec = item.durationSeconds ?: 0.0
        title.isNotBlank() &&
          artist.isNotBlank() &&
          item.instrumental != true &&
          durSec >= 60.0 &&
          isLikelyVocalTrack(cleanQuery, title, artist, item.albumName.orEmpty())
      }
      .distinctBy { "${it.trackName?.lowercase()?.trim()}|${it.artistName?.lowercase()?.trim()}" }
      .take(40)
      .map { item ->
        val title = item.trackName!!.trim()
        val artist = item.artistName!!.trim()
        val album = item.albumName?.takeIf { it.isNotBlank() } ?: "Single Penuh"
        val durationMs = ((item.durationSeconds ?: 200.0) * 1000.0).toLong()
        val lyrics =
          item.syncedLyrics?.takeIf { it.isNotBlank() }
            ?: item.plainLyrics?.takeIf { it.isNotBlank() }
        val encodedQuery = Uri.encode("$title $artist")
        SpotifyTrackUi(
          id = "lrclib:${item.id}",
          title = title,
          artist = artist,
          album = album,
          durationMs = durationMs,
          coverUrl = null,
          previewUrl = null,
          spotifyUrl = "https://open.spotify.com/search/$encodedQuery",
          lyrics = lyrics,
        )
      }
      .toList()
  }

  suspend fun searchAsSpotifyTracksPaged(
    query: String,
    region: CatalogRegion = CatalogRegion.ALL_WORLD,
    offset: Int = 0,
  ): Result<SpotifyPagedResult> =
    withContext(Dispatchers.IO) {
      CloudNetworkGuard.safeRestCall(context = appContext) {
        val clean = IndonesianArtists.normalizeSearchTerm(query)
        coroutineScope {
          val audiusDeferred = async {
            searchFullLengthTracksPaged(query = clean, region = region, offset = offset, limit = 50)
          }
          val lrcCatalogDeferred = async {
            if (offset == 0) searchLrcLibCatalog(cleanQuery = clean, region = region)
            else emptyList()
          }

          val audiusResult = audiusDeferred.await()
          val audiusPage = audiusResult.getOrNull()
          val lrcTracksRaw = lrcCatalogDeferred.await()
          if (audiusPage == null && lrcTracksRaw.isEmpty()) {
            audiusResult.getOrThrow()
          }

          val audiusMapped =
            audiusPage?.tracks.orEmpty().map { item ->
              val encodedQuery = Uri.encode("${item.title} ${item.artist}")
              SpotifyTrackUi(
                id = item.externalKey,
                title = item.title,
                artist = item.artist,
                album = item.album,
                durationMs = item.durationMs,
                coverUrl = item.coverUrl,
                previewUrl = item.previewUrl,
                spotifyUrl = "https://open.spotify.com/search/$encodedQuery",
              )
            }

          val audiusKeys =
            audiusMapped.map { "${it.title.lowercase().trim()}|${it.artist.lowercase().trim()}" }.toSet()

          val uniqueLrcTracks =
            lrcTracksRaw.filter { track ->
              val key = "${track.title.lowercase().trim()}|${track.artist.lowercase().trim()}"
              !audiusKeys.contains(key)
            }

          // Resolve playable full-length Audius streams for top LRCLIB tracks when available
          val limiter = Semaphore(4)
          val resolvedLrcTracks =
            uniqueLrcTracks
              .mapIndexed { idx, track ->
                async {
                  if (idx < 8) {
                    limiter.withPermit {
                      val match = resolveFullLengthTrack(track.title, track.artist)
                      if (match?.previewUrl != null && match.durationMs >= 60_000L) {
                        track.copy(
                          previewUrl = match.previewUrl,
                          durationMs = maxOf(track.durationMs, match.durationMs),
                          coverUrl = track.coverUrl ?: match.coverUrl,
                        )
                      } else {
                        track
                      }
                    }
                  } else {
                    track
                  }
                }
              }
              .awaitAll()

          val mergedTracks =
            (resolvedLrcTracks.filter { !it.previewUrl.isNullOrBlank() } +
              audiusMapped +
              resolvedLrcTracks.filter { it.previewUrl.isNullOrBlank() })
              .distinctBy { "${it.title.lowercase().trim()}|${it.artist.lowercase().trim()}" }

          val apiArtists =
            audiusPage?.artists.orEmpty().map { art ->
              SpotifyArtistUi(
                id = art.id,
                name = art.name,
                genre = if (region == CatalogRegion.INDONESIA) "Indonesia" else "Global",
                followersCount = art.followerCount,
                imageUrl = art.avatarUrl,
                spotifyUrl = "https://open.spotify.com/search/${Uri.encode(art.name)}",
              )
            }
          val curatedIdArtists = IndonesianArtists.matchingSpotifyArtists(clean, region)
          val mergedArtists =
            (curatedIdArtists + apiArtists)
              .distinctBy { it.name.lowercase().removePrefix(".") }
              .take(40)

          SpotifyPagedResult(
            tracks = mergedTracks,
            artists = mergedArtists,
            totalMatches = 100_000_000,
            totalArtistMatches = 100_000_000,
            hasMore = audiusPage?.hasMore == true,
            nextOffset = audiusPage?.nextOffset ?: (offset + 25),
          )
        }
      }
    }

  suspend fun resolveFullLengthTrack(title: String, artist: String): OnlineTrackUi? =
    withContext(Dispatchers.IO) {
      val cleanArtist = artist.substringBefore(",").substringBefore("&").trim()
      val fullCandidates =
        searchFullLengthTracks("$title $cleanArtist", offset = 0, limit = 15)
          .getOrNull()
          .orEmpty()
      val bestFull = pickBestFullMatch(fullCandidates, title, cleanArtist)
      if (bestFull != null) return@withContext bestFull

      val titleCandidates =
        searchFullLengthTracks(title, offset = 0, limit = 15)
          .getOrNull()
          .orEmpty()
      pickBestFullMatch(titleCandidates, title, cleanArtist)
    }

  suspend fun ensurePlayableSpotifyTracks(tracks: List<SpotifyTrackUi>): List<SpotifyTrackUi> =
    withContext(Dispatchers.IO) {
      val limiter = Semaphore(4)
      coroutineScope {
        tracks
          .map { track ->
            async {
              limiter.withPermit {
                val resolved = resolveFullLengthTrack(track.title, track.artist)
                if (resolved?.previewUrl != null && resolved.durationMs >= 60_000L) {
                  track.copy(
                    previewUrl = resolved.previewUrl,
                    durationMs = maxOf(track.durationMs, resolved.durationMs),
                    coverUrl = track.coverUrl ?: resolved.coverUrl,
                  )
                } else {
                  track.copy(previewUrl = null)
                }
              }
            }
          }
          .awaitAll()
      }
    }

  private fun pickBestFullMatch(
    candidates: List<OnlineTrackUi>,
    title: String,
    artist: String,
  ): OnlineTrackUi? {
    val fullOnly = candidates.filter { it.durationMs >= 60_000L && !it.previewUrl.isNullOrBlank() }
    if (fullOnly.isEmpty()) return null
    val titleLower = title.lowercase().trim()
    val artistLower = artist.lowercase().trim()
    return fullOnly
      .filter { item ->
        val itemTitle = item.title.lowercase()
        itemTitle == titleLower ||
          itemTitle.contains(titleLower) ||
          (titleLower.length >= 4 && titleLower.contains(itemTitle))
      }
      .maxByOrNull { item ->
        var score = 0
        if (item.title.lowercase() == titleLower) score += 10
        else score += 5
        if (artistLower.isNotBlank() && item.artist.lowercase().contains(artistLower)) score += 10
        score
      }
  }

  suspend fun fetchLyrics(
    title: String,
    artist: String,
    album: String,
    durationMs: Long,
  ): String =
    withContext(Dispatchers.IO) {
      try {
        val resp =
          lrcLibApi.getLyrics(
            trackName = title,
            artistName = artist.substringBefore(",").substringBefore("&").trim(),
            albumName = album,
            durationSeconds = maxOf(1, (durationMs / 1000L).toInt()),
          )
        resp.syncedLyrics?.takeIf { it.isNotBlank() }
          ?: resp.plainLyrics?.takeIf { it.isNotBlank() }
          ?: ""
      } catch (_: Exception) {
        ""
      }
    }
}
