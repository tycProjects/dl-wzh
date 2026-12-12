package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.config.AppConfig
import com.example.data.remote.GitHubErrorMapper
import com.example.data.zip.ZipProcessor
import com.example.domain.model.ExtractedZipFile
import com.example.domain.model.GitHubRepository
import com.example.domain.model.PushResult
import com.example.domain.model.RepoTreeNode
import com.example.domain.model.ZipArchiveSelection
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.GitHubProjectRepository
import com.example.domain.usecase.TreeBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CreateRepoPhase {
  data object Editing : CreateRepoPhase

  data object CreatingRepository : CreateRepoPhase

  data class UploadingFiles(
    val completed: Int,
    val total: Int,
    val currentFile: String,
    val createdRepo: GitHubRepository,
  ) : CreateRepoPhase

  data class PartialFailure(
    val createdRepo: GitHubRepository,
    val errorMessage: String,
  ) : CreateRepoPhase

  data class Success(
    val repository: GitHubRepository,
    val pushResult: PushResult,
  ) : CreateRepoPhase

  data class Failure(val errorMessage: String) : CreateRepoPhase
}

data class CreateRepoUiState(
  val repoName: String = "",
  val repoNameError: String? = null,
  val description: String = "",
  val isPrivate: Boolean = false,
  val selectedZips: List<ZipArchiveSelection> = emptyList(),
  val deletedPaths: Set<String> = emptySet(),
  val expandedFolders: Set<String> = emptySet(),
  val previewTree: List<RepoTreeNode> = emptyList(),
  val isInspectingZip: Boolean = false,
  val zipError: String? = null,
  val phase: CreateRepoPhase = CreateRepoPhase.Editing,
  val inspectingFileText: Pair<String, String>? = null,
)

@HiltViewModel
class CreateRepositoryViewModel
@Inject
constructor(
  private val zipProcessor: ZipProcessor,
  private val authRepository: AuthRepository,
  private val gitHubRepository: GitHubProjectRepository,
) : ViewModel() {

  private val _uiState = MutableStateFlow(CreateRepoUiState())
  val uiState: StateFlow<CreateRepoUiState> = _uiState.asStateFlow()

  fun updateRepoName(name: String) {
    val err = if (name.isEmpty()) null else AppConfig.validateRepositoryName(name)
    _uiState.update { it.copy(repoName = name, repoNameError = err) }
  }

  fun updateDescription(desc: String) {
    _uiState.update { it.copy(description = desc) }
  }

  fun updateVisibility(isPrivate: Boolean) {
    _uiState.update { it.copy(isPrivate = isPrivate) }
  }

  fun addZipUris(uris: List<Uri>) {
    if (uris.isEmpty()) return
    viewModelScope.launch {
      _uiState.update { it.copy(isInspectingZip = true, zipError = null) }
      val newSelections = mutableListOf<ZipArchiveSelection>()
      var errorMsg: String? = null

      for (uri in uris) {
        runCatching { zipProcessor.inspectAndStageZipUri(uri) }
          .onSuccess { selection -> newSelections.add(selection) }
          .onFailure { err -> errorMsg = GitHubErrorMapper.map(err).userMessage }
      }

      _uiState.update { current ->
        val combined = current.selectedZips + newSelections
        val allFiles = mergeActiveFiles(combined, current.deletedPaths)
        val tree = TreeBuilder.fromExtractedFiles(allFiles, current.deletedPaths)
        val defaultExpanded = collectTopFolderPaths(tree)
        current.copy(
          selectedZips = combined,
          previewTree = tree,
          expandedFolders = current.expandedFolders + defaultExpanded,
          isInspectingZip = false,
          zipError = errorMsg,
        )
      }
    }
  }

  fun removeZipSelection(selectionId: String) {
    val target = _uiState.value.selectedZips.firstOrNull { it.id == selectionId } ?: return
    zipProcessor.cleanupStagingFolder(target)
    _uiState.update { current ->
      val remaining = current.selectedZips.filterNot { it.id == selectionId }
      val remainingPaths = remaining.flatMap { s -> s.entries.map { it.relativePath } }.toSet()
      val filteredDeletes = current.deletedPaths.intersect(remainingPaths)
      val allFiles = mergeActiveFiles(remaining, filteredDeletes)
      val tree = TreeBuilder.fromExtractedFiles(allFiles, filteredDeletes)
      current.copy(
        selectedZips = remaining,
        deletedPaths = filteredDeletes,
        previewTree = tree,
      )
    }
  }

  fun markFileDeleted(path: String) {
    _uiState.update { current ->
      val updatedDeletes = current.deletedPaths + path
      val allFiles = mergeActiveFiles(current.selectedZips, updatedDeletes)
      val tree = TreeBuilder.fromExtractedFiles(allFiles, updatedDeletes)
      current.copy(deletedPaths = updatedDeletes, previewTree = tree)
    }
  }

  fun markFolderDeleted(folder: RepoTreeNode.FolderNode) {
    val files = TreeBuilder.collectAllFilePathsUnderFolder(_uiState.value.previewTree, folder.path)
    _uiState.update { current ->
      val updatedDeletes = current.deletedPaths + files.map { it.path }
      val allFiles = mergeActiveFiles(current.selectedZips, updatedDeletes)
      val tree = TreeBuilder.fromExtractedFiles(allFiles, updatedDeletes)
      current.copy(deletedPaths = updatedDeletes, previewTree = tree)
    }
  }

  fun undoDelete(path: String) {
    _uiState.update { current ->
      val updatedDeletes = current.deletedPaths - path
      val allFiles = mergeActiveFiles(current.selectedZips, updatedDeletes)
      val tree = TreeBuilder.fromExtractedFiles(allFiles, updatedDeletes)
      current.copy(deletedPaths = updatedDeletes, previewTree = tree)
    }
  }

  fun toggleFolder(folderPath: String) {
    _uiState.update { current ->
      val next =
        if (folderPath in current.expandedFolders) current.expandedFolders - folderPath
        else current.expandedFolders + folderPath
      current.copy(expandedFolders = next)
    }
  }

  fun openPreviewFile(fileNode: RepoTreeNode.FileNode) {
    val path = fileNode.localStagingPath ?: return
    val file = File(path)
    if (!file.exists()) return
    if (!fileNode.isTextFile || file.length() > 1_000_000L) {
      _uiState.update {
        it.copy(
          zipError = "Binary or oversized file (${fileNode.name}) cannot be opened in text preview."
        )
      }
      return
    }
    val text = runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("")
    _uiState.update { it.copy(inspectingFileText = fileNode.path to text) }
  }

  fun closePreviewFile() {
    _uiState.update { it.copy(inspectingFileText = null) }
  }

  fun clearZipError() {
    _uiState.update { it.copy(zipError = null) }
  }

  fun createRepositoryAndUpload() {
    val state = _uiState.value
    val nameErr = AppConfig.validateRepositoryName(state.repoName)
    if (nameErr != null) {
      _uiState.update { it.copy(repoNameError = nameErr) }
      return
    }

    val activeFiles =
      mergeActiveFiles(state.selectedZips, state.deletedPaths)
        .filter { it.relativePath !in state.deletedPaths }

    viewModelScope.launch {
      val session = authRepository.getCurrentSession()
      if (session == null) {
        _uiState.update {
          it.copy(phase = CreateRepoPhase.Failure("Authentication required. Please sign in to GitHub."))
        }
        return@launch
      }

      _uiState.update { it.copy(phase = CreateRepoPhase.CreatingRepository) }
      val createRes =
        gitHubRepository.createRepository(
          name = state.repoName.trim(),
          description = state.description,
          isPrivate = state.isPrivate,
          autoInit = true,
        )

      val createdRepo =
        createRes.getOrElse { err ->
          _uiState.update {
            it.copy(phase = CreateRepoPhase.Failure(GitHubErrorMapper.map(err).userMessage))
          }
          return@launch
        }

      uploadExtractedFilesToRepo(createdRepo, activeFiles)
    }
  }

  fun retryPartialUpload() {
    val phase = _uiState.value.phase as? CreateRepoPhase.PartialFailure ?: return
    val state = _uiState.value
    val activeFiles =
      mergeActiveFiles(state.selectedZips, state.deletedPaths)
        .filter { it.relativePath !in state.deletedPaths }
    viewModelScope.launch { uploadExtractedFilesToRepo(phase.createdRepo, activeFiles) }
  }

  fun resetToEditing() {
    _uiState.update { it.copy(phase = CreateRepoPhase.Editing) }
  }

  private suspend fun uploadExtractedFilesToRepo(
    repo: GitHubRepository,
    activeFiles: List<ExtractedZipFile>,
  ) {
    val filesToUpload = activeFiles.map { it.relativePath to File(it.stagingPath) }
    _uiState.update {
      it.copy(
        phase =
          CreateRepoPhase.UploadingFiles(
            completed = 0,
            total = filesToUpload.size,
            currentFile = filesToUpload.firstOrNull()?.first ?: "",
            createdRepo = repo,
          )
      )
    }

    val uploadRes =
      gitHubRepository.uploadFilesToRepository(
        owner = repo.ownerLogin,
        repo = repo.name,
        branch = repo.defaultBranch,
        files = filesToUpload,
        commitMessage = "Initial upload via ZipExplorer (${filesToUpload.size} files)",
        onProgress = { completed, total, file ->
          _uiState.update {
            it.copy(
              phase =
                CreateRepoPhase.UploadingFiles(
                  completed = completed,
                  total = total,
                  currentFile = file,
                  createdRepo = repo,
                )
            )
          }
        },
      )

    uploadRes.fold(
      onSuccess = { pushResult ->
        _uiState.value.selectedZips.forEach { zipProcessor.cleanupStagingFolder(it) }
        _uiState.update { it.copy(phase = CreateRepoPhase.Success(repo, pushResult)) }
      },
      onFailure = { err ->
        _uiState.update {
          it.copy(
            phase =
              CreateRepoPhase.PartialFailure(
                createdRepo = repo,
                errorMessage = GitHubErrorMapper.map(err).userMessage,
              )
          )
        }
      },
    )
  }

  private fun mergeActiveFiles(
    selections: List<ZipArchiveSelection>,
    deletedPaths: Set<String>,
  ): List<ExtractedZipFile> {
    val byPath = linkedMapOf<String, ExtractedZipFile>()
    for (sel in selections) {
      for (entry in sel.entries) {
        byPath[entry.relativePath] = entry
      }
    }
    return byPath.values.toList()
  }

  private fun collectTopFolderPaths(nodes: List<RepoTreeNode>): Set<String> =
    nodes.filterIsInstance<RepoTreeNode.FolderNode>().map { it.path }.toSet()

  override fun onCleared() {
    super.onCleared()
    _uiState.value.selectedZips.forEach { zipProcessor.cleanupStagingFolder(it) }
  }
}
