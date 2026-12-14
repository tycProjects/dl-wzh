package com.aiscreentranslator.domain.ocr

import com.aiscreentranslator.domain.model.BoundingBoxRect
import com.aiscreentranslator.domain.model.OcrBlock
import com.aiscreentranslator.domain.model.OcrResult
import com.aiscreentranslator.domain.model.SourceLanguage
import java.security.MessageDigest
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Pure Kotlin OCR post-processing engine:
 * - Spatial sorting (reading order: top-to-bottom, left-to-right with row clustering)
 * - Duplicate/overlapping bounding box suppression (important when fusing Latin + Chinese ML Kit recognizers)
 * - Low-confidence filtering & explicit uncertainty reporting (never hallucinates text!)
 * - Language/script detection (English, Chinese Simplified, Chinese Traditional, Mixed)
 * - Stable text hashing & similarity comparison for Live Translation deduplication
 */
object OcrPostProcessor {

    // Characters distinctive to Traditional Chinese vs Simplified Chinese
    private val traditionalDistinctiveChars = setOf(
        '體', '國', '學', '說', '這', '個', '們', '來', '時', '會', '發', '對', '開', '關',
        '點', '東', '車', '馬', '長', '門', '問', '間', '見', '觀', '覺', '讓', '話', '語',
        '請', '謝', '誰', '變', '歡', '樂', '機', '氣', '無', '為', '與', '萬', '業', '經',
        '頭', '體', '實', '寫', '愛', '應', '當', '從', '後', '進', '過', '還', '邊', '選',
        '錯', '難', '電', '風', '飛', '體', '戰', '鬥', '裝', '備', '務', '技', '屬', '護',
        '龍', '劍', '靈', '魂', '魔', '傳', '奇', '號', '碼', '網', '絡', '訊', '息', '設'
    )

    private val simplifiedDistinctiveChars = setOf(
        '体', '国', '学', '说', '这', '个', '们', '来', '时', '会', '发', '对', '开', '关',
        '点', '东', '车', '马', '长', '门', '问', '间', '见', '观', '觉', '让', '话', '语',
        '请', '谢', '谁', '变', '欢', '乐', '机', '气', '无', '为', '与', '万', '业', '经',
        '头', '实', '写', '爱', '应', '当', '从', '后', '进', '过', '还', '边', '选', '错',
        '难', '电', '风', '飞', '战', '斗', '装', '备', '属', '护', '龙', '剑', '灵', '传',
        '号', '码', '网', '络', '讯', '设', '击', '杀', '级', '蓝', '红', '药', '币'
    )

    fun processBlocks(
        rawBlocks: List<OcrBlock>,
        minConfidence: Float = 0.45f,
        suppressDuplicates: Boolean = true,
        processingTimeMs: Long = 0L
    ): OcrResult {
        if (rawBlocks.isEmpty()) {
            return OcrResult(
                blocks = emptyList(),
                fullOrderedText = "",
                detectedLanguage = SourceLanguage.AUTO,
                averageConfidence = 0f,
                hasLowConfidenceSegments = false,
                lowConfidenceWarning = null,
                textHash = "",
                processingTimeMs = processingTimeMs
            )
        }

        // 1. Filter pure noise/whitespace blocks while keeping low-confidence readable blocks flagged
        val cleaned = rawBlocks.mapNotNull { block ->
            val trimmed = normalizeBlockText(block.text)
            if (trimmed.isEmpty() || isPureNoise(trimmed)) {
                null
            } else {
                block.copy(
                    text = trimmed,
                    lines = block.lines.map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(trimmed) },
                    scriptHint = detectLanguage(trimmed).first
                )
            }
        }

        if (cleaned.isEmpty()) {
            return OcrResult(
                blocks = emptyList(),
                fullOrderedText = "",
                detectedLanguage = SourceLanguage.AUTO,
                averageConfidence = 0f,
                hasLowConfidenceSegments = false,
                lowConfidenceWarning = null,
                textHash = "",
                processingTimeMs = processingTimeMs
            )
        }

        // 2. Reject severely unreadable garbage (confidence < 0.20) so we never hallucinate
        val hardFloor = min(0.20f, minConfidence * 0.5f)
        val filtered = cleaned.filter { it.confidence >= hardFloor }
        val rejectedCount = cleaned.size - filtered.size

        // 3. Suppress duplicates / overlapping boxes (critical for fused Latin + Chinese passes)
        val deduped = if (suppressDuplicates) deduplicateBlocks(filtered) else filtered

        // 4. Sort spatially in natural reading order (top-to-bottom rows, left-to-right columns)
        val sorted = sortBlocksInReadingOrder(deduped).mapIndexed { idx, block ->
            block.copy(orderIndex = idx)
        }

        val fullText = sorted.joinToString("\n") { it.text }.trim()
        val (detectedLang, isMixed) = detectLanguage(fullText)
        val avgConfidence = if (sorted.isNotEmpty()) {
            sorted.map { it.confidence }.average().toFloat()
        } else {
            0f
        }

        val lowConfBlocks = sorted.count { it.confidence < minConfidence }
        val hasLowConf = lowConfBlocks > 0 || rejectedCount > 0 || (sorted.isNotEmpty() && avgConfidence < minConfidence)
        val warning = when {
            sorted.isEmpty() && rejectedCount > 0 ->
                "ภาพไม่ชัดเจนพอสำหรับอ่านข้อความ (ความมั่นใจต่ำมาก) กรุณาซูมหรือเลือกพื้นที่เฉพาะข้อความ"
            lowConfBlocks > 0 ->
                "พบข้อความ $lowConfBlocks จุดที่ OCR มีความมั่นใจต่ำ (< ${(minConfidence * 100).toInt()}%) กรุณาตรวจสอบข้อความต้นฉบับ"
            rejectedCount > 0 ->
                "คัดกรองข้อความที่ไม่ชัดเจนออก $rejectedCount จุด เพื่อป้องกันการแปลผิดพลาด"
            else -> null
        }

        return OcrResult(
            blocks = sorted,
            fullOrderedText = fullText,
            detectedLanguage = detectedLang,
            averageConfidence = avgConfidence,
            hasLowConfidenceSegments = hasLowConf,
            lowConfidenceWarning = warning,
            textHash = computeNormalizedHash(fullText),
            processingTimeMs = processingTimeMs,
            isMixedLanguage = isMixed
        )
    }

    /**
     * Suppresses overlapping or identical OCR blocks (e.g., when both Latin and Chinese models detect the same box).
     * Prefers the block whose script matches its text and has higher confidence.
     */
    fun deduplicateBlocks(blocks: List<OcrBlock>): List<OcrBlock> {
        if (blocks.size <= 1) return blocks
        val kept = mutableListOf<OcrBlock>()
        // Process higher-confidence and richer blocks first
        val ranked = blocks.sortedWith(
            compareByDescending<OcrBlock> { blockQualityScore(it) }
                .thenByDescending { it.text.length }
        )

        for (candidate in ranked) {
            val isDup = kept.any { existing ->
                val iou = computeIoU(existing.boundingBox, candidate.boundingBox)
                val sameNormalized = normalizeForComparison(existing.text) == normalizeForComparison(candidate.text)
                val contained = isSignificantlyContained(candidate.boundingBox, existing.boundingBox) &&
                    normalizeForComparison(existing.text).contains(normalizeForComparison(candidate.text))
                iou >= 0.45f || contained || (sameNormalized && areSpaciallyClose(existing.boundingBox, candidate.boundingBox))
            }
            if (!isDup) {
                kept.add(candidate)
            }
        }
        return kept
    }

    /**
     * Clusters blocks into horizontal rows using vertical overlap, then orders rows top-to-bottom
     * and blocks within each row left-to-right.
     */
    fun sortBlocksInReadingOrder(blocks: List<OcrBlock>): List<OcrBlock> {
        if (blocks.size <= 1) return blocks

        val sortedByTop = blocks.sortedBy { it.boundingBox.top }
        val rows = mutableListOf<MutableList<OcrBlock>>()

        for (block in sortedByTop) {
            val matchingRow = rows.firstOrNull { row ->
                val rowMinTop = row.minOf { it.boundingBox.top }
                val rowMaxBottom = row.maxOf { it.boundingBox.bottom }
                val overlap = min(rowMaxBottom, block.boundingBox.bottom) - max(rowMinTop, block.boundingBox.top)
                val minHeight = max(1, min(rowMaxBottom - rowMinTop, block.boundingBox.height))
                overlap > minHeight * 0.4f
            }
            if (matchingRow != null) {
                matchingRow.add(block)
            } else {
                rows.add(mutableListOf(block))
            }
        }

        return rows
            .sortedBy { row -> row.minOf { it.boundingBox.top } }
            .flatMap { row -> row.sortedBy { it.boundingBox.left } }
    }

    /**
     * Detects English vs Chinese Simplified vs Chinese Traditional, and reports whether text is mixed-language.
     */
    fun detectLanguage(text: String): Pair<SourceLanguage, Boolean> {
        var latinCount = 0
        var cjkCount = 0
        var tradScore = 0
        var simpScore = 0

        for (ch in text) {
            when {
                ch in 'A'..'Z' || ch in 'a'..'z' -> latinCount++
                isCjkIdeograph(ch) -> {
                    cjkCount++
                    if (ch in traditionalDistinctiveChars) tradScore++
                    if (ch in simplifiedDistinctiveChars) simpScore++
                }
            }
        }

        val isMixed = latinCount >= 3 && cjkCount >= 2
        val language = when {
            cjkCount == 0 && latinCount == 0 -> SourceLanguage.AUTO
            cjkCount == 0 -> SourceLanguage.ENGLISH
            cjkCount >= latinCount / 2 -> {
                if (tradScore > simpScore) SourceLanguage.CHINESE_TRADITIONAL
                else SourceLanguage.CHINESE_SIMPLIFIED
            }
            else -> SourceLanguage.ENGLISH
        }
        return language to isMixed
    }

    fun computeNormalizedHash(text: String): String {
        val normalized = normalizeForComparison(text)
        if (normalized.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(normalized.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    /**
     * Computes normalized character similarity in [0.0, 1.0] to ignore tiny OCR jitter on static screens.
     */
    fun computeTextSimilarity(a: String, b: String): Float {
        val na = normalizeForComparison(a)
        val nb = normalizeForComparison(b)
        if (na == nb) return 1f
        if (na.isEmpty() || nb.isEmpty()) return 0f

        // Fast token/bigram Dice coefficient for O(n) live comparison
        val bigramsA = toBigrams(na)
        val bigramsB = toBigrams(nb)
        if (bigramsA.isEmpty() || bigramsB.isEmpty()) {
            return if (na == nb) 1f else 0f
        }
        var intersection = 0
        val countsB = bigramsB.groupingBy { it }.eachCount().toMutableMap()
        for (bg in bigramsA) {
            val count = countsB[bg] ?: 0
            if (count > 0) {
                intersection++
                countsB[bg] = count - 1
            }
        }
        return (2f * intersection) / (bigramsA.size + bigramsB.size)
    }

    fun computeIoU(a: BoundingBoxRect, b: BoundingBoxRect): Float {
        val interLeft = max(a.left, b.left)
        val interTop = max(a.top, b.top)
        val interRight = min(a.right, b.right)
        val interBottom = min(a.bottom, b.bottom)
        val interW = (interRight - interLeft).coerceAtLeast(0)
        val interH = (interBottom - interTop).coerceAtLeast(0)
        val interArea = interW.toFloat() * interH.toFloat()
        if (interArea <= 0f) return 0f
        val unionArea = a.area.toFloat() + b.area.toFloat() - interArea
        return if (unionArea <= 0f) 0f else interArea / unionArea
    }

    private fun isSignificantlyContained(inner: BoundingBoxRect, outer: BoundingBoxRect): Boolean {
        if (inner.area <= 0) return false
        val interLeft = max(inner.left, outer.left)
        val interTop = max(inner.top, outer.top)
        val interRight = min(inner.right, outer.right)
        val interBottom = min(inner.bottom, outer.bottom)
        val interArea = (interRight - interLeft).coerceAtLeast(0) * (interBottom - interTop).coerceAtLeast(0)
        return interArea.toFloat() / inner.area.toFloat() >= 0.75f
    }

    private fun areSpaciallyClose(a: BoundingBoxRect, b: BoundingBoxRect): Boolean {
        val tolX = max(24, max(a.width, b.width) / 4)
        val tolY = max(24, max(a.height, b.height) / 2)
        return abs(a.centerX - b.centerX) <= tolX && abs(a.centerY - b.centerY) <= tolY
    }

    private fun blockQualityScore(block: OcrBlock): Float {
        val cjkCount = block.text.count { isCjkIdeograph(it) }
        val cjkBonus = if (cjkCount > 0) 0.15f else 0f
        return block.confidence + cjkBonus
    }

    private fun normalizeBlockText(text: String): String =
        text.lines()
            .map { it.trim().replace(Regex("\\s+"), " ") }
            .filter { it.isNotEmpty() }
            .joinToString("\n")
            .trim()

    private fun normalizeForComparison(text: String): String =
        text.lowercase()
            .replace(Regex("[\\s\\p{Punct}]+"), "")
            .trim()

    private fun isPureNoise(text: String): Boolean {
        val meaningful = text.count { it.isLetterOrDigit() || isCjkIdeograph(it) }
        return meaningful == 0 || (text.length == 1 && !isCjkIdeograph(text[0]) && !text[0].isDigit())
    }

    private fun isCjkIdeograph(ch: Char): Boolean {
        val code = ch.code
        return code in 0x4E00..0x9FFF || code in 0x3400..0x4DBF || code in 0xF900..0xFAFF
    }

    private fun toBigrams(s: String): List<String> {
        if (s.length < 2) return listOf(s)
        return (0 until s.length - 1).map { s.substring(it, it + 2) }
    }
}
