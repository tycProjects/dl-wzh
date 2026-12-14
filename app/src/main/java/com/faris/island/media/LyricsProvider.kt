package com.faris.island.media

import android.content.Context
import com.faris.island.core.LyricLine
import com.faris.island.engine.lyrics.LrcParser
import com.faris.island.engine.lyrics.LyricsService
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lirik per baris untuk listener. Pencarian dan parsing dikerjakan kode Java (com.faris.island.engine.lyrics).
 *
 * Hasil:
 *  - daftar kosong: pasti tidak ada lirik untuk lagu ini.
 *  - IOException: belum pasti (jaringan gagal). Listener mencoba lagi nanti.
 */
class LyricsProvider {
    suspend fun fetch(title: String, artist: String, durationMs: Long, playing: Boolean): List<LyricLine> =
        withContext(Dispatchers.IO) {
            if (!com.faris.island.core.BuildPolicy.ONLINE_LYRICS) return@withContext emptyList()
            if (!playing || title.isBlank()) return@withContext emptyList()
            val lrc = LyricsService.find(title, artist, durationMs)
            LrcParser.parse(lrc, durationMs).map { LyricLine(it.timeMs, it.text) }
        }

    companion object {
        fun init(context: Context) {
            LyricsService.init(File(context.applicationContext.filesDir, "lyrics"))
        }
    }
}
