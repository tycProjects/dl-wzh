package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(
  tableName = "cached_projects",
  primaryKeys = ["accountLogin", "fullName"],
)
data class CachedProjectEntity(
  val accountLogin: String,
  val id: Long,
  val name: String,
  val fullName: String,
  val description: String?,
  val isPrivate: Boolean,
  val defaultBranch: String,
  val updatedAt: String,
  val htmlUrl: String,
  val ownerLogin: String,
  val sizeKb: Long,
  val lastAccessedAtMs: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "pending_changes",
  indices =
    [
      Index(
        value = ["accountLogin", "repoFullName", "branch", "filePath"],
        unique = true,
      )
    ],
)
data class PendingChangeEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val accountLogin: String,
  val repoFullName: String,
  val branch: String,
  val filePath: String,
  val changeType: String,
  val originalSha: String? = null,
  val localStagingPath: String? = null,
  val sizeBytes: Long = 0L,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

@Entity(tableName = "repo_branch_snapshots")
data class RepoBranchSnapshotEntity(
  @PrimaryKey val key: String, // "$accountLogin|$repoFullName|$branch"
  val accountLogin: String,
  val repoFullName: String,
  val branch: String,
  val baseCommitSha: String,
  val capturedAtMs: Long = System.currentTimeMillis(),
)

@Dao
interface ProjectDao {
  @Query("SELECT * FROM cached_projects WHERE accountLogin = :accountLogin ORDER BY lastAccessedAtMs DESC, updatedAt DESC")
  fun observeProjects(accountLogin: String): Flow<List<CachedProjectEntity>>

  @Query("SELECT * FROM cached_projects WHERE accountLogin = :accountLogin ORDER BY lastAccessedAtMs DESC LIMIT :limit")
  fun observeRecentProjects(accountLogin: String, limit: Int): Flow<List<CachedProjectEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertProjects(projects: List<CachedProjectEntity>)

  @Query("UPDATE cached_projects SET lastAccessedAtMs = :timestamp WHERE accountLogin = :accountLogin AND fullName = :fullName")
  suspend fun touchProject(accountLogin: String, fullName: String, timestamp: Long = System.currentTimeMillis())

  @Query("DELETE FROM cached_projects WHERE accountLogin = :accountLogin")
  suspend fun clearForAccount(accountLogin: String)
}

@Dao
interface PendingChangeDao {
  @Query(
    "SELECT * FROM pending_changes WHERE accountLogin = :accountLogin AND repoFullName = :repoFullName AND branch = :branch ORDER BY filePath ASC"
  )
  fun observeChangesForRepoBranch(
    accountLogin: String,
    repoFullName: String,
    branch: String,
  ): Flow<List<PendingChangeEntity>>

  @Query("SELECT * FROM pending_changes WHERE accountLogin = :accountLogin ORDER BY updatedAtMs DESC")
  fun observeAllChangesForAccount(accountLogin: String): Flow<List<PendingChangeEntity>>

  @Query(
    "SELECT * FROM pending_changes WHERE accountLogin = :accountLogin AND repoFullName = :repoFullName AND branch = :branch"
  )
  suspend fun getChangesForRepoBranch(
    accountLogin: String,
    repoFullName: String,
    branch: String,
  ): List<PendingChangeEntity>

  @Query("SELECT COUNT(*) FROM pending_changes WHERE accountLogin = :accountLogin")
  fun observePendingCount(accountLogin: String): Flow<Int>

  @Query("SELECT COUNT(*) FROM pending_changes WHERE accountLogin = :accountLogin")
  suspend fun getPendingCount(accountLogin: String): Int

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertChange(entity: PendingChangeEntity): Long

  @Query(
    "DELETE FROM pending_changes WHERE accountLogin = :accountLogin AND repoFullName = :repoFullName AND branch = :branch AND filePath = :filePath"
  )
  suspend fun deleteChange(accountLogin: String, repoFullName: String, branch: String, filePath: String)

  @Query(
    "DELETE FROM pending_changes WHERE accountLogin = :accountLogin AND repoFullName = :repoFullName AND branch = :branch"
  )
  suspend fun clearRepoBranch(accountLogin: String, repoFullName: String, branch: String)

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBranchSnapshot(snapshot: RepoBranchSnapshotEntity)

  @Query("SELECT * FROM repo_branch_snapshots WHERE `key` = :key LIMIT 1")
  suspend fun getBranchSnapshot(key: String): RepoBranchSnapshotEntity?
}

@Database(
  entities = [CachedProjectEntity::class, PendingChangeEntity::class, RepoBranchSnapshotEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class ZipExplorerDatabase : RoomDatabase() {
  abstract fun projectDao(): ProjectDao

  abstract fun pendingChangeDao(): PendingChangeDao
}
