package com.hoangsub.app.translation

import android.content.Context
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.hoangsub.core.backend.ApiError
import com.hoangsub.core.backend.ApiResult
import com.hoangsub.core.backend.ErrorKind
import com.hoangsub.core.model.Cue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Dịch ngay trên máy bằng ML Kit (không cần token).
 * Model ngôn ngữ được tải lần đầu, sau đó dùng offline.
 */
class LocalTranslator(private val context: Context) {

    suspend fun translate(
        sourceLang: String,
        targetLang: String,
        cues: List<Cue>,
        onProgress: (Int, String) -> Unit = { _, _ -> },
        isCancelled: () -> Boolean = { false },
    ): ApiResult<List<Cue>> = withContext(Dispatchers.Default) {
        if (cues.isEmpty()) return@withContext ApiResult.Ok(emptyList())
        val source = resolveSource(sourceLang, cues)
        val target = TranslateLanguage.fromLanguageTag(targetLang)
            ?: return@withContext ApiResult.Err(
                ApiError(ErrorKind.CLIENT, "ML Kit chưa hỗ trợ ngôn ngữ đích \"$targetLang\"."),
            )
        if (source == target) {
            return@withContext ApiResult.Ok(cues)
        }
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(source)
            .setTargetLanguage(target)
            .build()
        val translator = Translation.getClient(options)
        return@withContext try {
            onProgress(0, "Đang tải model dịch trên máy…")
            translator.downloadModelIfNeeded(
                DownloadConditions.Builder().build(),
            ).await()

            val result = ArrayList<Cue>(cues.size)
            var failures = 0
            cues.forEachIndexed { index, cue ->
                if (isCancelled()) {
                    translator.close()
                    return@withContext ApiResult.Err(ApiError.cancelled())
                }
                val text = cue.text.trim()
                val translated = if (text.isEmpty()) {
                    text
                } else {
                    runCatching { translator.translate(text).await() }.getOrElse {
                        failures++
                        cue.text
                    }
                }
                result += cue.copy(text = translated)
                val percent = ((index + 1) * 100) / cues.size
                onProgress(percent, "Đã dịch ${index + 1}/${cues.size} dòng")
            }
            translator.close()
            if (failures > 0 && failures * 2 > cues.size) {
                ApiResult.Err(
                    ApiError(
                        ErrorKind.SERVER,
                        "Dịch trên máy lỗi ở $failures/${cues.size} dòng. Thử lại hoặc dùng máy chủ.",
                    ),
                )
            } else {
                ApiResult.Ok(result)
            }
        } catch (e: Exception) {
            runCatching { translator.close() }
            ApiResult.Err(
                ApiError(
                    ErrorKind.NETWORK,
                    "Không tải/ dùng được model dịch trên máy: ${e.message ?: "loikhongro"}",
                    cause = e,
                ),
            )
        }
    }

    private suspend fun resolveSource(sourceLang: String, cues: List<Cue>): String {
        if (!sourceLang.equals("auto", true)) {
            TranslateLanguage.fromLanguageTag(sourceLang)?.let { return it }
        }
        val sample = cues.asSequence()
            .map { it.text }
            .filter { it.isNotBlank() }
            .take(8)
            .joinToString(" ")
            .take(600)
        if (sample.isBlank()) return TranslateLanguage.ENGLISH
        return try {
            val identifier = LanguageIdentification.getClient(
                LanguageIdentificationOptions.Builder().setConfidenceThreshold(0.35f).build(),
            )
            val code = identifier.identifyLanguage(sample).await()
            identifier.close()
            if (code == "und") TranslateLanguage.ENGLISH else TranslateLanguage.fromLanguageTag(code) ?: TranslateLanguage.ENGLISH
        } catch (e: Exception) {
            TranslateLanguage.ENGLISH
        }
    }
}
