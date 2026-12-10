package com.example.data.local

import kotlinx.coroutines.flow.Flow

class MusicRepository(private val dao: MusicDao) {
  val allSongs: Flow<List<SongEntity>> = dao.getAllSongs()
  val favoriteSongs: Flow<List<SongEntity>> = dao.getFavoriteSongs()
  val recentlyPlayedSongs: Flow<List<SongEntity>> = dao.getRecentlyPlayedSongs()
  val topTracks: Flow<List<SongEntity>> = dao.getTopTracks()
  val playlistsWithSongs: Flow<List<PlaylistWithSongs>> = dao.getPlaylistsWithSongs()

  fun searchSongs(query: String): Flow<List<SongEntity>> = dao.searchSongs(query)

  suspend fun deleteShortPreviewSongs() {
    dao.deleteShortPreviewSongs()
  }

  suspend fun purgeLegacyNonSpotifySeededSongs() {
    dao.purgeLegacyNonSpotifySeededSongs()
  }

  suspend fun ensureDefaultPlaylistsCreated() {
    if (dao.getPlaylistCount() > 0) return
    val now = System.currentTimeMillis()
    val p1 =
      dao.insertPlaylist(
        PlaylistEntity(
          name = "Malam Tenang",
          description = "Pilihan lagu Spotify bernuansa tenang untuk menemani malam",
          coverResName = "img_cover_neon_hujan",
          createdAt = now - 2000L,
        )
      )
    val p2 =
      dao.insertPlaylist(
        PlaylistEntity(
          name = "Senja & Akustik",
          description = "Kumpulan lagu Spotify berdurasi penuh bernuansa hangat",
          coverResName = "img_cover_senja_akustik",
          createdAt = now - 1000L,
        )
      )
    val existing = dao.getAllSongsSnapshot()
    if (existing.size >= 4) {
      dao.addSongToPlaylist(PlaylistSongCrossRef(p1, existing[0].id))
      dao.addSongToPlaylist(PlaylistSongCrossRef(p1, existing[2].id))
      dao.addSongToPlaylist(PlaylistSongCrossRef(p2, existing[1].id))
      dao.addSongToPlaylist(PlaylistSongCrossRef(p2, existing[3].id))
    }
  }

  suspend fun seedPlaylistsIfEmpty(insertedIds: List<Long>) {
    val playlists = dao.getAllSongsSnapshot()
    if (dao.getPlaylistCount() == 0) {
      ensureDefaultPlaylistsCreated()
    }
    if (insertedIds.isEmpty() || playlists.isEmpty()) return
  }

  suspend fun getAllSongsSnapshot(): List<SongEntity> = dao.getAllSongsSnapshot()

  suspend fun getSongById(songId: Long): SongEntity? = dao.getSongById(songId)

  suspend fun getSongBySpotifyId(spotifyId: String): SongEntity? =
    dao.getSongBySpotifyId(spotifyId)

  suspend fun insertSong(song: SongEntity): Long = dao.insertSong(song)

  suspend fun insertSongs(songs: List<SongEntity>): List<Long> = dao.insertSongs(songs)

  suspend fun updateSong(song: SongEntity) = dao.updateSong(song)

  suspend fun deleteSong(song: SongEntity) = dao.deleteSong(song)

  suspend fun deleteSongById(songId: Long) = dao.deleteSongById(songId)

  suspend fun toggleFavorite(song: SongEntity) = dao.setFavorite(song.id, !song.isFavorite)

  suspend fun clearAllFavorites() = dao.clearAllFavorites()

  suspend fun recordPlayback(songId: Long, playedAt: Long = System.currentTimeMillis()) =
    dao.recordPlayback(songId, playedAt)

  suspend fun createPlaylist(name: String, description: String, coverResName: String?): Long =
    dao.insertPlaylist(
      PlaylistEntity(name = name, description = description, coverResName = coverResName)
    )

  suspend fun renamePlaylist(playlist: PlaylistEntity, newName: String, newDesc: String) =
    dao.updatePlaylist(playlist.copy(name = newName, description = newDesc))

  suspend fun deletePlaylist(playlistId: Long) = dao.deletePlaylistById(playlistId)

  suspend fun addSongToPlaylist(playlistId: Long, songId: Long) =
    dao.addSongToPlaylist(PlaylistSongCrossRef(playlistId, songId))

  suspend fun removeSongFromPlaylist(playlistId: Long, songId: Long) =
    dao.removeSongFromPlaylist(playlistId, songId)
}
