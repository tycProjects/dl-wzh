package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AgentRole
import com.example.data.model.AiEngineOption
import com.example.data.model.LocalAppSettings
import com.example.data.model.SecondaryAiConfig
import com.example.data.model.SecondaryProviderPreset
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nexusSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "nexus_ai_local_settings"
)

class SettingsDataStore(context: Context) {
    private val dataStore = context.applicationContext.nexusSettingsDataStore

    private object Keys {
        val SECONDARY_PROVIDER = stringPreferencesKey("secondary_provider")
        val SECONDARY_API_KEY = stringPreferencesKey("secondary_api_key")
        val SECONDARY_BASE_URL = stringPreferencesKey("secondary_base_url")
        val SECONDARY_MODEL = stringPreferencesKey("secondary_model")
        val SECONDARY_TEMPERATURE = floatPreferencesKey("secondary_temperature")
        val ACTIVE_ENGINE = stringPreferencesKey("active_engine")
        val ACTIVE_AGENT = stringPreferencesKey("active_agent")
        val PII_GUARDRAIL_ENABLED = booleanPreferencesKey("pii_guardrail_enabled")
        val AUTO_RAG_ENABLED = booleanPreferencesKey("auto_rag_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<LocalAppSettings> = dataStore.data.map { prefs ->
        val preset = SecondaryProviderPreset.fromId(prefs[Keys.SECONDARY_PROVIDER])
        LocalAppSettings(
            secondaryAi = SecondaryAiConfig(
                providerPreset = preset,
                apiKey = prefs[Keys.SECONDARY_API_KEY].orEmpty(),
                baseUrl = prefs[Keys.SECONDARY_BASE_URL]?.ifBlank { preset.defaultBaseUrl }
                    ?: preset.defaultBaseUrl,
                modelName = prefs[Keys.SECONDARY_MODEL]?.ifBlank { preset.defaultModel }
                    ?: preset.defaultModel,
                temperature = prefs[Keys.SECONDARY_TEMPERATURE] ?: 0.7f
            ),
            activeEngine = AiEngineOption.fromId(prefs[Keys.ACTIVE_ENGINE]),
            activeAgent = AgentRole.fromRaw(prefs[Keys.ACTIVE_AGENT]),
            piiGuardrailEnabled = prefs[Keys.PII_GUARDRAIL_ENABLED] ?: true,
            autoRagEnabled = prefs[Keys.AUTO_RAG_ENABLED] ?: true,
            themeMode = ThemeMode.fromRaw(prefs[Keys.THEME_MODE])
        )
    }

    suspend fun saveSecondaryAiConfig(config: SecondaryAiConfig) {
        dataStore.edit { prefs ->
            prefs[Keys.SECONDARY_PROVIDER] = config.providerPreset.id
            prefs[Keys.SECONDARY_API_KEY] = config.apiKey.trim()
            prefs[Keys.SECONDARY_BASE_URL] = config.baseUrl.trim()
            prefs[Keys.SECONDARY_MODEL] = config.modelName.trim()
            prefs[Keys.SECONDARY_TEMPERATURE] = config.temperature.coerceIn(0f, 1.5f)
        }
    }

    suspend fun clearSecondaryApiKey() {
        dataStore.edit { prefs ->
            prefs[Keys.SECONDARY_API_KEY] = ""
        }
    }

    suspend fun setActiveEngine(engine: AiEngineOption) {
        dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_ENGINE] = engine.id
        }
    }

    suspend fun setActiveAgent(agent: AgentRole) {
        dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_AGENT] = agent.name
        }
    }

    suspend fun setPiiGuardrailEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.PII_GUARDRAIL_ENABLED] = enabled
        }
    }

    suspend fun setAutoRagEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_RAG_ENABLED] = enabled
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }
}
