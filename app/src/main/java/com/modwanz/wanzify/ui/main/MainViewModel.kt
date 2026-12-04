package com.modwanz.wanzify.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.modwanz.wanzify.WanzifyApp
import com.modwanz.wanzify.data.local.DownloadEntity
import com.modwanz.wanzify.data.local.PlaylistEntity
import com.modwanz.wanzify.data.model.DownloadOption
import com.modwanz.wanzify.data.model.LibraryGroup
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.remote.LyricsApiClient
import com.modwanz.wanzify.data.remote.LyricsResult
import com.modwanz.wanzify.download.DownloadController
import com.modwanz.wanzify.player.MusicPlayerController
import com.modwanz.wanzify.util.NetworkMonitor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as WanzifyApp
    val repository = app.repository
    val prefs = app.prefs

    val playerController = MusicPlayerController(application)
    val downloadController = DownloadController(application, prefs, app.database)
    val networkMonitor = NetworkMonitor(application)

    // Home Discover States
    private val _featuredTracks = MutableStateFlow<List<Track>>(emptyList())
    val featuredTracks: StateFlow<List<Track>> = _featuredTracks.asStateFlow()

    private val _trendingYoutube = MutableStateFlow<List<Track>>(emptyList())
    val trendingYoutube: StateFlow<List<Track>> = _trendingYoutube.asStateFlow()

    private val _homeLoading = MutableStateFlow(false)
    val homeLoading: StateFlow<Boolean> = _homeLoading.asStateFlow()

    private val _youtubeError = MutableStateFlow<String?>(null)
    val youtubeError: StateFlow<String?> = _youtubeError.asStateFlow()

    // Search States
    private val _searchResults = MutableStateFlow<List<Track>>(emptyList())
    val searchResults: StateFlow<List<Track>> = _searchResults.asStateFlow()

    private val _searchLoading = MutableStateFlow(false)
    val searchLoading: StateFlow<Boolean> = _searchLoading.asStateFlow()

    private val _searchMessage = MutableStateFlow<String?>(null)
    val searchMessage: StateFlow<String?> = _searchMessage.asStateFlow()

    // Offline Local Library
    private val _localTracks = MutableStateFlow<List<Track>>(emptyList())
    val localTracks: StateFlow<List<Track>> = _localTracks.asStateFlow()

    // Detail View Context
    private val _detailTitle = MutableStateFlow("")
    val detailTitle: StateFlow<String> = _detailTitle.asStateFlow()

    private val _detailSubtitle = MutableStateFlow("")
    val detailSubtitle: StateFlow<String> = _detailSubtitle.asStateFlow()

    private val _detailTracks = MutableStateFlow<List<Track>>(emptyList())
    val detailTracks: StateFlow<List<Track>> = _detailTracks.asStateFlow()

    // Persistent YouTube Player States + Queue/History for Previous & Next
    private val _activeYoutubeTrack = MutableStateFlow<Track?>(null)
    val activeYoutubeTrack: StateFlow<Track?> = _activeYoutubeTrack.asStateFlow()

    private val _youtubeExpanded = MutableStateFlow(false)
    val youtubeExpanded: StateFlow<Boolean> = _youtubeExpanded.asStateFlow()

    private val _youtubeIsPlaying = MutableStateFlow(false)
    val youtubeIsPlaying: StateFlow<Boolean> = _youtubeIsPlaying.asStateFlow()

    private val _youtubePositionMs = MutableStateFlow(0L)
    val youtubePositionMs: StateFlow<Long> = _youtubePositionMs.asStateFlow()

    private val _youtubeDurationMs = MutableStateFlow(0L)
    val youtubeDurationMs: StateFlow<Long> = _youtubeDurationMs.asStateFlow()

    private val _youtubeLoopEnabled = MutableStateFlow(false)
    val youtubeLoopEnabled: StateFlow<Boolean> = _youtubeLoopEnabled.asStateFlow()

    private val _relatedYoutubeTracks = MutableStateFlow<List<Track>>(emptyList())
    val relatedYoutubeTracks: StateFlow<List<Track>> = _relatedYoutubeTracks.asStateFlow()

    private val _currentYoutubeLyrics = MutableStateFlow<LyricsResult?>(null)
    val currentYoutubeLyrics: StateFlow<LyricsResult?> = _currentYoutubeLyrics.asStateFlow()

    private val _youtubeLyricsLoading = MutableStateFlow(false)
    val youtubeLyricsLoading: StateFlow<Boolean> = _youtubeLyricsLoading.asStateFlow()

    // YouTube Queue & History Stack (powers Previous & Next!)
    private val ytQueue = mutableListOf<Track>()
    private var ytQueueIndex = -1

    // Picture-in-Picture State
    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    private var ytRelatedJob: Job? = null
    private var ytLyricsJob: Job? = null
    private var searchJob: Job? = null

    private val safeHandler = CoroutineExceptionHandler { _, throwable ->
        _searchLoading.value = false
        _homeLoading.value = false
        _searchMessage.value = throwable.localizedMessage ?: "An unexpected error occurred."
    }

    // Room Flows
    val favorites: StateFlow<List<Track>> = repository.observeFavorites()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val playlists: StateFlow<List<PlaylistEntity>> = repository.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val downloads: StateFlow<List<DownloadEntity>> = repository.observeDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), networkMonitor.isOnlineNow())

    init {
        playerController.connect()
        loadHomeData()
    }

    fun setPipMode(inPip: Boolean) {
        _isInPipMode.value = inPip
    }

    fun setYoutubeExpanded(expanded: Boolean) {
        _youtubeExpanded.value = expanded
    }

    fun setYoutubePlaying(playing: Boolean) {
        _youtubeIsPlaying.value = playing
    }

    fun updateYoutubePositionMs(posMs: Long) {
        _youtubePositionMs.value = posMs.coerceAtLeast(0L)
    }

    fun toggleYoutubeLoop(): Boolean {
        val next = !_youtubeLoopEnabled.value
        _youtubeLoopEnabled.value = next
        return next
    }

    /**
     * Records track into YouTube queue/history if not already at current index.
     */
    fun recordYoutubeQueue(tracks: List<Track>, startIndex: Int) {
        val ytOnly = tracks.filter { !it.youtubeVideoId.isNullOrBlank() }
        if (ytOnly.isEmpty()) return
        ytQueue.clear()
        ytQueue.addAll(ytOnly)
        ytQueueIndex = startIndex.coerceIn(0, ytQueue.lastIndex)
    }

    fun appendYoutubeHistory(track: Track) {
        if (ytQueueIndex in ytQueue.indices && ytQueue[ytQueueIndex].id == track.id) return
        val existingIdx = ytQueue.indexOfFirst { it.id == track.id }
        if (existingIdx >= 0) {
            ytQueueIndex = existingIdx
        } else {
            // Insert right after current index so Previous goes back cleanly
            val insertPos = (ytQueueIndex + 1).coerceIn(0, ytQueue.size)
            ytQueue.add(insertPos, track)
            ytQueueIndex = insertPos
        }
    }

    fun getPreviousYoutubeTrack(): Track? {
        if (ytQueueIndex > 0 && ytQueueIndex - 1 in ytQueue.indices) {
            ytQueueIndex--
            return ytQueue[ytQueueIndex]
        }
        return null
    }

    fun getNextYoutubeTrack(): Track? {
        if (ytQueueIndex + 1 in ytQueue.indices) {
            ytQueueIndex++
            return ytQueue[ytQueueIndex]
        }
        // Fallback to first unplayed related track
        val nextRelated = _relatedYoutubeTracks.value.firstOrNull { rel ->
            ytQueue.none { it.youtubeVideoId == rel.youtubeVideoId }
        } ?: _relatedYoutubeTracks.value.firstOrNull()

        if (nextRelated != null) {
            ytQueue.add(nextRelated)
            ytQueueIndex = ytQueue.lastIndex
            return nextRelated
        }
        return null
    }

    fun setActiveYoutubeTrack(track: Track?) {
        _activeYoutubeTrack.value = track
        _youtubePositionMs.value = 0L
        if (track == null) {
            _youtubeExpanded.value = false
            _youtubeIsPlaying.value = false
            _relatedYoutubeTracks.value = emptyList()
            _currentYoutubeLyrics.value = null
            return
        }

        appendYoutubeHistory(track)
        _youtubeExpanded.value = true
        _youtubeIsPlaying.value = true

        // Auto-fetch Synchronized Lyrics immediately (Spotify-style)
        ytLyricsJob?.cancel()
        ytLyricsJob = viewModelScope.launch {
            _youtubeLyricsLoading.value = true
            _currentYoutubeLyrics.value = null
            val lyrics = withContext(Dispatchers.IO) {
                LyricsApiClient.fetchAutomaticLyrics(track)
            }
            _currentYoutubeLyrics.value = lyrics
            _youtubeLyricsLoading.value = false
        }

        // Auto-fetch Related / Recommended YouTube Videos
        ytRelatedJob?.cancel()
        ytRelatedJob = viewModelScope.launch {
            val related = withContext(Dispatchers.IO) {
                repository.fetchRelatedYoutube(track)
            }
            _relatedYoutubeTracks.value = related
        }
    }

    fun loadHomeData() {
        viewModelScope.launch(safeHandler) {
            _homeLoading.value = true
            _featuredTracks.value = repository.getFeaturedPermittedTracks()

            if (networkMonitor.isOnlineNow()) {
                val audiusTrending = withContext(Dispatchers.IO) {
                    repository.fetchTrendingAudius().getOrDefault(emptyList())
                }
                if (audiusTrending.isNotEmpty()) {
                    _featuredTracks.value = (repository.getFeaturedPermittedTracks() + audiusTrending.take(10)).distinctBy { it.id }
                }
                val res = withContext(Dispatchers.IO) { repository.fetchTrendingYoutube() }
                res.onSuccess {
                    _trendingYoutube.value = it
                    _youtubeError.value = null
                }.onFailure {
                    _trendingYoutube.value = emptyList()
                    _youtubeError.value = it.message
                }
            } else {
                _youtubeError.value = "Offline mode: YouTube trending unavailable."
            }
            _homeLoading.value = false
        }
    }

    fun search(query: String, mode: SearchMode) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch(safeHandler) {
            val trimmed = query.trim()
            if (trimmed.isBlank() && mode == SearchMode.YOUTUBE) {
                _searchResults.value = emptyList()
                _searchMessage.value = "Type a song, artist, or album to search."
                _searchLoading.value = false
                return@launch
            }
            _searchLoading.value = true
            _searchMessage.value = null

            try {
                when (mode) {
                    SearchMode.YOUTUBE -> {
                        if (!networkMonitor.isOnlineNow()) {
                            _searchResults.value = emptyList()
                            _searchMessage.value = "No internet connection. Switch to Local Device tab."
                        } else {
                            val result = withContext(Dispatchers.IO) {
                                repository.searchYoutube(trimmed)
                            }
                            result.onSuccess { list ->
                                _searchResults.value = list
                                if (list.isEmpty()) {
                                    _searchMessage.value = "No YouTube results found for \"$trimmed\"."
                                }
                            }.onFailure { err ->
                                _searchResults.value = emptyList()
                                _searchMessage.value = err.message ?: "Unable to search YouTube right now."
                            }
                        }
                    }
                    SearchMode.FREE_CATALOG -> {
                        val ccMatches = repository.searchPermittedCatalog(trimmed)
                        val audiusMatches = if (networkMonitor.isOnlineNow()) {
                            withContext(Dispatchers.IO) {
                                if (trimmed.isBlank()) {
                                    repository.fetchTrendingAudius().getOrDefault(emptyList())
                                } else {
                                    repository.searchAudius(trimmed).getOrDefault(emptyList())
                                }
                            }
                        } else emptyList()
                        val combined = (ccMatches + audiusMatches).distinctBy { it.id }
                        _searchResults.value = combined
                        if (combined.isEmpty()) {
                            _searchMessage.value = if (networkMonitor.isOnlineNow()) {
                                "No downloadable MP3/MP4 tracks matched \"$trimmed\"."
                            } else {
                                "Offline mode: showing local catalog only."
                            }
                        }
                    }
                    SearchMode.LOCAL -> {
                        if (_localTracks.value.isEmpty()) {
                            _localTracks.value = withContext(Dispatchers.IO) { repository.scanLocalAudio() }
                        }
                        val q = trimmed.lowercase()
                        val list = _localTracks.value.filter {
                            it.title.lowercase().contains(q) ||
                                it.artist.lowercase().contains(q) ||
                                it.album.lowercase().contains(q)
                        }
                        _searchResults.value = list
                        if (list.isEmpty()) _searchMessage.value = "No local songs matched \"$trimmed\"."
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _searchResults.value = emptyList()
                _searchMessage.value = e.localizedMessage ?: "Search failed. Please try again."
            } finally {
                _searchLoading.value = false
            }
        }
    }

    fun scanLocalMusic() {
        viewModelScope.launch {
            _localTracks.value = repository.scanLocalAudio()
        }
    }

    fun getArtistsGroups(): List<LibraryGroup> =
        _localTracks.value.groupBy { it.artist }.map { (artist, list) ->
            LibraryGroup(artist, "${list.size} songs", "ARTIST", list)
        }.sortedBy { it.title }

    fun getAlbumsGroups(): List<LibraryGroup> =
        _localTracks.value.groupBy { it.album }.map { (album, list) ->
            LibraryGroup(album, "${list.size} songs • ${list.firstOrNull()?.artist.orEmpty()}", "ALBUM", list)
        }.sortedBy { it.title }

    fun getFolderGroups(): List<LibraryGroup> =
        _localTracks.value.groupBy { it.folderName }.map { (folder, list) ->
            LibraryGroup(folder, "${list.size} audio files", "FOLDER", list)
        }.sortedBy { it.title }

    fun openDetailCollection(title: String, subtitle: String, tracks: List<Track>) {
        _detailTitle.value = title
        _detailSubtitle.value = subtitle
        _detailTracks.value = tracks
    }

    fun openPlaylistDetail(playlist: PlaylistEntity, onReady: () -> Unit) {
        viewModelScope.launch {
            val tracks = repository.getPlaylistTracksSync(playlist.id)
            openDetailCollection(playlist.name, "Playlist • ${tracks.size} songs", tracks)
            onReady()
        }
    }

    fun playExoTrack(tracks: List<Track>, index: Int) {
        playerController.playTracks(tracks, index)
    }

    fun toggleFavorite(track: Track, onResult: ((Boolean) -> Unit)? = null) {
        viewModelScope.launch {
            val nowFav = repository.toggleFavorite(track)
            onResult?.invoke(nowFav)
        }
    }

    fun createPlaylist(name: String) {
        viewModelScope.launch {
            if (name.isNotBlank()) repository.createPlaylist(name.trim())
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repository.deletePlaylist(playlist)
        }
    }

    fun addTrackToPlaylist(playlistId: Long, track: Track) {
        viewModelScope.launch {
            repository.addTrackToPlaylist(playlistId, track)
        }
    }

    fun startPermittedDownload(track: Track, onMessage: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val msg = downloadController.startDownload(track)
            onMessage?.invoke(msg)
        }
    }

    fun startOptionDownload(track: Track, option: DownloadOption, onMessage: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            val msg = downloadController.startOptionDownload(track, option)
            onMessage?.invoke(msg)
        }
    }

    fun startDirectUrlDownload(
        title: String,
        artist: String,
        url: String,
        onMessage: ((String) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val msg = downloadController.startDirectUrlDownload(
                title = title.ifBlank { "Downloaded Media" },
                artist = artist.ifBlank { "Permitted Source" },
                url = url.trim()
            )
            onMessage?.invoke(msg)
        }
    }

    fun togglePauseResumeDownload(item: DownloadEntity) {
        viewModelScope.launch {
            if (item.status == DownloadEntity.STATUS_DOWNLOADING || item.status == DownloadEntity.STATUS_QUEUED) {
                downloadController.pauseDownload(item)
            } else if (item.status == DownloadEntity.STATUS_PAUSED || item.status == DownloadEntity.STATUS_FAILED) {
                downloadController.resumeDownload(item)
            }
        }
    }

    fun deleteDownload(item: DownloadEntity) {
        viewModelScope.launch {
            downloadController.cancelAndDelete(item)
        }
    }

    override fun onCleared() {
        playerController.release()
        super.onCleared()
    }

    enum class SearchMode {
        YOUTUBE, FREE_CATALOG, LOCAL
    }
}
