package com.example.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.domain.repository.GitHubProjectRepository
import com.example.domain.repository.PendingChangesRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class GitHubPushWorker
@AssistedInject
constructor(
  @Assisted appContext: Context,
  @Assisted params: WorkerParameters,
  private val gitHubProjectRepository: GitHubProjectRepository,
  private val pendingChangesRepository: PendingChangesRepository,
) : CoroutineWorker(appContext, params) {

  companion object {
    const val KEY_ACCOUNT_LOGIN = "account_login"
    const val KEY_OWNER = "owner"
    const val KEY_REPO = "repo"
    const val KEY_BRANCH = "branch"
    const val KEY_COMMIT_MESSAGE = "commit_message"

    const val KEY_PROGRESS_COMPLETED = "progress_completed"
    const val KEY_PROGRESS_TOTAL = "progress_total"
    const val KEY_PROGRESS_TEXT = "progress_text"

    const val KEY_RESULT_COMMIT_SHA = "result_commit_sha"
    const val KEY_RESULT_COMMIT_URL = "result_commit_url"
    const val KEY_ERROR_MESSAGE = "error_message"

    fun buildInputData(
      accountLogin: String,
      owner: String,
      repo: String,
      branch: String,
      commitMessage: String,
    ): Data =
      workDataOf(
        KEY_ACCOUNT_LOGIN to accountLogin,
        KEY_OWNER to owner,
        KEY_REPO to repo,
        KEY_BRANCH to branch,
        KEY_COMMIT_MESSAGE to commitMessage,
      )
  }

  override suspend fun doWork(): Result {
    val accountLogin = inputData.getString(KEY_ACCOUNT_LOGIN) ?: return Result.failure()
    val owner = inputData.getString(KEY_OWNER) ?: return Result.failure()
    val repo = inputData.getString(KEY_REPO) ?: return Result.failure()
    val branch = inputData.getString(KEY_BRANCH) ?: return Result.failure()
    val commitMessage =
      inputData.getString(KEY_COMMIT_MESSAGE) ?: "Update repository via ZipExplorer"

    val repoFullName = "$owner/$repo"
    val changes =
      pendingChangesRepository.getChangesForRepoBranch(accountLogin, repoFullName, branch)
    if (changes.isEmpty()) {
      return Result.failure(workDataOf(KEY_ERROR_MESSAGE to "No pending changes found."))
    }

    val pushResult =
      gitHubProjectRepository.pushPendingChanges(
        accountLogin = accountLogin,
        owner = owner,
        repo = repo,
        branch = branch,
        commitMessage = commitMessage,
        changes = changes,
        onProgress = { completed, total, text ->
          setProgressAsync(
            workDataOf(
              KEY_PROGRESS_COMPLETED to completed,
              KEY_PROGRESS_TOTAL to total,
              KEY_PROGRESS_TEXT to text,
            )
          )
        },
      )

    return pushResult.fold(
      onSuccess = { pushed ->
        pendingChangesRepository.clearSyncedChanges(accountLogin, repoFullName, branch)
        Result.success(
          workDataOf(
            KEY_RESULT_COMMIT_SHA to pushed.commitSha,
            KEY_RESULT_COMMIT_URL to pushed.commitUrl,
          )
        )
      },
      onFailure = { err ->
        Result.failure(
          workDataOf(KEY_ERROR_MESSAGE to (err.message ?: "Failed to push changes to GitHub."))
        )
      },
    )
  }
}
