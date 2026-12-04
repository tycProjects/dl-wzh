package com.example.alarm

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.ManOfFajarApplication
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        NotificationHelper.createNotificationChannels(context)
        val prayerId = intent.getStringExtra(AlarmScheduler.EXTRA_PRAYER_ID) ?: "fajr"
        val label = intent.getStringExtra(AlarmScheduler.EXTRA_LABEL) ?: "Fajr"
        val soundSource = intent.getStringExtra(AlarmScheduler.EXTRA_SOUND_SOURCE) ?: "UPLOADED_ADHAN"
        val volume = intent.getIntExtra(AlarmScheduler.EXTRA_VOLUME, 90)
        val vibration = intent.getBooleanExtra(AlarmScheduler.EXTRA_VIBRATION, true)
        val snooze = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 10)
        val reminderMins = intent.getIntExtra(AlarmScheduler.EXTRA_REMINDER_MINUTES, 10)
        val reqCode = intent.getIntExtra(AlarmScheduler.EXTRA_REQUEST_CODE, 1001)
        val repeatDaily = intent.getBooleanExtra(AlarmScheduler.EXTRA_REPEAT_DAILY, true)

        when (intent.action) {
            ACTION_PRE_PRAYER_REMINDER -> {
                val openPi = PendingIntent.getActivity(
                    context,
                    7200 + reqCode,
                    Intent(context, MainActivity::class.java),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val notif = NotificationCompat.Builder(context, NotificationHelper.CHANNEL_REMINDERS)
                    .setSmallIcon(R.mipmap.ic_launcher)
                    .setContentTitle("$label in $reminderMins minutes")
                    .setContentText("Prepare for $label prayer with Wudu and presence of heart.")
                    .setAutoCancel(true)
                    .setContentIntent(openPi)
                    .build()

                val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                nm.notify(7200 + reqCode, notif)

                val pendingResult = goAsync()
                CoroutineScope(Dispatchers.IO).launch {
                    runCatching {
                        val app = context.applicationContext as? ManOfFajarApplication
                        app?.container?.repository?.logNotification(
                            title = "$label in $reminderMins minutes",
                            body = "Pre-prayer reminder delivered.",
                            category = "REMINDER"
                        )
                    }
                    pendingResult.finish()
                }
            }

            ACTION_TRIGGER_AZAN -> {
                val serviceIntent = Intent(context, AzanForegroundService::class.java).apply {
                    action = AzanForegroundService.ACTION_START_ALARM
                    putExtra(AlarmScheduler.EXTRA_PRAYER_ID, prayerId)
                    putExtra(AlarmScheduler.EXTRA_LABEL, label)
                    putExtra(AlarmScheduler.EXTRA_SOUND_SOURCE, soundSource)
                    putExtra(AlarmScheduler.EXTRA_VOLUME, volume)
                    putExtra(AlarmScheduler.EXTRA_VIBRATION, vibration)
                    putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snooze)
                    putExtra(AlarmScheduler.EXTRA_REQUEST_CODE, reqCode)
                }
                ContextCompat.startForegroundService(context, serviceIntent)

                if (repeatDaily) {
                    AlarmRescheduleWorker.enqueueImmediate(context)
                }
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_AZAN = "com.example.alarm.ACTION_TRIGGER_AZAN"
        const val ACTION_PRE_PRAYER_REMINDER = "com.example.alarm.ACTION_PRE_PRAYER_REMINDER"
    }
}
