package com.example.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.MainActivity
import com.example.data.local.entity.PrayerAlarmConfigEntity
import com.example.domain.model.DailyPrayerTimes
import com.example.domain.model.PrayerType
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.PrayerTimeCalculator
import java.util.Calendar

data class AlarmScheduleResult(
    val scheduledCount: Int,
    val exactAlarmPermitted: Boolean
)

class AlarmScheduler(private val context: Context) {

    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun scheduleAllAlarms(
        alarms: List<PrayerAlarmConfigEntity>,
        prefs: UserPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): AlarmScheduleResult {
        val exactAllowed = canScheduleExactAlarms()
        val todayCal = Calendar.getInstance()
        val tomorrowCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 1) }

        val todayPrayers = PrayerTimeCalculator.calculateForDate(
            calendar = todayCal,
            location = prefs.location,
            method = prefs.calculationMethod,
            asrMethod = prefs.asrMethod,
            highLatitudeMethod = prefs.highLatitudeMethod,
            adjustments = prefs.adjustments,
            nowMillis = nowMillis
        )
        val tomorrowPrayers = PrayerTimeCalculator.calculateForDate(
            calendar = tomorrowCal,
            location = prefs.location,
            method = prefs.calculationMethod,
            asrMethod = prefs.asrMethod,
            highLatitudeMethod = prefs.highLatitudeMethod,
            adjustments = prefs.adjustments,
            nowMillis = nowMillis
        )

        var count = 0
        for (alarm in alarms) {
            cancelAlarm(alarm)
            if (!alarm.enabled) continue

            val triggerMillis = computeNextTriggerMillis(alarm, todayPrayers, tomorrowPrayers, nowMillis)
            scheduleExactOrFallback(
                triggerAtMillis = triggerMillis,
                pendingIntent = buildAlarmPendingIntent(alarm, isReminder = false),
                exactAllowed = exactAllowed
            )
            count++

            if (alarm.reminderMinutesBefore > 0 && prefs.notifyPrePrayer) {
                val reminderTrigger = triggerMillis - alarm.reminderMinutesBefore * 60_000L
                if (reminderTrigger > nowMillis) {
                    scheduleExactOrFallback(
                        triggerAtMillis = reminderTrigger,
                        pendingIntent = buildAlarmPendingIntent(alarm, isReminder = true),
                        exactAllowed = exactAllowed
                    )
                }
            }
        }
        return AlarmScheduleResult(scheduledCount = count, exactAlarmPermitted = exactAllowed)
    }

    fun scheduleSnooze(
        prayerId: String,
        label: String,
        soundSource: String,
        volumePercent: Int,
        vibrationEnabled: Boolean,
        snoozeMinutes: Int,
        requestCode: Int
    ) {
        val triggerAt = System.currentTimeMillis() + snoozeMinutes * 60_000L
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER_AZAN
            putExtra(EXTRA_PRAYER_ID, prayerId)
            putExtra(EXTRA_LABEL, "$label (Snoozed)")
            putExtra(EXTRA_SOUND_SOURCE, soundSource)
            putExtra(EXTRA_VOLUME, volumePercent)
            putExtra(EXTRA_VIBRATION, vibrationEnabled)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(EXTRA_REQUEST_CODE, requestCode)
            putExtra(EXTRA_REPEAT_DAILY, false)
        }
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode + 2000,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleExactOrFallback(triggerAt, pi, canScheduleExactAlarms())
    }

    fun triggerTestAlarmNow(alarm: PrayerAlarmConfigEntity) {
        val intent = Intent(context, AzanForegroundService::class.java).apply {
            action = AzanForegroundService.ACTION_START_ALARM
            putExtra(EXTRA_PRAYER_ID, alarm.prayerId)
            putExtra(EXTRA_LABEL, alarm.label)
            putExtra(EXTRA_SOUND_SOURCE, alarm.soundSource)
            putExtra(EXTRA_VOLUME, alarm.volumePercent)
            putExtra(EXTRA_VIBRATION, alarm.vibrationEnabled)
            putExtra(EXTRA_SNOOZE_MINUTES, alarm.snoozeMinutes)
            putExtra(EXTRA_REQUEST_CODE, alarm.requestCode)
        }
        androidx.core.content.ContextCompat.startForegroundService(context, intent)
    }

    fun cancelAlarm(alarm: PrayerAlarmConfigEntity) {
        alarmManager.cancel(buildAlarmPendingIntent(alarm, isReminder = false))
        alarmManager.cancel(buildAlarmPendingIntent(alarm, isReminder = true))
        val snoozePi = PendingIntent.getBroadcast(
            context,
            alarm.requestCode + 2000,
            Intent(context, AlarmReceiver::class.java).apply { action = AlarmReceiver.ACTION_TRIGGER_AZAN },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(snoozePi)
    }

    private fun computeNextTriggerMillis(
        alarm: PrayerAlarmConfigEntity,
        todayPrayers: DailyPrayerTimes,
        tomorrowPrayers: DailyPrayerTimes,
        nowMillis: Long
    ): Long {
        if (alarm.isPrayerAlarm && alarm.useAutoPrayerTime) {
            val type = PrayerType.fromId(alarm.prayerId)
            val todayTime = todayPrayers.entries[type]?.epochMillis
            if (todayTime != null && todayTime > nowMillis + 5_000L) {
                return todayTime
            }
            return tomorrowPrayers.entries[type]?.epochMillis ?: (nowMillis + 3_600_000L)
        }

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, alarm.customHour.coerceIn(0, 23))
            set(Calendar.MINUTE, alarm.customMinute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (cal.timeInMillis <= nowMillis + 5_000L) {
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    private fun buildAlarmPendingIntent(alarm: PrayerAlarmConfigEntity, isReminder: Boolean): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            action = if (isReminder) AlarmReceiver.ACTION_PRE_PRAYER_REMINDER else AlarmReceiver.ACTION_TRIGGER_AZAN
            putExtra(EXTRA_PRAYER_ID, alarm.prayerId)
            putExtra(EXTRA_LABEL, alarm.label)
            putExtra(EXTRA_SOUND_SOURCE, alarm.soundSource)
            putExtra(EXTRA_VOLUME, alarm.volumePercent)
            putExtra(EXTRA_VIBRATION, alarm.vibrationEnabled)
            putExtra(EXTRA_SNOOZE_MINUTES, alarm.snoozeMinutes)
            putExtra(EXTRA_REMINDER_MINUTES, alarm.reminderMinutesBefore)
            putExtra(EXTRA_REQUEST_CODE, alarm.requestCode)
            putExtra(EXTRA_REPEAT_DAILY, alarm.repeatDaily)
        }
        val code = if (isReminder) alarm.requestCode + 3000 else alarm.requestCode
        return PendingIntent.getBroadcast(
            context,
            code,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleExactOrFallback(
        triggerAtMillis: Long,
        pendingIntent: PendingIntent,
        exactAllowed: Boolean
    ) {
        if (exactAllowed) {
            val showIntent = PendingIntent.getActivity(
                context,
                9901,
                Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val clockInfo = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
            alarmManager.setAlarmClock(clockInfo, pendingIntent)
        } else {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    companion object {
        const val EXTRA_PRAYER_ID = "extra_prayer_id"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_SOUND_SOURCE = "extra_sound_source"
        const val EXTRA_VOLUME = "extra_volume"
        const val EXTRA_VIBRATION = "extra_vibration"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
        const val EXTRA_REMINDER_MINUTES = "extra_reminder_minutes"
        const val EXTRA_REQUEST_CODE = "extra_request_code"
        const val EXTRA_REPEAT_DAILY = "extra_repeat_daily"
    }
}
