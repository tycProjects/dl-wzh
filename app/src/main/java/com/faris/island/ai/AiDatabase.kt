package com.faris.island.ai

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * SQLite database for AI data: chat history (chat_messages), the topic digest (chat_topics) and the
 * encrypted memory (ai_memories). App settings stay in DataStore. The file is private to the app.
 */
class AiDatabase private constructor(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE chat_messages (" +
                "id INTEGER PRIMARY KEY, " +
                "role TEXT NOT NULL, " +
                "text TEXT NOT NULL, " +
                "attachments TEXT NOT NULL DEFAULT '[]', " +
                "created_at INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE chat_topics (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "line TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE ai_memories (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "value TEXT NOT NULL, " +
                "created_at INTEGER NOT NULL)"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Version 1 is the first schema. Later versions add their changes here and never drop user data.
    }

    companion object {
        private const val DB_NAME = "android_island.db"
        private const val DB_VERSION = 1

        @Volatile private var instance: AiDatabase? = null

        fun get(context: Context): AiDatabase {
            instance?.let { return it }
            synchronized(this) {
                instance?.let { return it }
                val created = AiDatabase(context)
                instance = created
                // One-time moves from the older files. A failed move leaves the source in place.
                runCatching { AiMemoryStore.migrateLegacy(context.applicationContext) }
                runCatching { ChatStore.migrateLegacyFiles(context.applicationContext) }
                return created
            }
        }
    }
}
