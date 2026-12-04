package com.example.data.repository

import com.example.data.datastore.PreferencesManager
import com.example.data.local.ManOfFajarDatabase
import com.example.data.local.entity.CachedPrayerDayEntity
import com.example.data.local.entity.FajrCheckInEntity
import com.example.data.local.entity.NotificationHistoryEntity
import com.example.data.local.entity.PrayerAlarmConfigEntity
import com.example.data.local.entity.PrayerLogEntity
import com.example.domain.model.AchievementBadge
import com.example.domain.model.AlarmSoundSource
import com.example.domain.model.DailyPrayerTimes
import com.example.domain.model.PrayerStatus
import com.example.domain.model.PrayerType
import com.example.domain.model.UserPreferences
import com.example.domain.prayer.PrayerTimeCalculator
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class PrayerStatisticsSummary(
    val totalCompleted: Int,
    val totalRecorded: Int,
    val completionPercentage: Float,
    val fajrConsistencyPercentage: Float,
    val currentFajrStreak: Int,
    val longestFajrStreak: Int,
    val weeklyCounts: List<Pair<String, Int>>, // Day label to completed prayers (0..5)
    val monthlyCompletionRates: List<Float>, // Last 30 days completion ratio (0f..1f)
    val badges: List<AchievementBadge>
)

class ManOfFajarRepository(
    private val db: ManOfFajarDatabase,
    private val prefsManager: PreferencesManager
) {
    private val alarmDao = db.prayerAlarmDao()
    private val logDao = db.prayerLogDao()
    private val fajrDao = db.fajrCheckInDao()
    private val notificationDao = db.notificationHistoryDao()
    private val cachedDayDao = db.cachedPrayerDayDao()

    val preferencesFlow: Flow<UserPreferences> = prefsManager.preferencesFlow
    val alarmsFlow: Flow<List<PrayerAlarmConfigEntity>> = alarmDao.observeAllAlarms()
    val allLogsFlow: Flow<List<PrayerLogEntity>> = logDao.observeAllLogs()
    val fajrCheckInsFlow: Flow<List<FajrCheckInEntity>> = fajrDao.observeAllCheckIns()
    val notificationsFlow: Flow<List<NotificationHistoryEntity>> = notificationDao.observeHistory()

    fun observeLogsForDate(dateKey: String): Flow<List<PrayerLogEntity>> =
        logDao.observeLogsForDate(dateKey)

    suspend fun getPreferencesOnce(): UserPreferences = prefsManager.getPreferencesOnce()

    suspend fun updatePreferences(transform: (UserPreferences) -> UserPreferences) {
        prefsManager.updatePreferences(transform)
    }

    /**
     * Seeds all 5 daily prayer alarms with the exact uploaded Adhan sound as the universal default.
     */
    suspend fun ensureDefaultAlarmsSeeded() {
        val existing = alarmDao.getAllAlarmsOnce()
        val defaults = PrayerType.fiveDailyPrayers.map { prayer ->
            PrayerAlarmConfigEntity(
                prayerId = prayer.id,
                isPrayerAlarm = true,
                label = prayer.displayNameEn,
                enabled = true,
                useAutoPrayerTime = true,
                customHour = when (prayer) {
                    PrayerType.FAJR -> 5
                    PrayerType.DHUHR -> 12
                    PrayerType.ASR -> 16
                    PrayerType.MAGHRIB -> 18
                    PrayerType.ISHA -> 19
                    else -> 5
                },
                customMinute = 0,
                soundSource = AlarmSoundSource.UPLOADED_ADHAN.name,
                volumePercent = 90,
                vibrationEnabled = true,
                reminderMinutesBefore = 10,
                repeatDaily = true,
                snoozeMinutes = 10,
                requestCode = prayer.requestCodeBase
            )
        }
        if (existing.none { it.isPrayerAlarm }) {
            alarmDao.insertAllIgnore(defaults)
        }
    }

    suspend fun getAllAlarmsOnce(): List<PrayerAlarmConfigEntity> {
        ensureDefaultAlarmsSeeded()
        return alarmDao.getAllAlarmsOnce()
    }

    suspend fun getAlarmById(prayerId: String): PrayerAlarmConfigEntity? =
        alarmDao.getAlarmById(prayerId)

    suspend fun upsertAlarm(alarm: PrayerAlarmConfigEntity) {
        alarmDao.upsertAlarm(alarm)
    }

    suspend fun addCustomAlarm(label: String, hour: Int, minute: Int, snoozeMinutes: Int, vibration: Boolean, volume: Int) {
        val id = "custom_${System.currentTimeMillis()}"
        val code = 4000 + (System.currentTimeMillis() % 5000).toInt()
        alarmDao.upsertAlarm(
            PrayerAlarmConfigEntity(
                prayerId = id,
                isPrayerAlarm = false,
                label = label.ifBlank { "Tahajjud / Custom Alarm" },
                enabled = true,
                useAutoPrayerTime = false,
                customHour = hour,
                customMinute = minute,
                soundSource = AlarmSoundSource.UPLOADED_ADHAN.name,
                volumePercent = volume,
                vibrationEnabled = vibration,
                reminderMinutesBefore = 0,
                repeatDaily = true,
                snoozeMinutes = snoozeMinutes,
                requestCode = code
            )
        )
    }

    suspend fun deleteCustomAlarm(prayerId: String) {
        alarmDao.deleteCustomAlarm(prayerId)
    }

    suspend fun setAllAlarmsSoundToUploadedAdhan() {
        val current = getAllAlarmsOnce()
        current.forEach { alarm ->
            alarmDao.upsertAlarm(alarm.copy(soundSource = AlarmSoundSource.UPLOADED_ADHAN.name))
        }
    }

    suspend fun recordPrayerStatus(dateKey: String, prayerType: PrayerType, status: PrayerStatus) {
        val log = PrayerLogEntity(
            id = "${dateKey}_${prayerType.id}",
            dateKey = dateKey,
            prayerId = prayerType.id,
            status = status.name,
            recordedAtMillis = System.currentTimeMillis()
        )
        logDao.upsertLog(log)
        if (prayerType == PrayerType.FAJR && status == PrayerStatus.COMPLETED) {
            fajrDao.upsertCheckIn(
                FajrCheckInEntity(
                    dateKey = dateKey,
                    completed = true,
                    checkedInAtMillis = System.currentTimeMillis()
                )
            )
        } else if (prayerType == PrayerType.FAJR && status != PrayerStatus.COMPLETED) {
            fajrDao.upsertCheckIn(
                FajrCheckInEntity(
                    dateKey = dateKey,
                    completed = false,
                    checkedInAtMillis = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun checkInFajrToday(dateKey: String) {
        recordPrayerStatus(dateKey, PrayerType.FAJR, PrayerStatus.COMPLETED)
    }

    suspend fun calculateAndCachePrayerTimes(
        prefs: UserPreferences,
        calendar: Calendar = Calendar.getInstance(),
        nowMillis: Long = System.currentTimeMillis()
    ): DailyPrayerTimes {
        val daily = PrayerTimeCalculator.calculateForDate(
            calendar = calendar,
            location = prefs.location,
            method = prefs.calculationMethod,
            asrMethod = prefs.asrMethod,
            highLatitudeMethod = prefs.highLatitudeMethod,
            adjustments = prefs.adjustments,
            nowMillis = nowMillis
        )
        cachedDayDao.upsertDay(
            CachedPrayerDayEntity(
                dateKey = daily.dateKey,
                fajrMillis = daily.entries[PrayerType.FAJR]?.epochMillis ?: 0L,
                sunriseMillis = daily.entries[PrayerType.SUNRISE]?.epochMillis ?: 0L,
                dhuhrMillis = daily.entries[PrayerType.DHUHR]?.epochMillis ?: 0L,
                asrMillis = daily.entries[PrayerType.ASR]?.epochMillis ?: 0L,
                maghribMillis = daily.entries[PrayerType.MAGHRIB]?.epochMillis ?: 0L,
                ishaMillis = daily.entries[PrayerType.ISHA]?.epochMillis ?: 0L,
                locationName = prefs.location.name,
                methodName = prefs.calculationMethod.name
            )
        )
        return daily
    }

    suspend fun logNotification(title: String, body: String, category: String) {
        notificationDao.insertNotification(
            NotificationHistoryEntity(
                title = title,
                body = body,
                category = category,
                timestampMillis = System.currentTimeMillis(),
                isRead = false
            )
        )
    }

    suspend fun markAllNotificationsRead() = notificationDao.markAllRead()
    suspend fun clearNotifications() = notificationDao.clearHistory()

    fun computeStatistics(
        logs: List<PrayerLogEntity>,
        fajrCheckIns: List<FajrCheckInEntity>
    ): PrayerStatisticsSummary {
        val completedLogs = logs.filter { it.status == PrayerStatus.COMPLETED.name }
        val recordedLogs = logs.filter { it.status != PrayerStatus.NOT_RECORDED.name }

        val totalCompleted = completedLogs.size
        val totalRecorded = recordedLogs.size
        val completionPercentage = if (totalRecorded == 0) 0f else (totalCompleted.toFloat() / totalRecorded.toFloat()) * 100f

        val fajrCompletedDates = fajrCheckIns.filter { it.completed }.map { it.dateKey }.toSet() +
            completedLogs.filter { it.prayerId == PrayerType.FAJR.id }.map { it.dateKey }.toSet()

        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val dayShortFmt = SimpleDateFormat("EEE", Locale.US)

        // Last 30 days Fajr consistency
        val last30Dates = (0 until 30).map { offset ->
            Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -offset) }.let { fmt.format(it.time) }
        }
        val fajrDaysCompletedIn30 = last30Dates.count { it in fajrCompletedDates }
        val activeDays = (fajrCompletedDates.size.coerceAtLeast(1)).coerceAtMost(30)
        val fajrConsistency = if (fajrCompletedDates.isEmpty()) 0f else (fajrDaysCompletedIn30.toFloat() / activeDays.toFloat()).coerceIn(0f, 1f) * 100f

        // Compute current & longest Fajr streak
        var currentStreak = 0
        val cal = Calendar.getInstance()
        val todayKey = fmt.format(cal.time)
        if (todayKey in fajrCompletedDates) {
            currentStreak++
            cal.add(Calendar.DAY_OF_MONTH, -1)
            while (fmt.format(cal.time) in fajrCompletedDates) {
                currentStreak++
                cal.add(Calendar.DAY_OF_MONTH, -1)
            }
        } else {
            cal.add(Calendar.DAY_OF_MONTH, -1)
            while (fmt.format(cal.time) in fajrCompletedDates) {
                currentStreak++
                cal.add(Calendar.DAY_OF_MONTH, -1)
            }
        }

        val sortedDates = fajrCompletedDates.sorted()
        var longestStreak = 0
        var run = 0
        var prevMillis: Long? = null
        for (dateStr in sortedDates) {
            val d = fmt.parse(dateStr)?.time ?: continue
            if (prevMillis != null && (d - prevMillis) <= 90_000_000L && (d - prevMillis) >= 70_000_000L) {
                run++
            } else {
                run = 1
            }
            if (run > longestStreak) longestStreak = run
            prevMillis = d
        }
        longestStreak = maxOf(longestStreak, currentStreak)

        // Weekly counts (last 7 days oldest -> today)
        val logsByDate = completedLogs.groupBy { it.dateKey }
        val weeklyCounts = (6 downTo 0).map { offset ->
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -offset) }
            val key = fmt.format(c.time)
            val label = dayShortFmt.format(c.time)
            val count = (logsByDate[key]?.size ?: 0).coerceAtMost(5)
            label to count
        }

        // Monthly rates (30 days oldest -> today)
        val monthlyRates = (29 downTo 0).map { offset ->
            val c = Calendar.getInstance().apply { add(Calendar.DAY_OF_MONTH, -offset) }
            val key = fmt.format(c.time)
            ((logsByDate[key]?.size ?: 0).coerceAtMost(5)) / 5f
        }

        val badges = listOf(
            AchievementBadge("b1", "Dawn Seeker", "ভোরের অভিযাত্রী", "طالب الفجر", "Complete your first Fajr prayer", 1, fajrCompletedDates.isNotEmpty()),
            AchievementBadge("b7", "7-Day Steadfast", "৭ দিনের অবিচলতা", "ثبات ٧ أيام", "7-day Fajr streak", 7, longestStreak >= 7),
            AchievementBadge("b30", "30-Day Guardian", "৩০ দিনের প্রহরী", "حارس ٣٠ يوماً", "30-day Fajr streak", 30, longestStreak >= 30),
            AchievementBadge("b90", "Man of Fajar", "ম্যান অব ফজর", "رجل الفجر", "90-day Fajr mastery", 90, longestStreak >= 90)
        )

        return PrayerStatisticsSummary(
            totalCompleted = totalCompleted,
            totalRecorded = totalRecorded,
            completionPercentage = completionPercentage,
            fajrConsistencyPercentage = fajrConsistency,
            currentFajrStreak = currentStreak,
            longestFajrStreak = longestStreak,
            weeklyCounts = weeklyCounts,
            monthlyCompletionRates = monthlyRates,
            badges = badges
        )
    }

    suspend fun exportBackupJson(): String {
        val prefs = prefsManager.getPreferencesOnce()
        val alarms = alarmDao.getAllAlarmsOnce()
        val logs = logDao.getAllLogsOnce()
        val checkIns = fajrDao.getAllCheckInsOnce()

        val root = JSONObject()
        root.put("app", "MAN OF FAJAR")
        root.put("exportedAt", System.currentTimeMillis())
        root.put("themeStyle", prefs.themeStyle.name)
        root.put("themeMode", prefs.themeMode.name)
        root.put("language", prefs.language.name)
        root.put("calculationMethod", prefs.calculationMethod.name)
        root.put("asrMethod", prefs.asrMethod.name)
        root.put("activeChallengeDays", prefs.activeChallengeDays)

        val alarmsArr = JSONArray()
        alarms.forEach { a ->
            alarmsArr.put(JSONObject().apply {
                put("prayerId", a.prayerId)
                put("isPrayerAlarm", a.isPrayerAlarm)
                put("label", a.label)
                put("enabled", a.enabled)
                put("useAutoPrayerTime", a.useAutoPrayerTime)
                put("customHour", a.customHour)
                put("customMinute", a.customMinute)
                put("soundSource", a.soundSource)
                put("volumePercent", a.volumePercent)
                put("vibrationEnabled", a.vibrationEnabled)
                put("reminderMinutesBefore", a.reminderMinutesBefore)
                put("repeatDaily", a.repeatDaily)
                put("snoozeMinutes", a.snoozeMinutes)
                put("requestCode", a.requestCode)
            })
        }
        root.put("alarms", alarmsArr)

        val logsArr = JSONArray()
        logs.forEach { l ->
            logsArr.put(JSONObject().apply {
                put("id", l.id)
                put("dateKey", l.dateKey)
                put("prayerId", l.prayerId)
                put("status", l.status)
                put("recordedAtMillis", l.recordedAtMillis)
            })
        }
        root.put("logs", logsArr)

        val checkInsArr = JSONArray()
        checkIns.forEach { c ->
            checkInsArr.put(JSONObject().apply {
                put("dateKey", c.dateKey)
                put("completed", c.completed)
                put("checkedInAtMillis", c.checkedInAtMillis)
            })
        }
        root.put("fajrCheckIns", checkInsArr)

        return root.toString(2)
    }

    suspend fun restoreFromBackupJson(jsonString: String): Result<Int> = runCatching {
        val root = JSONObject(jsonString)
        var restoredRecords = 0

        val alarmsArr = root.optJSONArray("alarms")
        if (alarmsArr != null) {
            for (i in 0 until alarmsArr.length()) {
                val obj = alarmsArr.getJSONObject(i)
                alarmDao.upsertAlarm(
                    PrayerAlarmConfigEntity(
                        prayerId = obj.getString("prayerId"),
                        isPrayerAlarm = obj.optBoolean("isPrayerAlarm", true),
                        label = obj.optString("label", "Prayer"),
                        enabled = obj.optBoolean("enabled", true),
                        useAutoPrayerTime = obj.optBoolean("useAutoPrayerTime", true),
                        customHour = obj.optInt("customHour", 5),
                        customMinute = obj.optInt("customMinute", 0),
                        soundSource = obj.optString("soundSource", AlarmSoundSource.UPLOADED_ADHAN.name),
                        volumePercent = obj.optInt("volumePercent", 90),
                        vibrationEnabled = obj.optBoolean("vibrationEnabled", true),
                        reminderMinutesBefore = obj.optInt("reminderMinutesBefore", 10),
                        repeatDaily = obj.optBoolean("repeatDaily", true),
                        snoozeMinutes = obj.optInt("snoozeMinutes", 10),
                        requestCode = obj.optInt("requestCode", 1001 + i)
                    )
                )
                restoredRecords++
            }
        }

        val logsArr = root.optJSONArray("logs")
        if (logsArr != null) {
            for (i in 0 until logsArr.length()) {
                val obj = logsArr.getJSONObject(i)
                logDao.upsertLog(
                    PrayerLogEntity(
                        id = obj.getString("id"),
                        dateKey = obj.getString("dateKey"),
                        prayerId = obj.getString("prayerId"),
                        status = obj.getString("status"),
                        recordedAtMillis = obj.optLong("recordedAtMillis", System.currentTimeMillis())
                    )
                )
                restoredRecords++
            }
        }

        val checkInsArr = root.optJSONArray("fajrCheckIns")
        if (checkInsArr != null) {
            for (i in 0 until checkInsArr.length()) {
                val obj = checkInsArr.getJSONObject(i)
                fajrDao.upsertCheckIn(
                    FajrCheckInEntity(
                        dateKey = obj.getString("dateKey"),
                        completed = obj.optBoolean("completed", true),
                        checkedInAtMillis = obj.optLong("checkedInAtMillis", System.currentTimeMillis())
                    )
                )
                restoredRecords++
            }
        }
        restoredRecords
    }
}
