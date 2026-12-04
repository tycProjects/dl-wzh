package com.example.alarm

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.R

object NotificationHelper {
    const val CHANNEL_AZAN_ALARM = "man_of_fajar_azan_alarm_v1"
    const val CHANNEL_REMINDERS = "man_of_fajar_reminders_v1"
    const val AZAN_NOTIFICATION_ID = 7001

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // Sound is null on the channel because AzanForegroundService plays R.raw.uploaded_azan directly on USAGE_ALARM
            val alarmChannel = NotificationChannel(
                CHANNEL_AZAN_ALARM,
                context.getString(R.string.azan_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.azan_channel_desc)
                setSound(null, null)
                enableLights(true)
                enableVibration(false)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.reminder_channel_desc)
                enableLights(true)
            }

            manager.createNotificationChannel(alarmChannel)
            manager.createNotificationChannel(reminderChannel)
        }
    }
}
