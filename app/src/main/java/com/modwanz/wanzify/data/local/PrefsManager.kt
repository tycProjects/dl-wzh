package com.modwanz.wanzify.data.local

import android.content.Context
import android.os.Environment
import java.io.File

class PrefsManager(private val context: Context) {

    private val prefs = context.getSharedPreferences("wanzify_prefs", Context.MODE_PRIVATE)

    var isOnboardingDone: Boolean
        get() = prefs.getBoolean(KEY_ONBOARDING, false)
        set(value) = prefs.edit().putBoolean(KEY_ONBOARDING, value).apply()

    /**
     * "external_music" -> App-specific external Music directory
     * "internal_files" -> App private internal storage
     */
    var downloadLocationMode: String
        get() = prefs.getString(KEY_DOWNLOAD_LOC, MODE_EXTERNAL_MUSIC) ?: MODE_EXTERNAL_MUSIC
        set(value) = prefs.edit().putString(KEY_DOWNLOAD_LOC, value).apply()

    fun getDownloadDirectory(): File {
        val dir = if (downloadLocationMode == MODE_EXTERNAL_MUSIC) {
            context.getExternalFilesDir(Environment.DIRECTORY_MUSIC)
                ?: File(context.filesDir, "downloads")
        } else {
            File(context.filesDir, "downloads")
        }
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    companion object {
        private const val KEY_ONBOARDING = "onboarding_done"
        private const val KEY_DOWNLOAD_LOC = "download_location_mode"
        const val MODE_EXTERNAL_MUSIC = "external_music"
        const val MODE_INTERNAL_FILES = "internal_files"
    }
}
