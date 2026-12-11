package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AnalysisMode
import com.example.model.AutoActionMode
import com.example.model.BubbleSizeOption
import com.example.model.CaptureHistoryItem
import com.example.model.OutputLanguage
import com.example.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "layarai_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DEFAULT_MODE = stringPreferencesKey("default_mode")
        val OUTPUT_LANGUAGE = stringPreferencesKey("output_language")
        val AUTO_COPY = booleanPreferencesKey("auto_copy")
        val HAPTIC = booleanPreferencesKey("haptic_feedback")
        val HISTORY_JSON = stringPreferencesKey("capture_history_json")
        val CUSTOM_BUBBLE_IMAGE_PATH = stringPreferencesKey("custom_bubble_image_path")
        val CUSTOM_BUBBLE_IMAGE_REVISION = longPreferencesKey("custom_bubble_image_revision")
        val BUBBLE_SIZE = stringPreferencesKey("bubble_size")
        val BUBBLE_OPACITY = floatPreferencesKey("bubble_opacity")
        val AUTO_ACTION_MODE = stringPreferencesKey("auto_action_mode")
        val AUTO_ACTION_DELAY_MS = longPreferencesKey("auto_action_delay_ms")
        val GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            val savedPath = prefs[Keys.CUSTOM_BUBBLE_IMAGE_PATH]
            val validPath = savedPath?.takeIf { it.isNotBlank() && File(it).exists() }
            UserPreferences(
                defaultMode = AnalysisMode.fromId(prefs[Keys.DEFAULT_MODE]),
                outputLanguage = OutputLanguage.fromId(prefs[Keys.OUTPUT_LANGUAGE]),
                autoCopyEnabled = prefs[Keys.AUTO_COPY] ?: false,
                hapticEnabled = prefs[Keys.HAPTIC] ?: true,
                customBubbleImagePath = validPath,
                customBubbleImageRevision = prefs[Keys.CUSTOM_BUBBLE_IMAGE_REVISION] ?: 0L,
                bubbleSize = BubbleSizeOption.fromId(prefs[Keys.BUBBLE_SIZE]),
                bubbleOpacity = (prefs[Keys.BUBBLE_OPACITY] ?: 1.0f).coerceIn(0.4f, 1.0f),
                autoActionMode = AutoActionMode.fromId(prefs[Keys.AUTO_ACTION_MODE]),
                autoActionDelayMs = (prefs[Keys.AUTO_ACTION_DELAY_MS] ?: 1000L).coerceIn(500L, 2500L),
                geminiApiKey = prefs[Keys.GEMINI_API_KEY].orEmpty().trim()
            )
        }

    val historyFlow: Flow<List<CaptureHistoryItem>> = context.dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .map { prefs ->
            parseHistoryJson(prefs[Keys.HISTORY_JSON].orEmpty())
        }

    suspend fun getPreferences(): UserPreferences = preferencesFlow.first()

    suspend fun setDefaultMode(mode: AnalysisMode) {
        context.dataStore.edit { it[Keys.DEFAULT_MODE] = mode.id }
    }

    suspend fun setOutputLanguage(language: OutputLanguage) {
        context.dataStore.edit { it[Keys.OUTPUT_LANGUAGE] = language.id }
    }

    suspend fun setAutoCopy(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_COPY] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC] = enabled }
    }

    suspend fun setCustomBubbleImage(path: String?, revision: Long) {
        context.dataStore.edit { prefs ->
            if (path.isNullOrBlank()) {
                prefs.remove(Keys.CUSTOM_BUBBLE_IMAGE_PATH)
                prefs[Keys.CUSTOM_BUBBLE_IMAGE_REVISION] = 0L
            } else {
                prefs[Keys.CUSTOM_BUBBLE_IMAGE_PATH] = path
                prefs[Keys.CUSTOM_BUBBLE_IMAGE_REVISION] = revision
            }
        }
    }

    suspend fun setBubbleSize(size: BubbleSizeOption) {
        context.dataStore.edit { it[Keys.BUBBLE_SIZE] = size.id }
    }

    suspend fun setBubbleOpacity(opacity: Float) {
        context.dataStore.edit { it[Keys.BUBBLE_OPACITY] = opacity.coerceIn(0.4f, 1.0f) }
    }

    suspend fun setAutoActionMode(mode: AutoActionMode) {
        context.dataStore.edit { it[Keys.AUTO_ACTION_MODE] = mode.id }
    }

    suspend fun setAutoActionDelayMs(delayMs: Long) {
        context.dataStore.edit { it[Keys.AUTO_ACTION_DELAY_MS] = delayMs.coerceIn(500L, 2500L) }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        val cleaned = apiKey.trim()
        context.dataStore.edit { prefs ->
            if (cleaned.isEmpty()) {
                prefs.remove(Keys.GEMINI_API_KEY)
            } else {
                prefs[Keys.GEMINI_API_KEY] = cleaned
            }
        }
    }

    suspend fun addHistoryItem(mode: AnalysisMode, responseText: String) {
        val trimmed = responseText.trim()
        if (trimmed.isEmpty()) return

        context.dataStore.edit { prefs ->
            val current = parseHistoryJson(prefs[Keys.HISTORY_JSON].orEmpty()).toMutableList()
            current.add(
                0,
                CaptureHistoryItem(
                    id = UUID.randomUUID().toString(),
                    timestampMillis = System.currentTimeMillis(),
                    mode = mode,
                    responseText = trimmed
                )
            )
            val bounded = current.take(MAX_HISTORY_ITEMS)
            prefs[Keys.HISTORY_JSON] = encodeHistoryJson(bounded)
        }
    }

    suspend fun deleteHistoryItem(id: String) {
        context.dataStore.edit { prefs ->
            val current = parseHistoryJson(prefs[Keys.HISTORY_JSON].orEmpty())
                .filterNot { it.id == id }
            prefs[Keys.HISTORY_JSON] = encodeHistoryJson(current)
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit { prefs ->
            prefs.remove(Keys.HISTORY_JSON)
        }
    }

    private fun parseHistoryJson(raw: String): List<CaptureHistoryItem> {
        if (raw.isBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val text = obj.optString("text")
                    if (id.isNotBlank() && text.isNotBlank()) {
                        add(
                            CaptureHistoryItem(
                                id = id,
                                timestampMillis = obj.optLong("ts", 0L),
                                mode = AnalysisMode.fromId(obj.optString("mode")),
                                responseText = text
                            )
                        )
                    }
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeHistoryJson(items: List<CaptureHistoryItem>): String {
        val array = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("ts", item.timestampMillis)
                put("mode", item.mode.id)
                put("text", item.responseText)
            }
            array.put(obj)
        }
        return array.toString()
    }

    companion object {
        private const val MAX_HISTORY_ITEMS = 20
    }
}
