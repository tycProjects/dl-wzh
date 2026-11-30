package com.mayaai.assistant.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Non-secret preferences. Credentials live in [com.mayaai.assistant.security.CredentialsRepository]. */
data class SettingsSnapshot(
    val geminiModel: String = AppSettings.DEFAULT_GEMINI_MODEL,
    val elevenModelId: String = AppSettings.DEFAULT_ELEVEN_MODEL,
    /** Saves conversations to the local Room database. Long-term facts are always explicit. */
    val memoryEnabled: Boolean = true,
    val speakResponses: Boolean = true,
    val fallbackTtsEnabled: Boolean = true,
    /** BCP-47 tag for speech recognition and the fallback voice. */
    val speechLanguage: String = "en-IN",
    /** Digits of the user's country calling code (e.g. "880"), used to build wa.me links from local numbers. */
    val defaultCountryCode: String = "",
)

class AppSettings(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("maya_settings", Context.MODE_PRIVATE)

    private val _flow = MutableStateFlow(load())
    val flow: StateFlow<SettingsSnapshot> = _flow.asStateFlow()
    val value: SettingsSnapshot get() = _flow.value

    private fun load() = SettingsSnapshot(
        geminiModel = prefs.getString(K_GEMINI_MODEL, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_GEMINI_MODEL,
        elevenModelId = prefs.getString(K_ELEVEN_MODEL, null)?.takeIf { it.isNotBlank() } ?: DEFAULT_ELEVEN_MODEL,
        memoryEnabled = prefs.getBoolean(K_MEMORY, true),
        speakResponses = prefs.getBoolean(K_SPEAK, true),
        fallbackTtsEnabled = prefs.getBoolean(K_FALLBACK, true),
        speechLanguage = prefs.getString(K_LANG, null)?.takeIf { it.isNotBlank() } ?: "en-IN",
        defaultCountryCode = prefs.getString(K_CC, "") ?: "",
    )

    fun setGeminiModel(model: String) {
        val m = model.trim().removePrefix("models/").ifBlank { DEFAULT_GEMINI_MODEL }
        prefs.edit().putString(K_GEMINI_MODEL, m).apply()
        _flow.value = _flow.value.copy(geminiModel = m)
    }

    fun setElevenModelId(id: String) {
        val m = id.trim().ifBlank { DEFAULT_ELEVEN_MODEL }
        prefs.edit().putString(K_ELEVEN_MODEL, m).apply()
        _flow.value = _flow.value.copy(elevenModelId = m)
    }

    fun setMemoryEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(K_MEMORY, enabled).apply()
        _flow.value = _flow.value.copy(memoryEnabled = enabled)
    }

    fun setSpeakResponses(enabled: Boolean) {
        prefs.edit().putBoolean(K_SPEAK, enabled).apply()
        _flow.value = _flow.value.copy(speakResponses = enabled)
    }

    fun setFallbackTtsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(K_FALLBACK, enabled).apply()
        _flow.value = _flow.value.copy(fallbackTtsEnabled = enabled)
    }

    fun setSpeechLanguage(tag: String) {
        prefs.edit().putString(K_LANG, tag).apply()
        _flow.value = _flow.value.copy(speechLanguage = tag)
    }

    fun setDefaultCountryCode(code: String) {
        val digits = code.filter { it.isDigit() }.take(4)
        prefs.edit().putString(K_CC, digits).apply()
        _flow.value = _flow.value.copy(defaultCountryCode = digits)
    }

    companion object {
        /**
         * Google's official "latest" alias, so the default never points at a retired model name.
         * The Settings screen can list the models your key can use and switch to a pinned one.
         */
        const val DEFAULT_GEMINI_MODEL = "gemini-flash-latest"
        const val DEFAULT_ELEVEN_MODEL = "eleven_multilingual_v2"

        private const val K_GEMINI_MODEL = "gemini_model"
        private const val K_ELEVEN_MODEL = "eleven_model_id"
        private const val K_MEMORY = "memory_enabled"
        private const val K_SPEAK = "speak_responses"
        private const val K_FALLBACK = "fallback_tts"
        private const val K_LANG = "speech_language"
        private const val K_CC = "country_code"

        val SPEECH_LANGUAGES: List<Pair<String, String>> = listOf(
            "en-IN" to "English (India)",
            "hi-IN" to "Hindi / Hinglish",
            "bn-BD" to "Bangla (Bangladesh)",
            "bn-IN" to "Bangla (India)",
            "en-US" to "English (US)",
        )
    }
}
