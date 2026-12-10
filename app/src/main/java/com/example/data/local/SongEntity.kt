package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "songs")
data class SongEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val artist: String,
  val album: String,
  val genre: String,
  val durationMs: Long,
  val audioResName: String? = null,
  val audioUri: String? = null,
  val coverResName: String? = null,
  val coverUri: String? = null,
  val accentHex: Long = 0xFFFA2D48,
  val lyrics: String = "",
  val isFavorite: Boolean = false,
  val playCount: Int = 0,
  val lastPlayedAt: Long = 0L,
  val spotifyId: String? = null,
  val spotifyUrl: String? = null,
  val isUserCreated: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
) {
  fun canEditByUser(): Boolean = isUserCreated
}
