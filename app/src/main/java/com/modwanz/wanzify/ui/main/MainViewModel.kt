package com.modwanz.wanzify.ui.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.modwanz.wanzify.WanzifyApp
import com.modwanz.wanzify.data.local.DownloadEntity
import com.modwanz.wanzify.data.local.PlaylistEntity
import com.modwanz.wanzify.data.model.LibraryGroup
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.remote.LyricsApiClient
import com.modwanz.wanzify.download.DownloadController
import com.modwanz.wanzify.player.MusicPlayerController
import com.modwanz.wanzify.util.NetworkMonitor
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

    // Detail View Context (Artist / Album / Folder / Playlist)
    private val _detailTitle = MutableStateFlow("")
    val detailTitle: StateFlow<String> = _detailTitle.asStateFlow()

    private val _detailSubtitle = MutableStateFlow("")
    val detailSubtitle: StateFlow<String> = _detailSubtitle.asStateFlow()

    private val _detailTracks = MutableStateFlow<List<Track>>(emptyList())
    val detailTracks: StateFlow<List<Track>> = _detailTracks.asStateFlow()

    // Persistent YouTube Player States (survives Back navigation!)
    private val _activeYoutubeTrack = MutableStateFlow<Track?>(null)
    val activeYoutubeTrack: StateFlow<Track?> = _activeYoutubeTrack.asStateFlow()

    private val _youtubeExpanded = MutableStateFlow(false)
    val youtubeExpanded: StateFlow<Boolean> = _youtubeExpanded.asStateFlow()

    private val _youtubeIsPlaying = MutableStateFlow(false)
    val youtubeIsPlaying: StateFlow<Boolean> = _youtubeIsPlaying.asStateFlow()

    private val _youtubeLoopEnabled = MutableStateFlow(false)
    val youtubeLoopEnabled: StateFlow<Boolean> = _youtubeLoopEnabled.asStateFlow()

    private val _relatedYoutubeTracks = MutableStateFlow<List<Track>>(emptyList())
    val relatedYoutubeTracks: StateFlow<List<Track>> = _relatedYoutubeTracks.asStateFlow()

    private val _currentYoutubeLyrics = MutableStateFlow<String?>(null)
    val currentYoutubeLyrics: StateFlow<String?> = _currentYoutubeLyrics.asStateFlow()

    private val _youtubeLyricsLoading = MutableStateFlow(false)
    val youtubeLyricsLoading: StateFlow<Boolean> = _youtubeLyricsLoading.asStateFlow()

    // Picture-in-Picture (Mini Popup) State
    private val _isInPipMode = MutableStateFlow(false)
    val isInPipMode: StateFlow<Boolean> = _isInPipMode.asStateFlow()

    private var ytRelatedJob: Job? = null
    private var ytLyricsJob: Job? = null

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

    fun toggleYoutubeLoop(): Boolean {
        val next = !_youtubeLoopEnabled.value
        _youtubeLoopEnabled.value = next
        return next
    }

    fun setActiveYoutubeTrack(track: Track?) {
        _activeYoutubeTrack.value = track
        if (track == null) {
            _youtubeExpanded.value = false
            _youtubeIsPlaying.value = false
            _relatedYoutubeTracks.value = emptyList()
            _currentYoutubeLyrics.value = null
            return
        }

        _youtubeExpanded.value = true
        _youtubeIsPlaying.value = true

        // Auto-fetch Lyrics immediately (Spotify-style)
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

        // Auto-fetch Related / Recommended YouTube Videos (Reference Image #3 style)
        ytRelatedJob?.cancel()
        ytRelatedJob = viewModelScope.launch {
            val related = withContext(Dispatchers.IO) {
                repository.fetchRelatedYoutube(track)
            }
            _relatedYoutubeTracks.value = related
        }
    }

    fun loadHomeData() {
        viewModelScope.launch {
            _homeLoading.value = true
            _featuredTracks.value = repository.getFeaturedPermittedTracks()

            if (networkMonitor.isOnlineNow()) {
                val res = repository.fetchTrendingYoutube()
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
        viewModelScope.launch {
            if (query.isBlank() && mode == SearchMode.YOUTUBE) {
                _searchResults.value = emptyList()
                _searchMessage.value = "Type a song, artist, or album to search."
                return@launch
            }
            _searchLoading.value = true
            _searchMessage.value = null

            when (mode) {
                SearchMode.YOUTUBE -> {
                    if (!networkMonitor.isOnlineNow()) {
                        _searchResults.value = emptyList()
                        _searchMessage.value = "No internet connection. Switch to Local Device tab."
                    } else {
                        repository.searchYoutube(query).onSuccess { list ->
                            _searchResults.value = list
                            if (list.isEmpty()) _searchMessage.value = "No YouTube results found for \"$query\"."
                        }.onFailure { err ->
                            _searchResults.value = emptyList()
                            _searchMessage.value = err.message ?: "YouTube API error"
                        }
                    }
                }
                SearchMode.FREE_CATALOG -> {
                    val list = repository.searchPermittedCatalog(query)
                    _searchResults.value = list
                    if (list.isEmpty()) _searchMessage.value = "No royalty-free tracks matched \"$query\"."
                }
                SearchMode.LOCAL -> {
                    if (_localTracks.value.isEmpty()) {
                        _localTracks.value = repository.scanLocalAudio()
                    }
                    val q = query.trim().lowercase()
                    val list = _localTracks.value.filter {
                        it.title.lowercase().contains(q) ||
                            it.artist.lowercase().contains(q) ||
                            it.album.lowercase().contains(q)
                    }
                    _searchResults.value = list
                    if (list.isEmpty()) _searchMessage.value = "No local songs matched \"$query\"."
                }
            }
            _searchLoading.value = false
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

    fun startPermittedDownload(track: Track) {
        viewModelScope.launch {
            downloadController.startDownload(track)
        }
    }

    fun startDirectUrlDownload(title: String, artist: String, url: String) {
        viewModelScope.launch {
            downloadController.startDirectUrlDownload(
                title = title.ifBlank { "Downloaded Audio" },
                artist = artist.ifBlank { "Permitted Source" },
                url = url.trim()
            )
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
