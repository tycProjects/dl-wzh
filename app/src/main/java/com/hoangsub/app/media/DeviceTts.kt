package com.hoangsub.app.media

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.hoangsub.core.audio.WavConcat
import com.hoangsub.core.audio.WavGain
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Locale

/**
 * TTS chạy trên máy bằng engine giọng nói của hệ thống.
 * Xuất WAV thật, có thể đổi tốc độ và âm lượng; báo lỗi rõ nếu thiếu gói giọng.
 */
class DeviceTts(private val context: Context) {

    suspend fun synthesize(
        text: String,
        languageTag: String,
        speed: Float,
        volume: Float,
        output: File,
    ): File = withContext(Dispatchers.IO) {
        require(text.isNotBlank()) { "Chưa có nội dung để đọc." }
        require(text.length <= 50_000) { "Văn bản quá dài (tối đa 50.000 ký tự)." }

        val engine = createEngine()
        try {
            val locale = Locale.forLanguageTag(languageTag)
            val availability = engine.setLanguage(locale)
            if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
                throw IllegalStateException(
                    "Thiết bị chưa có giọng đọc cho ${locale.displayName}. " +
                        "Hãy cài thêm gói giọng nói trong Cài đặt hệ thống.",
                )
            }
            engine.setSpeechRate(speed.coerceIn(0.25f, 2f))

            val chunks = splitForTts(text)
            val parts = ArrayList<ByteArray>(chunks.size)
            chunks.forEachIndexed { index, chunk ->
                val temp = File(output.parentFile ?: context.cacheDir, "tts_part_${System.nanoTime()}_$index.wav")
                try {
                    synthesizeChunk(engine, chunk, temp, "hoangsub-$index-${System.nanoTime()}")
                    var bytes = temp.readBytes()
                    if (WavConcat.parse(bytes) == null) {
                        throw IllegalStateException("Engine TTS không tạo được WAV hợp lệ.")
                    }
                    if (volume != 1f) {
                        bytes = WavGain.applyGain(bytes, volume)
                    }
                    parts += bytes
                } finally {
                    temp.delete()
                }
            }
            val merged = if (parts.size == 1) parts.first() else WavConcat.concat(parts)
            output.parentFile?.mkdirs()
            output.writeBytes(merged)
            output
        } finally {
            runCatching {
                engine.stop()
                engine.shutdown()
            }
        }
    }

    suspend fun availableLanguages(): List<Locale> = withContext(Dispatchers.IO) {
        val engine = try {
            createEngine()
        } catch (e: Exception) {
            return@withContext emptyList()
        }
        try {
            engine.availableLanguages.toList()
        } finally {
            runCatching {
                engine.stop()
                engine.shutdown()
            }
        }
    }

    fun installVoiceDataIntent(): Intent =
        Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)

    private suspend fun createEngine(): TextToSpeech {
        val ready = CompletableDeferred<Int>()
        val engine = TextToSpeech(context.applicationContext) { status -> ready.complete(status) }
        val status = try {
            withTimeout(20_000) { ready.await() }
        } catch (e: Exception) {
            runCatching { engine.shutdown() }
            throw IllegalStateException("Không khởi động được engine TTS của thiết bị.", e)
        }
        if (status != TextToSpeech.SUCCESS) {
            runCatching { engine.shutdown() }
            throw IllegalStateException("Thiết bị chưa có engine chuyển văn bản thành giọng nói.")
        }
        return engine
    }

    private suspend fun synthesizeChunk(
        engine: TextToSpeech,
        text: String,
        output: File,
        utteranceId: String,
    ) {
        val done = CompletableDeferred<Unit>()
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) {
                if (id == utteranceId) done.complete(Unit)
            }

            @Deprecated("Deprecated in Java")
            override fun onError(id: String?) {
                if (id == utteranceId) done.completeExceptionally(IllegalStateException("Engine TTS báo lỗi."))
            }

            override fun onError(id: String?, errorCode: Int) {
                if (id == utteranceId) {
                    done.completeExceptionally(IllegalStateException("Engine TTS báo lỗi (mã $errorCode)."))
                }
            }

            override fun onStop(id: String?, interrupted: Boolean) {
                if (id == utteranceId) done.completeExceptionally(IllegalStateException("TTS bị dừng."))
            }
        })
        val params = Bundle()
        val result = engine.synthesizeToFile(text, params, output, utteranceId)
        if (result != TextToSpeech.SUCCESS) {
            throw IllegalStateException("Không ghi được âm thanh TTS (mã $result).")
        }
        withTimeout(120_000) { done.await() }
        if (!output.exists() || output.length() < 44) {
            throw IllegalStateException("Engine TTS không ghi được tệp âm thanh.")
        }
    }

    /** Chia theo câu, ưu tiên dưới 3000 ký tự mỗi lần để engine không bị giới hạn. */
    private fun splitForTts(text: String): List<String> {
        val normalized = text.replace("\r\n", "\n").trim()
        if (normalized.length <= 3000) return listOf(normalized)
        val result = mutableListOf<String>()
        val current = StringBuilder()
        val sentences = normalized.split(Regex("(?<=[.!?。！？…])\\s+"))
        for (sentence in sentences) {
            if (sentence.length > 3000) {
                sentence.chunked(3000).forEach { piece ->
                    if (current.isNotEmpty()) {
                        result += current.toString()
                        current.clear()
                    }
                    result += piece
                }
                continue
            }
            if (current.length + sentence.length + 1 > 3000) {
                result += current.toString()
                current.clear()
            }
            if (current.isNotEmpty()) current.append(' ')
            current.append(sentence)
        }
        if (current.isNotEmpty()) result += current.toString()
        return result.filter { it.isNotBlank() }
    }
}
