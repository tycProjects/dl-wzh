package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ConversationEntity::class,
        ChatMessageEntity::class,
        GeneratedImageEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class IqEditDatabase : RoomDatabase() {
    abstract fun iqEditDao(): IqEditDao

    companion object {
        @Volatile
        private var INSTANCE: IqEditDatabase? = null

        fun getInstance(context: Context): IqEditDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    IqEditDatabase::class.java,
                    "iq_edit_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
