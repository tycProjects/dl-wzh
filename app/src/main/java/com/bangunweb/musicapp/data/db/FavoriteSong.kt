package com.bangunweb.musicapp.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.bangunweb.musicapp.data.Track

@Entity(tableName = "favorites")
data class FavoriteSong(
    @PrimaryKey val songId: Long,
    val title: String,
    val artist: String,
    val album: String,
    val duration: Long,
    val uri: String,
    val albumArtUri: String?,
    val likedAt: Long = System.currentTimeMillis(),
    val playCount: Int = 0,
) {
    fun toTrack(): Track = Track(songId, title, artist, album, duration, uri)
}
