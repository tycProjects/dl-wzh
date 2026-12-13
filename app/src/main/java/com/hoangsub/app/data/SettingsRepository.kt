package com.hoangsub.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hoangsub.app.BuildConfig
import com.hoangsub.core.backend.HoangSubHttpClient
import com.hoangsub.core.backend.TokenStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private val Context.settingsDataStore by preferencesDataStore(name = "hoangsub_settings")

data class AppSettings(
    val baseUrl: String = HoangSubHttpClient.DEFAULT_BASE_URL,
    val token: String = "",
    val tokenStyle: TokenStyle = TokenStyle.BEARER,
    val sourceLang: String = "auto",
    val targetLang: String = "vi",
    val asrEngine: String = "faster-whisper",
    val translateEngine: String = "backend",
    val translateStyle: String = "natural",
    val ttsProvider: String = "device",
    val ttsVoice: String = "",
    val ttsSpeed: Float = 1f,
    val aiBaseUrl: String = "https://api.openai.com/v1",
    val aiModel: String = "gpt-4o-mini",
    val aiKey: String = "",
    val defaultFontSize: Int = 54,
    val defaultPosition: String = "bottom",
    val defaultColor: String = "#FFFFFF",
    val autoSaveOutputs: Boolean = true,
    val preparedSetup: Boolean = false,
    val secureStorageAvailable: Boolean = true,
) {
    val hasToken: Boolean get() = token.isNotBlank()
    val hasAiKey: Boolean get() = aiKey.isNotBlank()
}

class SettingsRepository(private val context: Context) {

    private val secrets = SecretStore(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _settings = MutableStateFlow(
        AppSettings(
            token = secrets.get(SecretStore.KEY_BACKEND_TOKEN),
            aiKey = secrets.get(SecretStore.KEY_AI_KEY),
            secureStorageAvailable = secrets.isAvailable,
        ),
    )
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    val current: AppSettings get() = _settings.value

    init {
        scope.launch {
            context.settingsDataStore.data.collectLatest { prefs ->
                _settings.update { s ->
                    s.copy(
                        baseUrl = prefs[Keys.BASE_URL]?.takeIf { it.isNotBlank() } ?: HoangSubHttpClient.DEFAULT_BASE_URL,
                        tokenStyle = TokenStyle.fromId(prefs[Keys.TOKEN_STYLE]),
                        sourceLang = prefs[Keys.SOURCE_LANG] ?: s.sourceLang,
                        targetLang = prefs[Keys.TARGET_LANG] ?: s.targetLang,
                        asrEngine = prefs[Keys.ASR_ENGINE] ?: s.asrEngine,
                        translateEngine = prefs[Keys.TRANSLATE_ENGINE] ?: s.translateEngine,
                        translateStyle = prefs[Keys.TRANSLATE_STYLE] ?: s.translateStyle,
                        ttsProvider = prefs[Keys.TTS_PROVIDER] ?: s.ttsProvider,
                        ttsVoice = prefs[Keys.TTS_VOICE] ?: s.ttsVoice,
                        ttsSpeed = prefs[Keys.TTS_SPEED] ?: s.ttsSpeed,
                        aiBaseUrl = prefs[Keys.AI_BASE_URL] ?: s.aiBaseUrl,
                        aiModel = prefs[Keys.AI_MODEL] ?: s.aiModel,
                        defaultFontSize = prefs[Keys.FONT_SIZE] ?: s.defaultFontSize,
                        defaultPosition = prefs[Keys.POSITION] ?: s.defaultPosition,
                        defaultColor = prefs[Keys.COLOR] ?: s.defaultColor,
                        autoSaveOutputs = prefs[Keys.AUTO_SAVE] ?: s.autoSaveOutputs,
                        preparedSetup = prefs[Keys.SETUP_DONE] ?: s.preparedSetup,
                    )
                }
            }
        }
    }

    fun setBaseUrl(value: String) = edit { it[Keys.BASE_URL] = value.trim().trimEnd('/') }

    fun setToken(value: String) {
        val clean = value.trim()
        secrets.put(SecretStore.KEY_BACKEND_TOKEN, clean)
        _settings.update { it.copy(token = clean) }
    }

    fun setAiKey(value: String) {
        val clean = value.trim()
        secrets.put(SecretStore.KEY_AI_KEY, clean)
        _settings.update { it.copy(aiKey = clean) }
    }

    fun setProviderKey(provider: String, key: String) = secrets.setProviderKey(provider, key)

    fun providerKey(provider: String): String = secrets.get("provider_key_$provider")

    fun providerKeys(): Map<String, String> = secrets.providerKeys()

    fun setTokenStyle(style: TokenStyle) = edit { it[Keys.TOKEN_STYLE] = style.id }

    fun setLanguages(source: String, target: String) = edit {
        it[Keys.SOURCE_LANG] = source
        it[Keys.TARGET_LANG] = target
    }

    fun setAsrEngine(engine: String) = edit { it[Keys.ASR_ENGINE] = engine }

    fun setTranslateEngine(engine: String) = edit { it[Keys.TRANSLATE_ENGINE] = engine }

    fun setTranslateStyle(style: String) = edit { it[Keys.TRANSLATE_STYLE] = style }

    fun setTts(provider: String, voice: String, speed: Float) = edit {
        it[Keys.TTS_PROVIDER] = provider
        it[Keys.TTS_VOICE] = voice
        it[Keys.TTS_SPEED] = speed.coerceIn(0.25f, 2f)
    }

    fun setAiConfig(baseUrl: String, model: String) = edit {
        it[Keys.AI_BASE_URL] = baseUrl.trim().trimEnd('/')
        it[Keys.AI_MODEL] = model.trim()
    }

    fun setSubtitleStyle(fontSize: Int, position: String, color: String) = edit {
        it[Keys.FONT_SIZE] = fontSize.coerceIn(16, 160)
        it[Keys.POSITION] = position
        it[Keys.COLOR] = color
    }

    fun setAutoSave(enabled: Boolean) = edit { it[Keys.AUTO_SAVE] = enabled }

    fun markSetupDone() = edit { it[Keys.SETUP_DONE] = true }

    fun update(fn: (AppSettings) -> AppSettings) = _settings.update(fn)

    private fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        scope.launch {
            context.settingsDataStore.edit { prefs -> block(prefs) }
        }
    }

    private object Keys {
        val BASE_URL = stringPreferencesKey("base_url")
        val TOKEN_STYLE = stringPreferencesKey("token_style")
        val SOURCE_LANG = stringPreferencesKey("source_lang")
        val TARGET_LANG = stringPreferencesKey("target_lang")
        val ASR_ENGINE = stringPreferencesKey("asr_engine")
        val TRANSLATE_ENGINE = stringPreferencesKey("translate_engine")
        val TRANSLATE_STYLE = stringPreferencesKey("translate_style")
        val TTS_PROVIDER = stringPreferencesKey("tts_provider")
        val TTS_VOICE = stringPreferencesKey("tts_voice")
        val TTS_SPEED = floatPreferencesKey("tts_speed")
        val AI_BASE_URL = stringPreferencesKey("ai_base_url")
        val AI_MODEL = stringPreferencesKey("ai_model")
        val FONT_SIZE = intPreferencesKey("font_size")
        val POSITION = stringPreferencesKey("position")
        val COLOR = stringPreferencesKey("color")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val SETUP_DONE = booleanPreferencesKey("setup_done")
    }
}
