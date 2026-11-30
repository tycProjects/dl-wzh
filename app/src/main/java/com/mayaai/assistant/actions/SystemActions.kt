package com.mayaai.assistant.actions

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import com.mayaai.assistant.commands.SystemAction
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * A fixed whitelist of system settings panels. Android does not let apps toggle Wi-Fi/Bluetooth silently, so MAYA AI
 * opens the matching settings screen. Nothing outside this list can be triggered by a voice command.
 */
@Singleton
class SystemActions @Inject constructor(@ApplicationContext private val context: Context) {

    private val whitelist: Map<SystemAction, Pair<String, String>> = mapOf(
        SystemAction.WIFI_SETTINGS to (Settings.ACTION_WIFI_SETTINGS to "Wi-Fi"),
        SystemAction.BLUETOOTH_SETTINGS to (Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth"),
        SystemAction.LOCATION_SETTINGS to (Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Location"),
        SystemAction.SOUND_SETTINGS to (Settings.ACTION_SOUND_SETTINGS to "Sound"),
        SystemAction.DISPLAY_SETTINGS to (Settings.ACTION_DISPLAY_SETTINGS to "Display"),
    )

    /** @return the human label of the opened panel, or null if the action is unsupported / cannot be opened. */
    fun open(action: SystemAction): String? {
        val (intentAction, label) = whitelist[action] ?: return null
        return try {
            context.startActivity(Intent(intentAction).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            label
        } catch (e: ActivityNotFoundException) {
            null
        }
    }
}
