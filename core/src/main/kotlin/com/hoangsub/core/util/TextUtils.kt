package com.hoangsub.core.util

import kotlin.math.min

object TextUtils {

    private val CJK = Regex("[\\u3040-\\u30ff\\u3400-\\u4dbf\\u4e00-\\u9fff\\uac00-\\ud7af]")
    private val SPACE = Regex("\\s+")
    private val PUNCT = Regex("[\\p{Punct}，。！？、；：“”‘’（）《》…—–]")

    fun isMostlyCjk(text: String): Boolean {
        if (text.isBlank()) return false
        val cjk = CJK.findAll(text).count()
        val letters = text.count { !it.isWhitespace() }
        return letters > 0 && cjk.toDouble() / letters >= 0.35
    }

    fun normalizeForMatch(text: String): String {
        var value = foldDiacritics(text.lowercase())
        value = value.replace(Regex("<[^>]*>"), " ")
        value = value.replace(Regex("\\{[^}]*}"), " ")
        value = value.replace(PUNCT, " ")
        value = SPACE.replace(value, " ").trim()
        if (isMostlyCjk(value)) value = value.replace(" ", "")
        return value
    }

    /** Bỏ dấu tiếng Việt và các dấu kết hợp để so khớp ổn định hơn. */
    private fun foldDiacritics(value: String): String =
        java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')

    fun similarity(a: String, b: String): Double {
        val x = normalizeForMatch(a).take(300)
        val y = normalizeForMatch(b).take(300)
        if (x.isEmpty() && y.isEmpty()) return 1.0
        if (x.isEmpty() || y.isEmpty()) return 0.0
        if (x == y) return 1.0
        val distance = levenshtein(x, y)
        return 1.0 - distance.toDouble() / maxOf(x.length, y.length)
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var previous = IntArray(b.length + 1) { it }
        var current = IntArray(b.length + 1)
        for (i in a.indices) {
            current[0] = i + 1
            for (j in b.indices) {
                val cost = if (a[i] == b[j]) 0 else 1
                current[j + 1] = min(
                    min(current[j] + 1, previous[j + 1] + 1),
                    previous[j] + cost,
                )
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[b.length]
    }

    /** Bỏ thẻ HTML/ASS để hiển thị hoặc burn phụ đề. */
    fun cleanForOverlay(text: String): String {
        return text
            .replace(Regex("\\{[^}]*}"), "")
            .replace(Regex("<[^>]*>"), "")
            .replace("\\N", "\n")
            .replace("\\n", "\n")
            .replace("\\h", " ")
            .lines()
            .joinToString("\n") { SPACE.replace(it, " ").trim() }
            .trim()
    }

    /**
     * Ngắt dòng phụ đề để không tràn khung hình. Với CJK (không có dấu cách) cắt theo ký tự.
     */
    fun wrapForOverlay(text: String, maxChars: Int = 42): String {
        val cleaned = cleanForOverlay(text)
        if (cleaned.isEmpty()) return ""
        val limit = maxChars.coerceAtLeast(4)
        val result = StringBuilder()
        cleaned.lines().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            if (result.isNotEmpty()) result.append('\n')
            if (isMostlyCjk(line)) {
                var index = 0
                while (index < line.length) {
                    if (index > 0) result.append('\n')
                    val end = min(line.length, index + limit)
                    result.append(line, index, end)
                    index = end
                }
            } else {
                var currentLength = 0
                val words = line.split(SPACE)
                var first = true
                for (word in words) {
                    if (!first && currentLength + 1 + word.length > limit) {
                        result.append('\n')
                        currentLength = 0
                        first = true
                    }
                    if (!first) {
                        result.append(' ')
                        currentLength += 1
                    }
                    result.append(word)
                    currentLength += word.length
                    first = false
                }
            }
        }
        return result.toString()
    }

    fun defaultProjectName(text: String?, fallback: String = "Dự án HoangSub"): String {
        val clean = text?.trim()?.replace(SPACE, " ").orEmpty()
        if (clean.isEmpty()) return fallback
        return if (clean.length <= 40) clean else clean.take(40) + "…"
    }
}
