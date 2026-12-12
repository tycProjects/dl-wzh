package com.draco.buoy.models

import android.os.Build
import com.draco.buoy.repositories.constants.BatterySaverConstants
import com.draco.buoy.repositories.constants.PowerManagerLocationModes
import java.util.Locale

data class BatterySaverConstantsConfig(
    var advertiseIsEnabled: Boolean = true,
    var dataSaverDisabled: Boolean = true,
    var enableNightMode: Boolean = true,
    var launchBoostDisabled: Boolean = true,
    var vibrationDisabled: Boolean = true,
    var animationDisabled: Boolean = false,
    var soundTriggerDisabled: Boolean = true,
    var fullBackupDeferred: Boolean = true,
    var keyValueBackupDeferred: Boolean = true,
    var fireWallDisabled: Boolean = true,
    var gpsMode: Int = PowerManagerLocationModes.ALL_DISABLED_SCREEN_OFF,
    var adjustBrightnessDisabled: Boolean = true,
    var adjustBrightnessFactor: Float = 0.5f,
    var forceAllAppsStandby: Boolean = true,
    var forceBackgroundCheck: Boolean = true,
    var optionalSensorsDisabled: Boolean = true,
    var aodDisabled: Boolean = true,
    var quickDozeEnabled: Boolean = true
) {
    override fun toString(): String {
        val locationModeKey = if (Build.VERSION.SDK_INT >= ANDROID_12_API) {
            BatterySaverConstants.LOCATION_MODE
        } else {
            BatterySaverConstants.GPS_MODE
        }

        return "${BatterySaverConstants.ADVERTISE_IS_ENABLED}=$advertiseIsEnabled," +
            "${BatterySaverConstants.DATASAVER_DISABLED}=$dataSaverDisabled," +
            "${BatterySaverConstants.ENABLE_NIGHT_MODE}=$enableNightMode," +
            "${BatterySaverConstants.LAUNCH_BOOST_DISABLED}=$launchBoostDisabled," +
            "${BatterySaverConstants.VIBRATION_DISABLED}=$vibrationDisabled," +
            "${BatterySaverConstants.ANIMATION_DISABLED}=$animationDisabled," +
            "${BatterySaverConstants.SOUNDTRIGGER_DISABLED}=$soundTriggerDisabled," +
            "${BatterySaverConstants.FULLBACKUP_DEFERRED}=$fullBackupDeferred," +
            "${BatterySaverConstants.KEYVALUEBACKUP_DEFERRED}=$keyValueBackupDeferred," +
            "${BatterySaverConstants.FIREWALL_DISABLED}=$fireWallDisabled," +
            "$locationModeKey=$gpsMode," +
            "${BatterySaverConstants.ADJUST_BRIGHTNESS_DISABLED}=$adjustBrightnessDisabled," +
            "${BatterySaverConstants.ADJUST_BRIGHTNESS_FACTOR}=$adjustBrightnessFactor," +
            "${BatterySaverConstants.FORCE_ALL_APPS_STANDBY}=$forceAllAppsStandby," +
            "${BatterySaverConstants.FORCE_BACKGROUND_CHECK}=$forceBackgroundCheck," +
            "${BatterySaverConstants.OPTIONAL_SENSORS_DISABLED}=$optionalSensorsDisabled," +
            "${BatterySaverConstants.AOD_DISABLED}=$aodDisabled," +
            "${BatterySaverConstants.QUICK_DOZE_ENABLED}=$quickDozeEnabled"
    }

    /**
     * Import recognized constants defensively. Android settings can be edited
     * by other tools, so malformed or unsupported entries must not crash the UI.
     * Unrecognized keys are ignored by this UI model.
     */
    fun import(string: String) {
        for (entry in string.split(',')) {
            val separator = entry.indexOf('=')
            if (separator <= 0 || separator == entry.lastIndex) continue

            val key = entry.substring(0, separator).trim()
            val value = entry.substring(separator + 1).trim()
            if (key.isEmpty() || value.isEmpty()) continue

            when (key) {
                BatterySaverConstants.ADVERTISE_IS_ENABLED -> parseBoolean(value)?.let { advertiseIsEnabled = it }
                BatterySaverConstants.DATASAVER_DISABLED -> parseBoolean(value)?.let { dataSaverDisabled = it }
                BatterySaverConstants.ENABLE_NIGHT_MODE -> parseBoolean(value)?.let { enableNightMode = it }
                BatterySaverConstants.LAUNCH_BOOST_DISABLED -> parseBoolean(value)?.let { launchBoostDisabled = it }
                BatterySaverConstants.VIBRATION_DISABLED -> parseBoolean(value)?.let { vibrationDisabled = it }
                BatterySaverConstants.ANIMATION_DISABLED -> parseBoolean(value)?.let { animationDisabled = it }
                BatterySaverConstants.SOUNDTRIGGER_DISABLED -> parseBoolean(value)?.let { soundTriggerDisabled = it }
                BatterySaverConstants.FULLBACKUP_DEFERRED -> parseBoolean(value)?.let { fullBackupDeferred = it }
                BatterySaverConstants.KEYVALUEBACKUP_DEFERRED -> parseBoolean(value)?.let { keyValueBackupDeferred = it }
                BatterySaverConstants.FIREWALL_DISABLED -> parseBoolean(value)?.let { fireWallDisabled = it }
                BatterySaverConstants.GPS_MODE,
                BatterySaverConstants.LOCATION_MODE -> value.toIntOrNull()
                    ?.takeIf { it in PowerManagerLocationModes.NO_CHANGE..PowerManagerLocationModes.THROTTLE_SCREEN_OFF }
                    ?.let { gpsMode = it }
                BatterySaverConstants.ADJUST_BRIGHTNESS_DISABLED -> parseBoolean(value)?.let { adjustBrightnessDisabled = it }
                BatterySaverConstants.ADJUST_BRIGHTNESS_FACTOR -> value.toFloatOrNull()
                    ?.takeIf { it.isFinite() && it in 0f..1f }
                    ?.let { adjustBrightnessFactor = it }
                BatterySaverConstants.FORCE_ALL_APPS_STANDBY -> parseBoolean(value)?.let { forceAllAppsStandby = it }
                BatterySaverConstants.FORCE_BACKGROUND_CHECK -> parseBoolean(value)?.let { forceBackgroundCheck = it }
                BatterySaverConstants.OPTIONAL_SENSORS_DISABLED -> parseBoolean(value)?.let { optionalSensorsDisabled = it }
                BatterySaverConstants.AOD_DISABLED -> parseBoolean(value)?.let { aodDisabled = it }
                BatterySaverConstants.QUICK_DOZE_ENABLED -> parseBoolean(value)?.let { quickDozeEnabled = it }
            }
        }
    }

    private fun parseBoolean(value: String): Boolean? = when (value.toLowerCase(Locale.ROOT)) {
        "true" -> true
        "false" -> false
        else -> null
    }

    companion object {
        // Android 12 (API 31) renamed the battery-saver location policy key.
        private const val ANDROID_12_API = 31
    }
}
