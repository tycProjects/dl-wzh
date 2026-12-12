package com.draco.buoy.utils

import android.content.ContentResolver
import android.content.Context
import android.provider.Settings
import com.draco.buoy.models.BatterySaverConstantsConfig
import com.draco.buoy.repositories.constants.BatterySaverSecureSettings

class BatterySaverManager(
    private val contentResolver: ContentResolver,
    context: Context
) {
    private val snapshotStore = BatterySaverSettingsSnapshotStore(context)

    /** Enable or disable low power mode. */
    fun setLowPower(state: Boolean) {
        writeWithSnapshot(
            BatterySaverSecureSettings.LOW_POWER,
            if (state) "1" else "0"
        )
    }

    /** Return true if low power mode is enabled. */
    fun getLowPower(): Boolean {
        return Settings.Global.getInt(
            contentResolver,
            BatterySaverSecureSettings.LOW_POWER,
            0
        ) == 1
    }

    /** Enable or disable low power sticky mode. */
    fun setLowPowerSticky(state: Boolean) {
        writeWithSnapshot(
            BatterySaverSecureSettings.LOW_POWER_STICKY,
            if (state) "1" else "0"
        )
    }

    /** Enable or disable low power sticky auto-disable mode. */
    fun setLowPowerStickyAutoDisableEnabled(state: Boolean) {
        writeWithSnapshot(
            BatterySaverSecureSettings.LOW_POWER_STICKY_AUTO_DISABLE_ENABLED,
            if (state) "1" else "0"
        )
    }

    /** Set the raw Battery Saver constants global setting. */
    fun setConstantsString(constants: String?) {
        writeWithSnapshot(BatterySaverSecureSettings.BATTERY_SAVER_CONSTANTS, constants)
    }

    /** Get the raw Battery Saver constants global setting. */
    fun getConstantsString(): String? {
        return Settings.Global.getString(
            contentResolver,
            BatterySaverSecureSettings.BATTERY_SAVER_CONSTANTS
        )
    }

    fun setConstantsConfig(config: BatterySaverConstantsConfig) {
        setConstantsString(config.toString())
    }

    /**
     * Apply a profile as one recoverable operation. The original values are
     * captured for all affected keys before the first write is attempted.
     */
    fun apply(config: Any?) {
        val constants = when (config) {
            null -> null
            is String -> config
            is BatterySaverConstantsConfig -> config.toString()
            else -> throw IllegalArgumentException("Unsupported Battery Saver configuration type")
        }

        captureBeforeMutation(
            BatterySaverSecureSettings.BATTERY_SAVER_CONSTANTS,
            BatterySaverSecureSettings.LOW_POWER_STICKY,
            BatterySaverSecureSettings.LOW_POWER_STICKY_AUTO_DISABLE_ENABLED
        )

        try {
            writeGlobalString(BatterySaverSecureSettings.BATTERY_SAVER_CONSTANTS, constants)
            writeGlobalString(BatterySaverSecureSettings.LOW_POWER_STICKY, "1")
            writeGlobalString(BatterySaverSecureSettings.LOW_POWER_STICKY_AUTO_DISABLE_ENABLED, "0")
        } catch (failure: Exception) {
            // Keep the snapshot so the user can retry restoration if rollback fails.
            val rollback = snapshotStore.restore(contentResolver, clearAfterSuccess = false)
            if (rollback != RestoreStatus.RESTORED) {
                failure.addSuppressed(
                    IllegalStateException("Buoy could not fully roll back the partial settings update")
                )
            }
            throw failure
        }
    }

    /**
     * Restore the exact values captured before Buoy first changed them.
     * A missing snapshot means this installation predates snapshot support,
     * or Buoy has not modified any settings yet.
     */
    fun restoreOriginalSettings(clearSnapshot: Boolean = true): RestoreStatus =
        snapshotStore.restore(contentResolver, clearAfterSuccess = clearSnapshot)

    fun hasOriginalSettingsSnapshot(): Boolean = snapshotStore.hasSnapshot()

    /**
     * Legacy fallback for installations that were modified before snapshot
     * support existed. This returns Buoy-managed settings to Android defaults,
     * but cannot reconstruct values overwritten by an older release.
     */
    fun resetLegacySettingsToAndroidDefaults() {
        writeGlobalString(BatterySaverSecureSettings.BATTERY_SAVER_CONSTANTS, null)
        writeGlobalString(BatterySaverSecureSettings.LOW_POWER_STICKY, "0")
        writeGlobalString(BatterySaverSecureSettings.LOW_POWER_STICKY_AUTO_DISABLE_ENABLED, "1")
    }

    /**
     * Reset uses the original snapshot when available. On older installations,
     * it falls back to Buoy's documented Android-default reset behavior.
     */
    fun resetToDefault() {
        // Keep the baseline so a later uninstall can still restore it exactly.
        when (restoreOriginalSettings(clearSnapshot = false)) {
            RestoreStatus.RESTORED -> return
            RestoreStatus.NO_SNAPSHOT -> resetLegacySettingsToAndroidDefaults()
            RestoreStatus.FAILED -> throw IllegalStateException(
                "Could not restore the original Battery Saver settings"
            )
        }
    }

    private fun writeWithSnapshot(setting: String, value: String?) {
        captureBeforeMutation(setting)
        writeGlobalString(setting, value)
    }

    private fun captureBeforeMutation(vararg settings: String) {
        for (setting in settings) {
            val currentValue = Settings.Global.getString(contentResolver, setting)
            if (!snapshotStore.captureIfMissing(setting, currentValue)) {
                throw IllegalStateException("Could not save the original value of $setting")
            }
        }
    }

    private fun writeGlobalString(setting: String, value: String?) {
        val writeSucceeded = Settings.Global.putString(contentResolver, setting, value)
        if (!writeSucceeded) {
            throw IllegalStateException("Android rejected the update to $setting")
        }

        val actualValue = Settings.Global.getString(contentResolver, setting)
        if (actualValue != value) {
            throw IllegalStateException("Android did not retain the requested value for $setting")
        }
    }
}
