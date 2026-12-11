package com.faris.island.ui

import android.content.Context
import java.security.MessageDigest

/**
 * Tiny UI-only state that must survive a Shizuku hard restart (force-stop): the settings scroll
 * position and the last verified AI connection. Plain SharedPreferences, so a read is instant on
 * the first frame and no DataStore round-trip is needed.
 */
object UiPrefs {
    private const val FILE = "island_ui_state"
    private const val KEY_SCROLL = "home_scroll"
    private const val KEY_TAB = "home_tab"
    private const val KEY_AI_FP = "ai_verified_fp"
    private const val KEY_WELCOME = "welcome_done"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun homeScroll(context: Context): Int = prefs(context).getInt(KEY_SCROLL, 0).coerceAtLeast(0)

    /** Tab pengaturan terakhir (0..3), agar posisi scroll yang dipulihkan cocok dengan tab-nya. */
    fun homeTab(context: Context): Int = prefs(context).getInt(KEY_TAB, 0).coerceIn(0, 4)

    fun saveHomeTab(context: Context, tab: Int) {
        prefs(context).edit().putInt(KEY_TAB, tab.coerceIn(0, 4)).apply()
    }

    fun saveHomeScroll(context: Context, px: Int) {
        prefs(context).edit().putInt(KEY_SCROLL, px.coerceAtLeast(0)).apply()
    }

    /** Layar selamat datang hanya muncul sekali; setelah "Lanjut" ditekan tidak muncul lagi. */
    fun welcomeDone(context: Context): Boolean = prefs(context).getBoolean(KEY_WELCOME, false)

    fun saveWelcomeDone(context: Context) {
        prefs(context).edit().putBoolean(KEY_WELCOME, true).apply()
    }

    /** One-way fingerprint of the AI setup, so the API key itself is never written here. */
    fun aiFingerprint(provider: String, baseUrl: String, model: String, key: String): String {
        val raw = "$provider|$baseUrl|$model|$key"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    fun saveVerifiedAi(context: Context, fingerprint: String) {
        prefs(context).edit().putString(KEY_AI_FP, fingerprint).commit()
    }

    fun isAiVerified(context: Context, fingerprint: String): Boolean =
        prefs(context).getString(KEY_AI_FP, null) == fingerprint
}
