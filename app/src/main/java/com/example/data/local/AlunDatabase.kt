package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [SongEntity::class, PlaylistEntity::class, PlaylistSongCrossRef::class],
  version = 4,
  exportSchema = false,
)
abstract class AlunDatabase : RoomDatabase() {
  abstract fun musicDao(): MusicDao

  companion object {
    @Volatile private var INSTANCE: AlunDatabase? = null

    val MIGRATION_2_3 =
      object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE songs ADD COLUMN lastPlayedAt INTEGER NOT NULL DEFAULT 0")
        }
      }

    val MIGRATION_3_4 =
      object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
          db.execSQL("ALTER TABLE songs ADD COLUMN isUserCreated INTEGER NOT NULL DEFAULT 0")
          db.execSQL(
            """
            UPDATE songs
            SET isUserCreated = 1
            WHERE spotifyId IS NULL
              AND (audioUri IS NULL OR (audioUri NOT LIKE 'http://%' AND audioUri NOT LIKE 'https://%'))
            """.trimIndent()
          )
        }
      }

    fun getInstance(context: Context): AlunDatabase {
      return INSTANCE
        ?: synchronized(this) {
          val instance =
            Room.databaseBuilder(
                context.applicationContext,
                AlunDatabase::class.java,
                "alun_music.db",
              )
              .addMigrations(MIGRATION_2_3, MIGRATION_3_4)
              .fallbackToDestructiveMigration(true)
              .build()
          INSTANCE = instance
          instance
        }
    }
  }
}
