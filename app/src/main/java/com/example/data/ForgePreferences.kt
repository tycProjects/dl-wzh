package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "forge_prefs")

enum class ForgeThemeStyle(val title: String, val subtitle: String) {
    LIQUID_GLASS("Liquid Glass", "Kaca transparan bercahaya & refleksi halus"),
    AURORA_LIGHT("Aurora Frosted", "Kaca terang minimalis bernuansa mutiara"),
    CYBER_AMETHYST("Cyber Glass", "Kaca neon ungu-sian futuristik"),
    OBSIDIAN_PRO("Obsidian Matte", "Mode gelap bersih fokus tinggi")
}

class ForgePreferences(private val context: Context) {

    private val KEY_DARK_THEME = booleanPreferencesKey("dark_theme")
    private val KEY_THEME_STYLE = stringPreferencesKey("theme_style")
    private val KEY_DEFAULT_PKG_PREFIX = stringPreferencesKey("default_pkg_prefix")

    val themeStyle: Flow<ForgeThemeStyle> = context.dataStore.data.map { prefs ->
        val saved = prefs[KEY_THEME_STYLE]
        if (saved != null) {
            runCatching { ForgeThemeStyle.valueOf(saved) }.getOrDefault(ForgeThemeStyle.LIQUID_GLASS)
        } else {
            if (prefs[KEY_DARK_THEME] == false) ForgeThemeStyle.AURORA_LIGHT else ForgeThemeStyle.LIQUID_GLASS
        }
    }

    val isDarkTheme: Flow<Boolean> = themeStyle.map { it != ForgeThemeStyle.AURORA_LIGHT }

    val defaultPackagePrefix: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_DEFAULT_PKG_PREFIX] ?: "com.forge"
    }

    suspend fun setThemeStyle(style: ForgeThemeStyle) {
        context.dataStore.edit {
            it[KEY_THEME_STYLE] = style.name
            it[KEY_DARK_THEME] = (style != ForgeThemeStyle.AURORA_LIGHT)
        }
    }

    suspend fun setDefaultPackagePrefix(prefix: String) {
        context.dataStore.edit { it[KEY_DEFAULT_PKG_PREFIX] = prefix }
    }
}
