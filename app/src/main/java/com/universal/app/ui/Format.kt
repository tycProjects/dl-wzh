package com.universal.app.ui

import java.text.DateFormat
import java.util.Date

fun formatSize(bytes: Long): String = when {
    bytes <= 0L -> "Taille inconnue"
    bytes >= 1L shl 30 -> "%.2f Go".format(bytes / 1073741824.0)
    bytes >= 1L shl 20 -> "%.1f Mo".format(bytes / 1048576.0)
    bytes >= 1024L -> "${bytes / 1024} Ko"
    else -> "$bytes o"
}

fun formatDate(ms: Long): String =
    DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

fun formatDuration(ms: Long): String {
    val min = ms / 60000
    return if (min >= 60) "${min / 60} h ${min % 60} min" else "$min min"
}
