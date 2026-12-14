package com.saveme.app
import android.content.Context
import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "files", indices = [Index("hash"), Index("createdAt")])
data class SavedFile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String, val mime: String, val size: Long, val path: String,
    val source: String, val category: String, val hash: String,
    val createdAt: Long = System.currentTimeMillis(),
    val favorite: Boolean = false, val trashed: Boolean = false,
    val note: String = "", val folder: String = ""
)
@Dao interface FileDao {
    @Query("SELECT * FROM files ORDER BY createdAt DESC") fun all(): Flow<List<SavedFile>>
    @Query("SELECT COUNT(*) FROM files WHERE name = :n") suspend fun countName(n: String): Int
    @Insert suspend fun insert(f: SavedFile)
    @Update suspend fun update(f: SavedFile)
    @Delete suspend fun delete(f: SavedFile)
}
private val upgrade = object : androidx.room.migration.Migration(1, 2) {
    override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE files ADD COLUMN note TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE files ADD COLUMN folder TEXT NOT NULL DEFAULT ''")
    }
}
@Database(entities = [SavedFile::class], version = 2, exportSchema = false)
abstract class Db : RoomDatabase() {
    abstract fun files(): FileDao
    companion object {
        @Volatile private var i: Db? = null
        fun get(c: Context) = i ?: synchronized(this) {
            i ?: Room.databaseBuilder(c.applicationContext, Db::class.java, "saveme.db").addMigrations(upgrade).build().also { i = it }
        }
    }
}
