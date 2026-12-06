package com.example.ui

import android.app.Application
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AlunDatabase
import com.example.data.local.MusicRepository
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistWithSongs
import com.example.data.local.SongEntity
import com.example.data.local.ThemePreferences
import com.example.data.remote.CatalogRegion
import com.example.data.remote.OnlineArtistUi
import com.example.data.remote.OnlineCatalogRepository
import com.example.data.remote.OnlineTrackUi
import com.example.data.remote.SpotifyArtistUi
import com.example.data.remote.SpotifyRepository
import com.example.data.remote.SpotifyTrackUi
import com.example.player.AlunAudioPlayer
import com.example.player.LyricLine
import com.example.player.LyricsParser
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppearanceStyle
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

enum class RepeatMode {
  OFF,
  ALL,
  ONE,
}

class AlunViewModel(application: Application) : AndroidViewModel(application) {
  private val db = AlunDatabase.getInstance(application)
  private val repository = MusicRepository(db.musicDao())
  private val themePrefs = ThemePreferences(application)
  private val spotifyRepo = SpotifyRepository(application)
  private val onlineCatalogRepo = OnlineCatalogRepository(application)

  private val retriedRemoteSongIds = mutableSetOf<Long>()

  private val audioPlayer =
    AlunAudioPlayer(
      context = application,
      scope = viewModelScope,
      onTrackCompleted = { handleTrackCompleted() },
      onRemotePlaybackError = { failedSong -> handleRemotePlaybackFailure(failedSong) },
    )

  val allSongs: StateFlow<List<SongEntity>> =
    repository.allSongs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val favoriteSongs: StateFlow<List<SongEntity>> =
    repository.favoriteSongs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val playlistsWithSongs: StateFlow<List<PlaylistWithSongs>> =
    repository.playlistsWithSongs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val importedSpotifyIds: StateFlow<Set<String>> =
    allSongs
      .map { list -> list.mapNotNull { it.spotifyId }.toSet() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

  val importedTitleArtistKeys: StateFlow<Set<String>> =
    allSongs
      .map { list -> list.map { "${it.title.lowercase()}|${it.artist.lowercase()}" }.toSet() }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

  val appearanceStyle: StateFlow<AppearanceStyle> =
    themePrefs.appearanceStyle.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      AppearanceStyle.LIQUID_GLASS,
    )

  val themeMode: StateFlow<ThemeMode> =
    themePrefs.themeMode.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      ThemeMode.DARK,
    )

  val appLanguage: StateFlow<AppLanguage> =
    themePrefs.appLanguage.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      AppLanguage.INDONESIAN,
    )

  val glassBlurPercent: StateFlow<Float> =
    themePrefs.glassBlurPercent.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      65f,
    )

  val isGuestModeFlow = themePrefs.isGuestMode
  val ytMusicConnectedFlow = themePrefs.ytMusicConnected

  private val _currentSong = MutableStateFlow<SongEntity?>(null)
  val currentSong: StateFlow<SongEntity?> = _currentSong.asStateFlow()

  private val _queue = MutableStateFlow<List<SongEntity>>(emptyList())
  val queue: StateFlow<List<SongEntity>> = _queue.asStateFlow()

  private val _shuffleEnabled = MutableStateFlow(false)
  val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

  private val _repeatMode = MutableStateFlow(RepeatMode.ALL)
  val repeatMode: StateFlow<RepeatMode> = _repeatMode.asStateFlow()

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

  val searchResults: StateFlow<List<SongEntity>> =
    combine(allSongs, _searchQuery) { songs, query ->
        val q = query.trim().lowercase()
        if (q.isEmpty()) songs
        else {
          songs.filter {
            it.title.lowercase().contains(q) ||
              it.artist.lowercase().contains(q) ||
              it.album.lowercase().contains(q) ||
              it.genre.lowercase().contains(q) ||
              it.lyrics.lowercase().contains(q)
          }
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _catalogRegion = MutableStateFlow(CatalogRegion.ALL_WORLD)
  val catalogRegion: StateFlow<CatalogRegion> = _catalogRegion.asStateFlow()

  // Full-Length Catalog State (3-6+ minute full songs + artists)
  private val _fullQuery = MutableStateFlow("Pop Indonesia")
  val fullQuery: StateFlow<String> = _fullQuery.asStateFlow()

  private val _fullTracks = MutableStateFlow<List<OnlineTrackUi>>(emptyList())
  val fullTracks: StateFlow<List<OnlineTrackUi>> = _fullTracks.asStateFlow()

  private val _fullArtists = MutableStateFlow<List<OnlineArtistUi>>(emptyList())
  val fullArtists: StateFlow<List<OnlineArtistUi>> = _fullArtists.asStateFlow()

  private val _fullLoading = MutableStateFlow(false)
  val fullLoading: StateFlow<Boolean> = _fullLoading.asStateFlow()

  private val _fullLoadingMore = MutableStateFlow(false)
  val fullLoadingMore: StateFlow<Boolean> = _fullLoadingMore.asStateFlow()

  private val _fullHasMore = MutableStateFlow(false)
  val fullHasMore: StateFlow<Boolean> = _fullHasMore.asStateFlow()

  private var fullNextOffset = 0
  private var lastFullQuery = "Pop Indonesia"

  private val _fullError = MutableStateFlow<String?>(null)
  val fullError: StateFlow<String?> = _fullError.asStateFlow()

  private val _importingFullKey = MutableStateFlow<String?>(null)
  val importingFullKey: StateFlow<String?> = _importingFullKey.asStateFlow()

  // Spotify Catalog State (100M+ Indonesian & Global Songs + 100M+ Artists)
  private val _spotifyQuery = MutableStateFlow("")
  val spotifyQuery: StateFlow<String> = _spotifyQuery.asStateFlow()

  private val _spotifyTracks = MutableStateFlow<List<SpotifyTrackUi>>(emptyList())
  val spotifyTracks: StateFlow<List<SpotifyTrackUi>> = _spotifyTracks.asStateFlow()

  private val _spotifyArtists = MutableStateFlow<List<SpotifyArtistUi>>(emptyList())
  val spotifyArtists: StateFlow<List<SpotifyArtistUi>> = _spotifyArtists.asStateFlow()

  private val _spotifyLoading = MutableStateFlow(false)
  val spotifyLoading: StateFlow<Boolean> = _spotifyLoading.asStateFlow()

  private val _spotifyLoadingMore = MutableStateFlow(false)
  val spotifyLoadingMore: StateFlow<Boolean> = _spotifyLoadingMore.asStateFlow()

  private val _spotifyHasMore = MutableStateFlow(false)
  val spotifyHasMore: StateFlow<Boolean> = _spotifyHasMore.asStateFlow()

  private val _spotifyTotalMatches = MutableStateFlow(100_000_000)
  val spotifyTotalMatches: StateFlow<Int> = _spotifyTotalMatches.asStateFlow()

  private var spotifyNextOffset = 0
  private var lastSpotifySearchTerm = "Pop"

  private val _spotifyError = MutableStateFlow<String?>(null)
  val spotifyError: StateFlow<String?> = _spotifyError.asStateFlow()

  private val _spotifyUserName = MutableStateFlow(spotifyRepo.getUserDisplayName())
  val spotifyUserName: StateFlow<String?> = _spotifyUserName.asStateFlow()

  private val _spotifySignedIn = MutableStateFlow(spotifyRepo.isUserSignedIn())
  val spotifySignedIn: StateFlow<Boolean> = _spotifySignedIn.asStateFlow()

  private val _importingSpotifyId = MutableStateFlow<String?>(null)
  val importingSpotifyId: StateFlow<String?> = _importingSpotifyId.asStateFlow()

  val isSpotifyClientIdConfigured: Boolean
    get() = spotifyRepo.isClientIdConfigured()

  val isSpotifyCredentialsConfigured: Boolean
    get() = spotifyRepo.isClientCredentialsConfigured()

  val isPlaying: StateFlow<Boolean> = audioPlayer.isPlaying
  val isBuffering: StateFlow<Boolean> = audioPlayer.isBuffering
  val bufferingPercent: StateFlow<Int> = audioPlayer.bufferingPercent
  val positionMs: StateFlow<Long> = audioPlayer.positionMs
  val durationMs: StateFlow<Long> = audioPlayer.durationMs
  val playerError: StateFlow<String?> = audioPlayer.errorMessage

  val currentLyrics: StateFlow<List<LyricLine>> =
    combine(_currentSong, durationMs) { song, dur ->
        if (song == null) emptyList()
        else LyricsParser.parse(song.lyrics, maxOf(dur, song.durationMs))
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val activeLyricIndex: StateFlow<Int> =
    combine(currentLyrics, positionMs) { lines, pos ->
        LyricsParser.findActiveIndex(lines, pos)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), -1)

  init {
    viewModelScope.launch {
      withContext(Dispatchers.IO) {
        // Delete all 30-second / short preview clips so library only holds full-length songs
        repository.deleteShortPreviewSongs()
        if (!themePrefs.favoritesCleanV1.first()) {
          repository.clearAllFavorites()
          themePrefs.markFavoritesCleanV1()
        }
      }
      val initialSongs = repository.allSongs.first()
      if (initialSongs.isNotEmpty() && _currentSong.value == null) {
        _queue.value = initialSongs
        val firstPlayable =
          initialSongs.firstOrNull { !it.audioUri.isNullOrBlank() || !it.audioResName.isNullOrBlank() }
            ?: initialSongs.first()
        _currentSong.value = firstPlayable
        audioPlayer.playSong(firstPlayable, startPlaying = false)
      }
      hydrateFullLengthLibrary()
    }

    // Keep currentSong metadata & queue synced whenever SQLite updates (CRUD edits/deletes)
    viewModelScope.launch {
      allSongs.collect { songs ->
        if (songs.isNotEmpty()) {
          if (_queue.value.isEmpty()) {
            _queue.value = songs
          } else {
            val map = songs.associateBy { it.id }
            _queue.value = _queue.value.mapNotNull { map[it.id] }.ifEmpty { songs }
          }
          val cur = _currentSong.value
          if (cur != null && cur.id != 0L) {
            val updated = songs.find { it.id == cur.id }
            if (updated != null) {
              _currentSong.value = updated
            } else {
              audioPlayer.pause()
              _currentSong.value = songs.firstOrNull()
              songs.firstOrNull()?.let { audioPlayer.playSong(it, startPlaying = false) }
            }
          } else if (cur == null) {
            _currentSong.value = songs.firstOrNull()
            songs.firstOrNull()?.let { audioPlayer.playSong(it, startPlaying = false) }
          }
        } else {
          audioPlayer.pause()
          _currentSong.value = null
          _queue.value = emptyList()
        }
      }
    }
  }

  private fun hydrateFullLengthLibrary() {
    viewModelScope.launch(Dispatchers.IO) {
      val currentSongs = repository.allSongs.first()
      val existingFullCount = currentSongs.count { it.durationMs >= 60_000L }
      if (existingFullCount >= 16) {
        repository.ensureDefaultPlaylistsCreated()
        return@launch
      }

      val seedQueries = listOf("Pop Indonesia", "Indie Indonesia", "Hindia", "Tulus", "Trending", "Pop")
      val fetchedBatches =
        coroutineScope {
          seedQueries
            .map { q ->
              async { onlineCatalogRepo.searchFullLengthTracks(q, offset = 0, limit = 12).getOrNull().orEmpty() }
            }
            .awaitAll()
        }

      val existingKeys = currentSongs.map { "${it.title.lowercase()}|${it.artist.lowercase()}" }.toMutableSet()
      val picks = mutableListOf<OnlineTrackUi>()
      for (batch in fetchedBatches) {
        for (track in batch) {
          val key = "${track.title.lowercase()}|${track.artist.lowercase()}"
          if (track.durationMs >= 60_000L && !track.previewUrl.isNullOrBlank() && existingKeys.add(key)) {
            picks.add(track)
            if (picks.size >= 36) break
          }
        }
        if (picks.size >= 36) break
      }

      if (picks.isEmpty()) return@launch

      val now = System.currentTimeMillis()
      val accents = listOf(0xFFFA243C, 0xFF38BDF8, 0xFFE84C88, 0xFFF28B44, 0xFFD4A24C, 0xFF1DB954)
      val limiter = Semaphore(4)
      val preparedSongs =
        coroutineScope {
          picks
            .mapIndexed { index, track ->
              async {
                limiter.withPermit {
                  val lyrics =
                    onlineCatalogRepo.fetchLyrics(
                      title = track.title,
                      artist = track.artist,
                      album = track.album,
                      durationMs = track.durationMs,
                    )
                  val spotifySearch = Uri.encode("${track.title} ${track.artist}")
                  SongEntity(
                    title = track.title,
                    artist = track.artist,
                    album = track.album,
                    genre = track.genre.ifBlank { "Lagu Penuh" },
                    durationMs = track.durationMs,
                    audioUri = track.previewUrl,
                    coverUri = track.coverUrl,
                    accentHex = accents[index % accents.size],
                    isFavorite = false,
                    spotifyUrl = "https://open.spotify.com/search/$spotifySearch",
                    lyrics = lyrics,
                    createdAt = now + (picks.size - index) * 1000L,
                  )
                }
              }
            }
            .awaitAll()
        }

      repository.insertSongs(preparedSongs)
      repository.ensureDefaultPlaylistsCreated()
    }
  }

  private fun handleRemotePlaybackFailure(failedSong: SongEntity) {
    if (!com.example.data.remote.CloudNetworkGuard.isOnline(getApplication())) {
      audioPlayer.reportError(
        "Koneksi internet terputus. Tidak dapat memutar streaming \"${failedSong.title}\"."
      )
      return
    }
    if (failedSong.id > 0L && !retriedRemoteSongIds.add(failedSong.id)) {
      audioPlayer.reportError(
        "Stream audio \"${failedSong.title}\" sedang bermasalah. Coba lagi sebentar."
      )
      return
    }
    viewModelScope.launch {
      val refreshed =
        if (!failedSong.audioUri.isNullOrBlank() && failedSong.audioUri.startsWith("http")) {
          val match = onlineCatalogRepo.resolveFullLengthTrack(failedSong.title, failedSong.artist)
          if (match?.previewUrl != null && match.durationMs >= 60_000L) {
            failedSong.copy(
              audioUri = match.previewUrl,
              coverUri = match.coverUrl ?: failedSong.coverUri,
              durationMs = match.durationMs,
            )
          } else {
            failedSong
          }
        } else {
          resolveFullSongAudioAndLyrics(failedSong)
        }
      if (!refreshed.audioUri.isNullOrBlank() && refreshed.audioUri != failedSong.audioUri) {
        if (refreshed.id > 0L) {
          withContext(Dispatchers.IO) { repository.updateSong(refreshed) }
        }
        _currentSong.value = refreshed
        audioPlayer.playSong(refreshed, startPlaying = true)
      } else {
        audioPlayer.reportError(
          "Gagal memuat stream \"${failedSong.title}\". Periksa koneksi internet Anda."
        )
      }
    }
  }

  private suspend fun resolveFullSongAudioAndLyrics(song: SongEntity): SongEntity {
    val fullMatch = onlineCatalogRepo.resolveFullLengthTrack(song.title, song.artist)
    val fetchedLyrics =
      onlineCatalogRepo.fetchLyrics(
        title = fullMatch?.title ?: song.title,
        artist = fullMatch?.artist ?: song.artist,
        album = fullMatch?.album ?: song.album,
        durationMs = fullMatch?.durationMs ?: song.durationMs,
      )
    return song.copy(
      audioUri = fullMatch?.previewUrl ?: song.audioUri,
      coverUri = fullMatch?.coverUrl ?: song.coverUri,
      durationMs = fullMatch?.durationMs ?: song.durationMs,
      lyrics = fetchedLyrics.ifBlank { song.lyrics },
    )
  }

  fun setCatalogRegion(region: CatalogRegion) {
    if (_catalogRegion.value == region) return
    _catalogRegion.value = region
    val defaultTerm =
      when (region) {
        CatalogRegion.INDONESIA -> "Pop Indonesia"
        CatalogRegion.INTERNATIONAL -> "Global Hits"
        CatalogRegion.ALL_WORLD -> "Trending"
      }
    _fullQuery.value = defaultTerm
    _spotifyQuery.value = defaultTerm
    searchFullLengthCatalog(defaultTerm)
    searchSpotify(defaultTerm)
  }

  fun updateFullQuery(query: String) {
    _fullQuery.value = query
  }

  fun searchFullLengthCatalog(query: String = _fullQuery.value) {
    viewModelScope.launch {
      _fullLoading.value = true
      _fullError.value = null
      fullNextOffset = 0
      val region = _catalogRegion.value
      val clean =
        query.trim().ifBlank {
          when (region) {
            CatalogRegion.INDONESIA -> "Pop Indonesia"
            CatalogRegion.INTERNATIONAL -> "Global Hits"
            CatalogRegion.ALL_WORLD -> "Trending"
          }
        }
      lastFullQuery = clean
      onlineCatalogRepo
        .searchFullLengthTracksPaged(clean, region = region, offset = 0, limit = 50)
        .onSuccess { page ->
          _fullTracks.value = page.tracks
          _fullArtists.value = page.artists
          _fullHasMore.value = page.hasMore
          fullNextOffset = page.nextOffset
        }
        .onFailure { err ->
          _fullError.value = err.localizedMessage ?: "Gagal memuat katalog lagu penuh"
        }
      _fullLoading.value = false
    }
  }

  fun loadMoreFullLengthCatalog() {
    if (_fullLoadingMore.value || _fullLoading.value || !_fullHasMore.value) return
    viewModelScope.launch {
      _fullLoadingMore.value = true
      val existingKeys = _fullTracks.value.map { it.externalKey }.toSet()
      onlineCatalogRepo
        .searchFullLengthTracksPaged(lastFullQuery, region = _catalogRegion.value, offset = fullNextOffset, limit = 50)
        .onSuccess { page ->
          val fresh = page.tracks.filter { !existingKeys.contains(it.externalKey) }
          _fullTracks.value = _fullTracks.value + fresh
          _fullHasMore.value = page.hasMore && fresh.isNotEmpty()
          fullNextOffset = page.nextOffset
        }
      _fullLoadingMore.value = false
    }
  }

  fun previewFullTrack(track: OnlineTrackUi) {
    val spotifySearch = Uri.encode("${track.title} ${track.artist}")
    val song =
      SongEntity(
        id = 0L,
        title = track.title,
        artist = track.artist,
        album = track.album,
        genre = track.genre.ifBlank { "Lagu Penuh" },
        durationMs = track.durationMs,
        audioUri = track.previewUrl,
        coverUri = track.coverUrl,
        accentHex = 0xFFFA243C,
        spotifyUrl = "https://open.spotify.com/search/$spotifySearch",
      )
    _currentSong.value = song
    audioPlayer.playSong(song, startPlaying = true)
  }

  fun importFullTrack(
    track: OnlineTrackUi,
    playAfterImport: Boolean = true,
    onResult: (String) -> Unit,
  ) {
    viewModelScope.launch {
      _importingFullKey.value = track.externalKey
      val fetchedLyrics =
        onlineCatalogRepo.fetchLyrics(
          title = track.title,
          artist = track.artist,
          album = track.album,
          durationMs = track.durationMs,
        )

      val spotifySearch = Uri.encode("${track.title} ${track.artist}")
      val newSong =
        SongEntity(
          title = track.title,
          artist = track.artist,
          album = track.album,
          genre = track.genre.ifBlank { "Lagu Penuh" },
          durationMs = track.durationMs,
          audioUri = track.previewUrl,
          coverUri = track.coverUrl,
          accentHex = 0xFFFA243C,
          isFavorite = false,
          spotifyUrl = "https://open.spotify.com/search/$spotifySearch",
          lyrics = fetchedLyrics,
        )

      val saved =
        withContext(Dispatchers.IO) {
          val id = repository.insertSong(newSong)
          newSong.copy(id = id)
        }

      _importingFullKey.value = null
      if (playAfterImport) {
        playSong(saved)
      }
      onResult(
        if (fetchedLyrics.isNotBlank()) "Lagu penuh \"${saved.title}\" + lirik ditambahkan ke Alun"
        else "Lagu penuh \"${saved.title}\" ditambahkan ke Alun"
      )
    }
  }

  fun importLocalAudioUri(uri: Uri, onResult: (String) -> Unit) {
    viewModelScope.launch {
      val uriStr = uri.toString()
      val existing = withContext(Dispatchers.IO) {
        repository.allSongs.first().firstOrNull { it.audioUri == uriStr }
      }
      if (existing != null) {
        playSong(existing)
        onResult("\"${existing.title}\" sudah ada di pustaka dan langsung diputar")
        return@launch
      }

      val extracted =
        withContext(Dispatchers.IO) {
          extractLocalAudioMetadata(uri)
        }

      val fetchedLyrics =
        onlineCatalogRepo.fetchLyrics(
          title = extracted.title,
          artist = extracted.artist,
          album = extracted.album,
          durationMs = extracted.durationMs,
        )

      val newSong =
        SongEntity(
          title = extracted.title,
          artist = extracted.artist,
          album = extracted.album,
          genre = extracted.genre,
          durationMs = extracted.durationMs,
          audioUri = uriStr,
          coverResName = "img_cover_midnight_bloom",
          accentHex = 0xFFFA243C,
          isFavorite = false,
          lyrics = fetchedLyrics,
        )

      val saved =
        withContext(Dispatchers.IO) {
          val id = repository.insertSong(newSong)
          newSong.copy(id = id)
        }

      playSong(saved)
      onResult(
        if (fetchedLyrics.isNotBlank()) "Lagu penuh \"${saved.title}\" + lirik diimpor & diputar"
        else "Lagu penuh \"${saved.title}\" diimpor & diputar"
      )
    }
  }

  private data class LocalAudioMeta(
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val durationMs: Long,
  )

  private fun extractLocalAudioMetadata(uri: Uri): LocalAudioMeta {
    val app = getApplication<Application>()
    var displayNameTitle: String? = null
    try {
      app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) {
            val rawName = cursor.getString(idx)
            if (!rawName.isNullOrBlank()) {
              displayNameTitle = rawName.substringBeforeLast('.').trim()
            }
          }
        }
      }
    } catch (_: Exception) {
    }

    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(app, uri)
      val metaTitle =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)?.trim()?.takeIf { it.isNotBlank() }
      val metaArtist =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)?.trim()?.takeIf { it.isNotBlank() }
      val metaAlbum =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)?.trim()?.takeIf { it.isNotBlank() }
      val metaGenre =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)?.trim()?.takeIf { it.isNotBlank() }
      val duration =
        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
          ?.takeIf { it > 0L }
          ?: 180_000L

      LocalAudioMeta(
        title = metaTitle ?: displayNameTitle ?: "Lagu Lokal",
        artist = metaArtist ?: "Artis Lokal",
        album = metaAlbum ?: "File Perangkat",
        genre = metaGenre ?: "Audio Lokal",
        durationMs = duration,
      )
    } catch (_: Exception) {
      LocalAudioMeta(
        title = displayNameTitle ?: "Lagu Lokal",
        artist = "Artis Lokal",
        album = "File Perangkat",
        genre = "Audio Lokal",
        durationMs = 180_000L,
      )
    } finally {
      try {
        retriever.release()
      } catch (_: Exception) {
      }
    }
  }

  fun updateSpotifyQuery(query: String) {
    _spotifyQuery.value = query
  }

  fun jumpSearchSpotify(query: String) {
    _spotifyQuery.value = query
    searchSpotify(query)
  }

  fun searchSpotify(query: String = _spotifyQuery.value) {
    viewModelScope.launch {
      _spotifyLoading.value = true
      _spotifyError.value = null
      spotifyNextOffset = 0
      val region = _catalogRegion.value
      val cleanQuery =
        query.trim().ifBlank {
          when (region) {
            CatalogRegion.INDONESIA -> "Pop Indonesia"
            CatalogRegion.INTERNATIONAL -> "Global Hits"
            CatalogRegion.ALL_WORLD -> "Pop"
          }
        }
      lastSpotifySearchTerm = cleanQuery
      if (isSpotifyCredentialsConfigured || isSpotifySignedIn()) {
        val result = spotifyRepo.searchTracksPaged(cleanQuery, region = region, offset = 0)
        result
          .onSuccess { page ->
            val withFullStreams = onlineCatalogRepo.ensurePlayableSpotifyTracks(page.tracks)
            _spotifyTracks.value = withFullStreams
            _spotifyArtists.value = page.artists
            _spotifyTotalMatches.value = maxOf(page.totalMatches, withFullStreams.size)
            _spotifyHasMore.value = page.hasMore
            spotifyNextOffset = page.nextOffset
          }
          .onFailure {
            onlineCatalogRepo
              .searchAsSpotifyTracksPaged(cleanQuery, region = region, offset = 0)
              .onSuccess { page ->
                _spotifyTracks.value = page.tracks
                _spotifyArtists.value = page.artists
                _spotifyTotalMatches.value = page.totalMatches
                _spotifyHasMore.value = page.hasMore
                spotifyNextOffset = page.nextOffset
              }
              .onFailure { err -> _spotifyError.value = err.localizedMessage ?: "Gagal memuat lagu penuh" }
          }
      } else {
        onlineCatalogRepo
          .searchAsSpotifyTracksPaged(cleanQuery, region = region, offset = 0)
          .onSuccess { page ->
            _spotifyTracks.value = page.tracks
            _spotifyArtists.value = page.artists
            _spotifyTotalMatches.value = page.totalMatches
            _spotifyHasMore.value = page.hasMore
            spotifyNextOffset = page.nextOffset
          }
          .onFailure { err -> _spotifyError.value = err.localizedMessage ?: "Gagal memuat katalog lagu penuh" }
      }
      _spotifyLoading.value = false
    }
  }

  fun loadMoreSpotify() {
    if (_spotifyLoadingMore.value || _spotifyLoading.value || !_spotifyHasMore.value) return
    viewModelScope.launch {
      _spotifyLoadingMore.value = true
      val queryToUse = lastSpotifySearchTerm
      val region = _catalogRegion.value
      val existingIds = _spotifyTracks.value.map { it.id }.toSet()
      if (isSpotifyCredentialsConfigured || isSpotifySignedIn()) {
        val result = spotifyRepo.searchTracksPaged(queryToUse, region = region, offset = spotifyNextOffset)
        result
          .onSuccess { page ->
            val withFullStreams = onlineCatalogRepo.ensurePlayableSpotifyTracks(page.tracks)
            val fresh = withFullStreams.filter { !existingIds.contains(it.id) }
            _spotifyTracks.value = _spotifyTracks.value + fresh
            _spotifyHasMore.value = page.hasMore && fresh.isNotEmpty()
            spotifyNextOffset = page.nextOffset
          }
          .onFailure {
            onlineCatalogRepo
              .searchAsSpotifyTracksPaged(queryToUse, region = region, offset = spotifyNextOffset)
              .onSuccess { page ->
                val fresh = page.tracks.filter { !existingIds.contains(it.id) }
                _spotifyTracks.value = _spotifyTracks.value + fresh
                _spotifyHasMore.value = page.hasMore && fresh.isNotEmpty()
                spotifyNextOffset = page.nextOffset
              }
          }
      } else {
        onlineCatalogRepo
          .searchAsSpotifyTracksPaged(queryToUse, region = region, offset = spotifyNextOffset)
          .onSuccess { page ->
            val fresh = page.tracks.filter { !existingIds.contains(it.id) }
            _spotifyTracks.value = _spotifyTracks.value + fresh
            _spotifyHasMore.value = page.hasMore && fresh.isNotEmpty()
            spotifyNextOffset = page.nextOffset
          }
      }
      _spotifyLoadingMore.value = false
    }
  }

  private fun isSpotifySignedIn(): Boolean = _spotifySignedIn.value

  fun loadSpotifySavedTracks() {
    viewModelScope.launch {
      _spotifyLoading.value = true
      _spotifyError.value = null
      val result = spotifyRepo.getUserSavedTracks()
      result
        .onSuccess { rawTracks ->
          val withFullStreams = onlineCatalogRepo.ensurePlayableSpotifyTracks(rawTracks)
          _spotifyTracks.value = withFullStreams
        }
        .onFailure { err -> _spotifyError.value = err.localizedMessage ?: "Gagal memuat lagu Spotify" }
      _spotifyLoading.value = false
    }
  }

  fun setCustomSpotifyClientId(clientId: String) {
    spotifyRepo.setCustomClientId(clientId)
  }

  fun createSpotifySignInIntent(): Intent? = spotifyRepo.buildSignInIntent()

  fun handleSpotifyCallbackUri(uri: Uri?) {
    if (uri == null || uri.scheme != "alunmusic" || uri.host != "spotify-callback") return
    val error = uri.getQueryParameter("error")
    if (!error.isNullOrBlank()) {
      _spotifyError.value = "Login Spotify dibatalkan: $error"
      return
    }
    if (!spotifyRepo.isValidCallbackState(uri.getQueryParameter("state"))) {
      _spotifyError.value = "Validasi sesi Spotify tidak cocok. Silakan coba login lagi."
      return
    }
    val code = uri.getQueryParameter("code") ?: return
    viewModelScope.launch {
      _spotifyLoading.value = true
      _spotifyError.value = null
      spotifyRepo
        .handleAuthCallback(code)
        .onSuccess { profile ->
          _spotifySignedIn.value = true
          _spotifyUserName.value = profile.displayName ?: profile.id
          loadSpotifySavedTracks()
        }
        .onFailure { err ->
          _spotifyError.value = err.localizedMessage ?: "Gagal masuk ke akun Spotify"
          _spotifyLoading.value = false
        }
    }
  }

  fun signOutSpotify() {
    spotifyRepo.signOut()
    _spotifySignedIn.value = false
    _spotifyUserName.value = null
  }

  fun previewSpotifyTrack(
    track: SpotifyTrackUi,
    onOpenSpotify: ((String) -> Unit)? = null,
  ) {
    viewModelScope.launch {
      val resolvedFull =
        if (!track.previewUrl.isNullOrBlank() && track.durationMs >= 60_000L) {
          track.previewUrl to track.durationMs
        } else {
          val match = onlineCatalogRepo.resolveFullLengthTrack(track.title, track.artist)
          if (match?.previewUrl != null && match.durationMs >= 60_000L) {
            match.previewUrl to maxOf(track.durationMs, match.durationMs)
          } else {
            null
          }
        }

      if (resolvedFull == null) {
        val url = track.spotifyUrl
        if (!url.isNullOrBlank() && onOpenSpotify != null) {
          onOpenSpotify(url)
        } else {
          _spotifyError.value = "Putar lagu penuh \"${track.title}\" langsung di aplikasi Spotify."
        }
        return@launch
      }

      val (audioUrl, fullDurationMs) = resolvedFull
      val fetchedLyrics =
        track.lyrics?.takeIf { it.isNotBlank() }
          ?: spotifyRepo.fetchLyrics(
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = fullDurationMs,
          )
      val previewSong =
        SongEntity(
          id = 0L,
          title = track.title,
          artist = track.artist,
          album = track.album,
          genre = "Lagu Penuh",
          durationMs = fullDurationMs,
          audioUri = audioUrl,
          coverUri = track.coverUrl,
          accentHex = 0xFF1DB954,
          isFavorite = false,
          lyrics = fetchedLyrics,
          spotifyId = track.id,
          spotifyUrl = track.spotifyUrl,
        )
      _currentSong.value = previewSong
      audioPlayer.playSong(previewSong, startPlaying = true)
    }
  }

  fun importSpotifyTrack(
    track: SpotifyTrackUi,
    playAfterImport: Boolean = false,
    onResult: (String) -> Unit,
  ) {
    viewModelScope.launch {
      _importingSpotifyId.value = track.id
      val existing = withContext(Dispatchers.IO) { repository.getSongBySpotifyId(track.id) }
      if (existing != null) {
        _importingSpotifyId.value = null
        if (playAfterImport && !existing.audioUri.isNullOrBlank()) {
          playSong(existing)
        }
        onResult("\"${track.title}\" sudah ada di pustaka SQLite Alun")
        return@launch
      }

      val resolvedFull =
        if (!track.previewUrl.isNullOrBlank() && track.durationMs >= 60_000L) {
          track.previewUrl to track.durationMs
        } else {
          val match = onlineCatalogRepo.resolveFullLengthTrack(track.title, track.artist)
          if (match?.previewUrl != null && match.durationMs >= 60_000L) {
            match.previewUrl to maxOf(track.durationMs, match.durationMs)
          } else {
            null
          }
        }

      val finalDurationMs = resolvedFull?.second ?: maxOf(track.durationMs, 180_000L)
      val fetchedLyrics =
        track.lyrics?.takeIf { it.isNotBlank() }
          ?: spotifyRepo.fetchLyrics(
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = finalDurationMs,
          )

      val newSong =
        SongEntity(
          title = track.title,
          artist = track.artist,
          album = track.album,
          genre = "Lagu Penuh",
          durationMs = finalDurationMs,
          audioUri = resolvedFull?.first,
          coverUri = track.coverUrl,
          accentHex = 0xFF1DB954,
          isFavorite = false,
          lyrics = fetchedLyrics,
          spotifyId = track.id,
          spotifyUrl = track.spotifyUrl,
        )

      val saved =
        withContext(Dispatchers.IO) {
          val id = repository.insertSong(newSong)
          newSong.copy(id = id)
        }

      _importingSpotifyId.value = null
      if (playAfterImport && !saved.audioUri.isNullOrBlank()) {
        playSong(saved)
      }
      onResult(
        if (fetchedLyrics.isNotBlank()) "Lagu penuh \"${saved.title}\" + lirik ditambahkan ke Alun"
        else "Lagu penuh \"${saved.title}\" ditambahkan ke Alun"
      )
    }
  }

  fun playSong(song: SongEntity, queueOverride: List<SongEntity>? = null) {
    if (queueOverride != null && queueOverride.isNotEmpty()) {
      _queue.value = queueOverride
    } else if (_queue.value.none { it.id == song.id }) {
      _queue.value = allSongs.value
    }

    if (song.audioUri.isNullOrBlank() && song.audioResName.isNullOrBlank() && song.id > 0L) {
      _currentSong.value = song
      viewModelScope.launch {
        val hydrated = resolveFullSongAudioAndLyrics(song)
        if (!hydrated.audioUri.isNullOrBlank()) {
          withContext(Dispatchers.IO) { repository.updateSong(hydrated) }
          _currentSong.value = hydrated
          audioPlayer.playSong(hydrated, startPlaying = true)
          withContext(Dispatchers.IO) { repository.incrementPlayCount(hydrated.id) }
        } else {
          audioPlayer.playSong(song, startPlaying = true)
        }
      }
      return
    }

    _currentSong.value = song
    audioPlayer.playSong(song, startPlaying = true)
    if (song.id > 0L) {
      viewModelScope.launch(Dispatchers.IO) { repository.incrementPlayCount(song.id) }
    }
  }

  fun togglePlayPause() {
    val cur = _currentSong.value ?: allSongs.value.firstOrNull() ?: return
    if (_currentSong.value == null) {
      playSong(cur)
      return
    }
    if (durationMs.value <= 0L || (cur.audioUri.isNullOrBlank() && cur.audioResName.isNullOrBlank())) {
      playSong(cur)
    } else {
      audioPlayer.togglePlayPause()
    }
  }

  fun seekTo(ms: Long) {
    audioPlayer.seekTo(ms)
  }

  fun skipNext() {
    val list = _queue.value.ifEmpty { allSongs.value }
    if (list.isEmpty()) return
    val cur = _currentSong.value
    val nextSong =
      if (_shuffleEnabled.value && list.size > 1) {
        list.filter { it.id != cur?.id }.random()
      } else {
        val idx = list.indexOfFirst { it.id == cur?.id }
        val nextIdx = if (idx == -1 || idx + 1 >= list.size) 0 else idx + 1
        list[nextIdx]
      }
    playSong(nextSong)
  }

  fun skipPrevious() {
    if (positionMs.value > 3000L) {
      seekTo(0L)
      return
    }
    val list = _queue.value.ifEmpty { allSongs.value }
    if (list.isEmpty()) return
    val cur = _currentSong.value
    val idx = list.indexOfFirst { it.id == cur?.id }
    val prevIdx = if (idx <= 0) list.lastIndex else idx - 1
    playSong(list[prevIdx])
  }

  private fun handleTrackCompleted() {
    val list = _queue.value.ifEmpty { allSongs.value }
    val cur = _currentSong.value ?: return
    when (_repeatMode.value) {
      RepeatMode.ONE -> playSong(cur)
      RepeatMode.ALL -> skipNext()
      RepeatMode.OFF -> {
        val idx = list.indexOfFirst { it.id == cur.id }
        if (idx != -1 && idx + 1 < list.size) {
          skipNext()
        }
      }
    }
  }

  fun toggleShuffle() {
    _shuffleEnabled.value = !_shuffleEnabled.value
  }

  fun cycleRepeatMode() {
    _repeatMode.value =
      when (_repeatMode.value) {
        RepeatMode.OFF -> RepeatMode.ALL
        RepeatMode.ALL -> RepeatMode.ONE
        RepeatMode.ONE -> RepeatMode.OFF
      }
  }

  fun updateSearchQuery(query: String) {
    _searchQuery.value = query
  }

  fun clearPlayerError() {
    audioPlayer.clearError()
  }

  fun setAppearanceStyle(style: AppearanceStyle) {
    viewModelScope.launch { themePrefs.setAppearanceStyle(style) }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { themePrefs.setThemeMode(mode) }
  }

  fun setAppLanguage(language: AppLanguage) {
    viewModelScope.launch { themePrefs.setAppLanguage(language) }
  }

  fun setGlassBlurPercent(percent: Float) {
    viewModelScope.launch { themePrefs.setGlassBlurPercent(percent) }
  }

  fun setGuestMode(isGuest: Boolean) {
    viewModelScope.launch { themePrefs.setGuestMode(isGuest) }
  }

  fun setYtMusicConnected(connected: Boolean) {
    viewModelScope.launch { themePrefs.setYtMusicConnected(connected) }
  }

  fun syncSessionFavoriteOwner(ownerKey: String) {
    viewModelScope.launch(Dispatchers.IO) {
      val previousOwner = themePrefs.favoriteOwner.first()
      if (previousOwner != null && previousOwner != ownerKey) {
        repository.clearAllFavorites()
      }
      themePrefs.setFavoriteOwner(ownerKey)
    }
  }

  fun resetFavoritesOnSignOut() {
    viewModelScope.launch(Dispatchers.IO) {
      repository.clearAllFavorites()
      themePrefs.setFavoriteOwner(null)
    }
  }

  fun toggleFavorite(song: SongEntity) {
    if (song.id > 0L) {
      viewModelScope.launch(Dispatchers.IO) { repository.toggleFavorite(song) }
    } else {
      viewModelScope.launch {
        val saved =
          withContext(Dispatchers.IO) {
            val existing = song.spotifyId?.let { repository.getSongBySpotifyId(it) }
            if (existing != null) {
              repository.toggleFavorite(existing)
              existing.copy(isFavorite = !existing.isFavorite)
            } else {
              val toInsert = song.copy(isFavorite = true)
              val newId = repository.insertSong(toInsert)
              toInsert.copy(id = newId)
            }
          }
        if (_currentSong.value?.id == 0L && _currentSong.value?.title == saved.title) {
          _currentSong.value = saved
        }
      }
    }
  }

  fun saveSong(song: SongEntity, onSaved: ((SongEntity) -> Unit)? = null) {
    viewModelScope.launch {
      val savedSong =
        withContext(Dispatchers.IO) {
          val resolvedDuration =
            if (!song.audioUri.isNullOrBlank() && song.durationMs <= 0L) {
              extractAudioDuration(song.audioUri)
            } else {
              song.durationMs.takeIf { it > 0L } ?: 180_000L
            }
          val finalSong = song.copy(durationMs = resolvedDuration)
          if (finalSong.id == 0L) {
            val newId = repository.insertSong(finalSong)
            finalSong.copy(id = newId)
          } else {
            repository.updateSong(finalSong)
            finalSong
          }
        }
      if (_currentSong.value?.id == savedSong.id) {
        _currentSong.value = savedSong
      }
      onSaved?.invoke(savedSong)
    }
  }

  fun deleteSong(song: SongEntity) {
    viewModelScope.launch(Dispatchers.IO) { repository.deleteSong(song) }
  }

  fun createPlaylist(name: String, description: String, coverResName: String?) {
    viewModelScope.launch(Dispatchers.IO) {
      repository.createPlaylist(name.trim(), description.trim(), coverResName)
    }
  }

  fun renamePlaylist(playlist: PlaylistEntity, newName: String, newDesc: String) {
    viewModelScope.launch(Dispatchers.IO) {
      repository.renamePlaylist(playlist, newName.trim(), newDesc.trim())
    }
  }

  fun deletePlaylist(playlistId: Long) {
    viewModelScope.launch(Dispatchers.IO) { repository.deletePlaylist(playlistId) }
  }

  fun addSongToPlaylist(playlistId: Long, songId: Long) {
    viewModelScope.launch(Dispatchers.IO) { repository.addSongToPlaylist(playlistId, songId) }
  }

  fun removeSongFromPlaylist(playlistId: Long, songId: Long) {
    viewModelScope.launch(Dispatchers.IO) { repository.removeSongFromPlaylist(playlistId, songId) }
  }

  private fun extractAudioDuration(uriString: String): Long {
    if (uriString.startsWith("http://", ignoreCase = true) ||
      uriString.startsWith("https://", ignoreCase = true)
    ) {
      return 180_000L
    }
    val retriever = MediaMetadataRetriever()
    return try {
      retriever.setDataSource(getApplication(), Uri.parse(uriString))
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 180_000L
    } catch (_: Exception) {
      180_000L
    } finally {
      try {
        retriever.release()
      } catch (_: Exception) {
      }
    }
  }

  override fun onCleared() {
    super.onCleared()
    audioPlayer.release()
  }
}
