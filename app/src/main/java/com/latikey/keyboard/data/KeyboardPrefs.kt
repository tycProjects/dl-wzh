package com.latikey.keyboard.data

import android.content.Context
import com.latikey.keyboard.theme.ThemeMode

/** Altura de las filas de teclas, en dp. */
enum class KeyHeight(val dp: Int) { COMPACT(46), NORMAL(52), TALL(58) }

/** Preferencias locales (SharedPreferences). Nada se envía a servidores. */
class KeyboardPrefs(private val context: Context) {

    private val prefs get() = context.getSharedPreferences("latikey_prefs", Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() = readEnum(KEY_THEME, ThemeMode.SYSTEM)
        set(value) = prefs.edit().putString(KEY_THEME, value.name).apply()

    /** true = estilo cristal líquido (translúcido, con desenfoque si el sistema lo permite). */
    var glassEffect: Boolean
        get() = readBoolean(KEY_GLASS, false)
        set(value) = prefs.edit().putBoolean(KEY_GLASS, value).apply()

    var keyHeight: KeyHeight
        get() = readEnum(KEY_HEIGHT, KeyHeight.NORMAL)
        set(value) = prefs.edit().putString(KEY_HEIGHT, value.name).apply()

    var haptics: Boolean
        get() = readBoolean(KEY_HAPTICS, true)
        set(value) = prefs.edit().putBoolean(KEY_HAPTICS, value).apply()

    var suggestionsEnabled: Boolean
        get() = readBoolean(KEY_SUGGESTIONS, true)
        set(value) = prefs.edit().putBoolean(KEY_SUGGESTIONS, value).apply()

    private inline fun <reified T : Enum<T>> readEnum(key: String, default: T): T =
        runCatching { enumValueOf<T>(prefs.getString(key, default.name) ?: default.name) }
            .getOrDefault(default)

    private fun readBoolean(key: String, default: Boolean): Boolean =
        runCatching { prefs.getBoolean(key, default) }.getOrDefault(default)

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_GLASS = "glass_effect"
        const val KEY_HEIGHT = "key_height"
        const val KEY_HAPTICS = "haptics"
        const val KEY_SUGGESTIONS = "suggestions"
    }
}
