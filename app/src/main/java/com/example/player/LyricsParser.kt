package com.example.player

import java.util.Locale

data class LyricLine(
  val timestampMs: Long,
  val text: String,
  val hasExplicitTimestamp: Boolean,
)

object LyricsParser {
  private val lrcRegex = Regex("""^\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\]\s*(.*)$""")

  fun parse(rawLyrics: String, totalDurationMs: Long): List<LyricLine> {
    val cleaned = rawLyrics.lines().map { it.trim() }.filter { it.isNotEmpty() }
    if (cleaned.isEmpty()) return emptyList()

    val parsedWithTimestamps =
      cleaned.mapNotNull { line ->
        val match = lrcRegex.matchEntire(line) ?: return@mapNotNull null
        val min = match.groupValues[1].toLongOrNull() ?: 0L
        val sec = match.groupValues[2].toLongOrNull() ?: 0L
        val fracRaw = match.groupValues[3]
        val millis =
          when (fracRaw.length) {
            0 -> 0L
            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
            else -> fracRaw.take(3).toLongOrNull() ?: 0L
          }
        val text = match.groupValues[4].trim()
        if (text.isEmpty()) null
        else LyricLine(timestampMs = (min * 60_000L) + (sec * 1_000L) + millis, text = text, true)
      }

    if (parsedWithTimestamps.isNotEmpty()) {
      return parsedWithTimestamps.sortedBy { it.timestampMs }
    }

    val safeDuration = maxOf(totalDurationMs, cleaned.size * 3_500L)
    val step = safeDuration / cleaned.size
    return cleaned.mapIndexed { index, text ->
      LyricLine(
        timestampMs = index * step,
        text = text,
        hasExplicitTimestamp = false,
      )
    }
  }

  fun findActiveIndex(lines: List<LyricLine>, positionMs: Long): Int {
    if (lines.isEmpty()) return -1
    var active = 0
    for (i in lines.indices) {
      if (positionMs >= lines[i].timestampMs) {
        active = i
      } else {
        break
      }
    }
    return active
  }

  fun formatTime(ms: Long): String {
    val safeMs = maxOf(0L, ms)
    val totalSeconds = safeMs / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
  }

  fun formatLrcTag(ms: Long): String {
    val safeMs = maxOf(0L, ms)
    val minutes = (safeMs / 60_000L)
    val seconds = (safeMs % 60_000L) / 1000L
    val centis = (safeMs % 1000L) / 10L
    return String.format(Locale.US, "[%02d:%02d.%02d]", minutes, seconds, centis)
  }
}
