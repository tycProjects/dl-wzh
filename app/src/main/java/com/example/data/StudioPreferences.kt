package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.core.AppLanguage
import com.example.model.ExportFps
import com.example.model.ExportResolution
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "velocut_settings")

data class StudioSettings(
    val language: AppLanguage = AppLanguage.ENGLISH,
    val darkTheme: Boolean = true,
    val defaultResolution: ExportResolution = ExportResolution.FHD_1080P,
    val defaultFps: ExportFps = ExportFps.FPS_30,
    val snapToGrid: Boolean = true
)

class StudioPreferences(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DEFAULT_RES = stringPreferencesKey("default_resolution")
        val DEFAULT_FPS = intPreferencesKey("default_fps")
        val SNAP_TO_GRID = booleanPreferencesKey("snap_to_grid")
    }

    val settingsFlow: Flow<StudioSettings> = context.studioDataStore.data.map { prefs ->
        val langCode = prefs[Keys.LANGUAGE] ?: AppLanguage.ENGLISH.code
        val lang = AppLanguage.entries.firstOrNull { it.code == langCode } ?: AppLanguage.ENGLISH
        val resName = prefs[Keys.DEFAULT_RES] ?: ExportResolution.FHD_1080P.name
        val res = runCatching { ExportResolution.valueOf(resName) }.getOrDefault(ExportResolution.FHD_1080P)
        val fpsVal = prefs[Keys.DEFAULT_FPS] ?: 30
        val fps = ExportFps.entries.firstOrNull { it.value == fpsVal } ?: ExportFps.FPS_30

        StudioSettings(
            language = lang,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            defaultResolution = res,
            defaultFps = fps,
            snapToGrid = prefs[Keys.SNAP_TO_GRID] ?: true
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.studioDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setDarkTheme(dark: Boolean) {
        context.studioDataStore.edit { it[Keys.DARK_THEME] = dark }
    }

    suspend fun setDefaultResolution(res: ExportResolution) {
        context.studioDataStore.edit { it[Keys.DEFAULT_RES] = res.name }
    }

    suspend fun setDefaultFps(fps: ExportFps) {
        context.studioDataStore.edit { it[Keys.DEFAULT_FPS] = fps.value }
    }

    suspend fun setSnapToGrid(enabled: Boolean) {
        context.studioDataStore.edit { it[Keys.SNAP_TO_GRID] = enabled }
    }
}
