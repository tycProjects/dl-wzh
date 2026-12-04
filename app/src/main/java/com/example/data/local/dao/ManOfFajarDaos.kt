package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.local.entity.CachedPrayerDayEntity
import com.example.data.local.entity.FajrCheckInEntity
import com.example.data.local.entity.NotificationHistoryEntity
import com.example.data.local.entity.PrayerAlarmConfigEntity
import com.example.data.local.entity.PrayerLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PrayerAlarmDao {
    @Query("SELECT * FROM prayer_alarms ORDER BY isPrayerAlarm DESC, requestCode ASC")
    fun observeAllAlarms(): Flow<List<PrayerAlarmConfigEntity>>

    @Query("SELECT * FROM prayer_alarms ORDER BY isPrayerAlarm DESC, requestCode ASC")
    suspend fun getAllAlarmsOnce(): List<PrayerAlarmConfigEntity>

    @Query("SELECT * FROM prayer_alarms WHERE prayerId = :prayerId LIMIT 1")
    suspend fun getAlarmById(prayerId: String): PrayerAlarmConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAlarm(alarm: PrayerAlarmConfigEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(alarms: List<PrayerAlarmConfigEntity>)

    @Update
    suspend fun updateAlarm(alarm: PrayerAlarmConfigEntity)

    @Query("DELETE FROM prayer_alarms WHERE prayerId = :prayerId AND isPrayerAlarm = 0")
    suspend fun deleteCustomAlarm(prayerId: String)
}

@Dao
interface PrayerLogDao {
    @Query("SELECT * FROM prayer_logs WHERE dateKey = :dateKey")
    fun observeLogsForDate(dateKey: String): Flow<List<PrayerLogEntity>>

    @Query("SELECT * FROM prayer_logs ORDER BY dateKey DESC")
    fun observeAllLogs(): Flow<List<PrayerLogEntity>>

    @Query("SELECT * FROM prayer_logs ORDER BY dateKey DESC")
    suspend fun getAllLogsOnce(): List<PrayerLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLog(log: PrayerLogEntity)
}

@Dao
interface FajrCheckInDao {
    @Query("SELECT * FROM fajr_checkins ORDER BY dateKey DESC")
    fun observeAllCheckIns(): Flow<List<FajrCheckInEntity>>

    @Query("SELECT * FROM fajr_checkins ORDER BY dateKey DESC")
    suspend fun getAllCheckInsOnce(): List<FajrCheckInEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCheckIn(checkIn: FajrCheckInEntity)
}

@Dao
interface NotificationHistoryDao {
    @Query("SELECT * FROM notification_history ORDER BY timestampMillis DESC LIMIT 100")
    fun observeHistory(): Flow<List<NotificationHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(item: NotificationHistoryEntity)

    @Query("UPDATE notification_history SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM notification_history")
    suspend fun clearHistory()
}

@Dao
interface CachedPrayerDayDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDay(day: CachedPrayerDayEntity)

    @Query("SELECT * FROM cached_prayer_days WHERE dateKey = :dateKey LIMIT 1")
    suspend fun getDay(dateKey: String): CachedPrayerDayEntity?
}
