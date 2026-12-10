package com.example.data.remote

import android.content.Context
import com.example.data.local.SongEntity
import com.example.player.AudioSourcePolicy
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
      .readTimeout(18, TimeUnit.SECONDS)
      .followRedirects(true)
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

  private val audiusPrimaryApi: AudiusApi =
    Retrofit.Builder()
      .baseUrl(AUDIUS_PRIMARY_BASE)
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(AudiusApi::class.java)

  private val audiusMirrorApi: AudiusApi =
    Retrofit.Builder()
      .baseUrl(AUDIUS_MIRROR_BASE)
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(AudiusApi::class.java)

  private val lrcLibApi: LrcLibApi =
    Retrofit.Builder()
      .baseUrl("https://lrclib.net/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(LrcLibApi::class.java)

  private val radioApi: RadioBrowserApi =
    Retrofit.Builder()
      .baseUrl("https://de1.api.radio-browser.info/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(RadioBrowserApi::class.java)

  private val itunesApi: ItunesSearchApi =
    Retrofit.Builder()
      .baseUrl("https://itunes.apple.com/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(ItunesSearchApi::class.java)

  private val deezerApi: DeezerSearchApi =
    Retrofit.Builder()
      .baseUrl("https://api.deezer.com/")
      .client(okHttp)
      .addConverterFactory(MoshiConverterFactory.create(moshi))
      .build()
      .create(DeezerSearchApi::class.java)

  private fun mapDeezerTrack(dto: DeezerTrackDto): OnlineTrackUi? {
    val title = dto.title?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val artist = dto.artist?.name?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val streamUrl = dto.preview?.trim()?.takeIf { CloudNetworkGuard.isSafeHttpUrl(it) } ?: return null
    val coverUrl =
      listOfNotNull(
          dto.album?.coverXl,
          dto.album?.coverBig,
          dto.album?.coverMedium,
          dto.artist?.pictureBig,
          dto.artist?.pictureMedium,
        )
        .firstOrNull { CloudNetworkGuard.isSafeHttpUrl(it) }
    val catalogDur = ((dto.durationSeconds ?: 30L) * 1000L).coerceAtLeast(30_000L)
    val effectiveDur =
      AudioSourcePolicy.resolveEffectiveDurationMs(
        audioUri = streamUrl,
        catalogDurationMs = catalogDur,
        isExplicitPreview = true,
      )
    val idKey = dto.id?.toString() ?: "${title.hashCode()}_${artist.hashCode()}"
    return OnlineTrackUi(
      externalKey = "deezer:$idKey",
      title = title,
      artist = artist,
      album = dto.album?.title?.trim()?.takeIf { it.isNotBlank() } ?: "Single",
      genre = "Music",
      durationMs = effectiveDur,
      coverUrl = coverUrl,
      previewUrl = streamUrl,
      sourceLabel = "Deezer",
      isFullLength = false,
      fullAudioUrl = null,
      catalogDurationMs = catalogDur,
      itunesArtistId = null,
      countryCode = "GLOBAL",
    )
  }

  private fun mapItunesTrack(
    dto: ItunesResultDto,
    countryCode: String,
  ): OnlineTrackUi? {
    val title = dto.trackName?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val artist = dto.artistName?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val streamUrl = dto.previewUrl?.trim()?.takeIf { CloudNetworkGuard.isSafeHttpUrl(it) } ?: return null
    val cover600 = dto.upscaleArtwork600()
    val rawDur = dto.trackTimeMillis?.takeIf { it > 0L } ?: 30_000L
    val isPreview = AudioSourcePolicy.isKnownPreviewUrl(streamUrl)
    val effectiveDur =
      AudioSourcePolicy.resolveEffectiveDurationMs(
        audioUri = streamUrl,
        catalogDurationMs = rawDur,
        isExplicitPreview = isPreview,
      )
    val idKey = dto.trackId?.toString() ?: "${title.hashCode()}_${artist.hashCode()}"
    return OnlineTrackUi(
      externalKey = "itunes:${countryCode.lowercase()}:$idKey",
      title = title,
      artist = artist,
      album = dto.collectionName?.trim()?.takeIf { it.isNotBlank() } ?: "Single",
      genre = dto.primaryGenreName?.trim()?.takeIf { it.isNotBlank() } ?: "Pop",
      durationMs = effectiveDur,
      coverUrl = cover600,
      previewUrl = streamUrl,
      sourceLabel = "iTunes",
      isFullLength = !isPreview,
      fullAudioUrl = if (!isPreview) streamUrl else null,
      catalogDurationMs = rawDur,
      itunesArtistId = dto.artistId,
      countryCode = countryCode.uppercase(),
    )
  }

  private fun mapItunesAlbums(dtos: List<ItunesResultDto>): List<AlbumBriefUi> =
    dtos
      .filter {
        val title = it.collectionName
        val wrapper = it.wrapperType
        !title.isNullOrBlank() && (wrapper == null || wrapper.equals("collection", ignoreCase = true) || wrapper.equals("track", ignoreCase = true))
      }
      .distinctBy { (it.collectionName ?: "").lowercase() }
      .mapIndexed { idx, dto ->
        val year = dto.releaseDate?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) } ?: "Album"
        AlbumBriefUi(
          id = dto.collectionId?.toString() ?: "alb_${idx}_${dto.collectionName?.hashCode()}",
          title = dto.collectionName.orEmpty(),
          artistName = dto.artistName.orEmpty(),
          coverUrl = dto.upscaleArtwork600(),
          releaseYear = year,
          genre = dto.primaryGenreName ?: "Music",
          trackCount = dto.trackCount ?: 0,
        )
      }

  suspend fun loadHomeShelvesParallel(): Result<List<CatalogShelfUi>> =
    withContext(Dispatchers.IO) {
      CloudNetworkGuard.safeRestCall(context = appContext) {
        val semaphore = Semaphore(2)
        coroutineScope {
          defaultHomeShelves
            .mapIndexed { idx, spec ->
              async {
                semaphore.withPermit {
                  if (idx > 0) kotlinx.coroutines.delay(90L)
                  val audiusDeferred = async {
                    runCatching {
                      searchFullLengthTracksPaged(
                        query = spec.query,
                        region =
                          if (spec.countryCode.equals("id", ignoreCase = true)) CatalogRegion.INDONESIA
                          else CatalogRegion.INTERNATIONAL,
                        offset = 0,
                        limit = spec.limit,
                      ).getOrNull()?.tracks.orEmpty()
                    }.getOrDefault(emptyList())
                  }

                  val itunesDeferred = async {
                    runCatching {
                      itunesApi.search(
                        term = spec.query,
                        country = spec.countryCode,
                        media = "music",
                        entity = "song",
                        limit = spec.limit,
                        offset = 0,
                      ).results
                        .mapNotNull { mapItunesTrack(it, spec.countryCode) }
                        .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
                    }.getOrDefault(emptyList())
                  }

                  val audiusTracks = audiusDeferred.await()
                  val itunesTracks = itunesDeferred.await()

                  val finalTracks =
                    (audiusTracks + itunesTracks)
                      .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
                      .take(spec.limit)
                      .ifEmpty {
                        runCatching {
                          deezerApi.search(query = spec.query, index = 0, limit = spec.limit).data
                            .mapNotNull { mapDeezerTrack(it) }
                            .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
                        }.getOrDefault(emptyList())
                      }

                  CatalogShelfUi(
                    id = spec.id,
                    title = spec.title,
                    subtitle = spec.subtitle,
                    query = spec.query,
                    countryCode = spec.countryCode,
                    tracks = finalTracks,
                    nextOffset = finalTracks.size.coerceAtLeast(spec.limit),
                    hasMore = finalTracks.size >= 15,
                  )
                }
              }
            }
            .awaitAll()
        }
      }.onFailure { err ->
        if (err is CancellationException) throw err
      }
    }

  suspend fun loadShelfNextPage(shelf: CatalogShelfUi): Result<OnlinePagedResult> =
    searchItunesPaged(
      query = shelf.query,
      countryCode = shelf.countryCode,
      filter = ItunesSearchFilter.ALL,
      offset = shelf.nextOffset,
      limit = 35,
    )

  suspend fun searchItunesPaged(
    query: String,
    countryCode: String = "id",
    filter: ItunesSearchFilter = ItunesSearchFilter.ALL,
    offset: Int = 0,
    limit: Int = 35,
  ): Result<OnlinePagedResult> =
    withContext(Dispatchers.IO) {
      CloudNetworkGuard.safeRestCall(context = appContext) {
        val clean = IndonesianArtists.normalizeSearchTerm(query).ifBlank {
          when (countryCode.lowercase()) {
            "id" -> "pop indonesia"
            "kr" -> "kpop hits"
            "jp" -> "jpop hits"
            "gb" -> "uk hits"
            else -> "top hits"
          }
        }
        val pageSize = limit.coerceIn(25, 50)
        val safeOffset = offset.coerceAtLeast(0)
        var lastNetworkError: Throwable? = null

        suspend fun runItunes(targetCountry: String, targetAttr: String?): Pair<List<OnlineTrackUi>, Int> {
          return try {
            val res =
              itunesApi.search(
                term = clean,
                country = targetCountry,
                media = "music",
                entity = "song",
                attribute = targetAttr,
                limit = pageSize,
                offset = safeOffset,
              )
            val mapped =
              res.results
                .mapNotNull { mapItunesTrack(it, targetCountry) }
                .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
            mapped to res.resultCount
          } catch (e: CancellationException) {
            throw e
          } catch (e: Exception) {
            if (lastNetworkError == null) lastNetworkError = e
            emptyList<OnlineTrackUi>() to 0
          }
        }

        val audiusPrimaryDeferred =
          coroutineScope {
            async {
              runCatching {
                withAudiusFailover { api, host ->
                  api.searchTracks(
                    query = clean,
                    appName = AUDIUS_APP_NAME,
                    offset = safeOffset,
                    limit = pageSize,
                  ).data
                    .mapNotNull { dto -> mapAudiusTrack(clean, dto, host) }
                    .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
                }
              }.getOrDefault(emptyList())
            }
          }

        var (itunesTracks, itunesResultCount) = runItunes(countryCode.lowercase(), filter.attributeParam)

        // Retry without strict attribute filter if first page had zero matches
        if (itunesTracks.isEmpty() && safeOffset == 0 && filter != ItunesSearchFilter.ALL) {
          val relaxed = runItunes(countryCode.lowercase(), null)
          if (relaxed.first.isNotEmpty()) {
            itunesTracks = relaxed.first
            itunesResultCount = relaxed.second
          }
        }

        // Cross-market fallback to US when regional storefront lacks the track
        if (itunesTracks.isEmpty() && safeOffset == 0 && !countryCode.equals("us", ignoreCase = true)) {
          val globalFallback = runItunes("us", filter.attributeParam)
          if (globalFallback.first.isNotEmpty()) {
            itunesTracks = globalFallback.first
            itunesResultCount = globalFallback.second
          } else if (filter != ItunesSearchFilter.ALL) {
            val globalRelaxed = runItunes("us", null)
            if (globalRelaxed.first.isNotEmpty()) {
              itunesTracks = globalRelaxed.first
              itunesResultCount = globalRelaxed.second
            }
          }
        }

        val audiusPrimaryTracks = audiusPrimaryDeferred.await()

        // Resilient Deezer Search API fallback whenever both Audius & iTunes are empty
        var deezerHasMore = false
        val deezerTracks =
          if (itunesTracks.isNotEmpty() || audiusPrimaryTracks.isNotEmpty()) emptyList()
          else {
            try {
              val dQuery = buildDeezerQuery(clean, filter)
              val resp = deezerApi.search(query = dQuery, index = safeOffset, limit = pageSize)
              val primary =
                resp.data
                  .mapNotNull { mapDeezerTrack(it) }
                  .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
              if (primary.isNotEmpty() || filter == ItunesSearchFilter.ALL || safeOffset > 0) {
                deezerHasMore = resp.next != null || resp.data.size >= 15
                primary
              } else {
                val relaxedResp = deezerApi.search(query = clean, index = 0, limit = pageSize)
                deezerHasMore = relaxedResp.next != null || relaxedResp.data.size >= 15
                relaxedResp.data
                  .mapNotNull { mapDeezerTrack(it) }
                  .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
              }
            } catch (e: CancellationException) {
              throw e
            } catch (e: Exception) {
              if (lastNetworkError == null) lastNetworkError = e
              emptyList()
            }
          }

        val finalTracks =
          (audiusPrimaryTracks + itunesTracks + deezerTracks)
            .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
            .take(pageSize)

        if (finalTracks.isEmpty() && lastNetworkError != null) {
          throw lastNetworkError!!
        }

        val derivedArtists =
          finalTracks
            .distinctBy { it.artist.lowercase() }
            .take(20)
            .mapIndexed { idx, track ->
              OnlineArtistUi(
                id = "itunes_art_${track.itunesArtistId ?: track.artist.hashCode()}_$idx",
                name = track.artist,
                handle = track.genre,
                followerCount = 0,
                trackCount = 0,
                avatarUrl = track.coverUrl,
                itunesArtistId = track.itunesArtistId,
              )
            }

        val hasNext =
          audiusPrimaryTracks.size >= 15 || itunesResultCount >= 15 || deezerHasMore

        OnlinePagedResult(
          tracks = finalTracks,
          artists = derivedArtists,
          hasMore = hasNext,
          nextOffset = safeOffset + pageSize,
        )
      }.onFailure { err ->
        if (err is CancellationException) throw err
      }
    }

  suspend fun fetchArtistDetail(
    artistName: String,
    artistId: Long? = null,
    countryCode: String = "us",
  ): Result<ArtistDetailUi> =
    withContext(Dispatchers.IO) {
      CloudNetworkGuard.safeRestCall(context = appContext) {
        val cleanName = artistName.substringBefore(",").substringBefore("&").trim().ifBlank { artistName.trim() }
        val resolvedCountry =
          if (IndonesianArtists.directory.any { it.name.equals(cleanName, ignoreCase = true) }) "id"
          else countryCode.lowercase().ifBlank { "us" }

        coroutineScope {
          val songsDeferred = async {
            val lookupSongs =
              if (artistId != null && artistId > 0L) {
                runCatching {
                  itunesApi.lookup(id = artistId, entity = "song", country = resolvedCountry, limit = 40).results
                }.getOrDefault(emptyList())
              } else emptyList()

            val searchedSongs =
              if (lookupSongs.size >= 8) lookupSongs
              else {
                runCatching {
                  itunesApi.search(
                    term = cleanName,
                    country = resolvedCountry,
                    entity = "song",
                    attribute = "artistTerm",
                    limit = 40,
                    offset = 0,
                  ).results
                }.getOrDefault(emptyList())
              }

            val mappedItunes =
              (lookupSongs + searchedSongs)
                .mapNotNull { mapItunesTrack(it, resolvedCountry) }
                .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
                .sortedByDescending {
                  if (it.artist.equals(cleanName, ignoreCase = true)) 1 else 0
                }

            if (mappedItunes.isNotEmpty()) mappedItunes
            else {
              runCatching {
                searchFullLengthTracksPaged(
                  query = cleanName,
                  region = CatalogRegion.ALL_WORLD,
                  offset = 0,
                  limit = 35,
                ).getOrNull()?.tracks.orEmpty()
              }.getOrDefault(emptyList())
            }
          }

          val albumsDeferred = async {
            val lookupAlbums =
              if (artistId != null && artistId > 0L) {
                runCatching {
                  itunesApi.lookup(id = artistId, entity = "album", country = resolvedCountry, limit = 20).results
                }.getOrDefault(emptyList())
              } else emptyList()
            val searchAlbums =
              if (lookupAlbums.size >= 4) lookupAlbums
              else {
                runCatching {
                  itunesApi.search(
                    term = cleanName,
                    country = resolvedCountry,
                    entity = "album",
                    attribute = "artistTerm",
                    limit = 20,
                    offset = 0,
                  ).results
                }.getOrDefault(emptyList())
              }
            mapItunesAlbums(lookupAlbums + searchAlbums)
          }

          val tracks = songsDeferred.await()
          val albums = albumsDeferred.await()
          val primaryGenre = tracks.firstOrNull()?.genre ?: albums.firstOrNull()?.genre ?: "Pop"
          val avatar = tracks.firstOrNull()?.coverUrl ?: albums.firstOrNull()?.coverUrl

          // Derive related artists from matching Indonesian/genre directory or collaborating tracks
          val relatedFromDirectory =
            IndonesianArtists.directory
              .filter {
                !it.name.equals(cleanName, ignoreCase = true) &&
                  (resolvedCountry == "id" || it.genre.contains(primaryGenre, ignoreCase = true))
              }
              .take(8)
              .mapIndexed { idx, entry ->
                OnlineArtistUi(
                  id = "rel_dir_${idx}_${entry.name.hashCode()}",
                  name = entry.name,
                  handle = entry.genre,
                  followerCount = 0,
                  trackCount = 0,
                  avatarUrl = null,
                )
              }

          val relatedTracksFallback =
            if (relatedFromDirectory.size >= 6) emptyList()
            else {
              runCatching {
                itunesApi.search(
                  term = primaryGenre,
                  country = resolvedCountry,
                  entity = "song",
                  limit = 20,
                  offset = 0,
                ).results
                  .mapNotNull { mapItunesTrack(it, resolvedCountry) }
                  .filter { !it.artist.equals(cleanName, ignoreCase = true) }
                  .distinctBy { it.artist.lowercase() }
                  .take(8)
                  .mapIndexed { idx, t ->
                    OnlineArtistUi(
                      id = "rel_it_${t.itunesArtistId ?: idx}",
                      name = t.artist,
                      handle = t.genre,
                      followerCount = 0,
                      trackCount = 0,
                      avatarUrl = t.coverUrl,
                      itunesArtistId = t.itunesArtistId,
                    )
                  }
              }.getOrDefault(emptyList())
            }

          val relatedArtists =
            (relatedTracksFallback + relatedFromDirectory)
              .distinctBy { it.name.lowercase() }
              .take(10)

          ArtistDetailUi(
            artistName = cleanName,
            artistId = artistId ?: tracks.firstOrNull()?.itunesArtistId,
            genre = primaryGenre,
            avatarUrl = avatar,
            popularTracks = tracks,
            albums = albums,
            relatedArtists = relatedArtists,
            isLoading = false,
          )
        }
      }.onFailure { err ->
        if (err is CancellationException) throw err
      }
    }

  private suspend fun <T> withAudiusFailover(block: suspend (AudiusApi, String) -> T): T =
    try {
      block(audiusPrimaryApi, AUDIUS_PRIMARY_BASE)
    } catch (e: Exception) {
      if (e is CancellationException) throw e
      block(audiusMirrorApi, AUDIUS_MIRROR_BASE)
    }

  private fun mapAudiusTrack(
    cleanQuery: String,
    dto: AudiusTrackDto,
    baseHost: String,
  ): OnlineTrackUi? {
    if (dto.id.isBlank() || dto.isStreamable == false) return null
    val title = dto.title?.trim()?.takeIf { it.isNotBlank() } ?: return null
    val artist =
      dto.user?.name?.trim()?.takeIf { it.isNotBlank() }
        ?: dto.user?.handle?.trim()?.takeIf { it.isNotBlank() }
        ?: return null
    val durationMs = ((dto.durationSeconds ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L)
    if (!isOfficialAudiusTrack(cleanQuery, title, artist, dto.genre.orEmpty(), durationMs)) {
      return null
    }
    val resolvedDurationMs = durationMs.takeIf { it > 0L } ?: 180_000L
    val streamUrl = buildAudiusStreamUrl(dto.id, baseHost)
    return OnlineTrackUi(
      externalKey = "audius:${dto.id}",
      title = title,
      artist = artist,
      album = dto.mood?.takeIf { it.isNotBlank() } ?: dto.genre?.takeIf { it.isNotBlank() } ?: "Audius",
      genre = dto.genre?.takeIf { it.isNotBlank() } ?: "Pop",
      durationMs = resolvedDurationMs,
      coverUrl = dto.artwork?.bestUrl() ?: dto.user?.profilePicture?.bestUrl(),
      previewUrl = streamUrl,
      sourceLabel = "Audius",
      isFullLength = true,
      fullAudioUrl = streamUrl,
      catalogDurationMs = resolvedDurationMs,
    )
  }

  private fun mapAudiusArtists(dtos: List<AudiusUserDto>): List<OnlineArtistUi> =
    dtos.mapNotNull { u ->
      val name = u.name?.trim()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
      val handle = u.handle?.trim()?.takeIf { it.isNotBlank() } ?: name.lowercase().replace(" ", "")
      OnlineArtistUi(
        id = "audius_u_${u.id}",
        name = name,
        handle = handle,
        followerCount = u.followerCount ?: 0,
        trackCount = u.trackCount ?: 0,
        avatarUrl = u.profilePicture?.bestUrl(),
      )
    }

  suspend fun loadCustomSongsFromAssets(): List<SongEntity> =
    withContext(Dispatchers.IO) {
      val ctx = appContext ?: return@withContext emptyList()
      runCatching {
        val raw = ctx.assets.open("songs.json").bufferedReader().use { it.readText() }
        CustomCatalogJsonParser.parseSongs(raw)
      }.getOrDefault(emptyList())
    }

  suspend fun loadCustomOnlineTracksFromAssets(): List<OnlineTrackUi> =
    withContext(Dispatchers.IO) {
      val ctx = appContext ?: return@withContext emptyList()
      runCatching {
        val raw = ctx.assets.open("songs.json").bufferedReader().use { it.readText() }
        CustomCatalogJsonParser.parseOnlineTracks(raw)
      }.getOrDefault(emptyList())
    }

  suspend fun searchFullLengthTracks(
    query: String,
    offset: Int = 0,
    limit: Int = 40,
  ): Result<List<OnlineTrackUi>> =
    searchFullLengthTracksPaged(query = query, region = CatalogRegion.ALL_WORLD, offset = offset, limit = limit)
      .map { it.tracks }

  suspend fun searchFullLengthTracksPaged(
    query: String,
    region: CatalogRegion = CatalogRegion.ALL_WORLD,
    offset: Int = 0,
    limit: Int = 40,
  ): Result<OnlinePagedResult> =
    withContext(Dispatchers.IO) {
      CloudNetworkGuard.safeRestCall(context = appContext) {
        val rawClean = query.trim()
        val clean = IndonesianArtists.normalizeSearchTerm(rawClean)
        val pageSize = limit.coerceIn(30, 50)
        val qLower = clean.lowercase()

        if (qLower == "songs.json" || qLower == "lagu pribadi") {
          val customTracks = loadCustomOnlineTracksFromAssets()
          return@safeRestCall OnlinePagedResult(
            tracks = customTracks,
            artists = emptyList(),
            hasMore = false,
            nextOffset = customTracks.size,
          )
        }

        val isBroadIndonesianWave =
          IndonesianArtists.isIndonesianCatalogQuery(clean, region) &&
            (clean.isBlank() ||
              qLower in setOf(
                "trending",
                "viral 2025",
                "pop",
                "pop indonesia",
                "indie indonesia",
                "indonesia",
                "lagu indonesia",
                "musik indonesia",
                "10.000+ indonesia",
                "dangdut",
                "dangdut / koplo",
                "koplo",
                "pop jawa",
                "lofi indonesia",
                "remix indonesia",
              ))

        val trendingGenre =
          if (isBroadIndonesianWave) null
          else resolveAudiusTrendingGenre(clean)
        val isTrendingMode =
          !isBroadIndonesianWave &&
            (clean.isBlank() ||
              qLower == "trending" ||
              qLower == "viral 2025" ||
              qLower == "global hits" ||
              (trendingGenre != null && qLower != "pop indonesia" && qLower != "indie indonesia"))

        coroutineScope {
          var audiusError: Throwable? = null
          val tracksAndUsersDeferred = async {
            try {
              withAudiusFailover { api, host ->
                val waveIndex = (offset / pageSize).coerceAtLeast(0)
              val rawTracks =
                when {
                  isBroadIndonesianWave -> {
                    val batchesPerCycle = maxOf(1, IndonesianArtists.indonesianCatalogWaves.size / 4)
                    val apiSubOffset = (waveIndex / batchesPerCycle) * 40
                    val primaryTerms =
                      when {
                        qLower == "dangdut" || qLower == "dangdut / koplo" || qLower == "koplo" ->
                          if (waveIndex == 0) listOf("Dangdut", "Koplo", "Denny Caknan", "Happy Asmara")
                          else IndonesianArtists.indonesianWaveBatch(waveIndex + 2, batchSize = 4)
                        qLower == "indie indonesia" ->
                          if (waveIndex == 0) listOf("Indie Indonesia", "Hindia", "Nadin Amizah", "Fourtwnty")
                          else IndonesianArtists.indonesianWaveBatch(waveIndex + 1, batchSize = 4)
                        else ->
                          IndonesianArtists.indonesianWaveBatch(waveIndex, batchSize = 4)
                      }
                    val firstWave =
                      primaryTerms
                        .map { term ->
                          async {
                            runCatching {
                              api.searchTracks(
                                query = term,
                                appName = AUDIUS_APP_NAME,
                                offset = apiSubOffset,
                                limit = 20,
                              ).data
                            }.getOrDefault(emptyList())
                          }
                        }
                        .awaitAll()
                        .flatten()
                    if (firstWave.size < 24 && waveIndex + 1 < IndonesianArtists.MAX_INDONESIAN_WAVE_PAGES) {
                      val extraTerms = IndonesianArtists.indonesianWaveBatch(waveIndex + 7, batchSize = 4)
                      val extraWave =
                        extraTerms
                          .map { term ->
                            async {
                              runCatching {
                                api.searchTracks(
                                  query = term,
                                  appName = AUDIUS_APP_NAME,
                                  offset = apiSubOffset,
                                  limit = 16,
                                ).data
                              }.getOrDefault(emptyList())
                            }
                          }
                          .awaitAll()
                          .flatten()
                      firstWave + extraWave
                    } else {
                      firstWave
                    }
                  }
                  isTrendingMode -> {
                    api.getTrendingTracks(
                      appName = AUDIUS_APP_NAME,
                      genre = trendingGenre,
                      time = "week",
                      offset = offset,
                      limit = pageSize,
                    ).data
                  }
                  else -> {
                    val searchQueries = resolveCategoryQueries(clean, region).map { it.first }.distinct().take(4)
                    if (searchQueries.size == 1) {
                      api.searchTracks(
                        query = searchQueries.first(),
                        appName = AUDIUS_APP_NAME,
                        offset = offset,
                        limit = pageSize,
                      ).data
                    } else {
                      val perLimit = maxOf(14, (pageSize / searchQueries.size) + 4)
                      searchQueries
                        .map { term ->
                          async {
                            runCatching {
                              api.searchTracks(
                                query = term,
                                appName = AUDIUS_APP_NAME,
                                offset = offset,
                                limit = perLimit,
                              ).data
                            }.getOrDefault(emptyList())
                          }
                        }
                        .awaitAll()
                        .flatten()
                    }
                  }
                }

              val finalTracks =
                if (rawTracks.size < 18 && isTrendingMode && trendingGenre != null) {
                  val fallbackSearch =
                    runCatching {
                      api.searchTracks(
                        query = trendingGenre,
                        appName = AUDIUS_APP_NAME,
                        offset = offset,
                        limit = pageSize,
                      ).data
                    }.getOrDefault(emptyList())
                  rawTracks + fallbackSearch
                } else if (rawTracks.size < 12 &&
                  !isTrendingMode &&
                  !isBroadIndonesianWave &&
                  isCategoryOrGenreQuery(clean) &&
                  offset == 0
                ) {
                  val trendingFill =
                    runCatching {
                      api.getTrendingTracks(
                        appName = AUDIUS_APP_NAME,
                        genre = trendingGenre,
                        time = "month",
                        offset = 0,
                        limit = 25,
                      ).data
                    }.getOrDefault(emptyList())
                  rawTracks + trendingFill
                } else {
                  rawTracks
                }

              val mappedAudius =
                finalTracks
                  .mapNotNull { dto -> mapAudiusTrack(clean, dto, host) }
                  .distinctBy { it.externalKey }

              val users =
                if (clean.isNotBlank() && !isTrendingMode && !isBroadIndonesianWave) {
                  runCatching {
                    api.searchUsers(query = clean, appName = AUDIUS_APP_NAME, limit = 16).data
                  }.getOrDefault(emptyList())
                } else {
                  emptyList()
                }
              Triple(mappedAudius, mapAudiusArtists(users), finalTracks.size)
              }
            } catch (e: CancellationException) {
              throw e
            } catch (e: Exception) {
              audiusError = e
              Triple(emptyList(), emptyList(), 0)
            }
          }

          val customAssetsDeferred = async {
            if (offset == 0 && (clean.isBlank() || qLower == "trending")) loadCustomOnlineTracksFromAssets()
            else emptyList()
          }

          val (audiusTracks, audiusArtists, rawAudiusCount) = tracksAndUsersDeferred.await()
          val customAssetTracks = customAssetsDeferred.await()

          val supplementalCatalog =
            if (!isTrendingMode && !isBroadIndonesianWave && audiusTracks.size < 8 && clean.isNotBlank()) {
              val targetCountry = if (region == CatalogRegion.INDONESIA) "id" else "us"
              val itunesMatches =
                runCatching {
                  itunesApi.search(
                    term = clean,
                    country = targetCountry,
                    media = "music",
                    entity = "song",
                    limit = 25,
                    offset = offset.coerceAtLeast(0),
                  ).results.mapNotNull { mapItunesTrack(it, targetCountry) }
                }.getOrDefault(emptyList())
              val usMatches =
                if (itunesMatches.isNotEmpty() || targetCountry == "us") itunesMatches
                else {
                  runCatching {
                    itunesApi.search(
                      term = clean,
                      country = "us",
                      media = "music",
                      entity = "song",
                      limit = 25,
                      offset = offset.coerceAtLeast(0),
                    ).results.mapNotNull { mapItunesTrack(it, "us") }
                  }.getOrDefault(emptyList())
                }
              if (usMatches.isNotEmpty()) usMatches
              else {
                runCatching {
                  deezerApi.search(query = clean, index = offset.coerceAtLeast(0), limit = 25)
                    .data.mapNotNull { mapDeezerTrack(it) }
                }.getOrDefault(emptyList())
              }
            } else {
              emptyList()
            }

          if (audiusTracks.isEmpty() && supplementalCatalog.isEmpty() && customAssetTracks.isEmpty() && audiusError != null) {
            throw audiusError!!
          }

          val rawFetchedCount = maxOf(rawAudiusCount, supplementalCatalog.size)
          val mergedTracks =
            (customAssetTracks + audiusTracks + supplementalCatalog)
              .distinctBy { "${it.title.lowercase()}|${it.artist.lowercase()}" }
              .take(pageSize)

          val derivedArtists =
            mergedTracks
              .distinctBy { it.artist.lowercase() }
              .mapIndexed { idx, track ->
                OnlineArtistUi(
                  id = "audius_derived_${track.artist.hashCode()}_$idx",
                  name = track.artist,
                  handle = track.artist.lowercase().replace(" ", ""),
                  followerCount = 120_000,
                  trackCount = 25,
                  avatarUrl = track.coverUrl,
                )
              }

          val regionalArtists = IndonesianArtists.matchingOnlineArtists(clean, region)
          val combinedArtists =
            (audiusArtists + regionalArtists + derivedArtists)
              .distinctBy { it.name.lowercase().removePrefix(".") }
              .take(40)

          val waveIndex = (offset / pageSize).coerceAtLeast(0)
          val hasMoreWaves =
            if (isBroadIndonesianWave) {
              (waveIndex + 1) < IndonesianArtists.MAX_INDONESIAN_WAVE_PAGES &&
                (rawFetchedCount > 0 || audiusTracks.isNotEmpty() || waveIndex < 30)
            } else {
              rawFetchedCount >= 12 || audiusTracks.size >= 12
            }

          OnlinePagedResult(
            tracks = mergedTracks,
            artists = combinedArtists,
            hasMore = hasMoreWaves,
            nextOffset = offset + pageSize,
          )
        }
      }.onFailure { err ->
        if (err is CancellationException) throw err
      }
    }

  suspend fun fetchIndonesianBatchForLibrary(
    targetCount: Int = 50,
    startWaveIndex: Int = 0,
    existingKeys: Set<String> = emptySet(),
    maxWavesToScan: Int = 5,
  ): Result<Pair<List<OnlineTrackUi>, Int>> =
    withContext(Dispatchers.IO) {
      CloudNetworkGuard.safeRestCall(context = appContext) {
        val seenKeys = existingKeys.toMutableSet()
        val collected = mutableListOf<OnlineTrackUi>()
        var wave = startWaveIndex.coerceAtLeast(0)
        var scanned = 0
        while (collected.size < targetCount && scanned < maxWavesToScan) {
          val page =
            searchFullLengthTracksPaged(
              query = "Pop Indonesia",
              region = CatalogRegion.INDONESIA,
              offset = wave * 50,
              limit = 50,
            ).getOrNull()
          if (page != null) {
            for (item in page.tracks) {
              val key = "${item.title.lowercase()}|${item.artist.lowercase()}"
              val playable = item.fullAudioUrl ?: item.previewUrl
              if (!playable.isNullOrBlank() && seenKeys.add(key)) {
                collected.add(item)
                if (collected.size >= targetCount) break
              }
            }
          }
          wave++
          scanned++
        }
        collected to wave
      }.onFailure { err ->
        if (err is CancellationException) throw err
      }
    }

  suspend fun searchAsSpotifyTracksPaged(
    query: String,
    region: CatalogRegion = CatalogRegion.ALL_WORLD,
    offset: Int = 0,
  ): Result<SpotifyPagedResult> =
    withContext(Dispatchers.IO) {
      CloudNetworkGuard.safeRestCall(context = appContext) {
        val clean = IndonesianArtists.normalizeSearchTerm(query)
        val page =
          searchFullLengthTracksPaged(
            query = clean,
            region = region,
            offset = offset,
            limit = 40,
          ).getOrThrow()

        val mappedTracks =
          page.tracks.map { item ->
            val streamUrl = item.fullAudioUrl ?: item.previewUrl
            SpotifyTrackUi(
              id = item.externalKey,
              title = item.title,
              artist = item.artist,
              album = item.album,
              durationMs = item.durationMs,
              coverUrl = item.coverUrl,
              previewUrl = streamUrl,
              spotifyUrl = null,
              lyrics = item.lyrics,
              fullAudioUrl = streamUrl,
              isPreviewOnly = false,
              catalogDurationMs = item.catalogDurationMs,
            )
          }

        val mappedArtists =
          page.artists.map { art ->
            SpotifyArtistUi(
              id = art.id,
              name = art.name,
              genre = if (region == CatalogRegion.INDONESIA) "Indonesia" else "Audius",
              followersCount = art.followerCount,
              imageUrl = art.avatarUrl,
              spotifyUrl = null,
            )
          }

        SpotifyPagedResult(
          tracks = mappedTracks,
          artists = mappedArtists,
          totalMatches = mappedTracks.size,
          totalArtistMatches = mappedArtists.size,
          hasMore = page.hasMore,
          nextOffset = page.nextOffset,
        )
      }.onFailure { err ->
        if (err is CancellationException) throw err
      }
    }

  suspend fun ensurePlayableSpotifyTracks(tracks: List<SpotifyTrackUi>): List<SpotifyTrackUi> =
    withContext(Dispatchers.IO) {
      val limiter = Semaphore(4)
      coroutineScope {
        tracks
          .map { track ->
            async {
              val existingFull = track.fullAudioUrl?.takeIf { CloudNetworkGuard.isSafeHttpUrl(it) }
              if (existingFull != null) {
                track.copy(previewUrl = existingFull, isPreviewOnly = false)
              } else {
                limiter.withPermit {
                  val resolved = fetchTrackMetadata(track.title, track.artist)
                  val fullUrl = resolved?.fullAudioUrl ?: resolved?.previewUrl
                  if (fullUrl != null && resolved != null) {
                    track.copy(
                      previewUrl = fullUrl,
                      fullAudioUrl = fullUrl,
                      isPreviewOnly = false,
                      coverUrl = track.coverUrl ?: resolved.coverUrl,
                      durationMs = resolved.durationMs,
                      catalogDurationMs = resolved.catalogDurationMs,
                    )
                  } else {
                    track
                  }
                }
              }
            }
          }
          .awaitAll()
      }
    }

  suspend fun fetchTrackMetadata(title: String, artist: String): OnlineTrackUi? =
    withContext(Dispatchers.IO) {
      val cleanTitle = normalizeTrackTitleForLookup(title)
      val cleanArtist = normalizeArtistNameForLookup(artist)
      val primaryQuery = "$cleanTitle $cleanArtist".trim()
      val primaryCandidates =
        if (primaryQuery.isBlank()) emptyList()
        else {
          runCatching {
            withAudiusFailover { api, host ->
              api.searchTracks(query = primaryQuery, appName = AUDIUS_APP_NAME, offset = 0, limit = 18)
                .data
                .mapNotNull { mapAudiusTrack(primaryQuery, it, host) }
            }
          }.getOrDefault(emptyList())
        }

      val candidates =
        if (primaryCandidates.isNotEmpty() || cleanTitle.isBlank() || cleanTitle == primaryQuery) {
          primaryCandidates
        } else {
          runCatching {
            withAudiusFailover { api, host ->
              api.searchTracks(query = cleanTitle, appName = AUDIUS_APP_NAME, offset = 0, limit = 18)
                .data
                .mapNotNull { mapAudiusTrack(cleanTitle, it, host) }
            }
          }.getOrDefault(emptyList())
        }

      val titleLower = cleanTitle.lowercase().trim()
      val artistLower = cleanArtist.lowercase().trim()
      candidates
        .filter { item ->
          val itemTitle = normalizeTrackTitleForLookup(item.title).lowercase()
          itemTitle == titleLower ||
            itemTitle.contains(titleLower) ||
            (titleLower.length >= 4 && titleLower.contains(itemTitle))
        }
        .maxByOrNull { item ->
          val itemTitle = normalizeTrackTitleForLookup(item.title).lowercase()
          var score = 0
          if (itemTitle == titleLower) score += 12 else score += 5
          if (artistLower.isNotBlank() && item.artist.lowercase().contains(artistLower)) score += 12
          if (!item.fullAudioUrl.isNullOrBlank() && !AudioSourcePolicy.isKnownPreviewUrl(item.fullAudioUrl)) score += 8
          if (!item.coverUrl.isNullOrBlank()) score += 3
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
      val cleanTitle = normalizeTrackTitleForLookup(title)
      val cleanArtist = normalizeArtistNameForLookup(artist)
      if (cleanTitle.isBlank()) return@withContext ""

      val isRealAlbum =
        album.isNotBlank() &&
          album.lowercase().trim() !in setOf("single", "audius", "file perangkat", "wavely studio", "album", "music", "radio", "live radio")
      val durationSec = if (durationMs > 45_000L) (durationMs / 1000L).toInt() else 0

      // 1. Exact LRCLIB /api/get match when we have real full duration & album metadata
      var bestPlainFallback = ""
      if (durationSec > 45 && cleanArtist.isNotBlank() && isRealAlbum) {
        val exact =
          runCatching {
            lrcLibApi.getLyrics(
              trackName = cleanTitle,
              artistName = cleanArtist,
              albumName = album.trim(),
              durationSeconds = durationSec,
            )
          }.getOrNull()
        val synced = exact?.syncedLyrics?.trim().orEmpty()
        if (synced.isNotBlank()) return@withContext synced
        val plain = exact?.plainLyrics?.trim().orEmpty()
        if (plain.isNotBlank()) bestPlainFallback = plain
      }

      // 2. Flexible LRCLIB /api/search with combined title + artist
      val combinedQuery = "$cleanTitle $cleanArtist".trim()
      val searchResults =
        runCatching { lrcLibApi.searchLyrics(query = combinedQuery) }
          .getOrDefault(emptyList())
      val matchedFromCombined =
        selectBestLrcLibMatch(
          items = searchResults,
          targetTitle = cleanTitle,
          targetArtist = cleanArtist,
          targetDurationMs = durationMs,
        )
      if (!matchedFromCombined.isNullOrBlank()) {
        if (matchedFromCombined.contains('[')) return@withContext matchedFromCombined
        if (bestPlainFallback.isBlank()) bestPlainFallback = matchedFromCombined
      }

      // 3. Secondary LRCLIB /api/search by clean title alone (catches artist alias differences)
      if (cleanArtist.isNotBlank() && cleanTitle != combinedQuery) {
        val titleOnlyResults =
          runCatching { lrcLibApi.searchLyrics(query = cleanTitle) }
            .getOrDefault(emptyList())
        val matchedFromTitleOnly =
          selectBestLrcLibMatch(
            items = titleOnlyResults,
            targetTitle = cleanTitle,
            targetArtist = cleanArtist,
            targetDurationMs = durationMs,
          )
        if (!matchedFromTitleOnly.isNullOrBlank()) {
          if (matchedFromTitleOnly.contains('[')) return@withContext matchedFromTitleOnly
          if (bestPlainFallback.isBlank()) bestPlainFallback = matchedFromTitleOnly
        }
      }

      bestPlainFallback
    }

  suspend fun fetchRadioStations(region: CatalogRegion): Result<List<RadioStationUi>> =
    withContext(Dispatchers.IO) {
      CloudNetworkGuard.safeRestCall(context = appContext) {
        val dtos =
          runCatching {
            when (region) {
              CatalogRegion.INDONESIA ->
                radioApi.searchStations(countryCode = "ID", tag = null, limit = 30)
              CatalogRegion.INTERNATIONAL ->
                radioApi.searchStations(countryCode = null, tag = "pop", limit = 30)
              CatalogRegion.ALL_WORLD ->
                coroutineScope {
                  val idCalls = async {
                    runCatching { radioApi.searchStations(countryCode = "ID", tag = null, limit = 15) }
                      .getOrDefault(emptyList())
                  }
                  val globalCalls = async {
                    runCatching { radioApi.searchStations(countryCode = null, tag = "indie", limit = 15) }
                      .getOrDefault(emptyList())
                  }
                  idCalls.await() + globalCalls.await()
                }
            }
          }.getOrDefault(emptyList())

        val mapped =
          dtos.mapNotNull { dto ->
            val stream =
              listOfNotNull(dto.urlResolved, dto.url)
                .firstOrNull { url ->
                  url.startsWith("https://", ignoreCase = true) && CloudNetworkGuard.isSafeHttpUrl(url)
                } ?: return@mapNotNull null
            val name = dto.name.trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val genre =
              dto.tags
                ?.split(",")
                ?.firstOrNull { it.isNotBlank() }
                ?.trim()
                ?.replaceFirstChar { it.uppercase() }
                ?: "Radio"
            RadioStationUi(
              id = dto.stationUuid.ifBlank { "radio_${name.hashCode()}" },
              name = name,
              streamUrl = stream,
              genre = genre,
              country = dto.country?.takeIf { it.isNotBlank() } ?: "Global",
              artworkUrl = dto.favicon?.takeIf { CloudNetworkGuard.isSafeHttpUrl(it) },
              bitrateKbps = dto.bitrate?.takeIf { it > 0 } ?: 128,
            )
          }.distinctBy { it.streamUrl }

        if (mapped.isNotEmpty()) mapped else curatedFallbackStations()
      }
    }

  private fun curatedFallbackStations(): List<RadioStationUi> =
    listOf(
      RadioStationUi(
        id = "somafm_indiepop",
        name = "Indie Pop Rocks!",
        streamUrl = "https://ice1.somafm.com/indiepop-128-mp3",
        genre = "Indie Pop",
        country = "Global",
        bitrateKbps = 128,
      ),
      RadioStationUi(
        id = "somafm_groovesalad",
        name = "Groove Salad Chill",
        streamUrl = "https://ice1.somafm.com/groovesalad-128-mp3",
        genre = "Chill / Ambient",
        country = "Global",
        bitrateKbps = 128,
      ),
      RadioStationUi(
        id = "somafm_poptron",
        name = "PopTron Hits",
        streamUrl = "https://ice1.somafm.com/poptron-128-mp3",
        genre = "Electropop",
        country = "Global",
        bitrateKbps = 128,
      ),
      RadioStationUi(
        id = "somafm_lush",
        name = "Lush Vocal Mix",
        streamUrl = "https://ice1.somafm.com/lush-128-mp3",
        genre = "Vocal / Dream Pop",
        country = "Global",
        bitrateKbps = 128,
      ),
    )

  companion object {
    const val AUDIUS_APP_NAME = "Alun"
    const val AUDIUS_PRIMARY_BASE = "https://discoveryprovider.audius.co/"
    const val AUDIUS_MIRROR_BASE = "https://audius-discovery-1.cultur3stake.com/"

    val defaultHomeShelves: List<CatalogShelfSpec> =
      listOf(
        CatalogShelfSpec(
          id = "global_top_hits",
          title = "Global Top Hits",
          subtitle = "Chart dunia terpopuler saat ini",
          query = "top hits pop",
          countryCode = "us",
          limit = 35,
        ),
        CatalogShelfSpec(
          id = "trending_indonesia",
          title = "Trending Indonesia",
          subtitle = "Lagu hits Nusantara pilihan",
          query = "pop indonesia hits",
          countryCode = "id",
          limit = 35,
        ),
        CatalogShelfSpec(
          id = "pop_rnb_intl",
          title = "Pop & R&B Internasional",
          subtitle = "Vokal modern & melodi R&B pilihan",
          query = "rnb pop hits",
          countryCode = "us",
          limit = 35,
        ),
        CatalogShelfSpec(
          id = "kpop_hits",
          title = "K-Pop Hits",
          subtitle = "Lagu Korea terbaru & favorit",
          query = "kpop hits",
          countryCode = "kr",
          limit = 35,
        ),
        CatalogShelfSpec(
          id = "chill_late_night",
          title = "Chill & Late Night",
          subtitle = "Akustik santai & teman malam",
          query = "chill acoustic lofi",
          countryCode = "us",
          limit = 35,
        ),
        CatalogShelfSpec(
          id = "throwback_classics",
          title = "Throwback Classics",
          subtitle = "Nostalgia 90an & 2000an sepanjang masa",
          query = "90s 2000s classic hits",
          countryCode = "gb",
          limit = 35,
        ),
        CatalogShelfSpec(
          id = "indie_indonesia",
          title = "Indie & Senja Indonesia",
          subtitle = "Nada puitis & folk tanah air",
          query = "indie indonesia akustik",
          countryCode = "id",
          limit = 35,
        ),
        CatalogShelfSpec(
          id = "jpop_city_pop",
          title = "J-Pop & City Pop",
          subtitle = "Energi Tokyo & anime soundtrack",
          query = "jpop hits",
          countryCode = "jp",
          limit = 35,
        ),
      )

    val popularSearchSuggestions: List<String> =
      listOf(
        "Hindia",
        "Bernadya",
        "Tulus",
        "Nadin Amizah",
        "Mahalini",
        "Taylor Swift",
        "The Weeknd",
        "NewJeans",
        "Bruno Mars",
        "Coldplay",
        "YOASOBI",
        "Raim Laode",
      )

    fun buildAudiusStreamUrl(
      trackId: String,
      baseHost: String = AUDIUS_PRIMARY_BASE,
    ): String {
      val cleanHost = baseHost.trimEnd('/')
      return "$cleanHost/v1/tracks/$trackId/stream?app_name=$AUDIUS_APP_NAME"
    }

    fun buildDeezerQuery(clean: String, filter: ItunesSearchFilter): String {
      val safe = clean.replace("\"", "").trim()
      return when (filter) {
        ItunesSearchFilter.ALL -> safe
        ItunesSearchFilter.SONG -> "track:\"$safe\""
        ItunesSearchFilter.ARTIST -> "artist:\"$safe\""
        ItunesSearchFilter.ALBUM -> "album:\"$safe\""
      }
    }

    fun resolveAudiusTrendingGenre(rawQuery: String): String? {
      val q = rawQuery.trim().lowercase()
      return when (q) {
        "", "trending", "viral 2025", "global hits" -> null
        "pop", "us pop", "pop indonesia" -> "Pop"
        "electronic" -> "Electronic"
        "hip-hop" -> "Hip-Hop/Rap"
        "r&b" -> "R&B/Soul"
        "rock" -> "Rock"
        "jazz" -> "Jazz"
        "acoustic" -> "Acoustic"
        "indie", "uk indie", "indie indonesia" -> "Alternative"
        "latin pop" -> "Latin"
        else -> null
      }
    }

    private val blockedAiOrNonOfficialTerms =
      listOf(
        "ai cover",
        "ai version",
        "ai generated",
        "made by ai",
        "suno",
        "udio",
        "ringtone",
        "8-bit",
        "backing track",
        "minus one",
      )

    fun isCategoryOrGenreQuery(raw: String): Boolean {
      val clean = raw.trim().lowercase()
      return clean.isBlank() ||
        clean in setOf(
          "trending",
          "viral 2025",
          "global hits",
          "pop indonesia",
          "indie indonesia",
          "pop",
          "dangdut",
          "dangdut / koplo",
          "koplo",
          "us pop",
          "uk indie",
          "k-pop",
          "kpop",
          "j-pop",
          "jpop",
          "latin pop",
          "r&b",
          "rock",
          "hip-hop",
          "jazz",
          "electronic",
          "acoustic",
          "songs.json",
          "lagu pribadi",
          "10.000+ indonesia",
          "indonesia",
          "lagu indonesia",
          "musik indonesia",
          "pop jawa",
          "lofi indonesia",
          "remix indonesia",
        )
    }

    fun resolveCategoryQueries(
      clean: String,
      region: CatalogRegion,
    ): List<Pair<String, String>> {
      val q = clean.trim().lowercase()
      return when {
        q.isBlank() || q == "trending" || q == "viral 2025" || q == "pop" ->
          when (region) {
            CatalogRegion.INDONESIA ->
              listOf("Indonesia Pop" to "ID", "Lofi Indonesia" to "ID", "Hindia" to "ID", "Tulus" to "ID", "Indie Indonesia" to "ID")
            CatalogRegion.INTERNATIONAL ->
              listOf("Pop" to "US", "Electronic" to "US", "Hip-Hop" to "US", "R&B" to "US", "Synthwave" to "US")
            CatalogRegion.ALL_WORLD ->
              listOf("Trending" to "ALL", "Pop" to "ALL", "Electronic" to "ALL", "Indie" to "ALL", "Chill" to "ALL")
          }
        q == "pop indonesia" || q == "10.000+ indonesia" || q == "indonesia" || q == "lagu indonesia" || q == "musik indonesia" ->
          listOf("Indonesia" to "ID", "Tulus" to "ID", "Pop Indonesia" to "ID", "Lagu Indonesia" to "ID", "Jakarta" to "ID")
        q == "indie indonesia" ->
          listOf("Indie Indonesia" to "ID", "Hindia" to "ID", "Nadin Amizah" to "ID", "Folk Indonesia" to "ID", "Senja" to "ID")
        q == "dangdut" || q == "dangdut / koplo" || q == "koplo" || q == "pop jawa" ->
          listOf("Dangdut" to "ID", "Koplo" to "ID", "Jawa" to "ID", "Campursari" to "ID", "Remix Indonesia" to "ID")
        q == "lofi indonesia" ->
          listOf("Lofi Indonesia" to "ID", "Bandung" to "ID", "Jakarta" to "ID", "Senja" to "ID", "Chill Indonesia" to "ID")
        q == "remix indonesia" || q == "funkot" || q == "jedag jedug" ->
          listOf("Remix Indonesia" to "ID", "Funkot" to "ID", "Jedag Jedug" to "ID", "Breakbeat Indonesia" to "ID", "DJ Indonesia" to "ID")
        q == "global hits" ->
          listOf("Electronic" to "US", "Pop" to "US", "Hip-Hop" to "US", "House" to "US", "R&B" to "US")
        q == "us pop" ->
          listOf("Pop" to "US", "Synthpop" to "US", "Dance Pop" to "US", "Future Bass" to "US", "Electropop" to "US")
        q == "uk indie" ->
          listOf("Indie" to "GB", "Alternative" to "GB", "UK Garage" to "GB", "Dream Pop" to "GB", "Post Punk" to "GB")
        q == "k-pop" || q == "kpop" ->
          listOf("K-Pop" to "US", "Kpop" to "US", "Seoul" to "US", "Korean Pop" to "US", "K-R&B" to "US")
        q == "j-pop" || q == "jpop" ->
          listOf("J-Pop" to "JP", "Anime" to "JP", "City Pop" to "JP", "Tokyo" to "JP", "J-Rock" to "JP")
        q == "latin pop" ->
          listOf("Latin" to "US", "Reggaeton" to "US", "Latin Pop" to "US", "Salsa" to "US", "Afrobeats" to "US")
        q == "r&b" ->
          listOf("R&B" to "US", "Neo Soul" to "US", "Soul" to "US", "Chill R&B" to "US", "Slow Jams" to "US")
        q == "rock" ->
          listOf("Rock" to "US", "Indie Rock" to "US", "Alternative Rock" to "US", "Punk" to "US", "Grunge" to "US")
        q == "hip-hop" ->
          listOf("Hip-Hop" to "US", "Trap" to "US", "Boom Bap" to "US", "Rap" to "US", "Lo-Fi Beats" to "US")
        q == "jazz" ->
          listOf("Jazz" to "US", "Nu Jazz" to "US", "Smooth Jazz" to "US", "Jazz Hop" to "US", "Bossa Nova" to "US")
        q == "electronic" ->
          listOf("Electronic" to "US", "House" to "US", "Techno" to "US", "Melodic House" to "US", "Drum and Bass" to "US")
        q == "acoustic" ->
          listOf("Acoustic" to "US", "Guitar" to "US", "Folk" to "US", "Ambient" to "US", "Piano" to "US")
        else -> {
          val country = if (region == CatalogRegion.INTERNATIONAL) "US" else "ID"
          listOf(clean.trim() to country)
        }
      }
    }

    fun isOfficialAudiusTrack(
      query: String,
      title: String,
      artist: String,
      genre: String,
      durationMs: Long,
    ): Boolean {
      if (title.isBlank() || artist.isBlank()) return false
      if (durationMs in 1L..44_999L) return false
      val qLower = query.lowercase()
      val combined = "${title.lowercase()} ${artist.lowercase()} ${genre.lowercase()}"
      return blockedAiOrNonOfficialTerms.none { bad -> !qLower.contains(bad) && combined.contains(bad) }
    }

    fun isOfficialSpotifyTrack(
      query: String,
      title: String,
      artist: String,
      album: String,
      durationMs: Long,
    ): Boolean = isOfficialAudiusTrack(query, title, artist, album, durationMs)

    fun normalizeTrackTitleForLookup(rawTitle: String): String {
      var t = rawTitle.trim()
      t = t.replace(Regex("""\((?:feat\.|ft\.|with|official|lyric|audio|video|remaster|live|acoustic|ver\.|version)[^)]*\)""", RegexOption.IGNORE_CASE), "")
      t = t.replace(Regex("""\[[^\]]*]"""), "")
      t = t.replace(Regex("""\s*-\s*(?:remaster(?:ed)?|single version|radio edit|live|acoustic|instrumental|sped up|slowed).*$""", RegexOption.IGNORE_CASE), "")
      return t.replace(Regex("""\s{2,}"""), " ").trim()
    }

    fun normalizeArtistNameForLookup(rawArtist: String): String {
      val cleaned =
        rawArtist
          .substringBefore(",")
          .substringBefore("&")
          .replace(Regex("""\s+(?:feat\.|ft\.|x)\s+.*$""", RegexOption.IGNORE_CASE), "")
          .trim()
      return if (cleaned.equals("Artis Lokal", ignoreCase = true)) "" else cleaned
    }

    fun selectBestLrcLibMatch(
      items: List<LrcLibSearchItem>,
      targetTitle: String,
      targetArtist: String,
      targetDurationMs: Long,
    ): String? {
      if (items.isEmpty()) return null
      val cleanTitle = normalizeTrackTitleForLookup(targetTitle).lowercase()
      val cleanArtist = normalizeArtistNameForLookup(targetArtist).lowercase()
      val targetSec = if (targetDurationMs > 45_000L) (targetDurationMs / 1000.0) else 0.0

      val scored =
        items
          .asSequence()
          .filter { it.instrumental != true }
          .mapNotNull { item ->
            val synced = item.syncedLyrics?.trim()?.takeIf { it.isNotBlank() }
            val plain = item.plainLyrics?.trim()?.takeIf { it.isNotBlank() }
            val content = synced ?: plain ?: return@mapNotNull null

            val itemTitle = normalizeTrackTitleForLookup(item.trackName.orEmpty()).lowercase()
            val itemArtist = item.artistName.orEmpty().lowercase()

            val titleMatch =
              when {
                itemTitle == cleanTitle -> 30
                itemTitle.contains(cleanTitle) || (cleanTitle.length >= 4 && cleanTitle.contains(itemTitle)) -> 16
                else -> 0
              }
            if (titleMatch == 0) return@mapNotNull null

            val artistMatch =
              when {
                cleanArtist.isBlank() -> 4
                itemArtist == cleanArtist -> 28
                itemArtist.contains(cleanArtist) || cleanArtist.contains(itemArtist) -> 20
                else -> {
                  val targetTokens = cleanArtist.split(" ").filter { it.length >= 3 }
                  val overlap = targetTokens.count { itemArtist.contains(it) }
                  if (overlap > 0) 10 * overlap else -12
                }
              }
            if (cleanArtist.isNotBlank() && artistMatch < 0) return@mapNotNull null

            var score = titleMatch + artistMatch
            if (synced != null) score += 25
            val itemSec = item.durationSeconds ?: 0.0
            if (targetSec > 0.0 && itemSec > 0.0) {
              val diff = kotlin.math.abs(targetSec - itemSec)
              if (diff <= 3.0) score += 12 else if (diff <= 10.0) score += 5
            }
            content to score
          }
          .maxByOrNull { it.second }

      return scored?.first
    }
  }
}
