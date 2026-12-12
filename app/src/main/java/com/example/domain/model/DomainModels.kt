package com.example.domain.model

data class GitHubUser(
  val id: Long,
  val login: String,
  val name: String?,
  val avatarUrl: String,
  val htmlUrl: String,
  val email: String? = null,
)

data class AuthSession(
  val accessToken: String,
  val tokenType: String,
  val scope: String,
  val expiresAtMs: Long,
  val user: GitHubUser,
)

data class GitHubRepository(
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
)

data class GitHubBranch(
  val name: String,
  val commitSha: String,
  val isProtected: Boolean = false,
)

data class GitHubCommitInfo(
  val sha: String,
  val message: String,
  val authorName: String,
  val committedAt: String,
  val htmlUrl: String,
)

enum class ChangeStatus {
  UNCHANGED,
  ADDED,
  MODIFIED,
  DELETED,
}

sealed interface RepoTreeNode {
  val path: String
  val name: String
  val depth: Int
  val changeStatus: ChangeStatus

  data class FolderNode(
    override val path: String,
    override val name: String,
    override val depth: Int,
    override val changeStatus: ChangeStatus = ChangeStatus.UNCHANGED,
    val children: List<RepoTreeNode> = emptyList(),
    val fileCount: Int = 0,
  ) : RepoTreeNode

  data class FileNode(
    override val path: String,
    override val name: String,
    override val depth: Int,
    override val changeStatus: ChangeStatus = ChangeStatus.UNCHANGED,
    val sizeBytes: Long = 0L,
    val remoteSha: String? = null,
    val localStagingPath: String? = null,
    val isTextFile: Boolean = false,
  ) : RepoTreeNode
}

data class PendingChange(
  val id: Long = 0L,
  val accountLogin: String,
  val repoFullName: String,
  val branch: String,
  val filePath: String,
  val changeType: ChangeStatus,
  val originalSha: String? = null,
  val localStagingPath: String? = null,
  val sizeBytes: Long = 0L,
  val updatedAtMs: Long = System.currentTimeMillis(),
)

data class ZipArchiveSelection(
  val id: String,
  val uriString: String,
  val fileName: String,
  val sizeBytes: Long,
  val entries: List<ExtractedZipFile>,
)

data class ExtractedZipFile(
  val relativePath: String,
  val name: String,
  val sizeBytes: Long,
  val stagingPath: String,
  val isTextFile: Boolean,
)

data class PushResult(
  val commitSha: String,
  val commitUrl: String,
  val branch: String,
  val updatedCount: Int,
  val deletedCount: Int,
)

sealed class AppError(open val userMessage: String, open val causeThrowable: Throwable? = null) {
  data class NetworkUnavailable(
    override val userMessage: String = "Network unavailable. Check your internet connection and retry.",
    override val causeThrowable: Throwable? = null,
  ) : AppError(userMessage, causeThrowable)

  data class RateLimited(
    val resetEpochSeconds: Long?,
    override val userMessage: String = "GitHub API rate limit reached. Please wait and retry.",
  ) : AppError(userMessage)

  data class Unauthorized(
    override val userMessage: String = "GitHub session expired or unauthorized. Please sign in again."
  ) : AppError(userMessage)

  data class InsufficientPermissions(
    override val userMessage: String = "Your GitHub account lacks permission for this repository action."
  ) : AppError(userMessage)

  data class RepositoryConflict(
    override val userMessage: String = "A repository with this name already exists on your GitHub account."
  ) : AppError(userMessage)

  data class InvalidRepositoryName(override val userMessage: String) : AppError(userMessage)

  data class InvalidZipArchive(override val userMessage: String) : AppError(userMessage)

  data class PathTraversalBlocked(val offendingPath: String) :
    AppError("Blocked unsafe ZIP entry path: $offendingPath")

  data class DecompressionLimitExceeded(override val userMessage: String) : AppError(userMessage)

  data class FileTooLarge(override val userMessage: String) : AppError(userMessage)

  data class PushConflict(
    val expectedSha: String,
    val remoteSha: String,
    override val userMessage: String =
      "Remote branch updated since you loaded it. Refresh the project to reconcile changes before pushing.",
  ) : AppError(userMessage)

  data class BackendError(override val userMessage: String) : AppError(userMessage)

  data class GitHubApiFailure(
    val statusCode: Int,
    override val userMessage: String,
  ) : AppError(userMessage)

  data class UnknownError(
    override val userMessage: String,
    override val causeThrowable: Throwable? = null,
  ) : AppError(userMessage, causeThrowable)
}

sealed interface UiResult<out T> {
  data object Loading : UiResult<Nothing>

  data class Success<T>(val data: T) : UiResult<T>

  data class Error(val error: AppError) : UiResult<Nothing>
}
