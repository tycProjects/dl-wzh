package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.CreateDraft
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.Locale

private val Context.memoraDataStore by preferencesDataStore(name = "memora_vien_prefs")

data class AppPreferences(
    val language: AppLanguage = AppLanguage.EN,
    val hasSelectedLanguage: Boolean = false,
    val hasCompletedOnboarding: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val drafts: List<CreateDraft> = emptyList()
)

class PreferencesRepository(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val HAS_SELECTED_LANGUAGE = booleanPreferencesKey("has_selected_language")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DRAFTS_JSON = stringPreferencesKey("drafts_json")
    }

    val preferencesFlow: Flow<AppPreferences> = context.memoraDataStore.data.map { prefs ->
        val defaultLang = if (Locale.getDefault().language.equals("vi", ignoreCase = true)) {
            AppLanguage.VI
        } else {
            AppLanguage.EN
        }
        val lang = prefs[Keys.LANGUAGE]?.let { raw ->
            AppLanguage.entries.firstOrNull { it.name == raw }
        } ?: defaultLang

        val theme = prefs[Keys.THEME_MODE]?.let { raw ->
            ThemeMode.entries.firstOrNull { it.name == raw }
        } ?: ThemeMode.SYSTEM

        val drafts = prefs[Keys.DRAFTS_JSON]?.let { raw ->
            try {
                json.decodeFromString<List<CreateDraft>>(raw)
            } catch (_: Exception) {
                emptyList()
            }
        } ?: emptyList()

        AppPreferences(
            language = lang,
            hasSelectedLanguage = prefs[Keys.HAS_SELECTED_LANGUAGE] ?: false,
            hasCompletedOnboarding = prefs[Keys.HAS_COMPLETED_ONBOARDING] ?: false,
            themeMode = theme,
            drafts = drafts
        )
    }

    suspend fun setLanguage(language: AppLanguage, markSelected: Boolean = true) {
        context.memoraDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.name
            if (markSelected) {
                prefs[Keys.HAS_SELECTED_LANGUAGE] = true
            }
        }
    }

    suspend fun toggleLanguage() {
        context.memoraDataStore.edit { prefs ->
            val currentRaw = prefs[Keys.LANGUAGE]
            val current = currentRaw?.let { raw ->
                AppLanguage.entries.firstOrNull { it.name == raw }
            } ?: if (Locale.getDefault().language.equals("vi", ignoreCase = true)) {
                AppLanguage.VI
            } else {
                AppLanguage.EN
            }
            val next = if (current == AppLanguage.EN) AppLanguage.VI else AppLanguage.EN
            prefs[Keys.LANGUAGE] = next.name
            prefs[Keys.HAS_SELECTED_LANGUAGE] = true
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.memoraDataStore.edit { prefs ->
            prefs[Keys.HAS_COMPLETED_ONBOARDING] = completed
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.memoraDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun saveDraft(draft: CreateDraft) {
        context.memoraDataStore.edit { prefs ->
            val current = prefs[Keys.DRAFTS_JSON]?.let { raw ->
                try {
                    json.decodeFromString<List<CreateDraft>>(raw)
                } catch (_: Exception) {
                    emptyList()
                }
            } ?: emptyList()
            val updated = listOf(draft) + current.filterNot { it.id == draft.id }.take(9)
            prefs[Keys.DRAFTS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun deleteDraft(draftId: String) {
        context.memoraDataStore.edit { prefs ->
            val current = prefs[Keys.DRAFTS_JSON]?.let { raw ->
                try {
                    json.decodeFromString<List<CreateDraft>>(raw)
                } catch (_: Exception) {
                    emptyList()
                }
            } ?: emptyList()
            prefs[Keys.DRAFTS_JSON] = json.encodeToString(current.filterNot { it.id == draftId })
        }
    }
}
