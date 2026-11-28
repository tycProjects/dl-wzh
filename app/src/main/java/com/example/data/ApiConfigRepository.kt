package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ApiConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisApiDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jarvis_api_config",
)

interface ApiConfigRepository {
    val apiConfigFlow: Flow<ApiConfig>
    suspend fun saveGeminiConfig(apiKey: String, model: String)
    suspend fun clearGeminiKey()
    suspend fun saveElevenLabsConfig(apiKey: String, voiceId: String)
    suspend fun clearElevenLabsKey()
}

class DataStoreApiConfigRepository(
    private val context: Context,
) : ApiConfigRepository {

    private object Keys {
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key_enc")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val ELEVENLABS_API_KEY = stringPreferencesKey("elevenlabs_api_key_enc")
        val ELEVENLABS_VOICE_ID = stringPreferencesKey("elevenlabs_voice_id")
    }

    override val apiConfigFlow: Flow<ApiConfig> = context.jarvisApiDataStore.data.map { prefs ->
        val rawGemini = prefs[Keys.GEMINI_API_KEY].orEmpty()
        val rawEleven = prefs[Keys.ELEVENLABS_API_KEY].orEmpty()
        ApiConfig(
            geminiApiKey = ApiKeyCrypto.decrypt(rawGemini),
            geminiModel = prefs[Keys.GEMINI_MODEL]?.takeIf { it.isNotBlank() }
                ?: ApiConfig.DEFAULT_GEMINI_MODEL,
            elevenLabsApiKey = ApiKeyCrypto.decrypt(rawEleven),
            elevenLabsVoiceId = prefs[Keys.ELEVENLABS_VOICE_ID]?.takeIf { it.isNotBlank() }
                ?: ApiConfig.DEFAULT_ELEVENLABS_VOICE_ID,
        )
    }

    override suspend fun saveGeminiConfig(apiKey: String, model: String) {
        val trimmedKey = apiKey.trim()
        val trimmedModel = model.trim().ifEmpty { ApiConfig.DEFAULT_GEMINI_MODEL }
        context.jarvisApiDataStore.edit { prefs ->
            prefs[Keys.GEMINI_API_KEY] = ApiKeyCrypto.encrypt(trimmedKey)
            prefs[Keys.GEMINI_MODEL] = trimmedModel
        }
    }

    override suspend fun clearGeminiKey() {
        context.jarvisApiDataStore.edit { prefs ->
            prefs.remove(Keys.GEMINI_API_KEY)
        }
    }

    override suspend fun saveElevenLabsConfig(apiKey: String, voiceId: String) {
        val trimmedKey = apiKey.trim()
        val trimmedVoice = voiceId.trim().ifEmpty { ApiConfig.DEFAULT_ELEVENLABS_VOICE_ID }
        context.jarvisApiDataStore.edit { prefs ->
            prefs[Keys.ELEVENLABS_API_KEY] = ApiKeyCrypto.encrypt(trimmedKey)
            prefs[Keys.ELEVENLABS_VOICE_ID] = trimmedVoice
        }
    }

    override suspend fun clearElevenLabsKey() {
        context.jarvisApiDataStore.edit { prefs ->
            prefs.remove(Keys.ELEVENLABS_API_KEY)
        }
    }
}
