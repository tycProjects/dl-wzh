package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiProviderMode
import com.example.model.EditorSettings
import com.example.model.PreviewViewport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.novaDataStore by preferencesDataStore(name = "nova_studio_prefs")

class NovaPreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DEFAULT_PROVIDER = stringPreferencesKey("default_provider")
        val DEFAULT_MODEL = stringPreferencesKey("default_model")
        val FONT_SIZE_SP = intPreferencesKey("editor_font_size")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val AUTO_SAVE = booleanPreferencesKey("auto_save")
        val DEFAULT_VIEWPORT = stringPreferencesKey("default_viewport")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val INCLUDE_README = booleanPreferencesKey("include_readme")
        val INCLUDE_ARCH = booleanPreferencesKey("include_arch")
        val RECENT_PROMPTS = stringPreferencesKey("recent_prompts_json")
    }

    val settingsFlow: Flow<EditorSettings> = context.novaDataStore.data.map { prefs ->
        val provider = prefs[Keys.DEFAULT_PROVIDER]?.let { raw ->
            AiProviderMode.entries.firstOrNull { it.name == raw }
        } ?: AiProviderMode.FIREBASE_AI_LOGIC

        val viewport = prefs[Keys.DEFAULT_VIEWPORT]?.let { raw ->
            PreviewViewport.entries.firstOrNull { it.name == raw }
        } ?: PreviewViewport.MOBILE

        EditorSettings(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            defaultProvider = provider,
            defaultModelId = prefs[Keys.DEFAULT_MODEL] ?: "gemini-4-hydrogen",
            editorFontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: 13,
            wordWrap = prefs[Keys.WORD_WRAP] ?: true,
            autoSaveEnabled = prefs[Keys.AUTO_SAVE] ?: true,
            defaultViewport = viewport,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "English",
            includeReadmeInExport = prefs[Keys.INCLUDE_README] ?: true,
            includeArchitectureInExport = prefs[Keys.INCLUDE_ARCH] ?: true
        )
    }

    val recentPromptsFlow: Flow<List<String>> = context.novaDataStore.data.map { prefs ->
        val raw = prefs[Keys.RECENT_PROMPTS] ?: "[]"
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    suspend fun updateSettings(settings: EditorSettings) {
        context.novaDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = settings.darkTheme
            prefs[Keys.DEFAULT_PROVIDER] = settings.defaultProvider.name
            prefs[Keys.DEFAULT_MODEL] = settings.defaultModelId
            prefs[Keys.FONT_SIZE_SP] = settings.editorFontSizeSp
            prefs[Keys.WORD_WRAP] = settings.wordWrap
            prefs[Keys.AUTO_SAVE] = settings.autoSaveEnabled
            prefs[Keys.DEFAULT_VIEWPORT] = settings.defaultViewport.name
            prefs[Keys.LANGUAGE_CODE] = settings.languageCode
            prefs[Keys.INCLUDE_README] = settings.includeReadmeInExport
            prefs[Keys.INCLUDE_ARCH] = settings.includeArchitectureInExport
        }
    }

    suspend fun addRecentPrompt(prompt: String) {
        val trimmed = prompt.trim()
        if (trimmed.isBlank()) return
        context.novaDataStore.edit { prefs ->
            val current = runCatching {
                val arr = JSONArray(prefs[Keys.RECENT_PROMPTS] ?: "[]")
                (0 until arr.length()).map { arr.optString(it) }
            }.getOrDefault(emptyList())
            val updated = (listOf(trimmed) + current.filterNot { it == trimmed }).take(10)
            prefs[Keys.RECENT_PROMPTS] = JSONArray(updated).toString()
        }
    }

    suspend fun resetSettings() {
        context.novaDataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
