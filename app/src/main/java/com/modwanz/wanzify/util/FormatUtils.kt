package com.modwanz.wanzify.util

import java.util.Locale
import java.util.concurrent.TimeUnit

object FormatUtils {

    fun formatDuration(ms: Long): String {
        if (ms <= 0L) return "00:00"
        val minutes = TimeUnit.MILLISECONDS.toMinutes(ms)
        val seconds = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 KB"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return if (mb >= 1.0) {
            String.format(Locale.US, "%.2f MB", mb)
        } else {
            String.format(Locale.US, "%.0f KB", kb)
        }
    }

    fun parseIso8601Duration(iso: String?): Long {
        if (iso.isNullOrBlank()) return 0L
        var hours = 0L
        var minutes = 0L
        var seconds = 0L
        val regex = Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""")
        val match = regex.find(iso) ?: return 0L
        hours = match.groupValues[1].toLongOrNull() ?: 0L
        minutes = match.groupValues[2].toLongOrNull() ?: 0L
        seconds = match.groupValues[3].toLongOrNull() ?: 0L
        return (hours * 3600 + minutes * 60 + seconds) * 1000L
    }
}
