package com.typhai.app

import android.content.Context

object Prefs {
    const val DEFAULT_MODEL = "claude-sonnet-5-5"

    private fun sp(c: Context) = c.getSharedPreferences("typh", Context.MODE_PRIVATE)

    fun apiKey(c: Context): String = sp(c).getString("key", "") ?: ""
    fun model(c: Context): String = sp(c).getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
    fun speak(c: Context): Boolean = sp(c).getBoolean("speak", true)

    fun save(c: Context, key: String, model: String) {
        sp(c).edit()
            .putString("key", key.trim())
            .putString("model", model.trim().ifBlank { DEFAULT_MODEL })
            .apply()
    }

    fun setSpeak(c: Context, on: Boolean) {
        sp(c).edit().putBoolean("speak", on).apply()
    }
}
