package com.kozuo.shader;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

/**
 * Restarts Kozuo Shader automatically after device reboot.
 * Also re-arms the schedule alarms.
 */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        SharedPreferences prefs = context.getSharedPreferences(
                Constants.PREFS_NAME, Context.MODE_PRIVATE);

        // Re-arm schedule
        new ScheduleManager(context, prefs).reschedule();

        // If shader was ON before reboot, restart it
        if (prefs.getBoolean(Constants.KEY_SHADER_ON, false)) {
            Intent serviceIntent = new Intent(context, OverlayService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
        }
    }
}
