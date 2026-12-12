package com.example.data.repository

import com.example.core.config.AppConfig
import okio.ByteString.Companion.decodeBase64
import com.example.data.local.CachedProjectEntity
import com.example.data.local.PendingChangeDao
import com.example.data.local.ProjectDao
import com.example.data.local.RepoBranchSnapshotEntity
import com.example.data.remote.AppErrorException
import com.example.data.remote.CreateRepoRequestDto
import com.example.data.remote.CreateTreeItemDto
import com.example.data.remote.CreateTreeRequestDto
import com.example.data.remote.GitBlobRequestDto
import com.example.data.remote.GitCommitRequestDto
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubErrorMapper
import com.example.data.remote.PutContentRequestDto
import com.example.data.remote.UpdateRefRequestDto
import com.example.data.zip.ZipProcessor
import com.example.domain.model.AppError
import com.example.domain.model.ChangeStatus
import com.example.domain.model.GitHubBranch
import com.example.domain.model.GitHubCommitInfo
import com.example.domain.model.GitHubRepository
import com.example.domain.model.PendingChange
import com.example.domain.model.PushResult
import com.example.domain.repository.GitHubProjectRepository
import com.example.domain.usecase.TreeBuilder
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import retrofit2.HttpException

@Singleton
class GitHubProjectRepositoryImpl
@Inject
constructor(
  private val gitHubApi: GitHubApiService,
  private val projectDao: ProjectDao,
  private val pendingChangeDao: PendingChangeDao,
) : GitHubProjectRepository {

  companion object {
    private const val MAX_GITHUB_BLOB_BYTES = 50L * 1024L * 1024L
  }

  override fun observeCachedProjects(accountLogin: String): Flow<List<GitHubRepository>> =
    projectDao.observeProjects(accountLogin).map { list -> list.map { it.toDomain() } }

  override fun observeRecentProjects(
    accountLogin: String,
    limit: Int,
  ): Flow<List<GitHubRepository>> =
    projectDao.observeRecentProjects(accountLogin, limit).map { list -> list.map { it.toDomain() } }

  override suspend fun refreshRepositories(accountLogin: String): Result<List<GitHubRepository>> =
    withContext(Dispatchers.IO) {
      runCatching {
          val dtos = gitHubApi.listUserRepositories()
          val entities =
            dtos.map { dto ->
              CachedProjectEntity(
                accountLogin = accountLogin,
                id = dto.id,
                name = dto.name,
                fullName = dto.fullName,
                description = dto.description,
                isPrivate = dto.isPrivate,
                defaultBranch = dto.defaultBranch,
                updatedAt = dto.updatedAt,
                htmlUrl = dto.htmlUrl,
                ownerLogin = dto.owner.login,
                sizeKb = dto.size,
              )
            }
          projectDao.upsertProjects(entities)
          entities.map { it.toDomain() }
        }
        .recoverCatching { throw AppErrorException(GitHubErrorMapper.map(it)) }
    }

  override suspend fun markProjectAccessed(accountLogin: String, fullName: String) {
    projectDao.touchProject(accountLogin, fullName)
  }

  override suspend fun createRepository(
    name: String,
    description: String?,
    isPrivate: Boolean,
    autoInit: Boolean,
  ): Result<GitHubRepository> =
    withContext(Dispatchers.IO) {
      val nameValidationError = AppConfig.validateRepositoryName(name)
      if (nameValidationError != null) {
        return@withContext Result.failure(
          AppErrorException(AppError.InvalidRepositoryName(nameValidationError))
        )
      }

      runCatching {
          val dto =
            gitHubApi.createRepository(
              CreateRepoRequestDto(
                name = name.trim(),
                description = description?.trim()?.takeIf { it.isNotEmpty() },
                isPrivate = isPrivate,
                autoInit = autoInit,
              )
            )
          val entity =
            CachedProjectEntity(
              accountLogin = dto.owner.login,
              id = dto.id,
              name = dto.name,
              fullName = dto.fullName,
              description = dto.description,
              isPrivate = dto.isPrivate,
              defaultBranch = dto.defaultBranch,
              updatedAt = dto.updatedAt,
              htmlUrl = dto.htmlUrl,
              ownerLogin = dto.owner.login,
              sizeKb = dto.size,
            )
          projectDao.upsertProjects(listOf(entity))
          entity.toDomain()
        }
        .recoverCatching { throw AppErrorException(GitHubErrorMapper.map(it)) }
    }

  override suspend fun uploadFilesToRepository(
    owner: String,
    repo: String,
    branch: String,
    files: List<Pair<String, File>>,
    commitMessage: String,
    onProgress: (completed: Int, total: Int, currentFile: String) -> Unit,
  ): Result<PushResult> =
    withContext(Dispatchers.IO) {
      runCatching {
          if (files.isEmpty()) {
            val ref = gitHubApi.getBranchRef(owner, repo, branch)
            return@runCatching PushResult(
              commitSha = ref.refObject.sha,
              commitUrl = "https://github.com/$owner/$repo/commit/${ref.refObject.sha}",
              branch = branch,
              updatedCount = 0,
              deletedCount = 0,
            )
          }

          files.forEach { (path, file) ->
            if (!file.exists()) {
              throw AppErrorException(
                AppError.InvalidZipArchive("Extracted file missing from staging: $path")
              )
            }
            if (file.length() > MAX_GITHUB_BLOB_BYTES) {
              throw AppErrorException(
                AppError.FileTooLarge(
                  "File '$path' exceeds GitHub API safe blob upload limit (50 MB)."
                )
              )
            }
          }

          // Ensure branch head exists (handle uninitialized empty repo gracefully)
          var remainingFiles = files
          var headSha: String =
            try {
              gitHubApi.getBranchRef(owner, repo, branch).refObject.sha
            } catch (ex: HttpException) {
              if (ex.code() == 404 || ex.code() == 409) {
                val first = files.first()
                val firstB64 = okio.ByteString.of(*first.second.readBytes()).base64()
                val putRes =
                  gitHubApi.putFileContent(
                    owner = owner,
                    repo = repo,
                    path = first.first,
                    request =
                      PutContentRequestDto(
                        message = "Initialize repository with ${first.first}",
                        content = firstB64,
                        branch = branch,
                      ),
                  )
                remainingFiles = files.drop(1)
                onProgress(1, files.size, first.first)
                putRes.commit?.sha ?: gitHubApi.getBranchRef(owner, repo, branch).refObject.sha
              } else {
                throw ex
              }
            }

          if (remainingFiles.isEmpty()) {
            return@runCatching PushResult(
              commitSha = headSha,
              commitUrl = "https://github.com/$owner/$repo/commit/$headSha",
              branch = branch,
              updatedCount = files.size,
              deletedCount = 0,
            )
          }

          val treeItems = mutableListOf<CreateTreeItemDto>()
          val baseOffset = files.size - remainingFiles.size
          files.forEachIndexed { idx, (relativePath, file) ->
            if (idx < baseOffset) {
              // First file already committed during empty-repo bootstrap; re-read its blob or include base_tree
              val b64 = okio.ByteString.of(*file.readBytes()).base64()
              val blob = gitHubApi.createBlob(owner, repo, GitBlobRequestDto(b64, "base64"))
              treeItems.add(
                CreateTreeItemDto(path = relativePath, mode = "100644", type = "blob", sha = blob.sha)
              )
            } else {
              onProgress(idx, files.size, relativePath)
              val b64 = okio.ByteString.of(*file.readBytes()).base64()
              val blob = gitHubApi.createBlob(owner, repo, GitBlobRequestDto(b64, "base64"))
              treeItems.add(
                CreateTreeItemDto(path = relativePath, mode = "100644", type = "blob", sha = blob.sha)
              )
              onProgress(idx + 1, files.size, relativePath)
            }
          }

          val createdTree =
            gitHubApi.createTree(
              owner = owner,
              repo = repo,
              request = CreateTreeRequestDto(baseTree = null, tree = treeItems),
            )

          val createdCommit =
            gitHubApi.createCommit(
              owner = owner,
              repo = repo,
              request =
                GitCommitRequestDto(
                  message = commitMessage,
                  tree = createdTree.sha,
                  parents = listOf(headSha),
                ),
            )

          gitHubApi.updateBranchRef(
            owner = owner,
            repo = repo,
            branch = branch,
            request = UpdateRefRequestDto(sha = createdCommit.sha, force = false),
          )

          PushResult(
            commitSha = createdCommit.sha,
            commitUrl =
              createdCommit.htmlUrl.ifBlank {
                "https://github.com/$owner/$repo/commit/${createdCommit.sha}"
              },
            branch = branch,
            updatedCount = files.size,
            deletedCount = 0,
          )
        }
        .recoverCatching { throw AppErrorException(GitHubErrorMapper.map(it)) }
    }

  override suspend fun fetchBranches(owner: String, repo: String): Result<List<GitHubBranch>> =
    withContext(Dispatchers.IO) {
      runCatching {
          gitHubApi.listBranches(owner, repo).map {
            GitHubBranch(name = it.name, commitSha = it.commit.sha, isProtected = it.isProtected)
          }
        }
        .recoverCatching { throw AppErrorException(GitHubErrorMapper.map(it)) }
    }

  override suspend fun fetchBranchTreeAndLatestCommit(
    accountLogin: String,
    owner: String,
    repo: String,
    branch: String,
  ): Result<Pair<GitHubCommitInfo, List<TreeBuilder.RawTreeEntry>>> =
    withContext(Dispatchers.IO) {
      runCatching {
          val ref = gitHubApi.getBranchRef(owner, repo, branch)
          val headSha = ref.refObject.sha
          val commitDetail = gitHubApi.getCommit(owner, repo, headSha)
          val treeSha = commitDetail.commit.tree?.sha ?: headSha
          val treeResponse = gitHubApi.getGitTree(owner, repo, treeSha, recursive = 1)

          val snapshotKey = "$accountLogin|$owner/$repo|$branch"
          pendingChangeDao.upsertBranchSnapshot(
            RepoBranchSnapshotEntity(
              key = snapshotKey,
              accountLogin = accountLogin,
              repoFullName = "$owner/$repo",
              branch = branch,
              baseCommitSha = headSha,
            )
          )

          val commitInfo =
            GitHubCommitInfo(
              sha = commitDetail.sha,
              message = commitDetail.commit.message,
              authorName = commitDetail.commit.author?.name ?: owner,
              committedAt = commitDetail.commit.author?.date ?: "",
              htmlUrl =
                commitDetail.htmlUrl.ifBlank {
                  "https://github.com/$owner/$repo/commit/${commitDetail.sha}"
                },
            )

          val entries =
            treeResponse.tree
              .filter { it.type == "blob" && !it.sha.isNullOrBlank() }
              .map { item ->
                TreeBuilder.RawTreeEntry(
                  path = item.path,
                  sizeBytes = item.size ?: 0L,
                  remoteSha = item.sha,
                  changeStatus = ChangeStatus.UNCHANGED,
                  isTextFile = ZipProcessor.isTextExtension(item.path),
                )
              }

          commitInfo to entries
        }
        .recoverCatching { throw AppErrorException(GitHubErrorMapper.map(it)) }
    }

  override suspend fun fetchFileContentBytes(
    owner: String,
    repo: String,
    blobSha: String,
  ): Result<ByteArray> =
    withContext(Dispatchers.IO) {
      runCatching {
          val blob = gitHubApi.getBlob(owner, repo, blobSha)
          val cleaned = blob.content.replace("\n", "").replace("\r", "")
          cleaned.decodeBase64()?.toByteArray() ?: ByteArray(0)
        }
        .recoverCatching { throw AppErrorException(GitHubErrorMapper.map(it)) }
    }

  override suspend fun pushPendingChanges(
    accountLogin: String,
    owner: String,
    repo: String,
    branch: String,
    commitMessage: String,
    changes: List<PendingChange>,
    onProgress: (completed: Int, total: Int, statusText: String) -> Unit,
  ): Result<PushResult> =
    withContext(Dispatchers.IO) {
      runCatching {
          if (changes.isEmpty()) {
            throw AppErrorException(AppError.UnknownError("No pending changes to push."))
          }

          onProgress(0, changes.size + 3, "Checking remote branch state...")
          val repoFullName = "$owner/$repo"
          val snapshotKey = "$accountLogin|$repoFullName|$branch"
          val expectedBaseSha = pendingChangeDao.getBranchSnapshot(snapshotKey)?.baseCommitSha

          val remoteRef = gitHubApi.getBranchRef(owner, repo, branch)
          val remoteHeadSha = remoteRef.refObject.sha

          if (expectedBaseSha != null && expectedBaseSha != remoteHeadSha) {
            throw AppErrorException(
              AppError.PushConflict(expectedSha = expectedBaseSha, remoteSha = remoteHeadSha)
            )
          }

          val headCommit = gitHubApi.getCommit(owner, repo, remoteHeadSha)
          val remoteTreeSha = headCommit.commit.tree?.sha ?: remoteHeadSha
          val remoteTree = gitHubApi.getGitTree(owner, repo, remoteTreeSha, recursive = 1)

          val deletedPaths =
            changes.filter { it.changeType == ChangeStatus.DELETED }.map { it.filePath }.toSet()
          val upserts = changes.filter { it.changeType != ChangeStatus.DELETED }
          val upsertedPaths = upserts.map { it.filePath }.toSet()

          val finalTreeItems =
            remoteTree.tree
              .filter {
                it.type == "blob" &&
                  !it.sha.isNullOrBlank() &&
                  it.path !in deletedPaths &&
                  it.path !in upsertedPaths
              }
              .map {
                CreateTreeItemDto(path = it.path, mode = it.mode, type = "blob", sha = it.sha)
              }
              .toMutableList()

          upserts.forEachIndexed { idx, change ->
            onProgress(idx + 1, changes.size + 3, "Uploading ${change.filePath}...")
            val stagingPath =
              change.localStagingPath
                ?: throw AppErrorException(
                  AppError.UnknownError("Local staged content missing for ${change.filePath}")
                )
            val file = File(stagingPath)
            if (!file.exists()) {
              throw AppErrorException(
                AppError.UnknownError("Staged file no longer exists on disk: ${change.filePath}")
              )
            }
            if (file.length() > MAX_GITHUB_BLOB_BYTES) {
              throw AppErrorException(
                AppError.FileTooLarge("${change.filePath} exceeds 50 MB upload limit.")
              )
            }
            val b64 = okio.ByteString.of(*file.readBytes()).base64()
            val blobRes = gitHubApi.createBlob(owner, repo, GitBlobRequestDto(b64, "base64"))
            finalTreeItems.add(
              CreateTreeItemDto(
                path = change.filePath,
                mode = "100644",
                type = "blob",
                sha = blobRes.sha,
              )
            )
          }

          onProgress(changes.size + 1, changes.size + 3, "Building Git tree...")
          val newTree =
            gitHubApi.createTree(
              owner = owner,
              repo = repo,
              request = CreateTreeRequestDto(baseTree = null, tree = finalTreeItems),
            )

          onProgress(changes.size + 2, changes.size + 3, "Creating commit...")
          val newCommit =
            gitHubApi.createCommit(
              owner = owner,
              repo = repo,
              request =
                GitCommitRequestDto(
                  message = commitMessage.ifBlank { "Update repository via ZipExplorer" },
                  tree = newTree.sha,
                  parents = listOf(remoteHeadSha),
                ),
            )

          onProgress(changes.size + 3, changes.size + 3, "Updating branch reference...")
          gitHubApi.updateBranchRef(
            owner = owner,
            repo = repo,
            branch = branch,
            request = UpdateRefRequestDto(sha = newCommit.sha, force = false),
          )

          pendingChangeDao.upsertBranchSnapshot(
            RepoBranchSnapshotEntity(
              key = snapshotKey,
              accountLogin = accountLogin,
              repoFullName = repoFullName,
              branch = branch,
              baseCommitSha = newCommit.sha,
            )
          )

          PushResult(
            commitSha = newCommit.sha,
            commitUrl =
              newCommit.htmlUrl.ifBlank {
                "https://github.com/$owner/$repo/commit/${newCommit.sha}"
              },
            branch = branch,
            updatedCount = upserts.size,
            deletedCount = deletedPaths.size,
          )
        }
        .recoverCatching { throw AppErrorException(GitHubErrorMapper.map(it)) }
    }

  private fun CachedProjectEntity.toDomain(): GitHubRepository =
    GitHubRepository(
      id = id,
      name = name,
      fullName = fullName,
      description = description,
      isPrivate = isPrivate,
      defaultBranch = defaultBranch,
      updatedAt = updatedAt,
      htmlUrl = htmlUrl,
      ownerLogin = ownerLogin,
      sizeKb = sizeKb,
    )
}
