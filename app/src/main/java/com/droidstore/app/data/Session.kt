package com.droidstore.app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKeys

/** Сохраняет токены входа и флаг туториала. Если Keystore недоступен, используется обычное хранилище. */
object Session {
    private const val TAG = "DroidStoreSession"
    private const val FILE = "droidstore_session"
    private const val KEY_ACCESS = "access"
    private const val KEY_REFRESH = "refresh"
    private const val KEY_UID = "uid"
    private const val KEY_EMAIL = "email"
    private const val KEY_TUTORIAL = "tutorial_seen"
    private var prefs: SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        prefs = try {
            val alias = MasterKeys.getOrCreate(MasterKeys.AES256_GCM_SPEC)
            EncryptedSharedPreferences.create(
                FILE, alias, context,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        } catch (e: Throwable) {
            Log.w(TAG, "Зашифрованное хранилище недоступно, используем обычное", e)
            context.getSharedPreferences(FILE + "_plain", Context.MODE_PRIVATE)
        }
        val p = prefs
        com.droidstore.app.ui.components.AvatarPrefs.shape = p?.getString("avatar_shape", "triangle") ?: "triangle"
        com.droidstore.app.ui.Lang.code = p?.getString("lang", "ru") ?: "ru"
        com.droidstore.app.ui.theme.ThemeSettings.mode = p?.getInt("theme_mode", 0) ?: 0
        com.droidstore.app.ui.theme.ThemeSettings.dynamic = p?.getBoolean("theme_dynamic", false) ?: false
        com.droidstore.app.ui.theme.ThemeSettings.glass = p?.getBoolean("theme_glass", true) ?: true
        com.droidstore.app.ui.theme.ThemeSettings.bgStyle = p?.getString("bg_style", "signature") ?: "signature"
        com.droidstore.app.ui.theme.ThemeSettings.fontScale = p?.getFloat("font_scale", 1.0f) ?: 1.0f
        com.droidstore.app.ui.theme.ThemeSettings.haptics = p?.getBoolean("haptics", false) ?: false
        com.droidstore.app.ui.theme.ThemeSettings.winter = p?.getBoolean("winter", false) ?: false
        com.droidstore.app.ui.theme.ThemeSettings.navLabels = p?.getBoolean("nav_labels", false) ?: false
        com.droidstore.app.ui.theme.ThemeSettings.newYear = p?.getBoolean("new_year", false) ?: false
        com.droidstore.app.ui.theme.ThemeSettings.gta = p?.getBoolean("theme_gta", false) ?: false
        com.droidstore.app.ui.theme.ThemeSettings.vice = p?.getBoolean("theme_vice", false) ?: false
        Api.restore(
            p?.getString(KEY_ACCESS, null),
            p?.getString(KEY_REFRESH, null),
            p?.getString(KEY_UID, null),
            p?.getString(KEY_EMAIL, null),
        )
    }

    /** Сохраняет токены после входа или обновления. */
    fun saveFromApi() {
        prefs?.edit()
            ?.putString(KEY_ACCESS, Api.accessToken)
            ?.putString(KEY_REFRESH, Api.refreshToken)
            ?.putString(KEY_UID, Api.userId)
            ?.putString(KEY_EMAIL, Api.userEmail)
            ?.apply()
    }

    fun clear() {
        prefs?.edit()?.remove(KEY_ACCESS)?.remove(KEY_REFRESH)?.remove(KEY_UID)?.remove(KEY_EMAIL)?.apply()
        Api.restore(null, null, null, null)
    }

    val tutorialSeen: Boolean get() = prefs?.getBoolean(KEY_TUTORIAL, false) ?: false

    fun saveTheme() {
        prefs?.edit()
            ?.putInt("theme_mode", com.droidstore.app.ui.theme.ThemeSettings.mode)
            ?.putBoolean("theme_dynamic", com.droidstore.app.ui.theme.ThemeSettings.dynamic)
            ?.putBoolean("theme_glass", com.droidstore.app.ui.theme.ThemeSettings.glass)
            ?.putBoolean("theme_gta", com.droidstore.app.ui.theme.ThemeSettings.gta)
            ?.putBoolean("theme_vice", com.droidstore.app.ui.theme.ThemeSettings.vice)
            ?.putString("bg_style", com.droidstore.app.ui.theme.ThemeSettings.bgStyle)
            ?.putFloat("font_scale", com.droidstore.app.ui.theme.ThemeSettings.fontScale)
            ?.putBoolean("haptics", com.droidstore.app.ui.theme.ThemeSettings.haptics)
            ?.putBoolean("winter", com.droidstore.app.ui.theme.ThemeSettings.winter)
            ?.putBoolean("nav_labels", com.droidstore.app.ui.theme.ThemeSettings.navLabels)
            ?.putBoolean("new_year", com.droidstore.app.ui.theme.ThemeSettings.newYear)
            ?.apply()
    }

    fun saveLang() {
        prefs?.edit()?.putString("lang", com.droidstore.app.ui.Lang.code)?.apply()
    }

    fun saveAvatarShape() {
        prefs?.edit()?.putString("avatar_shape", com.droidstore.app.ui.components.AvatarPrefs.shape)?.apply()
    }

    fun markTutorialSeen() {
        prefs?.edit()?.putBoolean(KEY_TUTORIAL, true)?.apply()
    }

    val isLoggedIn: Boolean get() = Api.accessToken != null
}
