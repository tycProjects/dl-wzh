package com.bangunweb.musicapp.data

import android.content.Context
import com.bangunweb.musicapp.data.db.AppDatabase
import com.bangunweb.musicapp.data.db.FavoriteSong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Sumber tunggal untuk My Playlist. Semua UI membaca dari sini, jadi status hati selalu sinkron. */
object Favorites {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    private val _all = MutableStateFlow<List<FavoriteSong>>(emptyList())
    val all: StateFlow<List<FavoriteSong>> = _all.asStateFlow()

    private val _ids = MutableStateFlow<Set<Long>>(emptySet())
    val ids: StateFlow<Set<Long>> = _ids.asStateFlow()

    @Synchronized
    fun start(context: Context) {
        if (started) return
        started = true
        val dao = AppDatabase.get(context).favoriteDao()
        scope.launch {
            dao.getAll().collect { list ->
                _all.value = list
                _ids.value = list.map { it.songId }.toSet()
            }
        }
    }

    fun isLiked(id: Long): Boolean = _ids.value.contains(id)

    /** Toggle suka. [onResult] dipanggil dengan status baru (true = disukai) di main thread. */
    fun toggle(context: Context, track: Track, onResult: (Boolean) -> Unit = {}) {
        val dao = AppDatabase.get(context).favoriteDao()
        val wasLiked = isLiked(track.id)
        scope.launch {
            if (wasLiked) {
                dao.remove(track.id)
            } else {
                dao.add(
                    FavoriteSong(
                        songId = track.id,
                        title = track.title,
                        artist = track.artist,
                        album = track.album,
                        duration = track.duration,
                        uri = track.uri,
                        albumArtUri = null
                    )
                )
            }
        }
        onResult(!wasLiked)
    }

    fun countPlay(context: Context, id: Long) {
        val dao = AppDatabase.get(context).favoriteDao()
        scope.launch { dao.incrementPlayCount(id) }
    }

    fun totalDuration(list: List<FavoriteSong>): Long = list.sumOf { it.duration }
}
