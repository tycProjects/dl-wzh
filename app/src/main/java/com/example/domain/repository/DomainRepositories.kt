package com.example.domain.repository

import android.net.Uri
import com.example.domain.model.AuthSession
import com.example.domain.model.GitHubBranch
import com.example.domain.model.GitHubCommitInfo
import com.example.domain.model.GitHubRepository
import com.example.domain.model.PendingChange
import com.example.domain.model.PushResult
import com.example.domain.model.RepoTreeNode
import com.example.domain.model.ZipArchiveSelection
import com.example.domain.usecase.TreeBuilder
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
  val sessionFlow: Flow<AuthSession?>

  suspend fun getCurrentSession(): AuthSession?

  suspend fun validateActiveSession(): Result<AuthSession?>

  suspend fun prepareOAuthAuthorizeUrl(): Result<Uri>

  suspend fun handleOAuthCallback(callbackUri: Uri): Result<AuthSession>

  suspend fun signOut(): Result<Unit>

  suspend fun prepareAccountSwitch(): Result<Uri>
}

interface GitHubProjectRepository {
  fun observeCachedProjects(accountLogin: String): Flow<List<GitHubRepository>>

  fun observeRecentProjects(accountLogin: String, limit: Int = 5): Flow<List<GitHubRepository>>

  suspend fun refreshRepositories(accountLogin: String): Result<List<GitHubRepository>>

  suspend fun markProjectAccessed(accountLogin: String, fullName: String)

  suspend fun createRepository(
    name: String,
    description: String?,
    isPrivate: Boolean,
    autoInit: Boolean = true,
  ): Result<GitHubRepository>

  suspend fun uploadFilesToRepository(
    owner: String,
    repo: String,
    branch: String,
    files: List<Pair<String, java.io.File>>,
    commitMessage: String,
    onProgress: (completed: Int, total: Int, currentFile: String) -> Unit = { _, _, _ -> },
  ): Result<PushResult>

  suspend fun fetchBranches(owner: String, repo: String): Result<List<GitHubBranch>>

  suspend fun fetchBranchTreeAndLatestCommit(
    accountLogin: String,
    owner: String,
    repo: String,
    branch: String,
  ): Result<Pair<GitHubCommitInfo, List<TreeBuilder.RawTreeEntry>>>

  suspend fun fetchFileContentBytes(owner: String, repo: String, blobSha: String): Result<ByteArray>

  suspend fun pushPendingChanges(
    accountLogin: String,
    owner: String,
    repo: String,
    branch: String,
    commitMessage: String,
    changes: List<PendingChange>,
    onProgress: (completed: Int, total: Int, statusText: String) -> Unit = { _, _, _ -> },
  ): Result<PushResult>
}

interface PendingChangesRepository {
  fun observeRepoBranchChanges(
    accountLogin: String,
    repoFullName: String,
    branch: String,
  ): Flow<List<PendingChange>>

  fun observeAccountChanges(accountLogin: String): Flow<List<PendingChange>>

  fun observePendingCount(accountLogin: String): Flow<Int>

  suspend fun getPendingCount(accountLogin: String): Int

  suspend fun getChangesForRepoBranch(
    accountLogin: String,
    repoFullName: String,
    branch: String,
  ): List<PendingChange>

  suspend fun stageAddedFile(
    accountLogin: String,
    repoFullName: String,
    branch: String,
    relativePath: String,
    bytes: ByteArray,
  )

  suspend fun stageModifiedTextFile(
    accountLogin: String,
    repoFullName: String,
    branch: String,
    relativePath: String,
    originalSha: String?,
    newText: String,
  )

  suspend fun stageDeletedFile(
    accountLogin: String,
    repoFullName: String,
    branch: String,
    relativePath: String,
    originalSha: String?,
  )

  suspend fun stageDeletedFolder(
    accountLogin: String,
    repoFullName: String,
    branch: String,
    filesInFolder: List<RepoTreeNode.FileNode>,
  )

  suspend fun undoChange(
    accountLogin: String,
    repoFullName: String,
    branch: String,
    filePath: String,
  )

  suspend fun clearSyncedChanges(
    accountLogin: String,
    repoFullName: String,
    branch: String,
  )
}
