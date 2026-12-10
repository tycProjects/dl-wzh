package com.example.player

import java.util.Locale

data class LyricLine(
  val timestampMs: Long,
  val text: String,
  val hasExplicitTimestamp: Boolean,
)

object LyricsParser {
  private val lrcTagRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
  private val lrcOffsetRegex = Regex("""^\[offset:\s*([+-]?\d+)\s*]$""", RegexOption.IGNORE_CASE)
  private val lrcMetadataRegex = Regex("""^\[(ti|ar|al|au|lr|length|by|offset|re|ve):.*]$""", RegexOption.IGNORE_CASE)

  fun parse(rawLyrics: String, totalDurationMs: Long): List<LyricLine> {
    if (rawLyrics.isBlank()) return emptyList()
    var offsetMs = 0L
    val cleaned = mutableListOf<String>()
    for (rawLine in rawLyrics.lines()) {
      val trimmed = rawLine.trim()
      if (trimmed.isEmpty()) continue
      val offsetMatch = lrcOffsetRegex.matchEntire(trimmed)
      if (offsetMatch != null) {
        offsetMs = offsetMatch.groupValues[1].toLongOrNull() ?: 0L
        continue
      }
      if (!lrcMetadataRegex.matches(trimmed)) {
        cleaned.add(trimmed)
      }
    }
    if (cleaned.isEmpty()) return emptyList()

    val parsedWithTimestamps = mutableListOf<LyricLine>()
    for (line in cleaned) {
      val tags = mutableListOf<Long>()
      var cursor = 0
      while (cursor < line.length) {
        while (cursor < line.length && line[cursor].isWhitespace()) cursor++
        if (cursor >= line.length || line[cursor] != '[') break
        val match = lrcTagRegex.matchAt(line, cursor) ?: break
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
        tags.add(maxOf(0L, (min * 60_000L) + (sec * 1_000L) + millis + offsetMs))
        cursor = match.range.last + 1
      }
      if (tags.isEmpty()) continue
      val text = line.substring(cursor).trim()
      if (text.isNotEmpty()) {
        for (ts in tags) {
          parsedWithTimestamps.add(
            LyricLine(timestampMs = ts, text = text, hasExplicitTimestamp = true)
          )
        }
      }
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

  fun isSyncedLyrics(lines: List<LyricLine>): Boolean = lines.any { it.hasExplicitTimestamp }

  fun findActiveIndex(lines: List<LyricLine>, positionMs: Long): Int {
    if (lines.isEmpty() || !isSyncedLyrics(lines)) return -1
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
