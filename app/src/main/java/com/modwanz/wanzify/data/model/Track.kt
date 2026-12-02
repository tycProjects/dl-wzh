package com.modwanz.wanzify.data.model

import android.os.Parcelable
import kotlinx.parcelize.Parcelize

enum class TrackSource {
    LOCAL,
    DOWNLOADED,
    FREE_STREAM,
    YOUTUBE_OFFICIAL
}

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
    val isDownloadPermitted: Boolean = false,
    val youtubeVideoId: String? = null
) : Parcelable
