package com.aiscreentranslator.data.ocr

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Rect
import com.aiscreentranslator.domain.model.BoundingBoxRect
import com.aiscreentranslator.domain.model.OcrBlock
import com.aiscreentranslator.domain.model.OcrResult
import com.aiscreentranslator.domain.model.SourceLanguage
import com.aiscreentranslator.domain.ocr.OcrPostProcessor
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Real on-device OCR Engine powered by Google ML Kit Text Recognition v2
 * supporting English (Latin), Chinese Simplified, Chinese Traditional, and Mixed languages.
 */
interface ScreenOcrEngine {
    suspend fun recognize(
        bitmap: Bitmap,
        sourceLanguage: SourceLanguage,
        cropRect: Rect? = null,
        smallTextBoost: Boolean = true,
        minConfidence: Float = 0.45f,
        suppressDuplicates: Boolean = true
    ): OcrResult

    fun close()
}

class MlKitOcrEngine : ScreenOcrEngine {

    private val latinRecognizer: TextRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    private val chineseRecognizer: TextRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    override suspend fun recognize(
        bitmap: Bitmap,
        sourceLanguage: SourceLanguage,
        cropRect: Rect?,
        smallTextBoost: Boolean,
        minConfidence: Float,
        suppressDuplicates: Boolean
    ): OcrResult = withContext(Dispatchers.Default) {
        val startMs = System.currentTimeMillis()
        var workingBitmap: Bitmap? = null
        var createdWorkingBitmap = false

        try {
            val cropped = if (cropRect != null) {
                cropSafely(bitmap, cropRect)?.also { createdWorkingBitmap = true } ?: bitmap
            } else {
                bitmap
            }

            // Upscale and mildly enhance contrast for small text crops or dense screens
            val prepared = if (smallTextBoost && (cropped.width < 900 || cropRect != null)) {
                val boosted = enhanceForSmallText(cropped)
                if (createdWorkingBitmap && cropped != bitmap) cropped.recycle()
                createdWorkingBitmap = true
                boosted
            } else {
                cropped
            }
            workingBitmap = prepared

            val inputImage = InputImage.fromBitmap(prepared, 0)

            val rawBlocks: List<OcrBlock> = when (sourceLanguage) {
                SourceLanguage.ENGLISH -> {
                    val result = latinRecognizer.process(inputImage).await()
                    extractBlocks(result, SourceLanguage.ENGLISH)
                }

                SourceLanguage.CHINESE_SIMPLIFIED,
                SourceLanguage.CHINESE_TRADITIONAL -> {
                    val result = chineseRecognizer.process(inputImage).await()
                    extractBlocks(result, sourceLanguage)
                }

                SourceLanguage.AUTO -> coroutineScope {
                    // Run both Chinese (handles Simplified + Traditional + basic Latin) and Latin recognizers
                    // in parallel so mixed EN + ZH screens achieve maximum accuracy on both scripts.
                    val zhDeferred = async {
                        runCatching { chineseRecognizer.process(inputImage).await() }.getOrNull()
                    }
                    val enDeferred = async {
                        runCatching { latinRecognizer.process(inputImage).await() }.getOrNull()
                    }
                    val zhBlocks = zhDeferred.await()?.let { extractBlocks(it, SourceLanguage.CHINESE_SIMPLIFIED) }.orEmpty()
                    val enBlocks = enDeferred.await()?.let { extractBlocks(it, SourceLanguage.ENGLISH) }.orEmpty()
                    zhBlocks + enBlocks
                }
            }

            val elapsed = System.currentTimeMillis() - startMs
            OcrPostProcessor.processBlocks(
                rawBlocks = rawBlocks,
                minConfidence = minConfidence,
                suppressDuplicates = suppressDuplicates,
                processingTimeMs = elapsed
            )
        } finally {
            if (createdWorkingBitmap && workingBitmap != null && workingBitmap != bitmap && !workingBitmap.isRecycled) {
                workingBitmap.recycle()
            }
        }
    }

    private fun extractBlocks(visionText: Text, defaultScript: SourceLanguage): List<OcrBlock> {
        val output = mutableListOf<OcrBlock>()
        for (block in visionText.textBlocks) {
            val box = block.boundingBox ?: continue
            val lines = block.lines.map { it.text.trim() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue

            // ML Kit line confidence can be null on some devices/scripts; estimate conservatively when absent
            val lineConfidences = block.lines.mapNotNull { line ->
                val c = line.confidence
                if (c in 0f..1f) c else null
            }
            val blockConfidence = if (lineConfidences.isNotEmpty()) {
                lineConfidences.average().toFloat()
            } else {
                estimateConfidenceFallback(block.text)
            }

            output.add(
                OcrBlock(
                    text = lines.joinToString("\n"),
                    boundingBox = BoundingBoxRect(box.left, box.top, box.right, box.bottom),
                    confidence = blockConfidence,
                    scriptHint = defaultScript,
                    lines = lines
                )
            )
        }
        return output
    }

    private fun estimateConfidenceFallback(text: String): Float {
        val clean = text.trim()
        if (clean.isEmpty()) return 0f
        val validChars = clean.count { it.isLetterOrDigit() || it.code in 0x4E00..0x9FFF || it.isWhitespace() }
        val ratio = validChars.toFloat() / clean.length.toFloat()
        return (0.45f + 0.45f * ratio).coerceIn(0.25f, 0.90f)
    }

    private fun cropSafely(source: Bitmap, rect: Rect): Bitmap? {
        val left = rect.left.coerceIn(0, (source.width - 1).coerceAtLeast(0))
        val top = rect.top.coerceIn(0, (source.height - 1).coerceAtLeast(0))
        val right = rect.right.coerceIn(left + 1, source.width)
        val bottom = rect.bottom.coerceIn(top + 1, source.height)
        val width = right - left
        val height = bottom - top
        if (width < 4 || height < 4) return null
        return Bitmap.createBitmap(source, left, top, width, height)
    }

    /**
     * Scales small regions up to improve recognition of tiny game tooltips / chat subtitles,
     * with a gentle contrast boost for low-contrast UI overlays.
     */
    private fun enhanceForSmallText(source: Bitmap): Bitmap {
        val scale = when {
            source.width < 400 -> 2.0f
            source.width < 800 -> 1.5f
            else -> 1.0f
        }
        val targetW = (source.width * scale).toInt().coerceAtMost(2048)
        val targetH = (source.height * scale).toInt().coerceAtMost(2048)

        val result = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        // Subtle contrast enhancement (1.15x) to help low-contrast text on translucent game UIs
        val contrast = 1.15f
        val translate = (-0.5f * contrast + 0.5f) * 255f
        val cm = ColorMatrix(
            floatArrayOf(
                contrast, 0f, 0f, 0f, translate,
                0f, contrast, 0f, 0f, translate,
                0f, 0f, contrast, 0f, translate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        paint.colorFilter = ColorMatrixColorFilter(cm)
        val srcRect = Rect(0, 0, source.width, source.height)
        val dstRect = Rect(0, 0, targetW, targetH)
        canvas.drawBitmap(source, srcRect, dstRect, paint)
        return result
    }

    override fun close() {
        runCatching { latinRecognizer.close() }
        runCatching { chineseRecognizer.close() }
    }
}
