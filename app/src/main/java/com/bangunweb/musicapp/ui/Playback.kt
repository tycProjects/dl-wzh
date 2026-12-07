package com.bangunweb.musicapp.ui

import android.content.Context
import com.bangunweb.musicapp.data.Track
import com.bangunweb.musicapp.playback.PlayerConnector

/** Satu pintu untuk memutar daftar lagu. Daftar baru menggantikan antrean sebelumnya. */
object Playback {

    fun play(context: Context, tracks: List<Track>, index: Int, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val start = index.coerceIn(0, tracks.size - 1)
        PlayerConnector.get(context) { c ->
            c.setMediaItems(tracks.map { it.toMediaItem() }, start, 0L)
            c.shuffleModeEnabled = shuffle
            c.prepare()
            c.play()
        }
    }
}
