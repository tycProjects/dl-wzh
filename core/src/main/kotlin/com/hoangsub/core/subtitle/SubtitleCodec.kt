package com.hoangsub.core.subtitle

import com.hoangsub.core.model.Cue
import com.hoangsub.core.model.SubtitleFormat

/**
 * Đọc/ghi SRT, WebVTT và ASS. Không phụ thuộc Android nên có unit test.
 */
object SubtitleCodec {

    fun detect(content: String): SubtitleFormat {
        val text = content.trimStart('\uFEFF', ' ', '\t', '\r', '\n')
        return when {
            text.contains("[Events]", ignoreCase = true) ||
                text.startsWith("[Script Info]", ignoreCase = true) -> SubtitleFormat.ASS
            text.startsWith("WEBVTT", ignoreCase = true) -> SubtitleFormat.VTT
            else -> SubtitleFormat.SRT
        }
    }

    fun parse(content: String, format: SubtitleFormat? = null): List<Cue> {
        val cleaned = content.removePrefix("\uFEFF").replace("\r\n", "\n").replace('\r', '\n')
        if (cleaned.isBlank()) return emptyList()
        return when (format ?: detect(cleaned)) {
            SubtitleFormat.SRT -> parseSrt(cleaned)
            SubtitleFormat.VTT -> parseVtt(cleaned)
            SubtitleFormat.ASS -> parseAss(cleaned)
        }
    }

    fun serialize(cues: List<Cue>, format: SubtitleFormat): String = when (format) {
        SubtitleFormat.SRT -> serializeSrt(cues)
        SubtitleFormat.VTT -> serializeVtt(cues)
        SubtitleFormat.ASS -> serializeAss(cues)
    }

    // ---------------------------------------------------------------- SRT

    private fun parseSrt(content: String): List<Cue> {
        val result = mutableListOf<Cue>()
        val blocks = content.split(Regex("\\n\\s*\\n"))
        for (block in blocks) {
            val lines = block.lines().filterNot { it.isBlank() }
            val timingIndex = lines.indexOfFirst { it.contains("-->") }
            if (timingIndex < 0) continue
            val timing = parseTimingLine(lines[timingIndex]) ?: continue
            val text = lines.drop(timingIndex + 1).joinToString("\n").trim()
            if (text.isEmpty()) continue
            result += Cue(
                id = (result.size + 1).toLong(),
                startMs = timing.first,
                endMs = timing.second,
                text = text,
            )
        }
        return result
    }

    private fun parseTimingLine(line: String): Pair<Long, Long>? {
        val parts = line.split("-->")
        if (parts.size < 2) return null
        val start = Timecode.parse(parts[0].trim()) ?: return null
        val endToken = parts[1].trim().substringBefore(' ')
        val end = Timecode.parse(endToken) ?: return null
        if (end <= start) return null
        return start to end
    }

    private fun serializeSrt(cues: List<Cue>): String = buildString {
        cues.forEachIndexed { index, cue ->
            val safe = cue.clamped()
            append(index + 1).append('\n')
            append(Timecode.formatSrt(safe.startMs))
            append(" --> ")
            append(Timecode.formatSrt(safe.endMs))
            append('\n')
            append(safe.text.trim()).append("\n\n")
        }
    }

    // ---------------------------------------------------------------- VTT

    private fun parseVtt(content: String): List<Cue> {
        val result = mutableListOf<Cue>()
        val blocks = content.split(Regex("\\n\\s*\\n"))
        for (block in blocks) {
            val rawLines = block.lines().filterNot { it.isBlank() }
            if (rawLines.isEmpty()) continue
            if (rawLines.first().startsWith("WEBVTT", true)) continue
            if (rawLines.first().startsWith("NOTE", true)) continue
            if (rawLines.first().startsWith("STYLE", true)) continue
            val timingIndex = rawLines.indexOfFirst { it.contains("-->") }
            if (timingIndex < 0) continue
            val timing = parseTimingLine(rawLines[timingIndex]) ?: continue
            val text = rawLines.drop(timingIndex + 1).joinToString("\n").trim()
            if (text.isEmpty()) continue
            result += Cue(
                id = (result.size + 1).toLong(),
                startMs = timing.first,
                endMs = timing.second,
                text = text,
            )
        }
        return result
    }

    private fun serializeVtt(cues: List<Cue>): String = buildString {
        append("WEBVTT\n\n")
        cues.forEachIndexed { index, cue ->
            val safe = cue.clamped()
            append(index + 1).append('\n')
            append(Timecode.formatVtt(safe.startMs))
            append(" --> ")
            append(Timecode.formatVtt(safe.endMs))
            append('\n')
            append(safe.text.trim()).append("\n\n")
        }
    }

    // ---------------------------------------------------------------- ASS

    private fun parseAss(content: String): List<Cue> {
        val result = mutableListOf<Cue>()
        val lines = content.lines()
        var fields: List<String> = listOf(
            "Layer", "Start", "End", "Style", "Name", "MarginL", "MarginR", "MarginV", "Effect", "Text",
        )
        for (raw in lines) {
            val line = raw.trim()
            if (line.startsWith("Format:", ignoreCase = true) && line.contains("Start", true)) {
                fields = line.substringAfter(':').split(',').map { it.trim() }
                continue
            }
            if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
            val payload = line.substringAfter(':').trim()
            val parts = payload.split(',', limit = fields.size)
            if (parts.size < fields.size) continue
            val startIndex = fields.indexOfFirst { it.equals("Start", true) }
            val endIndex = fields.indexOfFirst { it.equals("End", true) }
            val textIndex = fields.indexOfFirst { it.equals("Text", true) }
            if (startIndex < 0 || endIndex < 0 || textIndex < 0) continue
            val start = parseAssTime(parts[startIndex]) ?: continue
            val end = parseAssTime(parts[endIndex]) ?: continue
            if (end <= start) continue
            val text = parts[textIndex]
                .replace("\\N", "\n")
                .replace("\\n", "\n")
                .replace("\\h", " ")
                .replace(Regex("\\{[^}]*}"), "")
                .trim()
            if (text.isEmpty()) continue
            result += Cue(
                id = (result.size + 1).toLong(),
                startMs = start,
                endMs = end,
                text = text,
            )
        }
        return result
    }

    private fun parseAssTime(input: String): Long? {
        val value = input.trim().replace(',', '.')
        // ASS dùng H:MM:SS.cc; Timecode.parse chấp nhận .cc và tự pad.
        return Timecode.parse(value)
    }

    private fun serializeAss(cues: List<Cue>): String = buildString {
        append("[Script Info]\n")
        append("Title: HoangSub\n")
        append("ScriptType: v4.00+\n")
        append("WrapStyle: 0\n")
        append("PlayResX: 1920\n")
        append("PlayResY: 1080\n")
        append("ScaledBorderAndShadow: yes\n\n")
        append("[V4+ Styles]\n")
        append(
            "Format: Name, Fontname, Fontsize, PrimaryColour, SecondaryColour, OutlineColour, " +
                "BackColour, Bold, Italic, Underline, StrikeOut, ScaleX, ScaleY, Spacing, Angle, " +
                "BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding\n",
        )
        append(
            "Style: Default,Arial,54,&H00FFFFFF,&H000000FF,&H00000000,&H80000000,0,0,0,0," +
                "100,100,0,0,1,3,0,2,40,40,60,1\n\n",
        )
        append("[Events]\n")
        append("Format: Layer, Start, End, Style, Name, MarginL, MarginR, MarginV, Effect, Text\n")
        cues.forEach { cue ->
            val safe = cue.clamped()
            val text = safe.text
                .trim()
                .replace(Regex("\\{[^}]*}"), "")
                .replace("\n", "\\N")
            append("Dialogue: 0,")
            append(Timecode.formatAss(safe.startMs)).append(',')
            append(Timecode.formatAss(safe.endMs)).append(",Default,,0,0,0,,")
            append(text).append('\n')
        }
    }
}
