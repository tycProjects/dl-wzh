package com.example.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.ManOfFajarApplication
import java.util.concurrent.TimeUnit

class BootAndTimeChangeReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                AlarmRescheduleWorker.enqueueImmediate(context)
            }
        }
    }
}

class AlarmRescheduleWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? ManOfFajarApplication ?: return Result.success()
        val repo = app.container.repository
        val scheduler = app.container.alarmScheduler
        val prefs = repo.getPreferencesOnce()
        val alarms = repo.getAllAlarmsOnce()
        repo.calculateAndCachePrayerTimes(prefs)
        scheduler.scheduleAllAlarms(alarms, prefs)
        return Result.success()
    }

    companion object {
        private const val IMMEDIATE_WORK = "man_of_fajar_reschedule_now"
        private const val PERIODIC_WORK = "man_of_fajar_daily_refresh"

        fun enqueueImmediate(context: Context) {
            val req = OneTimeWorkRequestBuilder<AlarmRescheduleWorker>().build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                IMMEDIATE_WORK,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }

        fun scheduleDailyPeriodicRefresh(context: Context) {
            val req = PeriodicWorkRequestBuilder<AlarmRescheduleWorker>(12, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }
    }
}
