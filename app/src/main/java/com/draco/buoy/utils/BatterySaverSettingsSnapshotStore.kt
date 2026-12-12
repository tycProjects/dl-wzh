package com.draco.buoy.utils

import android.content.Context
import android.content.ContentResolver
import android.content.SharedPreferences
import android.provider.Settings
import com.draco.buoy.repositories.constants.BatterySaverSecureSettings

/**
 * Stores the exact pre-Buoy values for every global setting Buoy can modify.
 * The snapshot is committed before the corresponding system setting is changed.
 */
internal class BatterySaverSettingsSnapshotStore(context: Context) {
    private val preferences: SharedPreferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    fun captureIfMissing(setting: String, currentValue: String?): Boolean = synchronized(SNAPSHOT_LOCK) {
        val capturedKey = capturedKey(setting)
        if (preferences.getBoolean(capturedKey, false)) return@synchronized true

        val editor = preferences.edit()
            .putBoolean(capturedKey, true)
            .putBoolean(existsKey(setting), currentValue != null)

        if (currentValue != null) {
            editor.putString(valueKey(setting), currentValue)
        } else {
            editor.remove(valueKey(setting))
        }

        editor.commit()
    }

    fun hasSnapshot(): Boolean = synchronized(SNAPSHOT_LOCK) {
        SETTINGS.any { setting ->
            preferences.getBoolean(capturedKey(setting), false)
        }
    }

    fun restore(
        contentResolver: ContentResolver,
        clearAfterSuccess: Boolean
    ): RestoreStatus = synchronized(SNAPSHOT_LOCK) {
        val capturedSettings = SETTINGS.filter { setting ->
            preferences.getBoolean(capturedKey(setting), false)
        }

        if (capturedSettings.isEmpty()) return@synchronized RestoreStatus.NO_SNAPSHOT

        for (setting in capturedSettings) {
            val value = if (preferences.getBoolean(existsKey(setting), false)) {
                preferences.getString(valueKey(setting), null)
            } else {
                null
            }

            val writeSucceeded = try {
                Settings.Global.putString(contentResolver, setting, value)
            } catch (_: Exception) {
                false
            }

            if (!writeSucceeded) return@synchronized RestoreStatus.FAILED

            val restoredValue = try {
                Settings.Global.getString(contentResolver, setting)
            } catch (_: Exception) {
                return@synchronized RestoreStatus.FAILED
            }

            if (restoredValue != value) return@synchronized RestoreStatus.FAILED
        }

        if (clearAfterSuccess && !preferences.edit().clear().commit()) {
            return@synchronized RestoreStatus.FAILED
        }

        RestoreStatus.RESTORED
    }

    fun clear(): Boolean = synchronized(SNAPSHOT_LOCK) {
        preferences.edit().clear().commit()
    }

    private fun capturedKey(setting: String) = "captured.$setting"
    private fun existsKey(setting: String) = "exists.$setting"
    private fun valueKey(setting: String) = "value.$setting"

    companion object {
        private const val PREFERENCES_NAME = "buoy_original_settings"
        private val SNAPSHOT_LOCK = Any()

        /** Only settings that Buoy actually changes are included. */
        private val SETTINGS = listOf(
            BatterySaverSecureSettings.BATTERY_SAVER_CONSTANTS,
            BatterySaverSecureSettings.LOW_POWER_STICKY,
            BatterySaverSecureSettings.LOW_POWER_STICKY_AUTO_DISABLE_ENABLED,
            BatterySaverSecureSettings.LOW_POWER
        )
    }
}

enum class RestoreStatus {
    RESTORED,
    NO_SNAPSHOT,
    FAILED
}
