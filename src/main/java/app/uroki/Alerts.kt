package app.uroki

import android.Manifest
import android.app.*
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

object Alerts {
    /** Сложная функция 1: живое уведомление с таймером на экране блокировки.
     *  Сложная функция 2: авто-режим «Не беспокоить» на время уроков (включается в приложении). */
    fun apply(c: Context, s: Schedule.State) {
        val p = c.getSharedPreferences("p", 0)
        val nm = c.getSystemService(NotificationManager::class.java)
        val ok = Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (p.getBoolean("live", true) && ok) {
            nm.createNotificationChannel(NotificationChannel("live", "Текущий урок", NotificationManager.IMPORTANCE_LOW))
            nm.notify(1, Notification.Builder(c, "live")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(s.title).setContentText(s.nextLine)
                .setUsesChronometer(true).setChronometerCountDown(true).setWhen(s.targetMs).setShowWhen(true)
                .setOngoing(true).setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentIntent(PendingIntent.getActivity(c, 0, android.content.Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
                .build())
        } else nm.cancel(1)
        if (p.getBoolean("dnd", false) && nm.isNotificationPolicyAccessGranted)
            nm.setInterruptionFilter(if (s.current != null) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
    }
}
