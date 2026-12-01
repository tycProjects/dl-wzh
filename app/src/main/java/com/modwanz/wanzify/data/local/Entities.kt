package com.modwanz.wanzify.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.modwanz.wanzify.data.model.Track
import com.modwanz.wanzify.data.model.TrackSource

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String,
    val mediaUri: String,
    val source: String,
    val isDownloadPermitted: Boolean,
    val youtubeVideoId: String?,
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toTrack() = Track(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        artworkUrl = artworkUrl,
        mediaUri = mediaUri,
        source = runCatching { TrackSource.valueOf(source) }.getOrDefault(TrackSource.LOCAL),
        isDownloadPermitted = isDownloadPermitted,
        youtubeVideoId = youtubeVideoId
    )

    companion object {
        fun fromTrack(track: Track) = FavoriteEntity(
            trackId = track.id,
            title = track.title,
            artist = track.artist,
            album = track.album,
            durationMs = track.durationMs,
            artworkUrl = track.artworkUrl,
            mediaUri = track.mediaUri,
            source = track.source.name,
            isDownloadPermitted = track.isDownloadPermitted,
            youtubeVideoId = track.youtubeVideoId
        )
    }
}

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlist_tracks", primaryKeys = ["playlistId", "trackId"])
data class PlaylistTrackEntity(
    val playlistId: Long,
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val artworkUrl: String,
    val mediaUri: String,
    val source: String,
    val youtubeVideoId: String?,
    val addedAt: Long = System.currentTimeMillis()
) {
    fun toTrack() = Track(
        id = trackId,
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        artworkUrl = artworkUrl,
        mediaUri = mediaUri,
        source = runCatching { TrackSource.valueOf(source) }.getOrDefault(TrackSource.LOCAL),
        youtubeVideoId = youtubeVideoId
    )
}

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val sourceUrl: String,
    val localFilePath: String,
    val artworkUrl: String,
    val totalBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val progress: Int = 0,
    val status: String = STATUS_QUEUED, // QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED
    val workId: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toTrack() = Track(
        id = "dl_$id",
        title = title,
        artist = artist,
        album = "Downloads",
        artworkUrl = artworkUrl,
        mediaUri = localFilePath,
        source = TrackSource.DOWNLOADED,
        isDownloadPermitted = false
    )

    companion object {
        const val STATUS_QUEUED = "QUEUED"
        const val STATUS_DOWNLOADING = "DOWNLOADING"
        const val STATUS_PAUSED = "PAUSED"
        const val STATUS_COMPLETED = "COMPLETED"
        const val STATUS_FAILED = "FAILED"
        const val STATUS_CANCELLED = "CANCELLED"
    }
}
