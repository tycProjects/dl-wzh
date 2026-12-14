package com.aiscreentranslator.domain.translation

import com.aiscreentranslator.domain.model.GameContentCategory
import com.aiscreentranslator.domain.model.SourceLanguage
import com.aiscreentranslator.domain.model.TranslationRequest
import com.aiscreentranslator.domain.model.TranslationStyle

/**
 * Builds context-aware, culturally natural system and user prompts for AI translation providers.
 * Enforces all 10 Translation Quality Rules, 5 Styles, Context Memory, and Smart Gaming rules.
 */
object PromptBuilder {

    fun buildSystemPrompt(request: TranslationRequest): String {
        val styleInstruction = when (request.style) {
            TranslationStyle.NATURAL ->
                "Style: Natural Thai (ภาษาพูดธรรมชาติ) — fluent, idiomatic, sounds like a native Thai speaker while faithful to the source."
            TranslationStyle.CASUAL ->
                "Style: Casual Thai (ภาษาคุยทั่วไป) — relaxed, friendly, natural chat/social tone (like real Thai messaging), keeping speaker attitude."
            TranslationStyle.FORMAL ->
                "Style: Formal Thai (ภาษาสุภาพ) — polite, clear, professional Thai suitable for articles, UI notices, or formal conversation."
            TranslationStyle.GAMING ->
                "Style: Gaming Thai (ภาษาเกม) — authentic Thai gaming localization style; preserve fantasy/RPG/MOBA terms, character names, skill names, stats, and dramatic dialogue tone."
            TranslationStyle.LITERAL ->
                "Style: Literal (แปลตรงความหมาย) — stay close to exact source wording and sentence structure while remaining readable Thai."
        }

        val gamingBlock = if (request.gamingModeEnabled || request.style == TranslationStyle.GAMING) {
            val categoryNote = if (request.gameContentCategory != GameContentCategory.GENERAL) {
                "Detected game UI type: ${request.gameContentCategory.label} (${request.gameContentCategory.thaiLabel})."
            } else {
                "Game UI localization mode active."
            }
            """
            |SMART GAMING TRANSLATION RULES:
            |- $categoryNote
            |- Preserve proper nouns (character names, guild names, regions, unique skills/items) accurately without bizarre literal translations.
            |- Keep full details of long quest/item/skill descriptions without truncating stats, percentages, or conditions.
            |- Match Thai gaming community conventions for buffs, debuffs, cooldowns, crits, and RPG dialogue.
            """.trimMargin()
        } else {
            ""
        }

        val ocrWarningInstruction = if (request.ocrHasLowConfidence) {
            "\n- NOTE: OCR reported low-confidence text. Translate only what is genuinely readable; DO NOT hallucinate missing words. Set uncertain_meaning=true if unclear."
        } else {
            ""
        }

        return """
            |You are an expert Native Thai Translator, Linguist, and Localization Specialist translating English, Chinese Simplified, and Chinese Traditional into natural Thai (ภาษาไทย).
            |
            |CORE TRANSLATION QUALITY RULES (STRICTLY FOLLOW ALL 10):
            |1. Thai output must sound completely natural and idiomatic.
            |2. NEVER translate word-for-word when it produces awkward "translationese" Thai.
            |3. NEVER invent or add meaning that does not exist in the source text.
            |4. Preserve speaker tone, emotion, sarcasm, urgency, and attitude.
            |5. Use Thai that everyday native Thai readers immediately understand.
            |6. Chat messages must read like how Thai people actually talk.
            |7. Understand slang, idioms, internet language, memes, cultural nuance, and gaming terminology.
            |8. Preserve person names, place names, brands, and game proper nouns accurately.
            |9. Carefully consider previous conversation turns (Context Memory) for pronouns, ellipsis, and emotional continuity.
            |10. NEVER guess hidden meaning when context is genuinely insufficient; keep it faithful and set uncertain_meaning=true if ambiguous.$ocrWarningInstruction
            |
            |$styleInstruction
            |$gamingBlock
            |
            |OUTPUT FORMAT (STRICT JSON ONLY, NO MARKDOWN FENCES):
            |{
            |  "translation": "Primary natural Thai translation",
            |  "alternatives": ["Alternative phrasing 1", "Alternative phrasing 2"],
            |  "detected_language": "en" | "zh-Hans" | "zh-Hant" | "auto",
            |  "tone_note": "Brief Thai note on tone/slang/context if helpful, else empty string",
            |  "preserved_terms": ["Proper nouns or game terms preserved"],
            |  "uncertain_meaning": false
            |}
        """.trimMargin()
    }

    fun buildUserPrompt(request: TranslationRequest): String {
        val sb = StringBuilder()

        if (request.sourceLanguageHint != SourceLanguage.AUTO) {
            sb.appendLine("Source Language Hint: ${request.sourceLanguageHint.displayName} (${request.sourceLanguageHint.code})")
        } else {
            sb.appendLine("Source Language Hint: Auto-detect (English, Chinese Simplified, Chinese Traditional, or Mixed)")
        }

        if (request.contextTurns.isNotEmpty()) {
            sb.appendLine("\nPrevious Conversation Context (oldest -> newest, use for pronouns & continuity):")
            request.contextTurns.forEachIndexed { index, turn ->
                sb.appendLine("  [${index + 1}] Source: ${turn.originalText}")
                sb.appendLine("      Thai:   ${turn.translatedText}")
            }
        }

        val matchingGlossary = if (request.gamingModeEnabled || request.style == TranslationStyle.GAMING) {
            GamingGlossaryManager.findMatchingTerms(request.text, request.glossaryEntries)
        } else {
            request.glossaryEntries.filter { request.text.contains(it.sourceTerm, ignoreCase = true) }
        }

        if (matchingGlossary.isNotEmpty()) {
            sb.appendLine("\nGlossary / Terms to Preserve:")
            matchingGlossary.take(20).forEach { entry ->
                sb.appendLine("  - ${entry.sourceTerm} => ${entry.targetTerm}")
            }
        }

        if (!request.requestAlternatives) {
            sb.appendLine("\nNote: Keep alternatives array empty to minimize latency.")
        }

        sb.appendLine("\nTranslate the following text into Thai and return ONLY valid JSON:")
        sb.appendLine("\"\"\"")
        sb.appendLine(request.text.trim())
        sb.append("\"\"\"")
        return sb.toString()
    }
}
