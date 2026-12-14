package com.faris.island.island

/**
 * The lyric line that is playing right now plus the time window it occupies.
 * [timed] is false when there is no timestamped line to show (the line is just the artist name).
 */
data class LyricSlot(
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val timed: Boolean
)

/**
 * Baris tambahan yang dibutuhkan lirik: 0 untuk satu sampai dua baris, lalu bertambah satu per baris
 * sampai batas [LYRIC_MAX_EXTRA_LINES] (total empat baris). Lirik yang lebih panjang dari itu dipotong
 * dengan elipsis, supaya kartu tetap masuk jendela gambar.
 */
const val LYRIC_MAX_EXTRA_LINES = 2
fun lyricExtraLinesFor(measuredLines: Int): Int = (measuredLines - 2).coerceIn(0, LYRIC_MAX_EXTRA_LINES)

/** Tinggi satu baris lirik (dp) untuk ukuran font lirik. Dipakai menambah tinggi kartu saat lirik tiga baris. */
fun lyricLineHeightDp(lyricFontSize: Int): Float = lyricFontSize.coerceIn(9, 22) * 1.3f
