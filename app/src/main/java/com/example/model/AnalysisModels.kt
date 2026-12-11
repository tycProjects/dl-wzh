package com.example.model

enum class AnalysisMode(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String,
    val promptDirective: String
) {
    DIRECT(
        id = "direct",
        label = "Jawab Langsung",
        shortLabel = "Langsung",
        description = "Langsung berikan jawaban inti dari soal, pertanyaan, atau error di layar.",
        promptDirective = """
            Mode: JAWAB LANGSUNG.
            Berikan jawaban inti paling tepat secara langsung tanpa pembukaan panjang.
            - Jika ada soal/kuis/pilihan ganda: sebutkan jawaban yang benar terlebih dahulu lalu beri alasan singkat 1-2 kalimat.
            - Jika ada error kode/terminal: sebutkan penyebab utamanya dan kode/perintah perbaikannya langsung.
            - Jika ada teks asing/pesan: langsung berikan terjemahan atau balasan intinya.
            - Jika ada artikel/halaman umum: jawab apa inti masalah atau informasi terpentingnya dalam 2-4 baris.
        """.trimIndent()
    ),
    SUMMARIZE(
        id = "summarize",
        label = "Ringkas",
        shortLabel = "Ringkas",
        description = "Ubah teks panjang, chat, atau halaman menjadi poin-poin singkat yang padat.",
        promptDirective = """
            Mode: RINGKAS.
            Rangkum konten utama yang terlihat di layar secara sangat padat dan mudah dipindai:
            - Awali dengan 1 kalimat ringkasan utama (TL;DR).
            - Diikuti maksimal 3-5 poin bullet singkat berisi fakta, angka, atau keputusan penting.
            - Abaikan elemen UI navigasi, iklan, atau status bar ponsel.
        """.trimIndent()
    ),
    EXPLAIN(
        id = "explain",
        label = "Jelaskan",
        shortLabel = "Jelaskan",
        description = "Penjelasan runtut tentang makna, konsep, terjemahan, atau solusi langkah demi langkah.",
        promptDirective = """
            Mode: JELASKAN.
            Jelaskan konten utama di layar secara jernih namun tetap efisien:
            - Identifikasi apa yang sedang ditampilkan (soal, error, artikel, grafik, atau teks bahasa asing).
            - Jelaskan maksud atau penyebabnya langkah demi langkah dengan bahasa yang mudah dipahami.
            - Sertakan solusi, contoh, atau terjemahan lengkap jika relevan.
        """.trimIndent()
    );

    companion object {
        fun fromId(id: String?): AnalysisMode =
            entries.firstOrNull { it.id == id } ?: DIRECT
    }
}

enum class AutoActionMode(
    val id: String,
    val label: String,
    val shortLabel: String,
    val description: String
) {
    MANUAL(
        id = "manual",
        label = "Manual (Baca Saja)",
        shortLabel = "Manual",
        description = "Hanya menampilkan jawaban di kartu tanpa menyentuh layar secara otomatis."
    ),
    FILL_ONLY(
        id = "fill_only",
        label = "Hanya Isi Jawaban",
        shortLabel = "Isi Saja",
        description = "Otomatis memilih opsi atau mengisi jawaban, lalu berhenti agar Anda bisa memeriksa sebelum lanjut."
    ),
    AUTO_ANSWER_AND_NEXT(
        id = "auto_next",
        label = "Auto-Jawab & Lanjut",
        shortLabel = "Auto + Lanjut",
        description = "Otomatis memilih/mengisi jawaban, menunggu jeda aman, lalu menekan tombol Lanjut."
    );

    companion object {
        fun fromId(id: String?): AutoActionMode =
            entries.firstOrNull { it.id == id } ?: MANUAL
    }
}

enum class OutputLanguage(
    val id: String,
    val label: String,
    val directive: String
) {
    INDONESIAN(
        id = "id",
        label = "Indonesia",
        directive = "Selalu jawab dalam Bahasa Indonesia yang jelas, natural, dan ringkas."
    ),
    MATCH_SCREEN(
        id = "auto",
        label = "Ikuti Layar",
        directive = "Jawab mengikuti bahasa utama teks yang terlihat di layar (jika campuran atau visual saja, gunakan Bahasa Indonesia)."
    ),
    ENGLISH(
        id = "en",
        label = "English",
        directive = "Always answer in clear, concise English."
    );

    companion object {
        fun fromId(id: String?): OutputLanguage =
            entries.firstOrNull { it.id == id } ?: INDONESIAN
    }
}

enum class BubbleSizeOption(
    val id: String,
    val label: String,
    val sizeDp: Int
) {
    COMPACT("compact", "Kecil", 48),
    MEDIUM("medium", "Sedang", 58),
    LARGE("large", "Besar", 68);

    companion object {
        fun fromId(id: String?): BubbleSizeOption =
            entries.firstOrNull { it.id == id } ?: MEDIUM
    }
}

enum class DetectedActionType {
    TAP,
    TYPE_TEXT,
    NONE;

    companion object {
        fun fromString(raw: String?): DetectedActionType = when (raw?.uppercase()) {
            "TAP" -> TAP
            "TYPE_TEXT" -> TYPE_TEXT
            else -> NONE
        }
    }
}

data class ScreenTargetAction(
    val actionType: DetectedActionType,
    val targetLabel: String,
    val textToType: String = "",
    val optionLetter: String = "",
    val normalizedX: Float,
    val normalizedY: Float
) {
    fun hasValidCoordinates(): Boolean =
        normalizedX in 0f..1000f && normalizedY in 0f..1000f

    fun normalizedOptionLetter(): String? {
        val fromField = extractOptionLetter(optionLetter)
        if (fromField != null) return fromField
        return extractOptionLetter(targetLabel)
    }

    companion object {
        private val LETTER_REGEX = Regex(
            pattern = "^(?:pilihan|opsi|option)?\\s*[\\(\\[]?([A-E])[\\)\\].:\\s]*\$",
            option = RegexOption.IGNORE_CASE
        )

        fun extractOptionLetter(raw: String?): String? {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isEmpty()) return null
            val match = LETTER_REGEX.matchEntire(cleaned) ?: return null
            return match.groupValues[1].uppercase()
        }
    }
}

data class NextButtonTarget(
    val found: Boolean,
    val targetLabel: String,
    val normalizedX: Float,
    val normalizedY: Float
) {
    fun hasValidCoordinates(): Boolean =
        found && normalizedX in 0f..1000f && normalizedY in 0f..1000f
}

data class StructuredScreenPlan(
    val answerText: String,
    val confidence: Double,
    val isUncertain: Boolean,
    val answerAction: ScreenTargetAction?,
    val nextAction: NextButtonTarget?
) {
    fun isSafeToAutomate(minConfidence: Double = 0.65): Boolean =
        !isUncertain && confidence >= minConfidence
}

enum class AutomationPhase {
    IDLE,
    RUNNING,
    COMPLETED,
    CANCELLED,
    ABORTED_SAFETY,
    FAILED
}

data class AutomationExecutionStatus(
    val phase: AutomationPhase = AutomationPhase.IDLE,
    val currentStepMessage: String = "",
    val logs: List<String> = emptyList()
)

data class UserPreferences(
    val defaultMode: AnalysisMode = AnalysisMode.DIRECT,
    val outputLanguage: OutputLanguage = OutputLanguage.INDONESIAN,
    val autoCopyEnabled: Boolean = false,
    val hapticEnabled: Boolean = true,
    val customBubbleImagePath: String? = null,
    val customBubbleImageRevision: Long = 0L,
    val bubbleSize: BubbleSizeOption = BubbleSizeOption.MEDIUM,
    val bubbleOpacity: Float = 1.0f,
    val autoActionMode: AutoActionMode = AutoActionMode.MANUAL,
    val autoActionDelayMs: Long = 1000L,
    val geminiApiKey: String = ""
)

data class CaptureHistoryItem(
    val id: String,
    val timestampMillis: Long,
    val mode: AnalysisMode,
    val responseText: String
)

enum class OverlayErrorType {
    SCREENSHOT_FAILED,
    PROJECTION_REVOKED,
    NO_INTERNET,
    AI_ERROR
}

sealed interface OverlayUiState {
    data object BubbleIdle : OverlayUiState
    data object Capturing : OverlayUiState
    data class Loading(val mode: AnalysisMode) : OverlayUiState
    data class Streaming(
        val mode: AnalysisMode,
        val text: String
    ) : OverlayUiState
    data class Success(
        val mode: AnalysisMode,
        val text: String,
        val plan: StructuredScreenPlan? = null
    ) : OverlayUiState
    data class Error(
        val mode: AnalysisMode,
        val type: OverlayErrorType,
        val message: String
    ) : OverlayUiState
}
