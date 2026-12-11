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
