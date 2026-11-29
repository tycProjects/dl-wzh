package com.example.simplekeyboard

import android.content.Context

object KeyboardPrefs {

    private const val PREFS_NAME = "keyboard_prefs"
    private const val KEY_HEIGHT_DP = "keyboard_height_dp"

    const val MIN_HEIGHT_DP = 180
    const val MAX_HEIGHT_DP = 360
    const val DEFAULT_HEIGHT_DP = 244

    fun getHeightDp(context: Context): Int =
        prefs(context).getInt(KEY_HEIGHT_DP, DEFAULT_HEIGHT_DP)
            .coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP)

    fun setHeightDp(context: Context, heightDp: Int) {
        prefs(context).edit()
            .putInt(KEY_HEIGHT_DP, heightDp.coerceIn(MIN_HEIGHT_DP, MAX_HEIGHT_DP))
            .apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
