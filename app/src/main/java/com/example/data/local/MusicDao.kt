package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface MusicDao {
  @Query("SELECT * FROM songs ORDER BY createdAt DESC")
  fun getAllSongs(): Flow<List<SongEntity>>

  @Query("SELECT * FROM songs ORDER BY createdAt DESC")
  suspend fun getAllSongsSnapshot(): List<SongEntity>

  @Query("SELECT * FROM songs WHERE isFavorite = 1 ORDER BY createdAt DESC")
  fun getFavoriteSongs(): Flow<List<SongEntity>>

  @Query(
    """
    SELECT * FROM songs
    WHERE title LIKE '%' || :query || '%'
       OR artist LIKE '%' || :query || '%'
       OR album LIKE '%' || :query || '%'
       OR genre LIKE '%' || :query || '%'
       OR lyrics LIKE '%' || :query || '%'
    ORDER BY playCount DESC, createdAt DESC
    """
  )
  fun searchSongs(query: String): Flow<List<SongEntity>>

  @Query("SELECT COUNT(*) FROM songs")
  suspend fun getSongCount(): Int

  @Query("SELECT * FROM songs WHERE id = :songId LIMIT 1")
  suspend fun getSongById(songId: Long): SongEntity?

  @Query("SELECT * FROM songs WHERE spotifyId = :spotifyId LIMIT 1")
  suspend fun getSongBySpotifyId(spotifyId: String): SongEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSong(song: SongEntity): Long

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertSongs(songs: List<SongEntity>): List<Long>

  @Update
  suspend fun updateSong(song: SongEntity)

  @Delete
  suspend fun deleteSong(song: SongEntity)

  @Query("DELETE FROM songs WHERE id = :songId")
  suspend fun deleteSongById(songId: Long)

  @Query("UPDATE songs SET isFavorite = :isFavorite WHERE id = :songId")
  suspend fun setFavorite(songId: Long, isFavorite: Boolean)

  @Query("UPDATE songs SET isFavorite = 0")
  suspend fun clearAllFavorites()

  @Query(
    """
    DELETE FROM songs
    WHERE audioUri LIKE '%audio-ssl.itunes.apple.com%'
       OR audioUri LIKE '%p.scdn.co/mp3-preview%'
       OR audioUri LIKE '%cdns-preview-%'
       OR audioUri LIKE '%dzcdn.net/stream/%'
       OR audioResName IN ('track_midnight_bloom', 'track_senja_akustik', 'track_neon_hujan', 'track_classic_vinyl', 'track_embun_pagi')
    """
  )
  suspend fun deleteShortPreviewSongs()

  @Query(
    """
    DELETE FROM songs
    WHERE audioResName IS NULL
      AND (audioUri IS NULL OR audioUri = '')
    """
  )
  suspend fun purgeLegacyNonSpotifySeededSongs()

  @Query("SELECT COUNT(*) FROM playlists")
  suspend fun getPlaylistCount(): Int

  @Query("UPDATE songs SET playCount = playCount + 1, lastPlayedAt = :playedAt WHERE id = :songId")
  suspend fun recordPlayback(songId: Long, playedAt: Long)

  @Query("SELECT * FROM songs WHERE lastPlayedAt > 0 ORDER BY lastPlayedAt DESC LIMIT 20")
  fun getRecentlyPlayedSongs(): Flow<List<SongEntity>>

  @Query("SELECT * FROM songs WHERE playCount > 0 ORDER BY playCount DESC, lastPlayedAt DESC LIMIT 20")
  fun getTopTracks(): Flow<List<SongEntity>>

  @Transaction
  @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
  fun getPlaylistsWithSongs(): Flow<List<PlaylistWithSongs>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun insertPlaylist(playlist: PlaylistEntity): Long

  @Update
  suspend fun updatePlaylist(playlist: PlaylistEntity)

  @Query("DELETE FROM playlists WHERE id = :playlistId")
  suspend fun deletePlaylistById(playlistId: Long)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun addSongToPlaylist(crossRef: PlaylistSongCrossRef)

  @Query("DELETE FROM playlist_song_cross_ref WHERE playlistId = :playlistId AND songId = :songId")
  suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long)
}
