package com.hoangsub.core.subtitle

import com.hoangsub.core.model.Cue
import kotlin.math.max
import kotlin.math.min

object SubtitleOps {

    fun reindex(cues: List<Cue>): List<Cue> =
        cues.mapIndexed { index, cue -> cue.copy(id = (index + 1).toLong()).clamped() }

    fun update(cues: List<Cue>, updated: Cue): List<Cue> =
        reindex(cues.map { if (it.id == updated.id) updated else it })

    fun delete(cues: List<Cue>, id: Long): List<Cue> =
        reindex(cues.filterNot { it.id == id })

    fun addAfter(cues: List<Cue>, afterId: Long?): List<Cue> {
        val base = cues.firstOrNull { it.id == afterId } ?: cues.lastOrNull()
        val start = base?.endMs?.plus(1) ?: 0L
        val cue = Cue(id = 0, startMs = start, endMs = start + 2_000, text = "")
        val index = if (base == null) cues.size else cues.indexOf(base) + 1
        return reindex(cues.toMutableList().apply { add(index, cue) })
    }

    fun shift(cues: List<Cue>, deltaMs: Long): List<Cue> = cues.map { cue ->
        val start = max(0L, cue.startMs + deltaMs)
        val end = max(start + 100, cue.endMs + deltaMs)
        cue.copy(startMs = start, endMs = end)
    }

    fun shiftFrom(cues: List<Cue>, fromMs: Long, deltaMs: Long): List<Cue> = cues.map { cue ->
        if (cue.startMs >= fromMs) {
            val start = max(0L, cue.startMs + deltaMs)
            val end = max(start + 100, cue.endMs + deltaMs)
            cue.copy(startMs = start, endMs = end)
        } else {
            cue
        }
    }

    /**
     * Tách một cue tại thời điểm [atMs] (mặc định giữa cue) và chia text theo tỉ lệ thời gian.
     */
    fun split(cues: List<Cue>, id: Long, atMs: Long? = null): List<Cue> {
        val index = cues.indexOfFirst { it.id == id }
        if (index < 0) return cues
        val cue = cues[index]
        val start = cue.startMs
        val end = cue.endMs
        if (end - start < 200) return cues
        val cut = (atMs ?: ((start + end) / 2)).coerceIn(start + 100, end - 100)
        val ratio = ((cut - start).toDouble() / (end - start).coerceAtLeast(1)).coerceIn(0.05, 0.95)
        val (leftText, rightText) = splitText(cue.text, ratio)
        val left = cue.copy(id = 0, startMs = start, endMs = cut, text = leftText.ifBlank { cue.text })
        val right = cue.copy(id = 0, startMs = cut, endMs = end, text = rightText.ifBlank { " " })
        val updated = cues.toMutableList()
        updated[index] = left
        updated.add(index + 1, right)
        return reindex(updated)
    }

    private fun splitText(text: String, ratio: Double): Pair<String, String> {
        val normalized = text.trim()
        if (normalized.isEmpty()) return "" to ""
        val words = normalized.split(Regex("\\s+"))
        if (words.size >= 2) {
            val cut = (words.size * ratio).toInt().coerceIn(1, words.size - 1)
            return words.take(cut).joinToString(" ") to words.drop(cut).joinToString(" ")
        }
        val chars = normalized.toList()
        if (chars.size >= 2) {
            val cut = (chars.size * ratio).toInt().coerceIn(1, chars.size - 1)
            return chars.take(cut).joinToString("") to chars.drop(cut).joinToString("")
        }
        return normalized to ""
    }

    /** Gộp cue [id] với cue kế tiếp. */
    fun mergeWithNext(cues: List<Cue>, id: Long): List<Cue> {
        val index = cues.indexOfFirst { it.id == id }
        if (index < 0 || index >= cues.lastIndex) return cues
        val first = cues[index]
        val second = cues[index + 1]
        val text = listOf(first.text.trim(), second.text.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
        val merged = first.copy(
            id = 0,
            startMs = min(first.startMs, second.startMs),
            endMs = max(first.endMs, second.endMs),
            text = text,
        )
        val updated = cues.toMutableList()
        updated[index] = merged
        updated.removeAt(index + 1)
        return reindex(updated)
    }

    /** Sửa cue bị chồng lấn: cắt end của cue trước tại start của cue sau. */
    fun fixOverlaps(cues: List<Cue>): List<Cue> {
        val sorted = cues.sortedBy { it.startMs }.toMutableList()
        for (i in 0 until sorted.lastIndex) {
            val current = sorted[i]
            val next = sorted[i + 1]
            if (current.endMs > next.startMs) {
                val newEnd = max(current.startMs + 100, next.startMs)
                sorted[i] = current.copy(endMs = newEnd)
            }
        }
        return reindex(sorted)
    }

    /** Kéo dài cue ngắn hơn [minDurationMs] nhưng không vượt cue kế tiếp. */
    fun ensureMinDuration(cues: List<Cue>, minDurationMs: Long = 700): List<Cue> {
        val sorted = cues.sortedBy { it.startMs }
        return sorted.mapIndexed { index, cue ->
            val nextStart = sorted.getOrNull(index + 1)?.startMs ?: Long.MAX_VALUE
            val desiredEnd = (cue.startMs + minDurationMs).coerceAtMost(nextStart)
            if (cue.endMs < desiredEnd) cue.copy(endMs = desiredEnd) else cue
        }.let(::reindex)
    }
}
