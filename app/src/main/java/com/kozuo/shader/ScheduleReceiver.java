package com.kozuo.shader;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

/**
 * Receives scheduled alarm broadcasts and starts/stops the shader.
 * Also reschedules the next alarm (for Android M+ exact alarms).
 */
public class ScheduleReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getStringExtra("action");
        SharedPreferences prefs = context.getSharedPreferences(
                Constants.PREFS_NAME, Context.MODE_PRIVATE);

        if ("ON".equals(action)) {
            // Apply night preset if configured
            String nightPreset = prefs.getString(Constants.KEY_NIGHT_PRESET, Constants.PRESET_MIDNIGHT);
            new PresetManager(prefs).applyPreset(nightPreset);

            prefs.edit().putBoolean(Constants.KEY_SHADER_ON, true).apply();
            Intent serviceIntent = new Intent(context, OverlayService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
        } else if ("OFF".equals(action)) {
            prefs.edit().putBoolean(Constants.KEY_SHADER_ON, false).apply();
            context.stopService(new Intent(context, OverlayService.class));
        }

        // Reschedule next occurrence (for setExactAndAllowWhileIdle)
        new ScheduleManager(context, prefs).reschedule();
    }
}
