package com.hoangsub.core.model

import kotlinx.serialization.Serializable

/**
 * Một dòng phụ đề. Thời gian tính bằng mili-giây.
 */
@Serializable
data class Cue(
    val id: Long = 0,
    val startMs: Long = 0,
    val endMs: Long = 0,
    val text: String = "",
) {
    val durationMs: Long get() = (endMs - startMs).coerceAtLeast(0)
    val isValid: Boolean get() = endMs > startMs && text.isNotBlank()

    fun clamped(): Cue {
        val s = startMs.coerceAtLeast(0)
        val e = endMs.coerceAtLeast(s + 1)
        return copy(startMs = s, endMs = e)
    }
}
