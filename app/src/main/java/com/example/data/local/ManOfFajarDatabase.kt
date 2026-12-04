package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.local.dao.CachedPrayerDayDao
import com.example.data.local.dao.FajrCheckInDao
import com.example.data.local.dao.NotificationHistoryDao
import com.example.data.local.dao.PrayerAlarmDao
import com.example.data.local.dao.PrayerLogDao
import com.example.data.local.entity.CachedPrayerDayEntity
import com.example.data.local.entity.FajrCheckInEntity
import com.example.data.local.entity.NotificationHistoryEntity
import com.example.data.local.entity.PrayerAlarmConfigEntity
import com.example.data.local.entity.PrayerLogEntity

@Database(
    entities = [
        PrayerAlarmConfigEntity::class,
        PrayerLogEntity::class,
        FajrCheckInEntity::class,
        NotificationHistoryEntity::class,
        CachedPrayerDayEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class ManOfFajarDatabase : RoomDatabase() {
    abstract fun prayerAlarmDao(): PrayerAlarmDao
    abstract fun prayerLogDao(): PrayerLogDao
    abstract fun fajrCheckInDao(): FajrCheckInDao
    abstract fun notificationHistoryDao(): NotificationHistoryDao
    abstract fun cachedPrayerDayDao(): CachedPrayerDayDao

    companion object {
        @Volatile
        private var INSTANCE: ManOfFajarDatabase? = null

        fun getInstance(context: Context): ManOfFajarDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ManOfFajarDatabase::class.java,
                    "man_of_fajar.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
