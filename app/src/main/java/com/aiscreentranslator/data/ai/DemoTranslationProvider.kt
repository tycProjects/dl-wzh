package com.aiscreentranslator.data.ai

import com.aiscreentranslator.domain.model.AiConfig
import com.aiscreentranslator.domain.model.SourceLanguage
import com.aiscreentranslator.domain.model.TranslationOutcome
import com.aiscreentranslator.domain.model.TranslationRequest
import com.aiscreentranslator.domain.model.TranslationResult
import com.aiscreentranslator.domain.ocr.OcrPostProcessor

/**
 * Explicitly segregated Demo Mode provider.
 * NEVER masquerades as live AI translation: every result carries `isDemoResult = true`
 * and an explicit `[DEMO MODE]` disclaimer so users always know whether they are using
 * a real AI API or offline UI preview mode.
 */
class DemoTranslationProvider : AiTranslationProvider {

    override val providerName: String = "Demo Mode (Offline Preview)"

    private val demoExamples: Map<String, Pair<String, List<String>>> = mapOf(
        "why did you leave?" to (
            "ทำไมคุณถึงจากไปล่ะ?" to listOf("ทำไมเธอถึงไปล่ะ?", "ทำไมถึงทิ้งไปแบบนั้น?")
        ),
        "i had no choice." to (
            "ฉันไม่มีทางเลือกเลย" to listOf("ผมไม่มีทางเลือกจริง ๆ", "มันจำเป็นจริง ๆ ฉันเลือกไม่ได้")
        ),
        "no cap, that boss fight was insane!" to (
            "พูดจริงเลยนะ บอสตัวนั้นสู้โหดมาก!" to listOf("เอาจริงนะ ด่านบอสนั่นเดือดสุด ๆ!", "ไม่จกตา บอสนั่นโหดเกิน!")
        ),
        "你准备好了吗？" to (
            "คุณพร้อมหรือยัง?" to listOf("พร้อมลุยหรือยัง?", "เตรียมตัวพร้อมแล้วใช่ไหม?")
        ),
        "别担心，一切都会好起来的。" to (
            "ไม่ต้องห่วงนะ เดี๋ยวทุกอย่างก็จะดีขึ้นเอง" to listOf("อย่ากังวลไปเลย เดี๋ยวอะไร ๆ ก็จะคลี่คลายเอง")
        )
    )

    override suspend fun translate(
        request: TranslationRequest,
        config: AiConfig,
        apiKey: String
    ): TranslationOutcome {
        val normalized = request.text.trim().lowercase()
        val (detected, _) = OcrPostProcessor.detectLanguage(request.text)
        val matched = demoExamples[normalized]

        val translatedText = if (matched != null) {
            "[DEMO] ${matched.first}"
        } else {
            "[DEMO MODE — ยังไม่ได้เชื่อมต่อ AI จริง] ตัวอย่างข้อความที่อ่านได้ (${detected.thaiLabel}): \"${request.text.trim()}\"\nกรุณาปิด Demo Mode และตั้งค่า Gemini / OpenAI API Key เพื่อแปลด้วย AI จริง"
        }

        val alternatives = matched?.second?.map { "[DEMO] $it" } ?: emptyList()

        return TranslationOutcome.Success(
            TranslationResult(
                originalText = request.text,
                translatedText = translatedText,
                alternatives = alternatives,
                detectedLanguage = if (detected == SourceLanguage.AUTO) request.sourceLanguageHint else detected,
                style = request.style,
                toneNote = "โหมดสาธิต (Demo Mode) — ไม่ได้ส่งข้อมูลไปยัง AI API จริง",
                usedContextCount = request.contextTurns.size,
                providerName = providerName,
                latencyMs = 15L,
                isDemoResult = true
            )
        )
    }
}
