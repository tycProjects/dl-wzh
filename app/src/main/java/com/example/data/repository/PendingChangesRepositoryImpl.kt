package com.example.data.repository

import android.content.Context
import com.example.data.local.PendingChangeDao
import com.example.data.local.PendingChangeEntity
import com.example.domain.model.ChangeStatus
import com.example.domain.model.PendingChange
import com.example.domain.model.RepoTreeNode
import com.example.domain.repository.PendingChangesRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

@Singleton
class PendingChangesRepositoryImpl
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val pendingChangeDao: PendingChangeDao,
) : PendingChangesRepository {

  override fun observeRepoBranchChanges(
    accountLogin: String,
    repoFullName: String,
    branch: String,
  ): Flow<List<PendingChange>> =
    pendingChangeDao.observeChangesForRepoBranch(accountLogin, repoFullName, branch).map { list ->
      list.map { it.toDomain() }
    }

  override fun observeAccountChanges(accountLogin: String): Flow<List<PendingChange>> =
    pendingChangeDao.observeAllChangesForAccount(accountLogin).map { list ->
      list.map { it.toDomain() }
    }

  override fun observePendingCount(accountLogin: String): Flow<Int> =
    pendingChangeDao.observePendingCount(accountLogin)

  override suspend fun getPendingCount(accountLogin: String): Int =
    pendingChangeDao.getPendingCount(accountLogin)

  override suspend fun getChangesForRepoBranch(
    accountLogin: String,
    repoFullName: String,
    branch: String,
  ): List<PendingChange> =
    pendingChangeDao.getChangesForRepoBranch(accountLogin, repoFullName, branch).map { it.toDomain() }

  override suspend fun stageAddedFile(
    accountLogin: String,
    repoFullName: String,
    branch: String,
    relativePath: String,
    bytes: ByteArray,
  ) =
    withContext(Dispatchers.IO) {
      val stagingFile = createStagingFile(accountLogin, repoFullName)
      stagingFile.writeBytes(bytes)
      pendingChangeDao.upsertChange(
        PendingChangeEntity(
          accountLogin = accountLogin,
          repoFullName = repoFullName,
          branch = branch,
          filePath = relativePath,
          changeType = ChangeStatus.ADDED.name,
          originalSha = null,
          localStagingPath = stagingFile.absolutePath,
          sizeBytes = bytes.size.toLong(),
          updatedAtMs = System.currentTimeMillis(),
        )
      )
      Unit
    }

  override suspend fun stageModifiedTextFile(
    accountLogin: String,
    repoFullName: String,
    branch: String,
    relativePath: String,
    originalSha: String?,
    newText: String,
  ) =
    withContext(Dispatchers.IO) {
      val existing =
        pendingChangeDao
          .getChangesForRepoBranch(accountLogin, repoFullName, branch)
          .firstOrNull { it.filePath == relativePath }

      val stagingFile =
        existing?.localStagingPath?.let { File(it) } ?: createStagingFile(accountLogin, repoFullName)
      stagingFile.parentFile?.mkdirs()
      val bytes = newText.toByteArray(Charsets.UTF_8)
      stagingFile.writeBytes(bytes)

      val status =
        if (existing?.changeType == ChangeStatus.ADDED.name || originalSha == null) {
          ChangeStatus.ADDED.name
        } else {
          ChangeStatus.MODIFIED.name
        }

      pendingChangeDao.upsertChange(
        PendingChangeEntity(
          id = existing?.id ?: 0L,
          accountLogin = accountLogin,
          repoFullName = repoFullName,
          branch = branch,
          filePath = relativePath,
          changeType = status,
          originalSha = originalSha ?: existing?.originalSha,
          localStagingPath = stagingFile.absolutePath,
          sizeBytes = bytes.size.toLong(),
          updatedAtMs = System.currentTimeMillis(),
        )
      )
      Unit
    }

  override suspend fun stageDeletedFile(
    accountLogin: String,
    repoFullName: String,
    branch: String,
    relativePath: String,
    originalSha: String?,
  ) =
    withContext(Dispatchers.IO) {
      val existing =
        pendingChangeDao
          .getChangesForRepoBranch(accountLogin, repoFullName, branch)
          .firstOrNull { it.filePath == relativePath }

      if (existing?.changeType == ChangeStatus.ADDED.name && originalSha == null) {
        // File was only added locally and not on remote: undo the addition cleanly
        existing.localStagingPath?.let { File(it).delete() }
        pendingChangeDao.deleteChange(accountLogin, repoFullName, branch, relativePath)
        return@withContext
      }

      existing?.localStagingPath?.let { File(it).delete() }
      pendingChangeDao.upsertChange(
        PendingChangeEntity(
          id = existing?.id ?: 0L,
          accountLogin = accountLogin,
          repoFullName = repoFullName,
          branch = branch,
          filePath = relativePath,
          changeType = ChangeStatus.DELETED.name,
          originalSha = originalSha ?: existing?.originalSha,
          localStagingPath = null,
          sizeBytes = existing?.sizeBytes ?: 0L,
          updatedAtMs = System.currentTimeMillis(),
        )
      )
      Unit
    }

  override suspend fun stageDeletedFolder(
    accountLogin: String,
    repoFullName: String,
    branch: String,
    filesInFolder: List<RepoTreeNode.FileNode>,
  ) {
    for (fileNode in filesInFolder) {
      stageDeletedFile(
        accountLogin = accountLogin,
        repoFullName = repoFullName,
        branch = branch,
        relativePath = fileNode.path,
        originalSha = fileNode.remoteSha,
      )
    }
  }

  override suspend fun undoChange(
    accountLogin: String,
    repoFullName: String,
    branch: String,
    filePath: String,
  ) =
    withContext(Dispatchers.IO) {
      val existing =
        pendingChangeDao
          .getChangesForRepoBranch(accountLogin, repoFullName, branch)
          .firstOrNull { it.filePath == filePath }
      existing?.localStagingPath?.let { File(it).delete() }
      pendingChangeDao.deleteChange(accountLogin, repoFullName, branch, filePath)
    }

  override suspend fun clearSyncedChanges(
    accountLogin: String,
    repoFullName: String,
    branch: String,
  ) =
    withContext(Dispatchers.IO) {
      val existing = pendingChangeDao.getChangesForRepoBranch(accountLogin, repoFullName, branch)
      existing.forEach { entity -> entity.localStagingPath?.let { File(it).delete() } }
      pendingChangeDao.clearRepoBranch(accountLogin, repoFullName, branch)
    }

  private fun createStagingFile(accountLogin: String, repoFullName: String): File {
    val safeAccount = accountLogin.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val safeRepo = repoFullName.replace("/", "__").replace(Regex("[^A-Za-z0-9._-]"), "_")
    val dir = File(context.filesDir, "pending_staging/$safeAccount/$safeRepo").apply { mkdirs() }
    return File(dir, "${UUID.randomUUID()}.bin")
  }

  private fun PendingChangeEntity.toDomain(): PendingChange =
    PendingChange(
      id = id,
      accountLogin = accountLogin,
      repoFullName = repoFullName,
      branch = branch,
      filePath = filePath,
      changeType = ChangeStatus.valueOf(changeType),
      originalSha = originalSha,
      localStagingPath = localStagingPath,
      sizeBytes = sizeBytes,
      updatedAtMs = updatedAtMs,
    )
}
