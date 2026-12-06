package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Junction
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "playlists")
data class PlaylistEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  val description: String = "",
  val coverResName: String? = "img_cover_midnight_bloom",
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "playlist_song_cross_ref",
  primaryKeys = ["playlistId", "songId"],
  foreignKeys = [
    ForeignKey(
      entity = PlaylistEntity::class,
      parentColumns = ["id"],
      childColumns = ["playlistId"],
      onDelete = ForeignKey.CASCADE,
    ),
    ForeignKey(
      entity = SongEntity::class,
      parentColumns = ["id"],
      childColumns = ["songId"],
      onDelete = ForeignKey.CASCADE,
    ),
  ],
  indices = [Index(value = ["songId"])],
)
data class PlaylistSongCrossRef(
  val playlistId: Long,
  val songId: Long,
  val addedAt: Long = System.currentTimeMillis(),
)

data class PlaylistWithSongs(
  @Embedded val playlist: PlaylistEntity,
  @Relation(
    parentColumn = "id",
    entityColumn = "id",
    associateBy =
      Junction(
        value = PlaylistSongCrossRef::class,
        parentColumn = "playlistId",
        entityColumn = "songId",
      ),
  )
  val songs: List<SongEntity>,
)
