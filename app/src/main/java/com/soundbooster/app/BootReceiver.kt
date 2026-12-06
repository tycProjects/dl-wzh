package com.soundbooster.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val prefs = context.getSharedPreferences("booster", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("auto_start", false)) return
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(context)) return
        try {
            ContextCompat.startForegroundService(context,
                Intent(context, OverlayService::class.java).setAction(OverlayService.ACTION_SHOW))
        } catch (_: Exception) {
            // Android/MIUI may restrict background startup; the user can start it from the app.
        }
    }
}
