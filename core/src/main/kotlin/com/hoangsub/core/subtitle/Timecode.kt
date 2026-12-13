package com.hoangsub.core.subtitle

import java.util.Locale
import kotlin.math.max

object Timecode {
    private val TIMECODE = Regex("""^(?:(\d{1,3}):)?(\d{1,2}):(\d{1,2})(?:[,.](\d{1,3}))?$""")

    /** Chấp nhận HH:MM:SS,mmm / HH:MM:SS.mmm / MM:SS,mmm / MM:SS. */
    fun parse(input: String): Long? {
        val value = input.trim()
        if (value.isEmpty()) return null
        val match = TIMECODE.matchEntire(value) ?: return null
        val groups = match.groupValues
        val hours = groups[1].toLongOrNull() ?: 0L
        val minutes = groups[2].toLongOrNull() ?: return null
        val seconds = groups[3].toLongOrNull() ?: return null
        if (minutes > 59 || seconds > 59) return null
        val millisText = if (groups.size > 4 && groups[4].isNotEmpty()) {
            groups[4].padEnd(3, '0').take(3)
        } else {
            "0"
        }
        val millis = millisText.toLongOrNull() ?: 0L
        return ((hours * 3600 + minutes * 60 + seconds) * 1000 + millis).coerceAtLeast(0)
    }

    /** Chấp nhận số giây, ví dụ "1.5" hoặc "-0.5" (dùng cho dịch thời gian). */
    fun parseOffsetSeconds(input: String): Long? =
        input.trim().replace(',', '.').toDoubleOrNull()?.let { (it * 1000).toLong() }

    fun formatSrt(ms: Long): String = format(ms, ',')

    fun formatVtt(ms: Long): String = format(ms, '.')

    private fun format(ms: Long, separator: Char): String {
        val safe = max(0L, ms)
        val hours = safe / 3_600_000
        val minutes = (safe % 3_600_000) / 60_000
        val seconds = (safe % 60_000) / 1000
        val millis = safe % 1000
        return String.format(
            Locale.US,
            "%02d:%02d:%02d%c%03d",
            hours,
            minutes,
            seconds,
            separator,
            millis,
        )
    }

    fun formatAss(ms: Long): String {
        val safe = max(0L, ms)
        val hours = safe / 3_600_000
        val minutes = (safe % 3_600_000) / 60_000
        val seconds = (safe % 60_000) / 1000
        val centis = (safe % 1000) / 10
        return String.format(Locale.US, "%d:%02d:%02d.%02d", hours, minutes, seconds, centis)
    }

    /** "1:23" hoặc "1:02:03" để hiển thị gọn. */
    fun formatClock(ms: Long): String {
        val totalSeconds = max(0L, ms) / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    /** "1:23,500" để hiển thị trong danh sách phụ đề. */
    fun formatCompact(ms: Long): String {
        val safe = max(0L, ms)
        val hours = safe / 3_600_000
        val minutes = (safe % 3_600_000) / 60_000
        val seconds = (safe % 60_000) / 1000
        val millis = safe % 1000
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d,%03d", hours, minutes, seconds, millis)
        } else {
            String.format(Locale.US, "%02d:%02d,%03d", minutes, seconds, millis)
        }
    }
}
