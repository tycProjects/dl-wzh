package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.AlarmSoundSource

@Entity(tableName = "prayer_alarms")
data class PrayerAlarmConfigEntity(
    @PrimaryKey val prayerId: String,
    val isPrayerAlarm: Boolean,
    val label: String,
    val enabled: Boolean = true,
    val useAutoPrayerTime: Boolean = true,
    val customHour: Int = 5,
    val customMinute: Int = 0,
    val soundSource: String = AlarmSoundSource.UPLOADED_ADHAN.name,
    val volumePercent: Int = 90,
    val vibrationEnabled: Boolean = true,
    val reminderMinutesBefore: Int = 10,
    val repeatDaily: Boolean = true,
    val snoozeMinutes: Int = 10,
    val requestCode: Int
)

@Entity(tableName = "prayer_logs")
data class PrayerLogEntity(
    @PrimaryKey val id: String,
    val dateKey: String,
    val prayerId: String,
    val status: String,
    val recordedAtMillis: Long
)

@Entity(tableName = "fajr_checkins")
data class FajrCheckInEntity(
    @PrimaryKey val dateKey: String,
    val completed: Boolean,
    val checkedInAtMillis: Long
)

@Entity(tableName = "notification_history")
data class NotificationHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val category: String,
    val timestampMillis: Long,
    val isRead: Boolean = false
)

@Entity(tableName = "cached_prayer_days")
data class CachedPrayerDayEntity(
    @PrimaryKey val dateKey: String,
    val fajrMillis: Long,
    val sunriseMillis: Long,
    val dhuhrMillis: Long,
    val asrMillis: Long,
    val maghribMillis: Long,
    val ishaMillis: Long,
    val locationName: String,
    val methodName: String
)
