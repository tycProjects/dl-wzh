package com.example.ui

import android.app.Application
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.ActiveAccountSession
import com.example.data.local.AlunDatabase
import com.example.data.local.LocalAccountStore
import com.example.data.local.MusicRepository
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistWithSongs
import com.example.data.local.SongEntity
import com.example.data.local.ThemePreferences
import com.example.data.remote.AlbumBriefUi
import com.example.data.remote.ArtistDetailUi
import com.example.data.remote.CatalogRegion
import com.example.data.remote.CatalogShelfUi
import com.example.data.remote.ItunesMarket
import com.example.data.remote.ItunesSearchFilter
import com.example.data.remote.OnlineArtistUi
import com.example.data.remote.OnlineCatalogRepository
import com.example.data.remote.OnlineTrackUi
import com.example.data.remote.RadioStationUi
import com.example.data.remote.SpotifyArtistUi
import com.example.data.remote.SpotifyRepository
import com.example.data.remote.SpotifyTrackUi
import com.example.player.AlunAudioPlayer
import com.example.player.LyricLine
import com.example.player.LyricsParser
import com.example.player.QueueOps
import com.example.ui.theme.AppLanguage
import com.example.ui.theme.AppearanceStyle
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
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
  private val localAccountStore = LocalAccountStore(application)
  private val spotifyRepo = SpotifyRepository(application)
  private val onlineCatalogRepo = OnlineCatalogRepository(application)

  private val retriedRemoteSongIds = mutableSetOf<Long>()

  private val audioPlayer =
    AlunAudioPlayer(
      context = application,
      scope = viewModelScope,
      onTrackCompleted = { handleTrackCompleted() },
      onRemotePlaybackError = { failedSong -> handleRemotePlaybackFailure(failedSong) },
      onDurationResolved = { resolvedSong, actualDurationMs ->
        syncResolvedAudioDuration(resolvedSong, actualDurationMs)
      },
    )

  val allSongs: StateFlow<List<SongEntity>> =
    repository.allSongs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val favoriteSongs: StateFlow<List<SongEntity>> =
    repository.favoriteSongs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val recentlyPlayedSongs: StateFlow<List<SongEntity>> =
    repository.recentlyPlayedSongs.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val topTracks: StateFlow<List<SongEntity>> =
    repository.topTracks.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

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

  val gradientBackgroundEnabled: StateFlow<Boolean> =
    themePrefs.gradientBackgroundEnabled.stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      true,
    )

  val isGuestModeFlow = themePrefs.isGuestMode
  val ytMusicConnectedFlow = themePrefs.ytMusicConnected

  private val _optimisticAccountSession = MutableStateFlow<ActiveAccountSession?>(null)
  val localAccountSession: StateFlow<ActiveAccountSession?> =
    combine(localAccountStore.activeSession, _optimisticAccountSession) { stored, optimistic ->
        stored ?: optimistic
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  private val _currentSong = MutableStateFlow<SongEntity?>(null)
  val currentSong: StateFlow<SongEntity?> = _currentSong.asStateFlow()

  private val _queue = MutableStateFlow<List<SongEntity>>(emptyList())
  val queue: StateFlow<List<SongEntity>> = _queue.asStateFlow()

  private var sleepTimerJob: Job? = null
  private val _sleepTimerRemainingMs = MutableStateFlow<Long?>(null)
  val sleepTimerRemainingMs: StateFlow<Long?> = _sleepTimerRemainingMs.asStateFlow()

  private val _sleepTimerTotalMs = MutableStateFlow(0L)
  val sleepTimerTotalMs: StateFlow<Long> = _sleepTimerTotalMs.asStateFlow()

  private val _sleepTimerEndOfTrack = MutableStateFlow(false)
  val sleepTimerEndOfTrack: StateFlow<Boolean> = _sleepTimerEndOfTrack.asStateFlow()

  private val _sleepTimerEvent = MutableStateFlow<String?>(null)
  val sleepTimerEvent: StateFlow<String?> = _sleepTimerEvent.asStateFlow()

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

  private val _catalogRegion = MutableStateFlow(CatalogRegion.INDONESIA)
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
  private var fullSearchJob: Job? = null

  private val _fullError = MutableStateFlow<String?>(null)
  val fullError: StateFlow<String?> = _fullError.asStateFlow()

  private val _importingFullKey = MutableStateFlow<String?>(null)
  val importingFullKey: StateFlow<String?> = _importingFullKey.asStateFlow()

  private val _batchImportingIndonesia = MutableStateFlow(false)
  val batchImportingIndonesia: StateFlow<Boolean> = _batchImportingIndonesia.asStateFlow()
  private var indonesiaBatchWaveIndex = 2

  // Online Catalog State (10,000+ Indonesian & Global Full-Length Songs + Artists)
  private val _spotifyQuery = MutableStateFlow("Pop Indonesia")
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

  private val _spotifyTotalMatches = MutableStateFlow(0)
  val spotifyTotalMatches: StateFlow<Int> = _spotifyTotalMatches.asStateFlow()

  private var spotifyNextOffset = 0
  private var lastSpotifySearchTerm = "Pop Indonesia"
  private var spotifySearchJob: Job? = null

  private val _spotifyError = MutableStateFlow<String?>(null)
  val spotifyError: StateFlow<String?> = _spotifyError.asStateFlow()

  private val _spotifyUserName = MutableStateFlow(spotifyRepo.getUserDisplayName())
  val spotifyUserName: StateFlow<String?> = _spotifyUserName.asStateFlow()

  private val _spotifySignedIn = MutableStateFlow(spotifyRepo.isUserSignedIn())
  val spotifySignedIn: StateFlow<Boolean> = _spotifySignedIn.asStateFlow()

  private val _importingSpotifyId = MutableStateFlow<String?>(null)
  val importingSpotifyId: StateFlow<String?> = _importingSpotifyId.asStateFlow()

  // Multi-Section Home & Explore Shelves (iTunes Search API 600x600bb parallel fetch)
  private val _homeShelves = MutableStateFlow<List<CatalogShelfUi>>(emptyList())
  val homeShelves: StateFlow<List<CatalogShelfUi>> = _homeShelves.asStateFlow()

  private val _homeShelvesLoading = MutableStateFlow(false)
  val homeShelvesLoading: StateFlow<Boolean> = _homeShelvesLoading.asStateFlow()

  private val _homeShelvesError = MutableStateFlow<String?>(null)
  val homeShelvesError: StateFlow<String?> = _homeShelvesError.asStateFlow()

  private val _activeShelfId = MutableStateFlow<String?>(null)
  val activeShelf: StateFlow<CatalogShelfUi?> =
    combine(_homeShelves, _activeShelfId) { shelves, id ->
        if (id == null) null else shelves.firstOrNull { it.id == id }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

  // Live Cross-Country Global Search State (iTunes Search API: US, ID, KR, JP, GB)
  private val _liveMarket = MutableStateFlow(ItunesMarket.INDONESIA)
  val liveMarket: StateFlow<ItunesMarket> = _liveMarket.asStateFlow()

  private val _liveFilter = MutableStateFlow(ItunesSearchFilter.ALL)
  val liveFilter: StateFlow<ItunesSearchFilter> = _liveFilter.asStateFlow()

  private val _liveSearchTracks = MutableStateFlow<List<OnlineTrackUi>>(emptyList())
  val liveSearchTracks: StateFlow<List<OnlineTrackUi>> = _liveSearchTracks.asStateFlow()

  private val _liveSearchArtists = MutableStateFlow<List<OnlineArtistUi>>(emptyList())
  val liveSearchArtists: StateFlow<List<OnlineArtistUi>> = _liveSearchArtists.asStateFlow()

  private val _liveSearchLoading = MutableStateFlow(false)
  val liveSearchLoading: StateFlow<Boolean> = _liveSearchLoading.asStateFlow()

  private val _liveSearchLoadingMore = MutableStateFlow(false)
  val liveSearchLoadingMore: StateFlow<Boolean> = _liveSearchLoadingMore.asStateFlow()

  private val _liveSearchHasMore = MutableStateFlow(false)
  val liveSearchHasMore: StateFlow<Boolean> = _liveSearchHasMore.asStateFlow()

  private val _liveSearchError = MutableStateFlow<String?>(null)
  val liveSearchError: StateFlow<String?> = _liveSearchError.asStateFlow()

  private var liveSearchOffset = 0
  private var liveSearchDebounceJob: Job? = null
  private var liveSearchRequestJob: Job? = null

  // Artist Detail State
  private val _artistDetail = MutableStateFlow<ArtistDetailUi?>(null)
  val artistDetail: StateFlow<ArtistDetailUi?> = _artistDetail.asStateFlow()
  private var artistDetailJob: Job? = null

  // Single active playback prep job to prevent race/hang when rapidly switching songs
  private var activePlayJob: Job? = null
  private var lyricsFetchJob: Job? = null

  // Radio Live Stream State
  private val _radioStations = MutableStateFlow<List<RadioStationUi>>(emptyList())
  val radioStations: StateFlow<List<RadioStationUi>> = _radioStations.asStateFlow()

  private val _radioLoading = MutableStateFlow(false)
  val radioLoading: StateFlow<Boolean> = _radioLoading.asStateFlow()

  private val _radioError = MutableStateFlow<String?>(null)
  val radioError: StateFlow<String?> = _radioError.asStateFlow()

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

  private val _playbackErrorBanner = MutableStateFlow<String?>(null)
  val playbackErrorBanner: StateFlow<String?> = _playbackErrorBanner.asStateFlow()

  private val _lyricsRefreshing = MutableStateFlow(false)
  val lyricsRefreshing: StateFlow<Boolean> = _lyricsRefreshing.asStateFlow()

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
        // Delete 30s iTunes/Spotify/Deezer preview URLs and legacy demo clips, keeping full Audius & local tracks
        repository.deleteShortPreviewSongs()
        if (!themePrefs.spotifyCleanV2.first() ||
          !themePrefs.spotifyAudioRefreshV3.first() ||
          !themePrefs.audiusCatalogV4.first()
        ) {
          repository.purgeLegacyNonSpotifySeededSongs()
          themePrefs.markSpotifyCleanV2()
          themePrefs.markSpotifyAudioRefreshV3()
          themePrefs.markAudiusCatalogV4()
        }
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
        if ((!firstPlayable.audioUri.isNullOrBlank() &&
            !com.example.data.remote.CloudNetworkGuard.isSafeHttpUrl(firstPlayable.audioUri)) ||
          !firstPlayable.audioResName.isNullOrBlank()
        ) {
          audioPlayer.playSong(firstPlayable, startPlaying = false)
        } else {
          audioPlayer.loadMetadataOnly(firstPlayable)
        }
      }
      hydrateSpotifyLibrary()
      loadHomeShelves()
    }

    // Mirror player error messages to a persistent inline banner inside NowPlayingScreen until dismissed/retried/succeeded
    viewModelScope.launch {
      audioPlayer.errorMessage.collect { msg ->
        if (!msg.isNullOrBlank()) {
          _playbackErrorBanner.value = msg
        }
      }
    }
    viewModelScope.launch {
      audioPlayer.isPlaying.collect { playing ->
        if (playing) {
          _playbackErrorBanner.value = null
        }
      }
    }

    // Keep currentSong metadata & queue synced whenever SQLite updates (CRUD edits/deletes)
    viewModelScope.launch {
      allSongs.collect { songs ->
        if (songs.isNotEmpty()) {
          if (_queue.value.isEmpty()) {
            _queue.value = songs
          } else {
            val map = songs.associateBy { it.id }
            _queue.value =
              _queue.value
                .mapNotNull { queued -> if (queued.id == 0L) queued else map[queued.id] }
                .ifEmpty { songs }
          }
          val cur = _currentSong.value
          if (cur != null && cur.id != 0L) {
            val updated = songs.find { it.id == cur.id }
            if (updated != null) {
              _currentSong.value = updated
            } else {
              audioPlayer.pause()
              val next = songs.firstOrNull()
              _currentSong.value = next
              next?.let {
                if ((!it.audioUri.isNullOrBlank() &&
                    !com.example.data.remote.CloudNetworkGuard.isSafeHttpUrl(it.audioUri)) ||
                  !it.audioResName.isNullOrBlank()
                ) {
                  audioPlayer.playSong(it, startPlaying = false)
                } else {
                  audioPlayer.loadMetadataOnly(it)
                }
              }
            }
          } else if (cur == null) {
            val first = songs.firstOrNull()
            _currentSong.value = first
            first?.let {
              if ((!it.audioUri.isNullOrBlank() &&
                  !com.example.data.remote.CloudNetworkGuard.isSafeHttpUrl(it.audioUri)) ||
                !it.audioResName.isNullOrBlank()
              ) {
                audioPlayer.playSong(it, startPlaying = false)
              } else {
                audioPlayer.loadMetadataOnly(it)
              }
            }
          }
        } else {
          audioPlayer.pause()
          _currentSong.value = null
          _queue.value = emptyList()
        }
      }
    }
  }

  private fun hydrateSpotifyLibrary() {
    viewModelScope.launch(Dispatchers.IO) {
      val currentSongs = repository.allSongs.first()
      val existingKeys = currentSongs.map { "${it.title.lowercase()}|${it.artist.lowercase()}" }.toMutableSet()

      // 1. Always merge any user-defined tracks from assets/songs.json
      val customJsonSongs = onlineCatalogRepo.loadCustomSongsFromAssets()
      val freshCustomSongs =
        customJsonSongs.filter { s -> existingKeys.add("${s.title.lowercase()}|${s.artist.lowercase()}") }
      if (freshCustomSongs.isNotEmpty()) {
        repository.insertSongs(freshCustomSongs)
      }

      val existingPlayableCount =
        currentSongs.count {
          (!it.audioUri.isNullOrBlank() || !it.audioResName.isNullOrBlank()) &&
            !com.example.player.AudioSourcePolicy.isKnownPreviewUrl(it.audioUri)
        } + freshCustomSongs.size
      val needsIndonesiaHydration = !themePrefs.indonesiaCatalog10kV1.first()
      if (existingPlayableCount >= 60 && !needsIndonesiaHydration) {
        repository.ensureDefaultPlaylistsCreated()
        return@launch
      }

      // 2. Hydrate 60 full-length Indonesian tracks fast from rotating Audius waves
      val targetHydrateCount = if (needsIndonesiaHydration) 60 else 24
      val indonesiaBatch =
        onlineCatalogRepo
          .fetchIndonesianBatchForLibrary(
            targetCount = targetHydrateCount,
            startWaveIndex = 0,
            existingKeys = existingKeys,
            maxWavesToScan = 4,
          )
          .getOrNull()
          ?.first
          .orEmpty()

      val picks = mutableListOf<OnlineTrackUi>()
      for (track in indonesiaBatch) {
        val key = "${track.title.lowercase()}|${track.artist.lowercase()}"
        val playable = track.fullAudioUrl ?: track.previewUrl
        if (!playable.isNullOrBlank() && existingKeys.add(key)) {
          picks.add(track)
          if (picks.size >= targetHydrateCount) break
        }
      }

      if (picks.size < 16) {
        val fallbackQueries = listOf("Trending", "Pop", "Indie")
        val extraResults =
          coroutineScope {
            fallbackQueries
              .map { q ->
                async {
                  onlineCatalogRepo.searchFullLengthTracks(q, offset = 0, limit = 30).getOrNull().orEmpty()
                }
              }
              .awaitAll()
              .flatten()
          }
        for (track in extraResults) {
          val key = "${track.title.lowercase()}|${track.artist.lowercase()}"
          val playable = track.fullAudioUrl ?: track.previewUrl
          if (!playable.isNullOrBlank() && existingKeys.add(key)) {
            picks.add(track)
            if (picks.size >= targetHydrateCount) break
          }
        }
      }

      if (picks.isEmpty()) {
        repository.ensureDefaultPlaylistsCreated()
        return@launch
      }

      val now = System.currentTimeMillis()
      val accents = listOf(0xFF1DB954, 0xFFFA243C, 0xFF38BDF8, 0xFFE84C88, 0xFFF28B44, 0xFFD4A24C)
      val preparedSongs =
        picks.mapIndexed { index, track ->
          val playable = track.fullAudioUrl ?: track.previewUrl
          SongEntity(
            title = track.title,
            artist = track.artist,
            album = track.album,
            genre = track.genre.ifBlank { "Pop Indonesia" },
            durationMs = track.durationMs,
            audioUri = playable,
            coverUri = track.coverUrl,
            accentHex = accents[index % accents.size],
            isFavorite = false,
            spotifyId = track.externalKey,
            spotifyUrl = null,
            lyrics = track.lyrics.orEmpty(),
            createdAt = now + (picks.size - index) * 1000L,
          )
        }

      val insertedIds = repository.insertSongs(preparedSongs)
      themePrefs.markIndonesiaCatalog10kV1()
      repository.ensureDefaultPlaylistsCreated()

      // Non-blocking background lyrics enrichment so library shows immediately
      val savedForLyrics =
        preparedSongs.mapIndexedNotNull { idx, song ->
          val id = insertedIds.getOrNull(idx) ?: return@mapIndexedNotNull null
          if (id > 0L && song.lyrics.isBlank()) song.copy(id = id) else null
        }.take(24)
      if (savedForLyrics.isNotEmpty()) {
        val limiter = Semaphore(3)
        coroutineScope {
          savedForLyrics.map { song ->
            async {
              limiter.withPermit {
                val lrc =
                  onlineCatalogRepo.fetchLyrics(
                    title = song.title,
                    artist = song.artist,
                    album = song.album,
                    durationMs = song.durationMs,
                  )
                if (lrc.isNotBlank()) {
                  repository.updateSong(song.copy(lyrics = lrc))
                }
              }
            }
          }.awaitAll()
        }
      }
    }
  }

  private fun syncResolvedAudioDuration(song: SongEntity, actualDurationMs: Long) {
    if (actualDurationMs <= 0L || song.genre.equals("Radio", ignoreCase = true)) return
    val current = _currentSong.value
    if (QueueOps.sameSong(current, song) && current != null && current.durationMs != actualDurationMs) {
      _currentSong.value = current.copy(durationMs = actualDurationMs)
    }
    _queue.value =
      _queue.value.map { queued ->
        if (QueueOps.sameSong(queued, song) && queued.durationMs != actualDurationMs) {
          queued.copy(durationMs = actualDurationMs)
        } else {
          queued
        }
      }
    if (song.id > 0L && kotlin.math.abs(song.durationMs - actualDurationMs) > 1_000L) {
      viewModelScope.launch(Dispatchers.IO) {
        repository.updateSong(song.copy(durationMs = actualDurationMs))
      }
    }
  }

  private fun handleRemotePlaybackFailure(failedSong: SongEntity) {
    if (!com.example.data.remote.CloudNetworkGuard.isOnline(getApplication())) {
      audioPlayer.reportError(
        "Koneksi internet terputus. Tidak dapat memutar streaming \"${failedSong.title}\"."
      )
      return
    }
    audioPlayer.reportError(
      "Stream audio \"${failedSong.title}\" sedang bermasalah. Coba lagu lain atau impor audio lokal."
    )
  }

  private suspend fun resolveSpotifyMetadataAndLyrics(song: SongEntity): SongEntity {
    val fetchedMeta =
      if (song.coverUri.isNullOrBlank()) {
        onlineCatalogRepo.fetchTrackMetadata(song.title, song.artist)
      } else {
        null
      }
    val resolvedDuration = fetchedMeta?.durationMs ?: song.durationMs
    val fetchedLyrics =
      if (song.lyrics.isBlank()) {
        onlineCatalogRepo.fetchLyrics(
          title = fetchedMeta?.title ?: song.title,
          artist = fetchedMeta?.artist ?: song.artist,
          album = fetchedMeta?.album ?: song.album,
          durationMs = resolvedDuration,
        )
      } else {
        ""
      }
    return song.copy(
      coverUri = song.coverUri ?: fetchedMeta?.coverUrl,
      durationMs = resolvedDuration,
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
    if (_radioStations.value.isNotEmpty()) {
      loadRadioStations(force = true)
    }
  }

  fun loadRadioStations(force: Boolean = false) {
    if (_radioLoading.value) return
    if (!force && _radioStations.value.isNotEmpty()) return
    viewModelScope.launch {
      _radioLoading.value = true
      _radioError.value = null
      onlineCatalogRepo
        .fetchRadioStations(_catalogRegion.value)
        .onSuccess { list -> _radioStations.value = list }
        .onFailure { err -> _radioError.value = err.localizedMessage ?: "Gagal memuat stasiun radio" }
      _radioLoading.value = false
    }
  }

  fun playRadioStation(station: RadioStationUi) {
    val radioSong =
      SongEntity(
        id = 0L,
        title = station.name,
        artist = "${station.genre} • ${station.country}",
        album = "Live Radio",
        genre = "Radio",
        durationMs = 0L,
        audioUri = station.streamUrl,
        coverUri = station.artworkUrl,
        accentHex = 0xFFFA243C,
        isFavorite = false,
        spotifyUrl = null,
      )
    _currentSong.value = radioSong
    audioPlayer.playSong(radioSong, startPlaying = true)
  }

  fun updateFullQuery(query: String) {
    _fullQuery.value = query
  }

  fun searchFullLengthCatalog(query: String = _fullQuery.value) {
    fullSearchJob?.cancel()
    val launched =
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
            if (err !is kotlinx.coroutines.CancellationException) {
              _fullError.value = err.localizedMessage ?: "Gagal memuat katalog lagu penuh"
            }
          }
        _fullLoading.value = false
      }
    fullSearchJob = launched
  }

  fun loadMoreFullLengthCatalog() {
    if (_fullLoadingMore.value || _fullLoading.value || !_fullHasMore.value) return
    viewModelScope.launch {
      _fullLoadingMore.value = true
      val existingKeys = _fullTracks.value.map { "${it.title.lowercase()}|${it.artist.lowercase()}" }.toMutableSet()
      var offsetCursor = fullNextOffset
      var collectedFresh = emptyList<OnlineTrackUi>()
      var latestHasMore = _fullHasMore.value
      var attempts = 0
      while (attempts < 3 && latestHasMore && collectedFresh.isEmpty()) {
        val result =
          onlineCatalogRepo.searchFullLengthTracksPaged(
            lastFullQuery,
            region = _catalogRegion.value,
            offset = offsetCursor,
            limit = 50,
          )
        val page = result.getOrNull() ?: break
        val fresh =
          page.tracks.filter {
            existingKeys.add("${it.title.lowercase()}|${it.artist.lowercase()}")
          }
        collectedFresh = fresh
        latestHasMore = page.hasMore
        offsetCursor = page.nextOffset
        attempts++
      }
      if (collectedFresh.isNotEmpty()) {
        _fullTracks.value = _fullTracks.value + collectedFresh
      }
      _fullHasMore.value = latestHasMore
      fullNextOffset = offsetCursor
      _fullLoadingMore.value = false
    }
  }

  fun loadHomeShelves(forceRefresh: Boolean = false) {
    if (_homeShelvesLoading.value) return
    if (!forceRefresh && _homeShelves.value.isNotEmpty()) return
    viewModelScope.launch {
      _homeShelvesLoading.value = true
      _homeShelvesError.value = null
      onlineCatalogRepo
        .loadHomeShelvesParallel()
        .onSuccess { shelves ->
          _homeShelves.value = shelves.filter { it.tracks.isNotEmpty() }
          if (_homeShelves.value.isEmpty()) {
            _homeShelvesError.value = "Katalog online belum merespons. Ketuk Muat Ulang."
          }
        }
        .onFailure { err ->
          _homeShelvesError.value = err.localizedMessage ?: "Gagal memuat rak musik"
        }
      _homeShelvesLoading.value = false
    }
  }

  fun openShelf(shelfId: String) {
    _activeShelfId.value = shelfId
  }

  fun closeShelf() {
    _activeShelfId.value = null
  }

  fun loadMoreShelfTracks(shelfId: String) {
    val currentShelf = _homeShelves.value.firstOrNull { it.id == shelfId } ?: return
    if (currentShelf.isLoadingMore || !currentShelf.hasMore) return

    _homeShelves.value =
      _homeShelves.value.map { if (it.id == shelfId) it.copy(isLoadingMore = true) else it }

    viewModelScope.launch {
      onlineCatalogRepo
        .loadShelfNextPage(currentShelf)
        .onSuccess { page ->
          val latestShelf = _homeShelves.value.firstOrNull { it.id == shelfId } ?: currentShelf
          val seen = latestShelf.tracks.map { "${it.title.lowercase()}|${it.artist.lowercase()}" }.toMutableSet()
          val fresh = page.tracks.filter { seen.add("${it.title.lowercase()}|${it.artist.lowercase()}") }
          val updatedTracks = latestShelf.tracks + fresh
          _homeShelves.value =
            _homeShelves.value.map {
              if (it.id == shelfId) {
                it.copy(
                  tracks = updatedTracks,
                  nextOffset = page.nextOffset,
                  hasMore = page.hasMore && fresh.isNotEmpty(),
                  isLoadingMore = false,
                )
              } else it
            }
        }
        .onFailure {
          _homeShelves.value =
            _homeShelves.value.map { if (it.id == shelfId) it.copy(isLoadingMore = false) else it }
        }
    }
  }

  fun openArtistDetail(
    artistName: String,
    artistId: Long? = null,
    countryCode: String = _liveMarket.value.code,
  ) {
    val cleanName = artistName.substringBefore(",").substringBefore("&").trim().ifBlank { artistName.trim() }
    if (cleanName.isBlank()) return
    artistDetailJob?.cancel()
    _artistDetail.value =
      ArtistDetailUi(
        artistName = cleanName,
        artistId = artistId,
        isLoading = true,
      )
    artistDetailJob =
      viewModelScope.launch {
        onlineCatalogRepo
          .fetchArtistDetail(cleanName, artistId, countryCode)
          .onSuccess { detail ->
            _artistDetail.value = detail.copy(isLoading = false)
          }
          .onFailure { err ->
            if (err !is kotlinx.coroutines.CancellationException) {
              _artistDetail.value =
                ArtistDetailUi(
                  artistName = cleanName,
                  artistId = artistId,
                  isLoading = false,
                  errorMessage = err.localizedMessage ?: "Gagal memuat detail artis",
                )
            }
          }
      }
  }

  fun closeArtistDetail() {
    artistDetailJob?.cancel()
    _artistDetail.value = null
  }

  fun setLiveSearchMarket(market: ItunesMarket) {
    if (_liveMarket.value == market) return
    _liveMarket.value = market
    if (_searchQuery.value.isNotBlank()) {
      triggerLiveSearchNow(_searchQuery.value)
    }
  }

  fun setLiveSearchFilter(filter: ItunesSearchFilter) {
    if (_liveFilter.value == filter) return
    _liveFilter.value = filter
    if (_searchQuery.value.isNotBlank()) {
      triggerLiveSearchNow(_searchQuery.value)
    }
  }

  fun triggerLiveSearchNow(
    rawQuery: String = _searchQuery.value,
    fromDebounce: Boolean = false,
  ) {
    val clean = rawQuery.trim()
    if (!fromDebounce) {
      liveSearchDebounceJob?.cancel()
    }
    liveSearchRequestJob?.cancel()
    _liveSearchError.value = null
    if (clean.isBlank()) {
      _liveSearchTracks.value = emptyList()
      _liveSearchArtists.value = emptyList()
      _liveSearchHasMore.value = false
      _liveSearchLoading.value = false
      liveSearchOffset = 0
      return
    }
    liveSearchRequestJob =
      viewModelScope.launch {
        _liveSearchLoading.value = true
        _liveSearchTracks.value = emptyList()
        _liveSearchArtists.value = emptyList()
        _liveSearchHasMore.value = false
        liveSearchOffset = 0
        onlineCatalogRepo
          .searchItunesPaged(
            query = clean,
            countryCode = _liveMarket.value.code,
            filter = _liveFilter.value,
            offset = 0,
            limit = 35,
          )
          .onSuccess { page ->
            _liveSearchTracks.value = page.tracks
            _liveSearchArtists.value = page.artists
            _liveSearchHasMore.value = page.hasMore
            _liveSearchError.value = null
            liveSearchOffset = page.nextOffset
          }
          .onFailure { err ->
            if (err !is kotlinx.coroutines.CancellationException) {
              _liveSearchHasMore.value = false
              _liveSearchError.value =
                err.localizedMessage?.takeIf { it.isNotBlank() }
                  ?: "Gagal mencari lagu. Periksa koneksi internet Anda."
            }
          }
        _liveSearchLoading.value = false
      }
  }

  fun loadMoreLiveSearch() {
    val clean = _searchQuery.value.trim()
    if (clean.isBlank() || _liveSearchLoading.value || _liveSearchLoadingMore.value || !_liveSearchHasMore.value) {
      return
    }
    viewModelScope.launch {
      _liveSearchLoadingMore.value = true
      onlineCatalogRepo
        .searchItunesPaged(
          query = clean,
          countryCode = _liveMarket.value.code,
          filter = _liveFilter.value,
          offset = liveSearchOffset,
          limit = 35,
        )
        .onSuccess { page ->
          val seen =
            _liveSearchTracks.value.map { "${it.title.lowercase()}|${it.artist.lowercase()}" }.toMutableSet()
          val fresh = page.tracks.filter { seen.add("${it.title.lowercase()}|${it.artist.lowercase()}") }
          _liveSearchTracks.value = _liveSearchTracks.value + fresh
          _liveSearchHasMore.value = page.hasMore && fresh.isNotEmpty()
          liveSearchOffset = page.nextOffset
        }
      _liveSearchLoadingMore.value = false
    }
  }

  private fun OnlineTrackUi.toPlayableEntity(): SongEntity {
    val preferred =
      com.example.player.AudioSourcePolicy.selectPreferredAudioUrl(fullAudioUrl, previewUrl)
    val effectiveDur =
      com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
        audioUri = preferred,
        catalogDurationMs = durationMs,
        isExplicitPreview = !isFullLength,
      )
    return SongEntity(
      id = 0L,
      title = title,
      artist = artist,
      album = album,
      genre = genre.ifBlank { "Music" },
      durationMs = effectiveDur,
      audioUri = preferred,
      coverUri = coverUrl,
      accentHex = 0xFFFA243C,
      isFavorite = false,
      lyrics = lyrics.orEmpty(),
      spotifyId = externalKey,
      spotifyUrl = null,
    )
  }

  private fun SpotifyTrackUi.toPlayableEntity(): SongEntity {
    val preferred =
      com.example.player.AudioSourcePolicy.selectPreferredAudioUrl(fullAudioUrl, previewUrl)
    val effectiveDur =
      com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
        audioUri = preferred,
        catalogDurationMs = durationMs,
        isExplicitPreview = isPreviewOnly,
      )
    return SongEntity(
      id = 0L,
      title = title,
      artist = artist,
      album = album,
      genre = "Audius",
      durationMs = effectiveDur,
      audioUri = preferred,
      coverUri = coverUrl,
      accentHex = 0xFF1DB954,
      isFavorite = false,
      lyrics = lyrics.orEmpty(),
      spotifyId = id,
      spotifyUrl = null,
    )
  }

  fun playOnlineTrackInList(
    track: OnlineTrackUi,
    sourceList: List<OnlineTrackUi>,
    shuffleStart: Boolean = false,
  ) {
    activePlayJob?.cancel()
    _playbackErrorBanner.value = null
    val rawList = if (sourceList.isEmpty()) listOf(track) else sourceList
    val queueEntities = rawList.map { it.toPlayableEntity() }
    val orderedQueue = if (shuffleStart && queueEntities.size > 1) queueEntities.shuffled() else queueEntities
    val targetEntity =
      if (shuffleStart) orderedQueue.first()
      else orderedQueue.firstOrNull { it.spotifyId == track.externalKey } ?: track.toPlayableEntity()

    _queue.value = orderedQueue
    _currentSong.value = targetEntity

    activePlayJob =
      viewModelScope.launch {
        var resolvedSong = targetEntity
        if (resolvedSong.audioUri.isNullOrBlank() ||
          com.example.player.AudioSourcePolicy.isKnownPreviewUrl(resolvedSong.audioUri)
        ) {
          val fetched = onlineCatalogRepo.fetchTrackMetadata(track.title, track.artist)
          val fullOnly =
            com.example.player.AudioSourcePolicy.selectFullAudioOnly(
              fullAudioUrl = fetched?.fullAudioUrl,
              candidateUrl = fetched?.previewUrl,
            )
          if (fullOnly != null) {
            resolvedSong =
              resolvedSong.copy(
                audioUri = fullOnly,
                coverUri = resolvedSong.coverUri ?: fetched?.coverUrl,
                durationMs =
                  com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
                    audioUri = fullOnly,
                    catalogDurationMs = fetched?.durationMs ?: track.catalogDurationMs,
                    isExplicitPreview = false,
                  ),
              )
          }
        }
        if (!QueueOps.sameSong(_currentSong.value, resolvedSong)) return@launch
        _currentSong.value = resolvedSong
        _queue.value =
          _queue.value.map { q -> if (QueueOps.sameSong(q, resolvedSong)) resolvedSong else q }
        if (!resolvedSong.audioUri.isNullOrBlank()) {
          audioPlayer.playSong(resolvedSong, startPlaying = true)
          if (resolvedSong.lyrics.isBlank()) {
            val fetchedLyrics =
              onlineCatalogRepo.fetchLyrics(
                title = resolvedSong.title,
                artist = resolvedSong.artist,
                album = resolvedSong.album,
                durationMs = track.catalogDurationMs.takeIf { it > 45_000L } ?: 0L,
              )
            if (fetchedLyrics.isNotBlank() && QueueOps.sameSong(_currentSong.value, resolvedSong)) {
              val withLyrics = resolvedSong.copy(lyrics = fetchedLyrics)
              _currentSong.value = withLyrics
              _queue.value =
                _queue.value.map { q -> if (QueueOps.sameSong(q, withLyrics)) withLyrics else q }
            }
          }
        } else {
          audioPlayer.reportError("Audio penuh untuk \"${resolvedSong.title}\" belum tersedia saat ini.")
        }
      }
  }

  fun previewFullTrack(
    track: OnlineTrackUi,
    sourceList: List<OnlineTrackUi> = _fullTracks.value,
  ) {
    playOnlineTrackInList(track = track, sourceList = sourceList)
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
          durationMs = track.catalogDurationMs.takeIf { it > 45_000L } ?: 0L,
        )
      val directFull =
        com.example.player.AudioSourcePolicy.selectFullAudioOnly(track.fullAudioUrl, track.previewUrl)
      val resolvedMeta =
        if (directFull != null) null else onlineCatalogRepo.fetchTrackMetadata(track.title, track.artist)
      val resolvedAudio =
        directFull
          ?: com.example.player.AudioSourcePolicy.selectPreferredAudioUrl(
            resolvedMeta?.fullAudioUrl ?: track.fullAudioUrl,
            resolvedMeta?.previewUrl ?: track.previewUrl,
          )
      val isFullResolved = !com.example.player.AudioSourcePolicy.isKnownPreviewUrl(resolvedAudio)
      val effectiveDur =
        com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
          audioUri = resolvedAudio,
          catalogDurationMs = resolvedMeta?.durationMs?.takeIf { it > 45_000L } ?: track.catalogDurationMs,
          isExplicitPreview = !isFullResolved,
        )

      val newSong =
        SongEntity(
          title = track.title,
          artist = track.artist,
          album = track.album,
          genre = track.genre.ifBlank { "Audius" },
          durationMs = effectiveDur,
          audioUri = resolvedAudio,
          coverUri = track.coverUrl,
          accentHex = 0xFF1DB954,
          isFavorite = false,
          spotifyId = track.externalKey,
          spotifyUrl = null,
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
        if (fetchedLyrics.isNotBlank()) "Lagu Spotify \"${saved.title}\" + lirik ditambahkan ke Wavely"
        else "Lagu Spotify \"${saved.title}\" ditambahkan ke Wavely"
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
          isUserCreated = true,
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
    spotifySearchJob?.cancel()
    val launched =
      viewModelScope.launch {
        _spotifyLoading.value = true
        _spotifyError.value = null
        spotifyNextOffset = 0
        val region = _catalogRegion.value
        val cleanQuery =
          query.trim().ifBlank {
            when (region) {
              CatalogRegion.INDONESIA -> "Pop Indonesia"
              CatalogRegion.INTERNATIONAL -> "Trending"
              CatalogRegion.ALL_WORLD -> "Trending"
            }
          }
        lastSpotifySearchTerm = cleanQuery
        onlineCatalogRepo
          .searchAsSpotifyTracksPaged(cleanQuery, region = region, offset = 0)
          .onSuccess { page ->
            _spotifyTracks.value = page.tracks
            _spotifyArtists.value = page.artists
            _spotifyTotalMatches.value = page.tracks.size
            _spotifyHasMore.value = page.hasMore
            spotifyNextOffset = page.nextOffset
          }
          .onFailure { err ->
            if (err !is kotlinx.coroutines.CancellationException) {
              _spotifyError.value = err.localizedMessage ?: "Gagal memuat katalog lagu penuh Audius"
            }
          }
        _spotifyLoading.value = false
      }
    spotifySearchJob = launched
  }

  fun loadMoreSpotify() {
    if (_spotifyLoadingMore.value || _spotifyLoading.value || !_spotifyHasMore.value) return
    viewModelScope.launch {
      _spotifyLoadingMore.value = true
      val queryToUse = lastSpotifySearchTerm
      val region = _catalogRegion.value
      val existingKeys = _spotifyTracks.value.map { "${it.title.lowercase()}|${it.artist.lowercase()}" }.toMutableSet()
      var offsetCursor = spotifyNextOffset
      var collectedFresh = emptyList<SpotifyTrackUi>()
      var latestHasMore = _spotifyHasMore.value
      var attempts = 0
      while (attempts < 3 && latestHasMore && collectedFresh.isEmpty()) {
        val page =
          onlineCatalogRepo
            .searchAsSpotifyTracksPaged(queryToUse, region = region, offset = offsetCursor)
            .getOrNull() ?: break
        val fresh =
          page.tracks.filter {
            existingKeys.add("${it.title.lowercase()}|${it.artist.lowercase()}")
          }
        collectedFresh = fresh
        latestHasMore = page.hasMore
        offsetCursor = page.nextOffset
        attempts++
      }
      val updated = _spotifyTracks.value + collectedFresh
      _spotifyTracks.value = updated
      _spotifyTotalMatches.value = updated.size
      _spotifyHasMore.value = latestHasMore
      spotifyNextOffset = offsetCursor
      _spotifyLoadingMore.value = false
    }
  }

  fun importIndonesianBatchToLibrary(targetCount: Int = 50, onResult: (String) -> Unit) {
    if (_batchImportingIndonesia.value) return
    viewModelScope.launch {
      _batchImportingIndonesia.value = true
      val existingKeys =
        withContext(Dispatchers.IO) {
          repository.getAllSongsSnapshot()
            .map { "${it.title.lowercase()}|${it.artist.lowercase()}" }
            .toSet()
        }
      val batchResult =
        onlineCatalogRepo.fetchIndonesianBatchForLibrary(
          targetCount = targetCount,
          startWaveIndex = indonesiaBatchWaveIndex,
          existingKeys = existingKeys,
          maxWavesToScan = 6,
        )
      batchResult
        .onSuccess { (tracks, nextWave) ->
          indonesiaBatchWaveIndex =
            if (nextWave >= com.example.data.remote.IndonesianArtists.MAX_INDONESIAN_WAVE_PAGES) 0 else nextWave
          if (tracks.isEmpty()) {
            onResult("Tidak ditemukan lagu Indonesia baru pada gelombang ini. Coba lagi sebentar.")
          } else {
            val now = System.currentTimeMillis()
            val accents = listOf(0xFF1DB954, 0xFFFA243C, 0xFF38BDF8, 0xFFE84C88, 0xFFF28B44, 0xFFD4A24C)
            val entities =
              tracks.mapIndexed { idx, track ->
                SongEntity(
                  title = track.title,
                  artist = track.artist,
                  album = track.album,
                  genre = track.genre.ifBlank { "Pop Indonesia" },
                  durationMs = track.durationMs,
                  audioUri = track.fullAudioUrl ?: track.previewUrl,
                  coverUri = track.coverUrl,
                  accentHex = accents[idx % accents.size],
                  isFavorite = false,
                  spotifyId = track.externalKey,
                  spotifyUrl = null,
                  lyrics = track.lyrics.orEmpty(),
                  createdAt = now + (tracks.size - idx) * 100L,
                )
              }
            withContext(Dispatchers.IO) { repository.insertSongs(entities) }
            onResult("${entities.size} lagu penuh Indonesia ditambahkan ke Pustaka Wavely")
          }
        }
        .onFailure { err ->
          onResult(err.localizedMessage ?: "Gagal memuat batch lagu Indonesia")
        }
      _batchImportingIndonesia.value = false
    }
  }

  fun importSongsJsonUri(uri: Uri, onResult: (String) -> Unit) {
    viewModelScope.launch {
      val parsed =
        withContext(Dispatchers.IO) {
          val app = getApplication<Application>()
          val raw =
            runCatching {
              app.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            }.getOrDefault("")
          com.example.data.remote.CustomCatalogJsonParser.parseSongs(raw)
            .map { it.copy(isUserCreated = true) }
        }
      if (parsed.isEmpty()) {
        onResult("File JSON tidak berisi daftar lagu yang valid (butuh title, artist, audioUrl).")
        return@launch
      }
      val inserted =
        withContext(Dispatchers.IO) {
          val existingKeys =
            repository.getAllSongsSnapshot()
              .map { "${it.title.lowercase()}|${it.artist.lowercase()}" }
              .toSet()
          val fresh = parsed.filter { !existingKeys.contains("${it.title.lowercase()}|${it.artist.lowercase()}") }
          if (fresh.isEmpty()) emptyList()
          else {
            val ids = repository.insertSongs(fresh)
            fresh.mapIndexed { idx, s -> s.copy(id = ids.getOrElse(idx) { 0L }) }
          }
        }
      val toPlay = inserted.firstOrNull() ?: parsed.first()
      playSong(toPlay)
      onResult(
        if (inserted.isNotEmpty()) "${inserted.size} lagu dari songs.json berhasil ditambahkan & diputar"
        else "Lagu dari songs.json sudah ada di pustaka dan langsung diputar"
      )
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
          _spotifyTracks.value =
            onlineCatalogRepo.ensurePlayableSpotifyTracks(rawTracks).map { it.copy(spotifyUrl = null) }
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
    sourceList: List<SpotifyTrackUi> = _spotifyTracks.value,
  ) {
    activePlayJob?.cancel()
    _playbackErrorBanner.value = null
    val rawList = if (sourceList.isEmpty()) listOf(track) else sourceList
    val queueEntities = rawList.map { it.toPlayableEntity() }
    val initialSong = queueEntities.firstOrNull { it.spotifyId == track.id } ?: track.toPlayableEntity()
    _queue.value = queueEntities
    _currentSong.value = initialSong

    activePlayJob =
      viewModelScope.launch {
        val directFull =
          com.example.player.AudioSourcePolicy.selectFullAudioOnly(track.fullAudioUrl, track.previewUrl)
        val resolvedMeta =
          if (directFull != null) null
          else onlineCatalogRepo.fetchTrackMetadata(track.title, track.artist)
        val audioUrl =
          directFull
            ?: com.example.player.AudioSourcePolicy.selectPreferredAudioUrl(
              resolvedMeta?.fullAudioUrl ?: track.fullAudioUrl,
              resolvedMeta?.previewUrl ?: track.previewUrl,
            )
        val isPreviewClip = com.example.player.AudioSourcePolicy.isKnownPreviewUrl(audioUrl)
        val effectiveDur =
          com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
            audioUri = audioUrl,
            catalogDurationMs = resolvedMeta?.durationMs?.takeIf { it > 45_000L } ?: track.catalogDurationMs,
            isExplicitPreview = isPreviewClip,
          )
        val previewSong =
          initialSong.copy(
            durationMs = effectiveDur,
            audioUri = audioUrl,
            coverUri = track.coverUrl ?: resolvedMeta?.coverUrl,
          )
        if (!QueueOps.sameSong(_currentSong.value, previewSong)) return@launch
        _currentSong.value = previewSong
        if (!previewSong.audioUri.isNullOrBlank()) {
          audioPlayer.playSong(previewSong, startPlaying = true)
          if (previewSong.lyrics.isBlank()) {
            val fetchedLyrics =
              onlineCatalogRepo.fetchLyrics(
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.catalogDurationMs.takeIf { it > 45_000L } ?: 0L,
              )
            if (fetchedLyrics.isNotBlank() && QueueOps.sameSong(_currentSong.value, previewSong)) {
              val withLyrics = previewSong.copy(lyrics = fetchedLyrics)
              _currentSong.value = withLyrics
              _queue.value =
                _queue.value.map { q -> if (QueueOps.sameSong(q, withLyrics)) withLyrics else q }
            }
          }
        } else {
          audioPlayer.reportError("Audio penuh untuk \"${track.title}\" belum tersedia di server.")
        }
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
      if (existing != null &&
        !existing.audioUri.isNullOrBlank() &&
        !com.example.player.AudioSourcePolicy.isKnownPreviewUrl(existing.audioUri)
      ) {
        _importingSpotifyId.value = null
        if (playAfterImport) {
          playSong(existing)
        }
        onResult("\"${track.title}\" sudah ada di pustaka Wavely")
        return@launch
      }

      val directFull =
        com.example.player.AudioSourcePolicy.selectFullAudioOnly(track.fullAudioUrl, track.previewUrl)
      val resolvedMeta =
        if (directFull != null && !track.coverUrl.isNullOrBlank()) null
        else onlineCatalogRepo.fetchTrackMetadata(track.title, track.artist)
      val resolvedAudio =
        directFull
          ?: com.example.player.AudioSourcePolicy.selectPreferredAudioUrl(
            resolvedMeta?.fullAudioUrl ?: track.fullAudioUrl,
            resolvedMeta?.previewUrl ?: track.previewUrl,
          )
      val resolvedCover = track.coverUrl ?: resolvedMeta?.coverUrl
      val isPreviewClip = com.example.player.AudioSourcePolicy.isKnownPreviewUrl(resolvedAudio)
      val effectiveDur =
        com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
          audioUri = resolvedAudio,
          catalogDurationMs = resolvedMeta?.durationMs?.takeIf { it > 45_000L } ?: track.catalogDurationMs,
          isExplicitPreview = isPreviewClip,
        )
      val fetchedLyrics =
        track.lyrics?.takeIf { it.isNotBlank() }
          ?: onlineCatalogRepo.fetchLyrics(
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.catalogDurationMs.takeIf { it > 45_000L } ?: 0L,
          )

      val newSong =
        (existing ?: SongEntity(
          title = track.title,
          artist = track.artist,
          album = track.album,
          genre = "Audius",
          durationMs = effectiveDur,
          audioUri = resolvedAudio,
          coverUri = resolvedCover,
          accentHex = 0xFF1DB954,
          isFavorite = false,
          lyrics = fetchedLyrics,
          spotifyId = track.id,
          spotifyUrl = null,
        )).copy(
          durationMs = effectiveDur,
          audioUri = resolvedAudio ?: existing?.audioUri,
          coverUri = resolvedCover ?: existing?.coverUri,
          spotifyUrl = null,
          lyrics = fetchedLyrics.ifBlank { existing?.lyrics.orEmpty() },
        )

      val saved =
        withContext(Dispatchers.IO) {
          if (existing != null) {
            repository.updateSong(newSong)
            newSong
          } else {
            val id = repository.insertSong(newSong)
            newSong.copy(id = id)
          }
        }

      _importingSpotifyId.value = null
      if (playAfterImport) {
        playSong(saved)
      }
      onResult(
        if (fetchedLyrics.isNotBlank()) "Lagu penuh \"${saved.title}\" + lirik ditambahkan ke Wavely"
        else "Lagu penuh \"${saved.title}\" ditambahkan ke Wavely"
      )
    }
  }

  fun playSong(song: SongEntity, queueOverride: List<SongEntity>? = null) {
    activePlayJob?.cancel()
    lyricsFetchJob?.cancel()
    _playbackErrorBanner.value = null
    if (queueOverride != null && queueOverride.isNotEmpty()) {
      _queue.value = queueOverride
    } else if (_queue.value.none { QueueOps.sameSong(it, song) }) {
      val baseQueue = _queue.value.ifEmpty { allSongs.value }
      _queue.value = QueueOps.insertPlayNext(baseQueue, _currentSong.value, song)
    }

    _currentSong.value = song
    if (song.id > 0L) {
      viewModelScope.launch(Dispatchers.IO) { repository.recordPlayback(song.id) }
    }

    val hasNonPreviewAudio =
      (!song.audioUri.isNullOrBlank() &&
        !com.example.player.AudioSourcePolicy.isKnownPreviewUrl(song.audioUri)) ||
        !song.audioResName.isNullOrBlank()

    if (hasNonPreviewAudio) {
      audioPlayer.playSong(song, startPlaying = true)
      if (song.lyrics.isBlank() && !song.genre.equals("Radio", ignoreCase = true)) {
        lyricsFetchJob =
          viewModelScope.launch {
            val fetchedLyrics =
              onlineCatalogRepo.fetchLyrics(
                title = song.title,
                artist = song.artist,
                album = song.album,
                durationMs = song.durationMs,
              )
            if (fetchedLyrics.isNotBlank() && QueueOps.sameSong(_currentSong.value, song)) {
              val withLyrics = (_currentSong.value ?: song).copy(lyrics = fetchedLyrics)
              _currentSong.value = withLyrics
              _queue.value =
                _queue.value.map { q -> if (QueueOps.sameSong(q, withLyrics)) withLyrics else q }
              if (withLyrics.id > 0L) {
                withContext(Dispatchers.IO) { repository.updateSong(withLyrics) }
              }
            }
          }
      }
      return
    }

    // Resolve full-length audio stream + LRCLIB lyrics automatically inside Wavely
    audioPlayer.loadSpotifyMetadataOnly(song)
    activePlayJob =
      viewModelScope.launch {
        val fetchedMeta = onlineCatalogRepo.fetchTrackMetadata(song.title, song.artist)
        val hydratedBase = resolveSpotifyMetadataAndLyrics(song)
        val resolvedAudio =
          com.example.player.AudioSourcePolicy.selectFullAudioOnly(
            fullAudioUrl = fetchedMeta?.fullAudioUrl,
            candidateUrl = fetchedMeta?.previewUrl,
          ) ?: hydratedBase.audioUri
        val resolvedDuration =
          if (!resolvedAudio.isNullOrBlank()) {
            com.example.player.AudioSourcePolicy.resolveEffectiveDurationMs(
              audioUri = resolvedAudio,
              catalogDurationMs = fetchedMeta?.durationMs?.takeIf { it > 45_000L } ?: hydratedBase.durationMs,
              isExplicitPreview = com.example.player.AudioSourcePolicy.isKnownPreviewUrl(resolvedAudio),
            )
          } else {
            hydratedBase.durationMs
          }
        val hydrated =
          hydratedBase.copy(
            audioUri = resolvedAudio,
            durationMs = resolvedDuration,
            coverUri = hydratedBase.coverUri ?: fetchedMeta?.coverUrl,
            spotifyUrl = null,
          )
        if (hydrated != song && hydrated.id > 0L) {
          withContext(Dispatchers.IO) { repository.updateSong(hydrated) }
        }
        if (QueueOps.sameSong(_currentSong.value, hydrated)) {
          _currentSong.value = hydrated
          _queue.value =
            _queue.value.map { q -> if (QueueOps.sameSong(q, hydrated)) hydrated else q }
          if (!hydrated.audioUri.isNullOrBlank()) {
            audioPlayer.playSong(hydrated, startPlaying = true)
          } else {
            audioPlayer.reportError("Audio penuh untuk \"${hydrated.title}\" belum tersedia saat ini.")
          }
        }
      }
  }

  fun playNext(song: SongEntity) {
    val updated = QueueOps.insertPlayNext(_queue.value.ifEmpty { allSongs.value }, _currentSong.value, song)
    _queue.value = updated
  }

  fun addToQueueEnd(song: SongEntity) {
    val base = _queue.value.ifEmpty { allSongs.value }
    _queue.value = QueueOps.appendToEnd(base, song)
  }

  fun moveQueueItem(fromIndex: Int, toIndex: Int) {
    _queue.value = QueueOps.moveItem(_queue.value, fromIndex, toIndex)
  }

  fun removeFromQueue(index: Int) {
    val cur = _currentSong.value
    val target = _queue.value.getOrNull(index) ?: return
    if (QueueOps.sameSong(cur, target)) return
    _queue.value = QueueOps.removeAt(_queue.value, index)
  }

  fun clearUpcomingQueue() {
    _queue.value = QueueOps.clearUpcoming(_queue.value, _currentSong.value)
  }

  fun startSleepTimer(minutes: Int) {
    val clampedMinutes = minutes.coerceIn(1, 180)
    val totalMs = clampedMinutes * 60_000L
    sleepTimerJob?.cancel()
    _sleepTimerEndOfTrack.value = false
    _sleepTimerTotalMs.value = totalMs
    _sleepTimerRemainingMs.value = totalMs

    sleepTimerJob =
      viewModelScope.launch {
        val deadlineMs = System.currentTimeMillis() + totalMs
        while (true) {
          val remaining = deadlineMs - System.currentTimeMillis()
          if (remaining <= 0L) {
            _sleepTimerRemainingMs.value = null
            _sleepTimerTotalMs.value = 0L
            audioPlayer.pause()
            _sleepTimerEvent.value = "sleep_timer_finished"
            break
          }
          _sleepTimerRemainingMs.value = remaining
          delay(1000L)
        }
      }
  }

  fun addSleepTimerMinutes(extraMinutes: Int) {
    val currentRemaining = _sleepTimerRemainingMs.value
    if (currentRemaining == null) {
      startSleepTimer(extraMinutes)
      return
    }
    val nextTotal = maxOf(60_000L, currentRemaining + extraMinutes * 60_000L)
    val nextMinutes = ((nextTotal + 59_999L) / 60_000L).toInt()
    startSleepTimer(nextMinutes)
  }

  fun setSleepTimerEndOfTrack(enabled: Boolean) {
    if (enabled) {
      sleepTimerJob?.cancel()
      _sleepTimerRemainingMs.value = null
      _sleepTimerTotalMs.value = 0L
    }
    _sleepTimerEndOfTrack.value = enabled
  }

  fun cancelSleepTimer() {
    sleepTimerJob?.cancel()
    sleepTimerJob = null
    _sleepTimerRemainingMs.value = null
    _sleepTimerTotalMs.value = 0L
    _sleepTimerEndOfTrack.value = false
  }

  fun clearSleepTimerEvent() {
    _sleepTimerEvent.value = null
  }

  fun togglePlayPause() {
    val cur = _currentSong.value ?: allSongs.value.firstOrNull() ?: return
    if (_currentSong.value == null) {
      playSong(cur)
      return
    }
    if (cur.audioUri.isNullOrBlank() && cur.audioResName.isNullOrBlank()) {
      playSong(cur)
      return
    }
    if (!audioPlayer.hasLoadedPlayer() || (durationMs.value <= 0L && cur.genre != "Radio")) {
      playSong(cur)
    } else {
      val nowPlaying = audioPlayer.togglePlayPause()
      if (nowPlaying && cur.id > 0L && cur.lastPlayedAt == 0L) {
        viewModelScope.launch(Dispatchers.IO) { repository.recordPlayback(cur.id) }
      }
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
        list.filter { !QueueOps.sameSong(it, cur) }.random()
      } else {
        val idx = list.indexOfFirst { QueueOps.sameSong(it, cur) }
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
    val idx = list.indexOfFirst { QueueOps.sameSong(it, cur) }
    val prevIdx = if (idx <= 0) list.lastIndex else idx - 1
    playSong(list[prevIdx])
  }

  private fun handleTrackCompleted() {
    if (_sleepTimerEndOfTrack.value) {
      _sleepTimerEndOfTrack.value = false
      audioPlayer.pause()
      _sleepTimerEvent.value = "sleep_timer_finished"
      return
    }
    val list = _queue.value.ifEmpty { allSongs.value }
    val cur = _currentSong.value ?: return
    when (_repeatMode.value) {
      RepeatMode.ONE -> playSong(cur)
      RepeatMode.ALL -> skipNext()
      RepeatMode.OFF -> {
        val idx = list.indexOfFirst { QueueOps.sameSong(it, cur) }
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
    liveSearchDebounceJob?.cancel()
    val clean = query.trim()
    if (clean.isBlank()) {
      liveSearchRequestJob?.cancel()
      _liveSearchTracks.value = emptyList()
      _liveSearchArtists.value = emptyList()
      _liveSearchError.value = null
      _liveSearchHasMore.value = false
      _liveSearchLoading.value = false
      liveSearchOffset = 0
      return
    }
    liveSearchDebounceJob =
      viewModelScope.launch {
        delay(320L)
        triggerLiveSearchNow(clean, fromDebounce = true)
      }
  }

  fun clearPlayerError() {
    audioPlayer.clearError()
  }

  fun dismissPlaybackError() {
    _playbackErrorBanner.value = null
    audioPlayer.clearError()
  }

  fun retryCurrentPlayback() {
    _playbackErrorBanner.value = null
    audioPlayer.clearError()
    val cur = _currentSong.value ?: return
    if (!audioPlayer.retryPlayback()) {
      playSong(cur)
    } else if (cur.audioUri.isNullOrBlank() && cur.audioResName.isNullOrBlank()) {
      playSong(cur)
    }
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

  fun setGradientBackgroundEnabled(enabled: Boolean) {
    viewModelScope.launch { themePrefs.setGradientBackgroundEnabled(enabled) }
  }

  fun setGuestMode(isGuest: Boolean) {
    viewModelScope.launch { themePrefs.setGuestMode(isGuest) }
  }

  fun onAccountAuthenticated(session: ActiveAccountSession) {
    _optimisticAccountSession.value = session
    viewModelScope.launch {
      themePrefs.setGuestMode(false)
      if (!session.isFirebaseBacked) {
        localAccountStore.setActiveSession(session)
      } else {
        localAccountStore.clearActiveSession()
      }
    }
  }

  fun clearAccountSession() {
    _optimisticAccountSession.value = null
    viewModelScope.launch { localAccountStore.clearActiveSession() }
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

  fun saveSong(
    song: SongEntity,
    onSaved: ((SongEntity) -> Unit)? = null,
    onRejected: ((String) -> Unit)? = null,
  ) {
    viewModelScope.launch {
      var rejectedMsg: String? = null
      val savedSong: SongEntity? =
        withContext(Dispatchers.IO) {
          val resolvedDuration =
            if (!song.audioUri.isNullOrBlank() && song.durationMs <= 0L) {
              extractAudioDuration(song.audioUri)
            } else {
              song.durationMs.takeIf { it > 0L } ?: 180_000L
            }
          if (song.id == 0L) {
            val newUserSong = song.copy(durationMs = resolvedDuration, isUserCreated = true)
            val newId = repository.insertSong(newUserSong)
            newUserSong.copy(id = newId)
          } else {
            val existing = repository.getSongById(song.id)
            if (existing == null || !existing.isUserCreated) {
              rejectedMsg = "Lagu ini bukan buatan Anda sehingga tidak dapat diubah."
              null
            } else {
              val updatedUserSong =
                song.copy(
                  durationMs = resolvedDuration,
                  isUserCreated = true,
                  spotifyId = existing.spotifyId,
                  playCount = existing.playCount,
                  lastPlayedAt = existing.lastPlayedAt,
                )
              repository.updateSong(updatedUserSong)
              updatedUserSong
            }
          }
        }
      if (savedSong == null) {
        onRejected?.invoke(rejectedMsg ?: "Lagu ini tidak dapat diubah.")
        return@launch
      }
      if (_currentSong.value?.id == savedSong.id) {
        _currentSong.value = savedSong
      }
      onSaved?.invoke(savedSong)
    }
  }

  fun updateSongLyrics(
    song: SongEntity,
    rawLyrics: String,
    onSaved: (() -> Unit)? = null,
  ) {
    val cleanLyrics = rawLyrics.trim()
    val updatedSong = song.copy(lyrics = cleanLyrics)
    if (QueueOps.sameSong(_currentSong.value, updatedSong)) {
      _currentSong.value = (_currentSong.value ?: updatedSong).copy(lyrics = cleanLyrics)
    }
    _queue.value =
      _queue.value.map { queued ->
        if (QueueOps.sameSong(queued, updatedSong)) queued.copy(lyrics = cleanLyrics) else queued
      }
    if (song.id > 0L) {
      viewModelScope.launch(Dispatchers.IO) {
        val existing = repository.getSongById(song.id) ?: song
        repository.updateSong(existing.copy(lyrics = cleanLyrics))
      }
    }
    onSaved?.invoke()
  }

  fun refreshLyricsForCurrentSong(onResult: ((Boolean) -> Unit)? = null) {
    val song = _currentSong.value ?: return
    if (_lyricsRefreshing.value) return
    lyricsFetchJob?.cancel()
    lyricsFetchJob =
      viewModelScope.launch {
        _lyricsRefreshing.value = true
        val effectiveDur = maxOf(durationMs.value, song.durationMs)
        val fetched =
          onlineCatalogRepo.fetchLyrics(
            title = song.title,
            artist = song.artist,
            album = song.album,
            durationMs = effectiveDur,
          )
        if (fetched.isNotBlank()) {
          updateSongLyrics(song, fetched)
          onResult?.invoke(true)
        } else {
          onResult?.invoke(false)
        }
        _lyricsRefreshing.value = false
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
    sleepTimerJob?.cancel()
    audioPlayer.release()
  }
}
