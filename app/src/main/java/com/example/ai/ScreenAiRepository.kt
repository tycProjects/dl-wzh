package com.example.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import com.example.getLocalAppCheckDebugSecret
import com.example.model.AnalysisMode
import com.example.model.DetectedActionType
import com.example.model.NextButtonTarget
import com.example.model.OutputLanguage
import com.example.model.ScreenTargetAction
import com.example.model.StructuredScreenPlan
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import kotlin.math.max

private const val TAG = "ScreenAiRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_IMAGE_DIMENSION_PX = 1280

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class NoInternetException(message: String) : Exception(message)

sealed interface AiStreamEvent {
    data class Streaming(val accumulatedText: String) : AiStreamEvent
    data class Completed(val fullText: String) : AiStreamEvent
}

class ScreenAiRepository(private val context: Context) {

    private val systemPrompt = content {
        text(
            """
            Kamu adalah LayarAI, asisten pembaca layar multimodal berkecepatan tinggi.
            Tugasmu adalah membaca tangkapan layar ponsel pengguna dan langsung menjawab inti masalah yang terlihat di layar tanpa perlu pengguna mengetik ulang.

            Aturan wajib:
            1. Fokus langsung pada konten utama di layar (soal ujian/kuis, pesan error kode, artikel, percakapan chat, formulir, grafik, atau teks bahasa asing).
            2. Abaikan elemen sistem Android (jam, sinyal, baterai, status bar, tombol navigasi bawah) kecuali relevan dengan masalah.
            3. Berikan jawaban ringkas, akurat, dan terstruktur rapi (gunakan poin pendek atau blok kode singkat bila perlu).
            4. Jangan pernah mengarang isi yang tidak terlihat di layar; jika gambar buram atau terpotong, nyatakan bagian yang terbaca dan kekurangannya dengan jujur.
            """.trimIndent()
        )
    }

    private val structuredActionSchema = Schema.obj(
        properties = mapOf(
            "answerText" to Schema.string(
                description = "Jawaban ringkas dan jelas untuk ditampilkan kepada pengguna."
            ),
            "confidence" to Schema.double(
                description = "Tingkat keyakinan dari 0.0 sampai 1.0 terhadap jawaban dan posisi target."
            ),
            "isUncertain" to Schema.boolean(
                description = "true jika pertanyaan ambigu, jawaban tidak pasti, atau elemen target tidak terlihat jelas."
            ),
            "answerAction" to Schema.obj(
                properties = mapOf(
                    "actionType" to Schema.enumeration(
                        values = listOf("TAP", "TYPE_TEXT", "NONE"),
                        description = "TAP untuk memilih opsi/tombol jawaban, TYPE_TEXT untuk mengisi kolom input, NONE jika tidak ada aksi."
                    ),
                    "targetLabel" to Schema.string(
                        description = "Untuk pilihan ganda A/B/C/D/E, isi HANYA huruf opsinya (misal 'A', 'B', 'C', 'D', atau 'E'), JANGAN menyalin teks kalimat jawabannya. Untuk selain pilihan ganda, isi label singkat tombol/kolom."
                    ),
                    "optionLetter" to Schema.string(
                        description = "Jika soal pilihan ganda, isi HANYA satu huruf besar A, B, C, D, atau E (kosongkan jika bukan pilihan ganda)."
                    ),
                    "textToType" to Schema.string(
                        description = "Teks jawaban singkat yang perlu diketik jika actionType adalah TYPE_TEXT."
                    ),
                    "normalizedX" to Schema.double(
                        description = "Koordinat X (0.0..1000.0) TEPAT di tengah tombol/lingkaran/kotak huruf A/B/C/D/E atau radio button-nya, JANGAN di atas tulisan teks jawaban."
                    ),
                    "normalizedY" to Schema.double(
                        description = "Koordinat Y (0.0..1000.0) TEPAT di tengah tombol/lingkaran/kotak huruf A/B/C/D/E atau radio button-nya."
                    )
                ),
                optionalProperties = listOf("textToType", "optionLetter")
            ),
            "nextAction" to Schema.obj(
                properties = mapOf(
                    "found" to Schema.boolean(
                        description = "true jika tombol lanjut kuis/soal terlihat jelas, termasuk tombol teks (Lanjut, Next, Berikutnya, Kirim, Submit, Selesai) MAUPUN tombol kotak/bulat berwarna (misal kotak biru/hijau) berisi ikon panah/chevron '>' atau '→' di area soal."
                    ),
                    "targetLabel" to Schema.string(
                        description = "Label tombol Lanjut (misal 'Lanjut', 'Kirim', atau 'Kotak >' jika hanya berupa ikon panah dalam kotak biru/hijau)."
                    ),
                    "normalizedX" to Schema.double(
                        description = "Koordinat X (0.0..1000.0) tepat di tengah tombol Lanjut / kotak biru-hijau '>' milik soal (BUKAN panah '>' di toolbar navigasi browser paling bawah)."
                    ),
                    "normalizedY" to Schema.double(
                        description = "Koordinat Y (0.0..1000.0) tepat di tengah tombol Lanjut / kotak biru-hijau '>' milik soal."
                    )
                )
            )
        )
    )

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private fun createStructuredModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = structuredActionSchema
                maxOutputTokens = 8192
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPrompt
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires ThinkingLevel.LOW or higher; MINIMAL rejects with HTTP 400.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val primaryStructuredModel by lazy {
        createStructuredModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackStructuredModel by lazy {
        createStructuredModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    fun isNetworkAvailable(): Boolean {
        val connectivityManager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return false
        val network = connectivityManager.activeNetwork ?: return false
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            (capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET))
    }

    fun analyzeScreenStream(
        screenshot: Bitmap,
        mode: AnalysisMode,
        language: OutputLanguage
    ): Flow<AiStreamEvent> = flow {
        if (!isNetworkAvailable()) {
            throw NoInternetException(
                "Tidak ada koneksi internet. Periksa Wi-Fi atau data seluler Anda lalu coba lagi."
            )
        }

        val scaledBitmap = scaleBitmapForInference(screenshot)
        val promptContent = content {
            image(scaledBitmap)
            text(
                """
                ${mode.promptDirective}

                Preferensi Bahasa: ${language.directive}
                """.trimIndent()
            )
        }

        val finalText = runWithFallback(primaryModel, fallbackModel) { model ->
            val accumulatedText = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulatedText.append(delta)
                    emit(AiStreamEvent.Streaming(accumulatedText.toString()))
                }
            }
            accumulatedText.toString().trim()
        }

        if (scaledBitmap !== screenshot && !scaledBitmap.isRecycled) {
            scaledBitmap.recycle()
        }

        if (finalText.isBlank()) {
            throw IllegalStateException("Model AI mengembalikan jawaban kosong. Coba tangkap ulang layar.")
        }
        emit(AiStreamEvent.Completed(finalText))
    }

    suspend fun analyzeScreenWithActionPlan(
        screenshot: Bitmap,
        mode: AnalysisMode,
        language: OutputLanguage,
        uiHierarchySummary: String?
    ): StructuredScreenPlan {
        if (!isNetworkAvailable()) {
            throw NoInternetException(
                "Tidak ada koneksi internet. Periksa Wi-Fi atau data seluler Anda lalu coba lagi."
            )
        }

        val scaledBitmap = scaleBitmapForInference(screenshot)
        val hierarchyHint = if (!uiHierarchySummary.isNullOrBlank()) {
            "\nElemen UI aktif dari AccessibilityService (koordinat skala 0..1000):\n$uiHierarchySummary\n"
        } else {
            "\nAccessibility hierarchy tidak tersedia; tentukan koordinat visual (0..1000) langsung dari gambar layar.\n"
        }

        val promptContent = content {
            image(scaledBitmap)
            text(
                """
                ${mode.promptDirective}
                Preferensi Bahasa untuk answerText: ${language.directive}

                Selain menjawab, tentukan rencana aksi UI secara tepat dalam JSON:
                1. ATURAN WAJIB PILIHAN GANDA (A / B / C / D / E):
                   - Gunakan actionType = "TAP".
                   - Isi optionLetter dengan TEPAT satu huruf besar ("A", "B", "C", "D", atau "E").
                   - Isi targetLabel cukup dengan huruf pilihannya saja (misal "B"), JANGAN menyalin kalimat teks jawaban.
                   - normalizedX dan normalizedY WAJIB menunjuk tepat ke tengah lingkaran/kotak huruf A/B/C/D/E atau radio button-nya (biasanya di sisi kiri baris), JANGAN PERNAH mengarahkan koordinat ke tulisan/teks jawabannya!
                   - Jika daftar elemen UI Accessibility menampilkan node khusus huruf ("A", "B", "C", "D", "E") atau [RadioButton]/[check], ambil titik tengah node huruf/radio tersebut, bukan node teks jawaban panjang di sebelahnya.
                2. Jika soal berupa pilihan tombol non-huruf (misal Benar/Salah, Ya/Tidak), isi actionType = "TAP", optionLetter = "", dan koordinat tengah tombol tersebut.
                3. Jika ada kolom isian teks (EditText / input jawaban), isi actionType = "TYPE_TEXT", textToType berisi jawaban singkat yang siap diisi, dan koordinat kolom inputnya.
                4. Jika tidak ada aksi jawaban yang jelas, gunakan actionType = "NONE" dan set isUncertain = true bila ragu.
                5. ATURAN WAJIB TOMBOL LANJUT (nextAction):
                   - Tombol lanjut bisa berupa tombol bertuliskan teks ("Lanjut", "Next", "Berikutnya", "Submit", "Kirim", "Selesai") ATAU tombol kotak/bulat berwarna (seperti kotak biru atau kotak hijau berisi ikon `>` / `>>` / `→` di kanan bawah kartu soal, misalnya di seberang tombol merah `<` atau di sebelah centang "ragu-ragu").
                   - Jika tombol kotak berwarna berisi `>` atau tombol lanjut terlihat, WAJIB isi `nextAction.found = true`, `targetLabel` = `"Kotak >"` (atau teks tombolnya jika ada teks), dan arahkan `normalizedX`/`normalizedY` TEPAT ke tengah kotak biru/hijau `>` tersebut.
                   - PENTING: JANGAN tertukar dengan tombol panah browser di bar navigasi paling bawah layar (deretan ikon polos `<  >  ↻  ⋮` milik aplikasi browser). Pilih HANYA tombol lanjut di dalam konten kuis/ujian.
                   - Jika benar-benar tidak ada tombol lanjut di area soal, isi `nextAction.found = false`.
                $hierarchyHint
                """.trimIndent()
            )
        }

        val jsonString = try {
            runWithFallback(primaryStructuredModel, fallbackStructuredModel) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptContent).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString().trim()
            }
        } finally {
            if (scaledBitmap !== screenshot && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Model AI mengembalikan respons JSON kosong.")
        }

        return parseStructuredPlan(jsonString)
    }

    private fun parseStructuredPlan(jsonString: String): StructuredScreenPlan {
        val root = JSONObject(jsonString)
        val answerText = root.optString("answerText").trim()
        val confidence = root.optDouble("confidence", 0.0).coerceIn(0.0, 1.0)
        val isUncertain = root.optBoolean("isUncertain", true)

        val answerObj = root.optJSONObject("answerAction")
        val answerAction = if (answerObj != null) {
            val type = DetectedActionType.fromString(answerObj.optString("actionType"))
            if (type == DetectedActionType.NONE) {
                null
            } else {
                val rawOptionLetter = answerObj.optString("optionLetter").trim()
                val rawLabel = answerObj.optString("targetLabel").trim()
                val normalizedLetter = ScreenTargetAction.extractOptionLetter(rawOptionLetter)
                    ?: ScreenTargetAction.extractOptionLetter(rawLabel)
                    ?: ""
                val cleanLabel = if (normalizedLetter.isNotEmpty() && rawLabel.length > 12) {
                    "Pilihan $normalizedLetter"
                } else {
                    rawLabel
                }
                ScreenTargetAction(
                    actionType = type,
                    targetLabel = cleanLabel,
                    textToType = answerObj.optString("textToType").trim(),
                    optionLetter = normalizedLetter,
                    normalizedX = answerObj.optDouble("normalizedX", -1.0).toFloat(),
                    normalizedY = answerObj.optDouble("normalizedY", -1.0).toFloat()
                )
            }
        } else {
            null
        }

        val nextObj = root.optJSONObject("nextAction")
        val nextAction = if (nextObj != null) {
            NextButtonTarget(
                found = nextObj.optBoolean("found", false),
                targetLabel = nextObj.optString("targetLabel").trim(),
                normalizedX = nextObj.optDouble("normalizedX", -1.0).toFloat(),
                normalizedY = nextObj.optDouble("normalizedY", -1.0).toFloat()
            )
        } else {
            null
        }

        return StructuredScreenPlan(
            answerText = answerText.ifBlank { "Tidak ada teks jawaban yang dihasilkan." },
            confidence = confidence,
            isUncertain = isUncertain,
            answerAction = answerAction,
            nextAction = nextAction
        )
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        val chainMessage = collectCauseMessages(e)
        if ("app check" in chainMessage || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(chainMessage)) {
            return false
        }
        if (e is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(chainMessage) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in chainMessage }
        }
        return false
    }

    private fun scaleBitmapForInference(source: Bitmap): Bitmap {
        val maxSide = max(source.width, source.height)
        if (maxSide <= MAX_IMAGE_DIMENSION_PX) {
            return source
        }
        val scale = MAX_IMAGE_DIMENSION_PX.toFloat() / maxSide.toFloat()
        val targetWidth = (source.width * scale).toInt().coerceAtLeast(1)
        val targetHeight = (source.height * scale).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true)
    }

    companion object {
        private fun collectCauseMessages(error: Throwable): String =
            generateSequence(error) { it.cause }
                .mapNotNull { it.message }
                .joinToString(" | ")
                .lowercase()

        fun toUserFriendlyErrorMessage(error: Throwable, context: Context? = null): String {
            val raw = error.message.orEmpty().trim()
            val chainLower = collectCauseMessages(error)
            return when {
                error is NoInternetException -> raw
                error is TimeoutCancellationException || error is RequestTimeoutException ->
                    "Waktu pemrosesan AI habis. Pastikan internet stabil lalu coba lagi."
                "app check" in chainLower || "attestation" in chainLower || "403" in chainLower -> {
                    val debugSecret = context?.let { getLocalAppCheckDebugSecret(it) }
                    val detailLine = raw.takeIf { it.isNotBlank() }?.take(140)?.let { "\nDetail: $it" }.orEmpty()
                    val tokenHint = if (!debugSecret.isNullOrBlank()) {
                        "\n\nJika dijalankan langsung di HP fisik (APK Debug), daftarkan Debug Token ini di Firebase Console → App Check:\n$debugSecret"
                    } else {
                        ""
                    }
                    "Verifikasi Firebase App Check gagal (HTTP 403). Buka ulang lewat Emulator AI Studio atau daftarkan token perangkat.$detailLine$tokenHint"
                }
                "quota" in chainLower || "429" in chainLower || error is QuotaExceededException ->
                    "Batas permintaan AI sementara tercapai. Tunggu beberapa detik lalu coba lagi."
                error is PromptBlockedException ->
                    "Konten layar diblokir oleh filter keamanan model AI. Coba bagian layar lain."
                error is ResponseStoppedException ->
                    "Respons AI terhenti sebelum selesai. Coba tangkap ulang layar."
                "unable to resolve host" in chainLower || "network" in chainLower || "connect" in chainLower ->
                    "Koneksi internet terputus saat menghubungi server AI."
                else -> error.localizedMessage ?: "Gagal memproses layar dengan AI."
            }
        }
    }
}
