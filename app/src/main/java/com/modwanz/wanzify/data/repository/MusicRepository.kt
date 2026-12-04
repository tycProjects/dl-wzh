package com.modwanz.wanzify.data.repository

import android.content.Context
import androidx.core.text.HtmlCompat
import com.modwanz.wanzify.data.local.*
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.model.TrackSource
import com.modwanz.wanzify.data.remote.AudiusApiClient
import com.modwanz.wanzify.data.remote.LyricsApiClient
import com.modwanz.wanzify.data.remote.PermittedAudioCatalog
import com.modwanz.wanzify.data.remote.YoutubeApiService
import com.modwanz.wanzify.util.FormatUtils
import com.modwanz.wanzify.util.SecureKeyProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MusicRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val youtubeApi: YoutubeApiService,
    private val localScanner: LocalMusicScanner,
    private val prefs: PrefsManager
) {
    private fun decodeHtml(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return HtmlCompat.fromHtml(raw, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
    }

    // --- Online YouTube Official Data API v3 ---
    suspend fun fetchTrendingYoutube(): Result<List<Track>> {
        val key = SecureKeyProvider.getYoutubeApiKey()
        if (key.isBlank()) {
            return Result.failure(IllegalStateException("YouTube API Key not configured"))
        }
        return runCatching {
            val response = youtubeApi.getPopularMusicVideos(apiKey = key)
            response.items.orEmpty()
                .filter { it.status?.embeddable != false }
                .mapNotNull { item ->
                    val videoId = item.id ?: return@mapNotNull null
                    val snippet = item.snippet ?: return@mapNotNull null
                    Track(
                        id = "yt_$videoId",
                        title = decodeHtml(snippet.title),
                        artist = decodeHtml(snippet.channelTitle),
                        album = "YouTube Music",
                        durationMs = FormatUtils.parseIso8601Duration(item.contentDetails?.duration),
                        artworkUrl = snippet.thumbnails?.bestUrl().orEmpty(),
                        mediaUri = "https://www.youtube.com/watch?v=$videoId",
                        source = TrackSource.YOUTUBE_OFFICIAL,
                        isDownloadPermitted = false,
                        youtubeVideoId = videoId
                    )
                }
        }
    }

    suspend fun searchYoutube(query: String): Result<List<Track>> {
        val key = SecureKeyProvider.getYoutubeApiKey()
        if (key.isBlank()) {
            return Result.failure(IllegalStateException("YouTube API service is temporarily unavailable"))
        }
        return runCatching {
            val searchResp = youtubeApi.searchMusic(query = query, apiKey = key)
            val ids = searchResp.items.orEmpty().mapNotNull { it.id?.videoId }.joinToString(",")
            val durations = if (ids.isNotBlank()) {
                youtubeApi.getVideoDetails(ids = ids, apiKey = key).items.orEmpty().associate {
                    it.id.orEmpty() to FormatUtils.parseIso8601Duration(it.contentDetails?.duration)
                }
            } else emptyMap()

            searchResp.items.orEmpty().mapNotNull { item ->
                val videoId = item.id?.videoId ?: return@mapNotNull null
                val snippet = item.snippet ?: return@mapNotNull null
                Track(
                    id = "yt_$videoId",
                    title = decodeHtml(snippet.title),
                    artist = decodeHtml(snippet.channelTitle),
                    album = "YouTube Music",
                    durationMs = durations[videoId] ?: 0L,
                    artworkUrl = snippet.thumbnails?.bestUrl().orEmpty(),
                    mediaUri = "https://www.youtube.com/watch?v=$videoId",
                    source = TrackSource.YOUTUBE_OFFICIAL,
                    isDownloadPermitted = false,
                    youtubeVideoId = videoId
                )
            }
        }
    }

    suspend fun fetchRelatedYoutube(currentTrack: Track): List<Track> {
        val parsed = LyricsApiClient.parseTrackInfo(currentTrack.title, currentTrack.artist)
        val q = when {
            parsed.artist.isNotBlank() -> "${parsed.artist} music"
            parsed.track.isNotBlank() -> parsed.track
            else -> "trending music"
        }
        return searchYoutube(q)
            .getOrDefault(emptyList())
            .filter { it.youtubeVideoId != currentTrack.youtubeVideoId }
            .take(12)
    }

    // --- Audius Open Music API (Direct MP3 Stream & Download) ---
    suspend fun searchAudius(query: String): Result<List<Track>> = AudiusApiClient.searchTracks(query)

    suspend fun fetchTrendingAudius(): Result<List<Track>> = AudiusApiClient.fetchTrendingTracks()

    // --- Free Permitted Catalog (CC Audio MP3 & Open Video MP4) ---
    fun getFeaturedPermittedTracks(): List<Track> = PermittedAudioCatalog.featuredTracks

    fun searchPermittedCatalog(query: String): List<Track> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return PermittedAudioCatalog.featuredTracks
        return PermittedAudioCatalog.featuredTracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }

    // --- Local Offline Device Audio ---
    suspend fun scanLocalAudio(): List<Track> = localScanner.scanDeviceAudio()

    // --- Favorites (Room) ---
    fun observeFavorites(): Flow<List<Track>> =
        db.favoriteDao().observeAll().map { list -> list.map { it.toTrack() } }

    suspend fun isFavorite(trackId: String): Boolean = db.favoriteDao().isFavorite(trackId)

    suspend fun toggleFavorite(track: Track): Boolean {
        return if (db.favoriteDao().isFavorite(track.id)) {
            db.favoriteDao().deleteById(track.id)
            false
        } else {
            db.favoriteDao().insert(FavoriteEntity.fromTrack(track))
            true
        }
    }

    // --- Playlists (Room) ---
    fun observePlaylists(): Flow<List<PlaylistEntity>> = db.playlistDao().observeAllPlaylists()

    suspend fun createPlaylist(name: String): Long =
        db.playlistDao().insertPlaylist(PlaylistEntity(name = name))

    suspend fun deletePlaylist(playlist: PlaylistEntity) = db.playlistDao().deletePlaylist(playlist)

    suspend fun getPlaylistTrackCount(playlistId: Long): Int = db.playlistDao().countTracks(playlistId)

    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> =
        db.playlistDao().observeTracksForPlaylist(playlistId).map { list -> list.map { it.toTrack() } }

    suspend fun getPlaylistTracksSync(playlistId: Long): List<Track> =
        db.playlistDao().getTracksForPlaylistSync(playlistId).map { it.toTrack() }

    suspend fun addTrackToPlaylist(playlistId: Long, track: Track) {
        db.playlistDao().addTrackToPlaylist(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = track.id,
                title = track.title,
                artist = track.artist,
                album = track.album,
                durationMs = track.durationMs,
                artworkUrl = track.artworkUrl,
                mediaUri = track.mediaUri,
                source = track.source.name,
                youtubeVideoId = track.youtubeVideoId
            )
        )
    }

    // --- Downloads (Room) ---
    fun observeDownloads(): Flow<List<DownloadEntity>> = db.downloadDao().observeAll()

    suspend fun upsertDownload(entity: DownloadEntity) = db.downloadDao().upsert(entity)

    suspend fun updateDownloadStatus(id: String, status: String) = db.downloadDao().updateStatus(id, status)

    suspend fun deleteDownload(id: String) = db.downloadDao().deleteById(id)
}
