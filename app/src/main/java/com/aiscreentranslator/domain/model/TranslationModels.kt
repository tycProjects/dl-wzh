package com.aiscreentranslator.domain.model

import kotlinx.serialization.Serializable

/**
 * Supported source languages for OCR and AI Translation.
 * Target language is Thai (ภาษาไทย).
 */
enum class SourceLanguage(
    val code: String,
    val displayName: String,
    val nativeLabel: String,
    val thaiLabel: String
) {
    AUTO("auto", "Auto Detect", "EN / 中文", "ตรวจจับอัตโนมัติ (EN / จีน)"),
    ENGLISH("en", "English", "English", "อังกฤษ"),
    CHINESE_SIMPLIFIED("zh-Hans", "Chinese (Simplified)", "简体中文", "จีนตัวย่อ"),
    CHINESE_TRADITIONAL("zh-Hant", "Chinese (Traditional)", "繁體中文", "จีนตัวเต็ม");

    companion object {
        fun fromCode(code: String?): SourceLanguage {
            val normalized = code?.trim()?.lowercase() ?: return AUTO
            return when {
                normalized in setOf("en", "english", "eng") -> ENGLISH
                normalized in setOf("zh-hans", "zh-cn", "zh_cn", "zh-sg", "simplified", "chinese simplified") -> CHINESE_SIMPLIFIED
                normalized in setOf("zh-hant", "zh-tw", "zh_tw", "zh-hk", "traditional", "chinese traditional") -> CHINESE_TRADITIONAL
                normalized.startsWith("zh") -> CHINESE_SIMPLIFIED
                else -> AUTO
            }
        }
    }
}

/**
 * Translation tone/style presets. Default is NATURAL.
 */
enum class TranslationStyle(
    val id: String,
    val displayName: String,
    val thaiLabel: String,
    val description: String
) {
    NATURAL("natural", "Natural", "ภาษาพูดธรรมชาติ", "ลื่นไหล เป็นธรรมชาติ เข้าใจง่ายแบบคนไทยใช้จริง"),
    CASUAL("casual", "Casual", "ภาษาคุยทั่วไป", "เป็นกันเอง เหมาะกับแชต โซเชียล และบทสนทนาทั่วไป"),
    FORMAL("formal", "Formal", "ภาษาสุภาพ", "สุภาพ เรียบร้อย เหมาะกับบทความ เอกสาร หรืองานทางการ"),
    GAMING("gaming", "Gaming", "ภาษาเกม", "เหมาะกับเกม RPG/MOBA รักษาชื่อเฉพาะและศัพท์เกมอย่างแม่นยำ"),
    LITERAL("literal", "Literal", "แปลตรงความหมาย", "รักษาโครงสร้างและความหมายใกล้เคียงต้นฉบับมากที่สุด");

    companion object {
        fun fromId(id: String?): TranslationStyle =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: NATURAL
    }
}

/**
 * Performance & Battery Optimization profiles for Continuous Live Translation.
 */
enum class PerformanceMode(
    val id: String,
    val displayName: String,
    val thaiLabel: String,
    val frameIntervalMs: Long,
    val visualDiffThreshold: Float,
    val debounceMs: Long,
    val maxRequestsPerMinute: Int
) {
    BATTERY_SAVER(
        id = "battery_saver",
        displayName = "Battery Saver",
        thaiLabel = "ประหยัดแบตเตอรี่",
        frameIntervalMs = 2000L,
        visualDiffThreshold = 0.045f,
        debounceMs = 650L,
        maxRequestsPerMinute = 18
    ),
    BALANCED(
        id = "balanced",
        displayName = "Balanced",
        thaiLabel = "สมดุล (แนะนำ)",
        frameIntervalMs = 1000L,
        visualDiffThreshold = 0.025f,
        debounceMs = 350L,
        maxRequestsPerMinute = 35
    ),
    PERFORMANCE(
        id = "performance",
        displayName = "Performance",
        thaiLabel = "ความเร็วสูง",
        frameIntervalMs = 500L,
        visualDiffThreshold = 0.015f,
        debounceMs = 200L,
        maxRequestsPerMinute = 60
    );

    companion object {
        fun fromId(id: String?): PerformanceMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BALANCED
    }
}

/**
 * Supported AI Translation Providers.
 */
enum class AiProviderType(
    val id: String,
    val displayName: String,
    val defaultEndpoint: String,
    val defaultModel: String,
    val recommendedModels: List<String>
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini API",
        defaultEndpoint = "https://generativelanguage.googleapis.com/v1beta",
        defaultModel = "gemini-2.5-flash",
        recommendedModels = listOf("gemini-2.5-flash", "gemini-2.0-flash", "gemini-2.5-pro")
    ),
    OPENAI_COMPATIBLE(
        id = "openai_compatible",
        displayName = "OpenAI-Compatible API",
        defaultEndpoint = "https://api.openai.com/v1/chat/completions",
        defaultModel = "gpt-4o-mini",
        recommendedModels = listOf("gpt-4o-mini", "gpt-4.1-mini", "gpt-4o", "deepseek-chat")
    ),
    CUSTOM_ENDPOINT(
        id = "custom_endpoint",
        displayName = "Custom / Backend Proxy",
        defaultEndpoint = "https://your-proxy.example.com/v1/translate",
        defaultModel = "default",
        recommendedModels = listOf("default", "gemini-2.5-flash", "gpt-4o-mini")
    );

    companion object {
        fun fromId(id: String?): AiProviderType =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GEMINI
    }
}

enum class GameContentCategory(val label: String, val thaiLabel: String) {
    DIALOGUE("Dialogue", "บทสนทนา"),
    QUEST("Quest", "ภารกิจ / เควสต์"),
    ITEM_DESCRIPTION("Item Description", "รายละเอียดไอเทม"),
    SKILL_DESCRIPTION("Skill Description", "คำอธิบายสกิล"),
    CHARACTER_INFO("Character Info", "ข้อมูลตัวละคร"),
    GAME_MENU("Game Menu", "เมนูเกม"),
    SYSTEM_MESSAGE("System Message", "ข้อความระบบ"),
    GENERAL("General", "ทั่วไป")
}

enum class AppThemeMode(val id: String, val thaiLabel: String) {
    DEEP_DARK("deep_dark", "Deep Dark (ค่าเริ่มต้น)"),
    HIGH_CONTRAST_DARK("high_contrast_dark", "High-Contrast Dark"),
    SYSTEM("system", "ตามระบบ Android");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEEP_DARK
    }
}

data class BoundingBoxRect(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
    val area: Int get() = width * height
    val centerX: Float get() = (left + right) / 2f
    val centerY: Float get() = (top + bottom) / 2f
}

data class OcrBlock(
    val text: String,
    val boundingBox: BoundingBoxRect,
    val confidence: Float,
    val scriptHint: SourceLanguage,
    val lines: List<String> = listOf(text),
    val orderIndex: Int = 0
)

data class OcrResult(
    val blocks: List<OcrBlock>,
    val fullOrderedText: String,
    val detectedLanguage: SourceLanguage,
    val averageConfidence: Float,
    val hasLowConfidenceSegments: Boolean,
    val lowConfidenceWarning: String? = null,
    val textHash: String = "",
    val processingTimeMs: Long = 0L,
    val isMixedLanguage: Boolean = false
) {
    val isEmpty: Boolean get() = fullOrderedText.isBlank()
}

data class ConversationTurn(
    val originalText: String,
    val translatedText: String,
    val sourceLanguage: SourceLanguage,
    val timestampMs: Long = System.currentTimeMillis()
)

data class GlossaryEntry(
    val id: Long = 0L,
    val sourceTerm: String,
    val targetTerm: String,
    val category: String = "Gaming",
    val gameTitle: String = "",
    val encounterCount: Int = 1
)

data class AiConfig(
    val providerType: AiProviderType = AiProviderType.GEMINI,
    val endpoint: String = AiProviderType.GEMINI.defaultEndpoint,
    val modelName: String = AiProviderType.GEMINI.defaultModel,
    val temperature: Float = 0.25f,
    val maxTokens: Int = 1024,
    val timeoutSeconds: Int = 25,
    val useBackendProxy: Boolean = false,
    val demoModeEnabled: Boolean = false
)

data class TranslationRequest(
    val text: String,
    val sourceLanguageHint: SourceLanguage = SourceLanguage.AUTO,
    val style: TranslationStyle = TranslationStyle.NATURAL,
    val gamingModeEnabled: Boolean = false,
    val gameContentCategory: GameContentCategory = GameContentCategory.GENERAL,
    val contextTurns: List<ConversationTurn> = emptyList(),
    val glossaryEntries: List<GlossaryEntry> = emptyList(),
    val ocrHasLowConfidence: Boolean = false,
    val forceBypassCache: Boolean = false,
    val requestAlternatives: Boolean = true
)

data class TranslationResult(
    val originalText: String,
    val translatedText: String,
    val alternatives: List<String> = emptyList(),
    val detectedLanguage: SourceLanguage = SourceLanguage.AUTO,
    val style: TranslationStyle = TranslationStyle.NATURAL,
    val toneNote: String? = null,
    val preservedTerms: List<String> = emptyList(),
    val confidenceWarning: String? = null,
    val usedContextCount: Int = 0,
    val providerName: String = "",
    val latencyMs: Long = 0L,
    val fromCache: Boolean = false,
    val isDemoResult: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

sealed class TranslationError(val userMessage: String, val technicalDetail: String = "") {
    data object ApiKeyMissing : TranslationError(
        userMessage = "ยังไม่ได้ตั้งค่า API Key กรุณาไปที่หน้า 'ตั้งค่า AI' เพื่อใส่ API Key ของคุณ หรือเปิด Demo Mode เพื่อทดลองอินเทอร์เฟซ",
        technicalDetail = "API key is missing in API mode"
    )

    data class QuotaExceeded(val retryAfterSeconds: Int? = null) : TranslationError(
        userMessage = if (retryAfterSeconds != null) {
            "API Quota เต็มหรือส่งคำขอถี่เกินไป กรุณารอ $retryAfterSeconds วินาที หรือตรวจสอบโควตาผู้ให้บริการ"
        } else {
            "API Quota เต็มหรือถูกจำกัดอัตราการเรียกใช้งาน กรุณาตรวจสอบโควตา API ของคุณ"
        },
        technicalDetail = "HTTP 429 Quota/Rate limit exceeded"
    )

    data object Unauthorized : TranslationError(
        userMessage = "API Key ไม่ถูกต้องหรือหมดอายุ กรุณาตรวจสอบคีย์ในหน้าตั้งค่า AI",
        technicalDetail = "HTTP 401/403 Authentication error"
    )

    data object NetworkUnavailable : TranslationError(
        userMessage = "ไม่สามารถเชื่อมต่ออินเทอร์เน็ตได้ กรุณาตรวจสอบการเชื่อมต่อเครือข่าย",
        technicalDetail = "Network unreachable or IO failure"
    )

    data object Timeout : TranslationError(
        userMessage = "การเชื่อมต่อ AI หมดเวลา กรุณาลองใหม่หรือเพิ่มค่า Timeout ในหน้าตั้งค่า",
        technicalDetail = "Request timed out"
    )

    data class ProviderFailure(val code: Int, val detail: String) : TranslationError(
        userMessage = "ผู้ให้บริการ AI ส่งข้อผิดพลาดกลับ (รหัส $code) กรุณาตรวจสอบ Model และ Endpoint",
        technicalDetail = detail
    )

    data class InvalidInput(val detail: String) : TranslationError(
        userMessage = detail,
        technicalDetail = detail
    )
}

sealed class TranslationOutcome {
    data class Success(val result: TranslationResult) : TranslationOutcome()
    data class Failure(val error: TranslationError) : TranslationOutcome()
}

enum class CaptureMode {
    INSTANT,
    LIVE
}

enum class ServiceStatus {
    STOPPED,
    STARTING,
    ACTIVE_INSTANT,
    ACTIVE_LIVE,
    PROTECTED_SCREEN,
    ERROR
}

data class LiveSubtitleItem(
    val id: Long,
    val originalText: String,
    val translatedText: String,
    val detectedLanguage: SourceLanguage,
    val timestampMs: Long,
    val isLowConfidence: Boolean = false,
    val isDemo: Boolean = false
)

data class AppSettings(
    val aiConfig: AiConfig = AiConfig(),
    val sourceLanguage: SourceLanguage = SourceLanguage.AUTO,
    val translationStyle: TranslationStyle = TranslationStyle.NATURAL,
    val performanceMode: PerformanceMode = PerformanceMode.BALANCED,
    val gamingModeEnabled: Boolean = false,
    val floatingButtonSizeDp: Int = 56,
    val floatingButtonOpacity: Float = 0.90f,
    val liveOverlayOpacity: Float = 0.85f,
    val showOriginalInOverlay: Boolean = true,
    val ocrSmallTextBoost: Boolean = true,
    val ocrMinConfidence: Float = 0.45f,
    val ocrSuppressDuplicates: Boolean = true,
    val saveTranslationHistory: Boolean = true,
    val privacyNoticeAccepted: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.DEEP_DARK
)

@Serializable
data class StructuredAiTranslationPayload(
    val translation: String = "",
    val alternatives: List<String> = emptyList(),
    val detected_language: String = "auto",
    val tone_note: String = "",
    val preserved_terms: List<String> = emptyList(),
    val uncertain_meaning: Boolean = false
)
