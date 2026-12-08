package com.hoangsub.app

data class SubtitleCue(val index: Int, val start: String, val end: String, val text: String)

object Srt {
    private val timePattern = Regex("(\\d{2}:\\d{2}:\\d{2},\\d{3})\\s*-->\\s*(\\d{2}:\\d{2}:\\d{2},\\d{3})")

    fun parse(source: String): List<SubtitleCue> {
        val normalized = source.removePrefix("\\uFEFF").replace("\r\n", "\n").replace('\r', '\n').trim()
        if (normalized.isBlank()) return emptyList()
        return normalized.split(Regex("\\n\\s*\\n")).mapNotNull { block ->
            val lines = block.lines()
            val timeIndex = lines.indexOfFirst { timePattern.containsMatchIn(it) }
            if (timeIndex < 0) return@mapNotNull null
            val match = timePattern.find(lines[timeIndex]) ?: return@mapNotNull null
            val number = lines.take(timeIndex).lastOrNull()?.trim()?.toIntOrNull()
                ?: (1)
            val body = lines.drop(timeIndex + 1).joinToString("\n").trim()
            SubtitleCue(number, match.groupValues[1], match.groupValues[2], body)
        }.mapIndexed { i, cue -> cue.copy(index = i + 1) }
    }

    fun serialize(cues: List<SubtitleCue>): String = cues.mapIndexed { i, cue ->
        "${i + 1}\n${cue.start} --> ${cue.end}\n${cue.text.trim()}"
    }.joinToString("\n\n").let { if (it.isBlank()) "" else "$it\n" }

    fun fixLineBreaks(cues: List<SubtitleCue>): List<SubtitleCue> = cues.map { cue ->
        cue.copy(text = cue.text.replace(Regex("[\\t ]+"), " ").replace(Regex("\\n{2,}"), "\n").trim())
    }
}
