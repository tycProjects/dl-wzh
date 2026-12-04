package com.modwanz.wanzify.data.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

enum class TrackSource {
    LOCAL,
    DOWNLOADED,
    FREE_STREAM,
    YOUTUBE_OFFICIAL
}

enum class MediaType {
    AUDIO,
    VIDEO
}

@Parcelize
data class DownloadOption(
    val format: String,        // "MP3", "M4A", "MP4"
    val quality: String,       // "128 kbps", "192 kbps", "320 kbps", "360p", "720p", "Best Available"
    val mediaType: MediaType,
    val downloadUrl: String,
    val estimatedBytes: Long = 0L,
    val pairedAudioUrl: String = ""
) : Parcelable

@Parcelize
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "Unknown Album",
    val durationMs: Long = 0L,
    val artworkUrl: String = "",
    val mediaUri: String = "",
    val folderName: String = "",
    val source: TrackSource = TrackSource.LOCAL,
    val mediaType: MediaType = MediaType.AUDIO,
    val isDownloadPermitted: Boolean = false,
    val youtubeVideoId: String? = null,
    val availableDownloads: List<DownloadOption> = emptyList()
) : Parcelable
