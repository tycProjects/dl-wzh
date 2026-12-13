package com.hoangsub.app.ocr

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.hoangsub.app.media.MediaTools
import com.hoangsub.app.media.OcrCueBuilder
import com.hoangsub.core.model.Cue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

enum class OcrScript(val label: String) {
    LATIN("Latin / Việt"),
    CHINESE("Trung / Nhật / Hàn"),
    ;
}

enum class OcrRegion(val label: String, val left: Float, val top: Float, val right: Float, val bottom: Float) {
    BOTTOM("Nửa dưới khung hình", 0.03f, 0.52f, 0.97f, 0.98f),
    TOP("Nửa trên khung hình", 0.03f, 0.02f, 0.97f, 0.48f),
    MIDDLE("Giữa khung hình", 0.05f, 0.28f, 0.95f, 0.72f),
    FULL("Toàn khung hình", 0f, 0f, 1f, 1f),
    ;

    fun crop(source: Bitmap): Bitmap {
        if (this == FULL) return source
        val x = (left * source.width).toInt().coerceIn(0, source.width - 1)
        val y = (top * source.height).toInt().coerceIn(0, source.height - 1)
        val w = ((right - left) * source.width).toInt().coerceIn(1, source.width - x)
        val h = ((bottom - top) * source.height).toInt().coerceIn(1, source.height - y)
        return Bitmap.createBitmap(source, x, y, w, h)
    }
}

/**
 * OCR chạy trên máy bằng ML Kit. Không gửi khung hình lên máy chủ.
 */
class OcrEngine(private val context: Context) {

    private var latin: TextRecognizer? = null
    private var chinese: TextRecognizer? = null

    private fun recognizer(script: OcrScript): TextRecognizer = when (script) {
        OcrScript.LATIN -> latin ?: TextRecognition
            .getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .also { latin = it }
        OcrScript.CHINESE -> chinese ?: TextRecognition
            .getClient(ChineseTextRecognizerOptions.Builder().build())
            .also { chinese = it }
    }

    fun close() {
        runCatching { latin?.close() }
        runCatching { chinese?.close() }
        latin = null
        chinese = null
    }

    suspend fun recognize(bitmap: Bitmap, script: OcrScript): List<String> =
        withContext(Dispatchers.Default) { recognizeBlocking(bitmap, script) }

    suspend fun recognizeImage(uri: Uri, script: OcrScript): List<String> = withContext(Dispatchers.Default) {
        val image = InputImage.fromFilePath(context, uri)
        val result = Tasks.await(recognizer(script).process(image))
        result.textBlocks
            .flatMap { it.lines }
            .map { it.text.trim() }
            .filter { it.isNotBlank() }
    }

    private fun recognizeBlocking(bitmap: Bitmap, script: OcrScript): List<String> {
        val image = InputImage.fromBitmap(bitmap, 0)
        val result = Tasks.await(recognizer(script).process(image))
        return result.textBlocks
            .flatMap { it.lines }
            .map { it.text.trim() }
            .filter { it.isNotBlank() }
    }

    /**
     * Lấy mẫu khung hình theo chu kỳ, OCR vùng phụ đề và gom thành các dòng có thời gian.
     * Trả về [Cue] đã sẵn sàng để sửa/dịch.
     */
    suspend fun ocrVideo(
        uri: Uri,
        script: OcrScript,
        region: OcrRegion,
        intervalMs: Long,
        maxFrames: Int = 600,
        onProgress: (processed: Int, cues: Int) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false },
    ): List<Cue> = withContext(Dispatchers.IO) {
        val samples = mutableListOf<Pair<Long, List<String>>>()
        val cancelled = AtomicBoolean(false)
        MediaTools.sampleFrames(
            context = context,
            uri = uri,
            intervalMs = intervalMs.coerceIn(300, 10_000),
            maxFrames = maxFrames.coerceAtLeast(1),
        ) { timeMs, bitmap ->
            if (isCancelled() || cancelled.get()) return@sampleFrames false
            val cropped = region.crop(bitmap)
            val lines = try {
                recognizeBlocking(cropped, script)
            } catch (e: Exception) {
                emptyList()
            } finally {
                if (cropped !== bitmap) cropped.recycle()
            }
            samples += timeMs to lines
            onProgress(samples.size, samples.count { it.second.isNotEmpty() })
            true
        }
        OcrCueBuilder.build(samples, intervalMs.coerceIn(300, 10_000))
    }
}
