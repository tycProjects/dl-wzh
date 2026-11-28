package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.JarvisSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "jarvis_settings",
)

interface SettingsRepository {
    val settingsFlow: Flow<JarvisSettings>
    suspend fun setDarkThemeEnabled(enabled: Boolean)
    suspend fun setVoiceFeedbackEnabled(enabled: Boolean)
    suspend fun setHudAnimationsEnabled(enabled: Boolean)
    suspend fun setConfirmBeforeActions(enabled: Boolean)
}

class DataStoreSettingsRepository(
    private val context: Context,
) : SettingsRepository {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
        val VOICE_FEEDBACK = booleanPreferencesKey("voice_feedback_enabled")
        val HUD_ANIMATIONS = booleanPreferencesKey("hud_animations_enabled")
        val CONFIRM_ACTIONS = booleanPreferencesKey("confirm_before_actions")
    }

    override val settingsFlow: Flow<JarvisSettings> = context.jarvisDataStore.data.map { prefs ->
        JarvisSettings(
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
            voiceFeedbackEnabled = prefs[Keys.VOICE_FEEDBACK] ?: true,
            hudAnimationsEnabled = prefs[Keys.HUD_ANIMATIONS] ?: true,
            confirmBeforeActions = prefs[Keys.CONFIRM_ACTIONS] ?: true,
        )
    }

    override suspend fun setDarkThemeEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    override suspend fun setVoiceFeedbackEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.VOICE_FEEDBACK] = enabled }
    }

    override suspend fun setHudAnimationsEnabled(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.HUD_ANIMATIONS] = enabled }
    }

    override suspend fun setConfirmBeforeActions(enabled: Boolean) {
        context.jarvisDataStore.edit { it[Keys.CONFIRM_ACTIONS] = enabled }
    }
}
