package com.aiscreentranslator.data.local.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.aiscreentranslator.domain.model.AiConfig
import com.aiscreentranslator.domain.model.AiProviderType
import com.aiscreentranslator.domain.model.AppSettings
import com.aiscreentranslator.domain.model.AppThemeMode
import com.aiscreentranslator.domain.model.PerformanceMode
import com.aiscreentranslator.domain.model.SourceLanguage
import com.aiscreentranslator.domain.model.TranslationStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "translator_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val PROVIDER = stringPreferencesKey("ai_provider")
        val ENDPOINT = stringPreferencesKey("ai_endpoint")
        val MODEL = stringPreferencesKey("ai_model")
        val TEMPERATURE = floatPreferencesKey("ai_temperature")
        val MAX_TOKENS = intPreferencesKey("ai_max_tokens")
        val TIMEOUT_SEC = intPreferencesKey("ai_timeout_sec")
        val USE_PROXY = booleanPreferencesKey("ai_use_backend_proxy")
        val DEMO_MODE = booleanPreferencesKey("ai_demo_mode")

        val SOURCE_LANG = stringPreferencesKey("source_language")
        val STYLE = stringPreferencesKey("translation_style")
        val PERFORMANCE = stringPreferencesKey("performance_mode")
        val GAMING_MODE = booleanPreferencesKey("gaming_mode")

        val FLOATING_SIZE = intPreferencesKey("floating_btn_size_dp")
        val FLOATING_OPACITY = floatPreferencesKey("floating_btn_opacity")
        val LIVE_OPACITY = floatPreferencesKey("live_overlay_opacity")
        val SHOW_ORIG_OVERLAY = booleanPreferencesKey("show_original_in_overlay")

        val OCR_SMALL_BOOST = booleanPreferencesKey("ocr_small_text_boost")
        val OCR_MIN_CONF = floatPreferencesKey("ocr_min_confidence")
        val OCR_SUPPRESS_DUP = booleanPreferencesKey("ocr_suppress_duplicates")

        val SAVE_HISTORY = booleanPreferencesKey("save_translation_history")
        val PRIVACY_ACCEPTED = booleanPreferencesKey("privacy_notice_accepted")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        val provider = AiProviderType.fromId(prefs[Keys.PROVIDER])
        AppSettings(
            aiConfig = AiConfig(
                providerType = provider,
                endpoint = prefs[Keys.ENDPOINT] ?: provider.defaultEndpoint,
                modelName = prefs[Keys.MODEL] ?: provider.defaultModel,
                temperature = prefs[Keys.TEMPERATURE] ?: 0.25f,
                maxTokens = prefs[Keys.MAX_TOKENS] ?: 1024,
                timeoutSeconds = prefs[Keys.TIMEOUT_SEC] ?: 25,
                useBackendProxy = prefs[Keys.USE_PROXY] ?: false,
                demoModeEnabled = prefs[Keys.DEMO_MODE] ?: false
            ),
            sourceLanguage = SourceLanguage.fromCode(prefs[Keys.SOURCE_LANG]),
            translationStyle = TranslationStyle.fromId(prefs[Keys.STYLE]),
            performanceMode = PerformanceMode.fromId(prefs[Keys.PERFORMANCE]),
            gamingModeEnabled = prefs[Keys.GAMING_MODE] ?: false,
            floatingButtonSizeDp = prefs[Keys.FLOATING_SIZE] ?: 56,
            floatingButtonOpacity = prefs[Keys.FLOATING_OPACITY] ?: 0.90f,
            liveOverlayOpacity = prefs[Keys.LIVE_OPACITY] ?: 0.85f,
            showOriginalInOverlay = prefs[Keys.SHOW_ORIG_OVERLAY] ?: true,
            ocrSmallTextBoost = prefs[Keys.OCR_SMALL_BOOST] ?: true,
            ocrMinConfidence = prefs[Keys.OCR_MIN_CONF] ?: 0.45f,
            ocrSuppressDuplicates = prefs[Keys.OCR_SUPPRESS_DUP] ?: true,
            saveTranslationHistory = prefs[Keys.SAVE_HISTORY] ?: true,
            privacyNoticeAccepted = prefs[Keys.PRIVACY_ACCEPTED] ?: false,
            themeMode = AppThemeMode.fromId(prefs[Keys.THEME_MODE])
        )
    }

    suspend fun getCurrentSettings(): AppSettings = settingsFlow.first()

    suspend fun updateProvider(provider: AiProviderType) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PROVIDER] = provider.id
            prefs[Keys.ENDPOINT] = provider.defaultEndpoint
            prefs[Keys.MODEL] = provider.defaultModel
        }
    }

    suspend fun updateAiConfig(config: AiConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.PROVIDER] = config.providerType.id
            prefs[Keys.ENDPOINT] = config.endpoint.trim()
            prefs[Keys.MODEL] = config.modelName.trim()
            prefs[Keys.TEMPERATURE] = config.temperature.coerceIn(0f, 1.2f)
            prefs[Keys.MAX_TOKENS] = config.maxTokens.coerceIn(128, 4096)
            prefs[Keys.TIMEOUT_SEC] = config.timeoutSeconds.coerceIn(5, 120)
            prefs[Keys.USE_PROXY] = config.useBackendProxy
            prefs[Keys.DEMO_MODE] = config.demoModeEnabled
        }
    }

    suspend fun setDemoMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DEMO_MODE] = enabled }
    }

    suspend fun setSourceLanguage(language: SourceLanguage) {
        context.settingsDataStore.edit { it[Keys.SOURCE_LANG] = language.code }
    }

    suspend fun setTranslationStyle(style: TranslationStyle) {
        context.settingsDataStore.edit { it[Keys.STYLE] = style.id }
    }

    suspend fun setPerformanceMode(mode: PerformanceMode) {
        context.settingsDataStore.edit { it[Keys.PERFORMANCE] = mode.id }
    }

    suspend fun setGamingMode(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.GAMING_MODE] = enabled }
    }

    suspend fun updateOverlaySettings(
        sizeDp: Int,
        buttonOpacity: Float,
        liveOpacity: Float,
        showOriginal: Boolean
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.FLOATING_SIZE] = sizeDp.coerceIn(44, 76)
            prefs[Keys.FLOATING_OPACITY] = buttonOpacity.coerceIn(0.35f, 1.0f)
            prefs[Keys.LIVE_OPACITY] = liveOpacity.coerceIn(0.45f, 1.0f)
            prefs[Keys.SHOW_ORIG_OVERLAY] = showOriginal
        }
    }

    suspend fun updateOcrSettings(
        smallTextBoost: Boolean,
        minConfidence: Float,
        suppressDuplicates: Boolean
    ) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.OCR_SMALL_BOOST] = smallTextBoost
            prefs[Keys.OCR_MIN_CONF] = minConfidence.coerceIn(0.20f, 0.85f)
            prefs[Keys.OCR_SUPPRESS_DUP] = suppressDuplicates
        }
    }

    suspend fun setSaveHistory(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SAVE_HISTORY] = enabled }
    }

    suspend fun setPrivacyNoticeAccepted(accepted: Boolean) {
        context.settingsDataStore.edit { it[Keys.PRIVACY_ACCEPTED] = accepted }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.settingsDataStore.edit { it[Keys.THEME_MODE] = mode.id }
    }
}
