package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.domain.model.AiProviderType
import com.example.domain.model.ApiConfig
import com.example.domain.model.PreferredLanguage
import com.example.domain.model.ResponseTone
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.iqEditDataStore: DataStore<Preferences> by preferencesDataStore(name = "iq_edit_settings")

class SettingsRepository(
    private val context: Context,
    private val cryptoManager: CryptoManager = CryptoManager()
) {
    private object Keys {
        val PROVIDER = stringPreferencesKey("api_provider")
        val BASE_URL = stringPreferencesKey("api_base_url")
        val CHAT_MODEL = stringPreferencesKey("api_chat_model")
        val IMAGE_MODEL = stringPreferencesKey("api_image_model")
        val ENCRYPTED_API_KEY = stringPreferencesKey("encrypted_api_key")

        val DISPLAY_NAME = stringPreferencesKey("user_display_name")
        val THEME_MODE = stringPreferencesKey("user_theme_mode")
        val PREFERRED_LANGUAGE = stringPreferencesKey("user_preferred_language")
        val RESPONSE_TONE = stringPreferencesKey("user_response_tone")
        val CUSTOM_SYSTEM_NOTE = stringPreferencesKey("user_custom_system_note")
    }

    private fun buildConfigKey(): String {
        val raw = BuildConfig.GEMINI_API_KEY.trim()
        return if (raw.isBlank() || raw == "MY_GEMINI_API_KEY") "" else raw
    }

    val apiConfigFlow: Flow<ApiConfig> = context.iqEditDataStore.data.map { prefs ->
        val encrypted = prefs[Keys.ENCRYPTED_API_KEY].orEmpty()
        val storedDecrypted = if (encrypted.isNotBlank()) cryptoManager.decrypt(encrypted) else ""
        val envKey = buildConfigKey()
        val effectiveKey = storedDecrypted.ifBlank { envKey }

        val savedProvider = enumValues<AiProviderType>().firstOrNull {
            it.name == prefs[Keys.PROVIDER]
        }

        val provider = when {
            savedProvider != null && savedProvider != AiProviderType.IQ_EDIT_CLOUD_FIREBASE -> savedProvider
            savedProvider == null && effectiveKey.isNotBlank() ->
                AiProviderType.preferredGoogleProviderForKey(effectiveKey)
            savedProvider == AiProviderType.IQ_EDIT_CLOUD_FIREBASE && storedDecrypted.isBlank() && envKey.isNotBlank() ->
                AiProviderType.preferredGoogleProviderForKey(envKey)
            else -> savedProvider ?: AiProviderType.IQ_EDIT_CLOUD_FIREBASE
        }

        val baseUrl = prefs[Keys.BASE_URL]?.takeIf { it.isNotBlank() } ?: provider.defaultBaseUrl
        val chatModel = prefs[Keys.CHAT_MODEL]?.takeIf { it.isNotBlank() && it != "preview-placeholder" }
            ?: provider.defaultChatModel
        val imageModel = prefs[Keys.IMAGE_MODEL]?.takeIf { it.isNotBlank() } ?: provider.defaultImageModel

        ApiConfig(
            provider = provider,
            baseUrl = baseUrl,
            chatModel = chatModel,
            imageModel = imageModel,
            hasApiKey = effectiveKey.isNotBlank(),
            maskedKeyPreview = maskKey(effectiveKey)
        )
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.iqEditDataStore.data.map { prefs ->
        UserPreferences(
            displayName = prefs[Keys.DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "Creator",
            themeMode = enumValues<ThemeMode>().firstOrNull { it.name == prefs[Keys.THEME_MODE] } ?: ThemeMode.DARK,
            preferredLanguage = enumValues<PreferredLanguage>().firstOrNull {
                it.name == prefs[Keys.PREFERRED_LANGUAGE]
            } ?: PreferredLanguage.AUTO,
            responseTone = enumValues<ResponseTone>().firstOrNull {
                it.name == prefs[Keys.RESPONSE_TONE]
            } ?: ResponseTone.BALANCED,
            customSystemNote = prefs[Keys.CUSTOM_SYSTEM_NOTE].orEmpty()
        )
    }

    suspend fun getDecryptedApiKey(): String {
        val encrypted = context.iqEditDataStore.data.first()[Keys.ENCRYPTED_API_KEY].orEmpty()
        val decrypted = if (encrypted.isNotBlank()) cryptoManager.decrypt(encrypted) else ""
        return decrypted.ifBlank { buildConfigKey() }
    }

    suspend fun saveApiConfiguration(
        provider: AiProviderType,
        baseUrl: String,
        chatModel: String,
        imageModel: String,
        newRawApiKey: String?
    ) {
        context.iqEditDataStore.edit { prefs ->
            prefs[Keys.PROVIDER] = provider.name
            prefs[Keys.BASE_URL] = baseUrl.trim().trimEnd('/')
            prefs[Keys.CHAT_MODEL] = chatModel.trim().ifBlank { provider.defaultChatModel }
            prefs[Keys.IMAGE_MODEL] = imageModel.trim()
            if (newRawApiKey != null) {
                val trimmed = newRawApiKey.trim()
                if (trimmed.isNotBlank()) {
                    prefs[Keys.ENCRYPTED_API_KEY] = cryptoManager.encrypt(trimmed)
                }
            }
        }
    }

    suspend fun removeApiKey() {
        context.iqEditDataStore.edit { prefs ->
            prefs.remove(Keys.ENCRYPTED_API_KEY)
        }
    }

    suspend fun updateUserPreferences(preferences: UserPreferences) {
        context.iqEditDataStore.edit { prefs ->
            prefs[Keys.DISPLAY_NAME] = preferences.displayName.trim().ifBlank { "Creator" }
            prefs[Keys.THEME_MODE] = preferences.themeMode.name
            prefs[Keys.PREFERRED_LANGUAGE] = preferences.preferredLanguage.name
            prefs[Keys.RESPONSE_TONE] = preferences.responseTone.name
            prefs[Keys.CUSTOM_SYSTEM_NOTE] = preferences.customSystemNote.trim()
        }
    }

    private fun maskKey(raw: String): String {
        if (raw.isBlank()) return ""
        return if (raw.length <= 8) {
            "••••••••"
        } else {
            "${raw.take(5)}••••••${raw.takeLast(4)}"
        }
    }
}
