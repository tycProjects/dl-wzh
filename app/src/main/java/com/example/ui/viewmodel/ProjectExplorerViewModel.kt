package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.security.TokenStorage
import com.example.data.remote.GitHubErrorMapper
import com.example.data.zip.ZipProcessor
import com.example.domain.model.AppError
import com.example.domain.model.ChangeStatus
import com.example.domain.model.GitHubBranch
import com.example.domain.model.GitHubCommitInfo
import com.example.domain.model.PendingChange
import com.example.domain.model.PushResult
import com.example.domain.model.RepoTreeNode
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.GitHubProjectRepository
import com.example.domain.repository.PendingChangesRepository
import com.example.domain.usecase.TreeBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PushPhase {
  data object Idle : PushPhase

  data object Confirming : PushPhase

  data class Pushing(val completed: Int, val total: Int, val statusText: String) : PushPhase

  data class Success(val result: PushResult) : PushPhase

  data class Failure(val errorMessage: String, val isConflict: Boolean) : PushPhase
}

data class ActiveFileContentState(
  val fileNode: RepoTreeNode.FileNode,
  val isLoading: Boolean = false,
  val textContent: String? = null,
  val rawBytes: ByteArray? = null,
  val isEditable: Boolean = false,
  val errorMessage: String? = null,
)

data class ProjectExplorerUiState(
  val owner: String = "",
  val repoName: String = "",
  val branches: List<GitHubBranch> = emptyList(),
  val selectedBranch: String = "main",
  val latestCommit: GitHubCommitInfo? = null,
  val remoteEntries: List<TreeBuilder.RawTreeEntry> = emptyList(),
  val pendingChanges: List<PendingChange> = emptyList(),
  val treeNodes: List<RepoTreeNode> = emptyList(),
  val expandedFolders: Set<String> = emptySet(),
  val isLoadingTree: Boolean = false,
  val errorMessage: String? = null,
  val activeFile: ActiveFileContentState? = null,
  val pushPhase: PushPhase = PushPhase.Idle,
  val commitMessage: String = "Update files via ZipExplorer",
) {
  val repoFullName: String
    get() = "$owner/$repoName"
}

@HiltViewModel
class ProjectExplorerViewModel
@Inject
constructor(
  @ApplicationContext private val context: Context,
  private val authRepository: AuthRepository,
  private val gitHubRepository: GitHubProjectRepository,
  private val pendingChangesRepository: PendingChangesRepository,
  private val tokenStorage: TokenStorage,
) : ViewModel() {

  private val _uiState = MutableStateFlow(ProjectExplorerUiState())
  val uiState: StateFlow<ProjectExplorerUiState> = _uiState.asStateFlow()

  private var loadedKey: String? = null

  fun loadProject(owner: String, repoName: String, defaultBranch: String) {
    val key = "$owner/$repoName"
    if (loadedKey == key && _uiState.value.branches.isNotEmpty()) return
    loadedKey = key

    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      val account = session.user.login
      gitHubRepository.markProjectAccessed(account, key)

      val savedBranch = tokenStorage.getLastSelectedBranch(key) ?: defaultBranch
      _uiState.update {
        it.copy(
          owner = owner,
          repoName = repoName,
          selectedBranch = savedBranch,
          isLoadingTree = true,
          errorMessage = null,
        )
      }

      observePendingChangesForBranch(account, key, savedBranch)

      gitHubRepository.fetchBranches(owner, repoName).fold(
        onSuccess = { branches ->
          val resolvedBranch =
            branches.firstOrNull { it.name == savedBranch }?.name
              ?: branches.firstOrNull { it.name == defaultBranch }?.name
              ?: branches.firstOrNull()?.name
              ?: defaultBranch
          _uiState.update { it.copy(branches = branches, selectedBranch = resolvedBranch) }
          loadBranchTree(account, owner, repoName, resolvedBranch)
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(isLoadingTree = false, errorMessage = GitHubErrorMapper.map(err).userMessage)
          }
        },
      )
    }
  }

  private fun observePendingChangesForBranch(account: String, repoFullName: String, branch: String) {
    viewModelScope.launch {
      pendingChangesRepository.observeRepoBranchChanges(account, repoFullName, branch).collectLatest {
        changes ->
        _uiState.update { current ->
          if (current.repoFullName != repoFullName || current.selectedBranch != branch) {
            current
          } else {
            val merged = TreeBuilder.mergeRemoteWithPendingChanges(current.remoteEntries, changes)
            current.copy(pendingChanges = changes, treeNodes = merged)
          }
        }
      }
    }
  }

  fun selectBranch(branch: String) {
    val state = _uiState.value
    if (branch == state.selectedBranch) return
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      tokenStorage.saveLastSelectedBranch(state.repoFullName, branch)
      _uiState.update { it.copy(selectedBranch = branch, isLoadingTree = true, errorMessage = null) }
      observePendingChangesForBranch(session.user.login, state.repoFullName, branch)
      loadBranchTree(session.user.login, state.owner, state.repoName, branch)
    }
  }

  fun refreshTree() {
    val state = _uiState.value
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      _uiState.update { it.copy(isLoadingTree = true, errorMessage = null) }
      loadBranchTree(session.user.login, state.owner, state.repoName, state.selectedBranch)
    }
  }

  private suspend fun loadBranchTree(
    accountLogin: String,
    owner: String,
    repoName: String,
    branch: String,
  ) {
    gitHubRepository.fetchBranchTreeAndLatestCommit(accountLogin, owner, repoName, branch).fold(
      onSuccess = { (commitInfo, entries) ->
        val pending =
          pendingChangesRepository.getChangesForRepoBranch(accountLogin, "$owner/$repoName", branch)
        val merged = TreeBuilder.mergeRemoteWithPendingChanges(entries, pending)
        val topFolders = merged.filterIsInstance<RepoTreeNode.FolderNode>().map { it.path }.toSet()
        _uiState.update {
          it.copy(
            latestCommit = commitInfo,
            remoteEntries = entries,
            pendingChanges = pending,
            treeNodes = merged,
            expandedFolders = it.expandedFolders + topFolders,
            isLoadingTree = false,
            errorMessage = null,
          )
        }
      },
      onFailure = { err ->
        _uiState.update {
          it.copy(isLoadingTree = false, errorMessage = GitHubErrorMapper.map(err).userMessage)
        }
      },
    )
  }

  fun toggleFolder(folderPath: String) {
    _uiState.update { current ->
      val next =
        if (folderPath in current.expandedFolders) current.expandedFolders - folderPath
        else current.expandedFolders + folderPath
      current.copy(expandedFolders = next)
    }
  }

  fun openFile(fileNode: RepoTreeNode.FileNode) {
    val state = _uiState.value
    _uiState.update {
      it.copy(
        activeFile =
          ActiveFileContentState(
            fileNode = fileNode,
            isLoading = true,
            isEditable = fileNode.isTextFile,
          )
      )
    }

    viewModelScope.launch {
      val localPath = fileNode.localStagingPath
      if (localPath != null && File(localPath).exists()) {
        val bytes = File(localPath).readBytes()
        val isText = fileNode.isTextFile && bytes.size <= 1_000_000
        _uiState.update {
          it.copy(
            activeFile =
              ActiveFileContentState(
                fileNode = fileNode,
                isLoading = false,
                textContent = if (isText) bytes.toString(Charsets.UTF_8) else null,
                rawBytes = bytes,
                isEditable = isText,
              )
          )
        }
        return@launch
      }

      val sha = fileNode.remoteSha
      if (sha.isNullOrBlank()) {
        _uiState.update {
          it.copy(
            activeFile =
              ActiveFileContentState(
                fileNode = fileNode,
                isLoading = false,
                errorMessage = "Remote file reference unavailable.",
              )
          )
        }
        return@launch
      }

      gitHubRepository.fetchFileContentBytes(state.owner, state.repoName, sha).fold(
        onSuccess = { bytes ->
          val isText =
            (fileNode.isTextFile || ZipProcessor.isLikelyTextFile(null, fileNode.path)) &&
              bytes.size <= 1_000_000 &&
              bytes.none { b -> b == 0.toByte() }
          _uiState.update {
            it.copy(
              activeFile =
                ActiveFileContentState(
                  fileNode = fileNode,
                  isLoading = false,
                  textContent = if (isText) bytes.toString(Charsets.UTF_8) else null,
                  rawBytes = bytes,
                  isEditable = isText,
                )
            )
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              activeFile =
                ActiveFileContentState(
                  fileNode = fileNode,
                  isLoading = false,
                  errorMessage = GitHubErrorMapper.map(err).userMessage,
                )
            )
          }
        },
      )
    }
  }

  fun closeActiveFile() {
    _uiState.update { it.copy(activeFile = null) }
  }

  fun saveEditedFile(newText: String) {
    val active = _uiState.value.activeFile ?: return
    val state = _uiState.value
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      pendingChangesRepository.stageModifiedTextFile(
        accountLogin = session.user.login,
        repoFullName = state.repoFullName,
        branch = state.selectedBranch,
        relativePath = active.fileNode.path,
        originalSha = active.fileNode.remoteSha,
        newText = newText,
      )
      _uiState.update {
        it.copy(
          activeFile =
            active.copy(
              textContent = newText,
              rawBytes = newText.toByteArray(Charsets.UTF_8),
            )
        )
      }
    }
  }

  fun createNewTextFile(relativePath: String, content: String) {
    val normalized =
      runCatching { ZipProcessor.validateAndNormalizeZipPath(relativePath.trim()) }.getOrElse {
        _uiState.update { s -> s.copy(errorMessage = "Invalid file path: $relativePath") }
        return
      }
    if (normalized.isEmpty()) {
      _uiState.update { it.copy(errorMessage = "Please enter a valid file path.") }
      return
    }
    val state = _uiState.value
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      pendingChangesRepository.stageAddedFile(
        accountLogin = session.user.login,
        repoFullName = state.repoFullName,
        branch = state.selectedBranch,
        relativePath = normalized,
        bytes = content.toByteArray(Charsets.UTF_8),
      )
    }
  }

  fun importFileFromDevice(uri: Uri, targetDirectory: String = "") {
    val state = _uiState.value
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      runCatching {
          var name = "uploaded_file"
          context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
              val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
              if (idx >= 0) name = cursor.getString(idx) ?: name
            }
          }
          val bytes =
            context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
              ?: error("Unable to read selected file.")
          if (bytes.size > 50 * 1024 * 1024) {
            error("File exceeds 50 MB GitHub upload limit.")
          }
          val prefix = targetDirectory.trim('/').let { if (it.isEmpty()) "" else "$it/" }
          val path = ZipProcessor.validateAndNormalizeZipPath("$prefix$name")
          pendingChangesRepository.stageAddedFile(
            accountLogin = session.user.login,
            repoFullName = state.repoFullName,
            branch = state.selectedBranch,
            relativePath = path,
            bytes = bytes,
          )
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Failed to import file.") }
        }
    }
  }

  fun exportActiveFileToUri(destinationUri: Uri) {
    val bytes = _uiState.value.activeFile?.rawBytes ?: return
    viewModelScope.launch {
      runCatching {
          context.contentResolver.openOutputStream(destinationUri)?.use { out -> out.write(bytes) }
            ?: error("Unable to write to destination.")
        }
        .onFailure { err ->
          _uiState.update { it.copy(errorMessage = err.message ?: "Failed to download file.") }
        }
    }
  }

  fun stageDeleteFile(file: RepoTreeNode.FileNode) {
    val state = _uiState.value
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      pendingChangesRepository.stageDeletedFile(
        accountLogin = session.user.login,
        repoFullName = state.repoFullName,
        branch = state.selectedBranch,
        relativePath = file.path,
        originalSha = file.remoteSha,
      )
    }
  }

  fun stageDeleteFolder(folder: RepoTreeNode.FolderNode) {
    val state = _uiState.value
    val files = TreeBuilder.collectAllFilePathsUnderFolder(state.treeNodes, folder.path)
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      pendingChangesRepository.stageDeletedFolder(
        accountLogin = session.user.login,
        repoFullName = state.repoFullName,
        branch = state.selectedBranch,
        filesInFolder = files,
      )
    }
  }

  fun undoChange(filePath: String) {
    val state = _uiState.value
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      pendingChangesRepository.undoChange(
        accountLogin = session.user.login,
        repoFullName = state.repoFullName,
        branch = state.selectedBranch,
        filePath = filePath,
      )
    }
  }

  fun discardAllPendingChanges() {
    val state = _uiState.value
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      pendingChangesRepository.clearSyncedChanges(
        accountLogin = session.user.login,
        repoFullName = state.repoFullName,
        branch = state.selectedBranch,
      )
    }
  }

  fun updateCommitMessage(msg: String) {
    _uiState.update { it.copy(commitMessage = msg) }
  }

  fun openPushConfirmation() {
    _uiState.update { it.copy(pushPhase = PushPhase.Confirming) }
  }

  fun dismissPushFlow() {
    _uiState.update { it.copy(pushPhase = PushPhase.Idle) }
  }

  fun executePush() {
    val state = _uiState.value
    if (state.pendingChanges.isEmpty()) return
    viewModelScope.launch {
      val session = authRepository.getCurrentSession() ?: return@launch
      _uiState.update {
        it.copy(pushPhase = PushPhase.Pushing(0, state.pendingChanges.size + 3, "Preparing push..."))
      }

      val res =
        gitHubRepository.pushPendingChanges(
          accountLogin = session.user.login,
          owner = state.owner,
          repo = state.repoName,
          branch = state.selectedBranch,
          commitMessage = state.commitMessage,
          changes = state.pendingChanges,
          onProgress = { completed, total, text ->
            _uiState.update { it.copy(pushPhase = PushPhase.Pushing(completed, total, text)) }
          },
        )

      res.fold(
        onSuccess = { pushResult ->
          pendingChangesRepository.clearSyncedChanges(
            accountLogin = session.user.login,
            repoFullName = state.repoFullName,
            branch = state.selectedBranch,
          )
          _uiState.update { it.copy(pushPhase = PushPhase.Success(pushResult)) }
          loadBranchTree(session.user.login, state.owner, state.repoName, state.selectedBranch)
        },
        onFailure = { err ->
          val mapped = GitHubErrorMapper.map(err)
          _uiState.update {
            it.copy(
              pushPhase =
                PushPhase.Failure(
                  errorMessage = mapped.userMessage,
                  isConflict = mapped is AppError.PushConflict,
                )
            )
          }
        },
      )
    }
  }
}
