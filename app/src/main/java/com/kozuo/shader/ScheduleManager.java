package com.kozuo.shader;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import java.util.Calendar;

/**
 * Schedules daily ON/OFF alarms for the shader.
 * Uses AlarmManager.setRepeating for compatibility across all Android versions.
 */
public class ScheduleManager {

    private static final int RC_ON  = 101;
    private static final int RC_OFF = 102;

    private final Context context;
    private final SharedPreferences prefs;
    private final AlarmManager alarmManager;

    public ScheduleManager(Context context, SharedPreferences prefs) {
        this.context = context;
        this.prefs   = prefs;
        this.alarmManager = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    }

    public void reschedule() {
        cancelAll();
        if (!prefs.getBoolean(Constants.KEY_SCHEDULE_ON, false)) return;

        int onH  = prefs.getInt(Constants.KEY_SCHEDULE_ON_H, 21);
        int onM  = prefs.getInt(Constants.KEY_SCHEDULE_ON_M, 0);
        int offH = prefs.getInt(Constants.KEY_SCHEDULE_OFF_H, 7);
        int offM = prefs.getInt(Constants.KEY_SCHEDULE_OFF_M, 0);

        scheduleAlarm(RC_ON,  onH,  onM,  true);
        scheduleAlarm(RC_OFF, offH, offM, false);
    }

    private void scheduleAlarm(int rc, int hour, int minute, boolean turnOn) {
        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, minute);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1); // next day if already passed
        }

        Intent intent = new Intent(context, ScheduleReceiver.class);
        intent.putExtra("action", turnOn ? "ON" : "OFF");
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(context, rc, intent, flags);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(), pi);
        } else {
            alarmManager.setRepeating(AlarmManager.RTC_WAKEUP, cal.getTimeInMillis(),
                    AlarmManager.INTERVAL_DAY, pi);
        }
    }

    public void cancelAll() {
        cancel(RC_ON,  true);
        cancel(RC_OFF, false);
    }

    private void cancel(int rc, boolean turnOn) {
        Intent intent = new Intent(context, ScheduleReceiver.class);
        intent.putExtra("action", turnOn ? "ON" : "OFF");
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(context, rc, intent, flags);
        alarmManager.cancel(pi);
    }
}
