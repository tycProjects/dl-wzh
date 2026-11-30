package com.mayaai.assistant.settings

import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** Non-secret app settings (language, fallback voice, country code). API keys live in the Gemini/ElevenLabs ViewModels. */
@HiltViewModel
class SettingsViewModel @Inject constructor(private val settings: AppSettings) : ViewModel() {
    val prefs: StateFlow<SettingsSnapshot> = settings.flow

    fun setFallbackTts(enabled: Boolean) = settings.setFallbackTtsEnabled(enabled)
    fun setLanguage(tag: String) = settings.setSpeechLanguage(tag.trim())
    fun setCountryCode(code: String) = settings.setDefaultCountryCode(code)
}
