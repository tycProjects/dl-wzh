package com.mayaai.assistant.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [ConversationEntity::class, MessageEntity::class, MemoryFactEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class MayaDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun memoryFactDao(): MemoryFactDao

    companion object {
        fun create(context: Context): MayaDatabase =
            Room.databaseBuilder(context.applicationContext, MayaDatabase::class.java, "maya_ai.db").build()
    }
}
