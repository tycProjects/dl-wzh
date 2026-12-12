package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.GitHubRepository
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.FolderTreeList
import com.example.ui.components.PendingDeleteTarget
import com.example.ui.components.StatusBannerCard
import com.example.ui.components.formatBytes
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.DarkGrayCard
import com.example.ui.theme.DeleteRed
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.FileBlue
import com.example.ui.theme.FolderYellow
import com.example.ui.theme.GitHubGreen
import com.example.ui.theme.GitHubGreenBright
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.ModifiedAmber
import com.example.ui.theme.NearBlackNav
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.CreateRepoPhase
import com.example.ui.viewmodel.CreateRepositoryViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateRepositoryScreen(
  onBack: () -> Unit,
  onRepositoryCreatedOpen: (GitHubRepository) -> Unit,
  viewModel: CreateRepositoryViewModel = hiltViewModel(),
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  var pendingDelete by remember { mutableStateOf<PendingDeleteTarget?>(null) }
  val uriHandler = LocalUriHandler.current

  BackHandler { onBack() }

  val zipPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris: List<Uri> ->
      if (uris.isNotEmpty()) {
        viewModel.addZipUris(uris)
      }
    }

  pendingDelete?.let { target ->
    DeleteConfirmationDialog(
      target = target,
      onDismissBack = { pendingDelete = null },
      onConfirmDelete = {
        when (target) {
          is PendingDeleteTarget.FileTarget -> viewModel.markFileDeleted(target.file.path)
          is PendingDeleteTarget.FolderTarget -> viewModel.markFolderDeleted(target.folder)
          is PendingDeleteTarget.ZipSelectionTarget -> viewModel.removeZipSelection(target.selectionId)
        }
        pendingDelete = null
      },
    )
  }

  uiState.inspectingFileText?.let { (path, content) ->
    AlertDialog(
      onDismissRequest = viewModel::closePreviewFile,
      containerColor = DarkGrayCard,
      title = {
        Text(
          text = path,
          style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
          color = TextPrimary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      },
      text = {
        Box(
          modifier =
            Modifier.fillMaxWidth()
              .height(340.dp)
              .background(CharcoalBg, RoundedCornerShape(8.dp))
              .verticalScroll(rememberScrollState())
              .padding(12.dp)
        ) {
          Text(
            text = content.ifEmpty { "(Empty file)" },
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
            color = TextPrimary,
          )
        }
      },
      confirmButton = {
        OutlinedButton(onClick = viewModel::closePreviewFile) { Text("Close", color = TextPrimary) }
      },
    )
  }

  Scaffold(
    containerColor = CharcoalBg,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = NearBlackNav),
        title = { Text("Create Repository", color = TextPrimary) },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("create_repo_back"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = TextPrimary,
            )
          }
        },
      )
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      when (val phase = uiState.phase) {
        is CreateRepoPhase.CreatingRepository,
        is CreateRepoPhase.UploadingFiles,
        is CreateRepoPhase.PartialFailure,
        is CreateRepoPhase.Success,
        is CreateRepoPhase.Failure -> {
          CreateRepoStatusView(
            phase = phase,
            onRetryPartial = viewModel::retryPartialUpload,
            onBackToForm = viewModel::resetToEditing,
            onOpenUrl = { url -> uriHandler.openUri(url) },
            onOpenProject = onRepositoryCreatedOpen,
          )
        }

        CreateRepoPhase.Editing -> {
          LazyColumn(
            modifier = Modifier.widthIn(max = 720.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
          ) {
            item {
              Card(
                colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
                border = BorderStroke(1.dp, SubtleBorder),
                shape = RoundedCornerShape(14.dp),
              ) {
                Column(modifier = Modifier.padding(16.dp)) {
                  Text(
                    text = "Repository Details",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                  )
                  Spacer(Modifier.height(12.dp))
                  OutlinedTextField(
                    value = uiState.repoName,
                    onValueChange = viewModel::updateRepoName,
                    label = { Text("New repository name") },
                    placeholder = { Text("my-awesome-project") },
                    isError = uiState.repoNameError != null,
                    supportingText = {
                      uiState.repoNameError?.let { Text(it, color = DeleteRed) }
                    },
                    singleLine = true,
                    colors = darkInputColors(),
                    modifier = Modifier.fillMaxWidth().testTag("repo_name_input"),
                  )
                  Spacer(Modifier.height(8.dp))
                  OutlinedTextField(
                    value = uiState.description,
                    onValueChange = viewModel::updateDescription,
                    label = { Text("New repository description (optional)") },
                    placeholder = { Text("Uploaded securely from ZipExplorer") },
                    minLines = 2,
                    maxLines = 4,
                    colors = darkInputColors(),
                    modifier = Modifier.fillMaxWidth().testTag("repo_description_input"),
                  )
                  Spacer(Modifier.height(14.dp))
                  Text(
                    text = "Visibility",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                  )
                  Spacer(Modifier.height(8.dp))
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    VisibilityOptionCard(
                      title = "Public",
                      subtitle = "Anyone on the internet can see this repository.",
                      icon = Icons.Default.Public,
                      selected = !uiState.isPrivate,
                      onClick = { viewModel.updateVisibility(false) },
                      modifier = Modifier.weight(1f).testTag("visibility_public"),
                    )
                    VisibilityOptionCard(
                      title = "Private",
                      subtitle = "You choose who can see and commit to it.",
                      icon = Icons.Default.Lock,
                      selected = uiState.isPrivate,
                      onClick = { viewModel.updateVisibility(true) },
                      modifier = Modifier.weight(1f).testTag("visibility_private"),
                    )
                  }
                }
              }
            }

            item {
              Card(
                colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
                border = BorderStroke(1.dp, SubtleBorder),
                shape = RoundedCornerShape(14.dp),
              ) {
                Column(modifier = Modifier.padding(16.dp)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "ZIP Archives",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                      )
                      Text(
                        text = "Select one or more .zip files from Android storage.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                      )
                    }
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                      onClick = {
                        zipPickerLauncher.launch(
                          arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream")
                        )
                      },
                      border = BorderStroke(1.dp, FileBlue),
                      modifier = Modifier.testTag("select_zip_button"),
                    ) {
                      Icon(
                        imageVector = Icons.Default.UploadFile,
                        contentDescription = null,
                        tint = FileBlue,
                        modifier = Modifier.size(18.dp),
                      )
                      Spacer(Modifier.width(6.dp))
                      Text("Select ZIP", color = FileBlue)
                    }
                  }

                  if (uiState.isInspectingZip) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                      modifier = Modifier.fillMaxWidth(),
                      color = GitHubGreenBright,
                      trackColor = ElevatedCard,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                      text = "Validating and extracting ZIP structure safely...",
                      style = MaterialTheme.typography.labelMedium,
                      color = TextSecondary,
                    )
                  }

                  uiState.zipError?.let { err ->
                    Spacer(Modifier.height(12.dp))
                    StatusBannerCard(
                      message = err,
                      accentColor = DeleteRed,
                      actionLabel = "Dismiss",
                      onAction = viewModel::clearZipError,
                    )
                  }

                  if (uiState.selectedZips.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    uiState.selectedZips.forEach { zip ->
                      Row(
                        modifier =
                          Modifier.fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .background(ElevatedCard, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                      ) {
                        Icon(
                          imageVector = Icons.Default.FolderZip,
                          contentDescription = null,
                          tint = FolderYellow,
                          modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                          Text(
                            text = zip.fileName,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                          Text(
                            text = "${formatBytes(zip.sizeBytes)} • ${zip.entries.size} files",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                          )
                        }
                        IconButton(
                          onClick = {
                            pendingDelete =
                              PendingDeleteTarget.ZipSelectionTarget(zip.id, zip.fileName)
                          },
                          modifier =
                            Modifier.minimumInteractiveComponentSize()
                              .testTag("remove_zip_${zip.fileName}"),
                        ) {
                          Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove ${zip.fileName}",
                            tint = DeleteRed,
                            modifier = Modifier.size(18.dp),
                          )
                        }
                      }
                    }
                  }
                }
              }
            }

            if (uiState.previewTree.isNotEmpty()) {
              item {
                Card(
                  colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
                  border = BorderStroke(1.dp, SubtleBorder),
                  shape = RoundedCornerShape(14.dp),
                ) {
                  Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                      text = "Folder Structure Preview",
                      style = MaterialTheme.typography.titleMedium,
                      color = TextPrimary,
                    )
                    Text(
                      text = "Tap any text file to preview or tap X to exclude files before upload.",
                      style = MaterialTheme.typography.bodyMedium,
                      color = TextSecondary,
                    )
                    Spacer(Modifier.height(10.dp))
                    FolderTreeList(
                      nodes = uiState.previewTree,
                      expandedFolders = uiState.expandedFolders,
                      onToggleFolder = viewModel::toggleFolder,
                      onFileClick = viewModel::openPreviewFile,
                      onRequestDeleteFile = { file ->
                        pendingDelete = PendingDeleteTarget.FileTarget(file)
                      },
                      onRequestDeleteFolder = { folder ->
                        val count =
                          com.example.domain.usecase.TreeBuilder.collectAllFilePathsUnderFolder(
                              uiState.previewTree,
                              folder.path,
                            )
                            .size
                        pendingDelete = PendingDeleteTarget.FolderTarget(folder, count)
                      },
                      onUndoNode = viewModel::undoDelete,
                    )
                  }
                }
              }
            }

            item {
              Button(
                onClick = viewModel::createRepositoryAndUpload,
                enabled = !uiState.isInspectingZip && uiState.repoName.isNotBlank(),
                modifier =
                  Modifier.fillMaxWidth()
                    .height(54.dp)
                    .testTag("submit_create_repository_button"),
                shape = RoundedCornerShape(12.dp),
                colors =
                  ButtonDefaults.buttonColors(
                    containerColor = GitHubGreen,
                    contentColor = TextPrimary,
                  ),
              ) {
                Icon(imageVector = Icons.Default.CloudUpload, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(
                  text = "Create Repository",
                  style = MaterialTheme.typography.titleMedium,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun VisibilityOptionCard(
  title: String,
  subtitle: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    modifier = modifier.clickable(onClick = onClick),
    color = if (selected) GitHubGreen.copy(alpha = 0.16f) else ElevatedCard,
    shape = RoundedCornerShape(12.dp),
    border = BorderStroke(1.dp, if (selected) GitHubGreenBright else SubtleBorder),
  ) {
    Column(modifier = Modifier.padding(12.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = icon,
          contentDescription = title,
          tint = if (selected) GitHubGreenBright else TextSecondary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
      }
      Spacer(Modifier.height(4.dp))
      Text(text = subtitle, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    }
  }
}

@Composable
private fun CreateRepoStatusView(
  phase: CreateRepoPhase,
  onRetryPartial: () -> Unit,
  onBackToForm: () -> Unit,
  onOpenUrl: (String) -> Unit,
  onOpenProject: (GitHubRepository) -> Unit,
) {
  Column(
    modifier =
      Modifier.widthIn(max = 560.dp)
        .fillMaxSize()
        .padding(24.dp),
    verticalArrangement = Arrangement.Center,
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    when (phase) {
      CreateRepoPhase.CreatingRepository -> {
        CircularProgressIndicator(color = GitHubGreenBright)
        Spacer(Modifier.height(16.dp))
        Text("Creating repository on GitHub...", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
      }

      is CreateRepoPhase.UploadingFiles -> {
        val progress =
          if (phase.total > 0) phase.completed.toFloat() / phase.total.toFloat() else 0f
        Text(
          text = "Uploading Extracted Files",
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
        )
        Spacer(Modifier.height(12.dp))
        LinearProgressIndicator(
          progress = { progress },
          modifier = Modifier.fillMaxWidth().height(8.dp),
          color = GitHubGreenBright,
          trackColor = ElevatedCard,
        )
        Spacer(Modifier.height(10.dp))
        Text(
          text = "${phase.completed} / ${phase.total} files • ${phase.currentFile}",
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMono,
          color = TextSecondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      is CreateRepoPhase.PartialFailure -> {
        Icon(
          imageVector = Icons.Default.ErrorOutline,
          contentDescription = "Partial failure",
          tint = ModifiedAmber,
          modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
          text = "Repository Created, Upload Incomplete",
          style = MaterialTheme.typography.titleLarge,
          color = TextPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
          text =
            "Created ${phase.createdRepo.fullName}, but file upload failed: ${phase.errorMessage}",
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        Spacer(Modifier.height(20.dp))
        Button(
          onClick = onRetryPartial,
          colors = ButtonDefaults.buttonColors(containerColor = GitHubGreen, contentColor = TextPrimary),
          modifier = Modifier.fillMaxWidth().testTag("retry_partial_upload_button"),
        ) {
          Text("Retry File Upload")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
          onClick = { onOpenProject(phase.createdRepo) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Open Repository Anyway", color = TextPrimary)
        }
      }

      is CreateRepoPhase.Success -> {
        Icon(
          imageVector = Icons.Default.CheckCircle,
          contentDescription = "Success",
          tint = GitHubGreenBright,
          modifier = Modifier.size(54.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
          text = "Repository Ready on GitHub",
          style = MaterialTheme.typography.headlineSmall,
          color = TextPrimary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
          text = "${phase.repository.fullName} • ${phase.pushResult.updatedCount} file(s) committed",
          style = MaterialTheme.typography.bodyMedium,
          color = TextSecondary,
        )
        Spacer(Modifier.height(8.dp))
        Text(
          text = phase.repository.htmlUrl,
          style = MaterialTheme.typography.labelSmall,
          fontFamily = JetBrainsMono,
          color = FileBlue,
        )
        Spacer(Modifier.height(20.dp))
        Button(
          onClick = { onOpenProject(phase.repository) },
          colors = ButtonDefaults.buttonColors(containerColor = GitHubGreen, contentColor = TextPrimary),
          modifier = Modifier.fillMaxWidth().testTag("open_created_repo_button"),
        ) {
          Text("Explore Repository Files")
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
          onClick = { onOpenUrl(phase.pushResult.commitUrl) },
          modifier = Modifier.fillMaxWidth(),
        ) {
          Icon(
            imageVector = Icons.Default.OpenInBrowser,
            contentDescription = null,
            tint = FileBlue,
            modifier = Modifier.size(18.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text("View Commit on GitHub", color = FileBlue)
        }
      }

      is CreateRepoPhase.Failure -> {
        Icon(
          imageVector = Icons.Default.ErrorOutline,
          contentDescription = "Failure",
          tint = DeleteRed,
          modifier = Modifier.size(48.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text("Repository Creation Failed", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
        Spacer(Modifier.height(8.dp))
        Text(phase.errorMessage, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        Spacer(Modifier.height(20.dp))
        Button(
          onClick = onBackToForm,
          colors = ButtonDefaults.buttonColors(containerColor = ElevatedCard, contentColor = TextPrimary),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text("Back to Form")
        }
      }

      CreateRepoPhase.Editing -> Unit
    }
  }
}

@Composable
fun darkInputColors() =
  OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedBorderColor = FileBlue,
    unfocusedBorderColor = SubtleBorder,
    focusedLabelColor = FileBlue,
    unfocusedLabelColor = TextSecondary,
    cursorColor = GitHubGreenBright,
    errorBorderColor = DeleteRed,
  )
