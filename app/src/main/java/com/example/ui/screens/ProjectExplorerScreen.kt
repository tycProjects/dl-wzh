package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ChangeStatus
import com.example.domain.model.PendingChange
import com.example.domain.usecase.TreeBuilder
import com.example.ui.components.ChangeStatusBadge
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.FolderTreeList
import com.example.ui.components.PendingDeleteTarget
import com.example.ui.components.StatusBannerCard
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.DarkGrayCard
import com.example.ui.theme.DeleteRed
import com.example.ui.theme.ElevatedCard
import com.example.ui.theme.FileBlue
import com.example.ui.theme.GitHubGreen
import com.example.ui.theme.GitHubGreenBright
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.ModifiedAmber
import com.example.ui.theme.NearBlackNav
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.ProjectExplorerViewModel
import com.example.ui.viewmodel.PushPhase

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProjectExplorerScreen(
  owner: String,
  repoName: String,
  defaultBranch: String,
  onBack: () -> Unit,
  viewModel: ProjectExplorerViewModel = hiltViewModel(),
) {
  LaunchedEffect(owner, repoName) { viewModel.loadProject(owner, repoName, defaultBranch) }

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val uriHandler = LocalUriHandler.current

  var selectedTab by remember { mutableIntStateOf(0) }
  var branchMenuExpanded by remember { mutableStateOf(false) }
  var pendingDelete by remember { mutableStateOf<PendingDeleteTarget?>(null) }
  var showNewFileDialog by remember { mutableStateOf(false) }
  var showDiscardAllDialog by remember { mutableStateOf(false) }

  val activeFile = uiState.activeFile
  if (activeFile != null) {
    FileViewerEditorScreen(
      activeFile = activeFile,
      onBack = viewModel::closeActiveFile,
      onSaveEdit = viewModel::saveEditedFile,
      onDownloadToUri = viewModel::exportActiveFileToUri,
    )
    return
  }

  BackHandler { onBack() }

  val importFileLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        viewModel.importFileFromDevice(uri)
      }
    }

  pendingDelete?.let { target ->
    DeleteConfirmationDialog(
      target = target,
      onDismissBack = { pendingDelete = null },
      onConfirmDelete = {
        when (target) {
          is PendingDeleteTarget.FileTarget -> viewModel.stageDeleteFile(target.file)
          is PendingDeleteTarget.FolderTarget -> viewModel.stageDeleteFolder(target.folder)
          is PendingDeleteTarget.ZipSelectionTarget -> Unit
        }
        pendingDelete = null
      },
    )
  }

  if (showNewFileDialog) {
    NewTextFileDialog(
      onDismiss = { showNewFileDialog = false },
      onCreate = { path, content ->
        viewModel.createNewTextFile(path, content)
        showNewFileDialog = false
      },
    )
  }

  if (showDiscardAllDialog) {
    AlertDialog(
      onDismissRequest = { showDiscardAllDialog = false },
      containerColor = DarkGrayCard,
      title = { Text("Discard all pending changes?", color = TextPrimary) },
      text = {
        Text(
          "This will discard ${uiState.pendingChanges.size} local staged change(s) for ${uiState.selectedBranch}. Remote files on GitHub will not be changed.",
          color = TextSecondary,
        )
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.discardAllPendingChanges()
            showDiscardAllDialog = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = DeleteRed, contentColor = TextPrimary),
        ) {
          Text("Discard")
        }
      },
      dismissButton = {
        OutlinedButton(onClick = { showDiscardAllDialog = false }) {
          Text("Back", color = TextPrimary)
        }
      },
    )
  }

  if (uiState.pushPhase !is PushPhase.Idle) {
    PushFlowDialog(
      repoFullName = uiState.repoFullName,
      branch = uiState.selectedBranch,
      pendingChanges = uiState.pendingChanges,
      commitMessage = uiState.commitMessage,
      onCommitMessageChange = viewModel::updateCommitMessage,
      pushPhase = uiState.pushPhase,
      onDismiss = viewModel::dismissPushFlow,
      onConfirmPush = viewModel::executePush,
      onRefreshAfterConflict = {
        viewModel.dismissPushFlow()
        viewModel.refreshTree()
      },
      onOpenCommitUrl = { url -> uriHandler.openUri(url) },
    )
  }

  Scaffold(
    containerColor = CharcoalBg,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = NearBlackNav),
        title = {
          Column {
            Text(
              text = repoName,
              style = MaterialTheme.typography.titleLarge,
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = uiState.repoFullName,
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        },
        navigationIcon = {
          IconButton(
            onClick = onBack,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("explorer_back"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = TextPrimary,
            )
          }
        },
        actions = {
          IconButton(
            onClick = { showNewFileDialog = true },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("add_new_file_button"),
          ) {
            Icon(Icons.Default.NoteAdd, contentDescription = "New text file", tint = FileBlue)
          }
          IconButton(
            onClick = { importFileLauncher.launch(arrayOf("*/*")) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("import_device_file_button"),
          ) {
            Icon(Icons.Default.UploadFile, contentDescription = "Upload file", tint = FileBlue)
          }
          IconButton(
            onClick = viewModel::refreshTree,
            modifier = Modifier.minimumInteractiveComponentSize().testTag("explorer_refresh_button"),
          ) {
            Icon(Icons.Default.Refresh, contentDescription = "Refresh repository tree", tint = TextPrimary)
          }
        },
      )
    },
    bottomBar = {
      if (uiState.pendingChanges.isNotEmpty()) {
        Surface(color = NearBlackNav, tonalElevation = 4.dp) {
          Box(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Button(
              onClick = viewModel::openPushConfirmation,
              modifier =
                Modifier.fillMaxWidth()
                  .height(52.dp)
                  .testTag("push_changes_to_github_button"),
              colors =
                ButtonDefaults.buttonColors(
                  containerColor = GitHubGreen,
                  contentColor = TextPrimary,
                ),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(Icons.Default.CloudUpload, contentDescription = null)
              Spacer(Modifier.width(8.dp))
              Text(
                text =
                  "${stringResource(R.string.push_changes_to_github)} (${uiState.pendingChanges.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }
      }
    },
  ) { innerPadding ->
    Box(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.widthIn(max = 760.dp).fillMaxSize()) {
        // Branch + Latest Commit Header
        Card(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
          colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
          border = BorderStroke(1.dp, SubtleBorder),
          shape = RoundedCornerShape(12.dp),
        ) {
          Column(modifier = Modifier.padding(12.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Box {
                Surface(
                  modifier =
                    Modifier.clickable { branchMenuExpanded = true }
                      .testTag("branch_selector_chip"),
                  color = ElevatedCard,
                  shape = RoundedCornerShape(8.dp),
                  border = BorderStroke(1.dp, SubtleBorder),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Icon(
                      imageVector = Icons.Default.AccountTree,
                      contentDescription = "Current branch",
                      tint = FileBlue,
                      modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                      text = uiState.selectedBranch,
                      style = MaterialTheme.typography.labelSmall,
                      fontFamily = JetBrainsMono,
                      color = TextPrimary,
                    )
                  }
                }
                DropdownMenu(
                  expanded = branchMenuExpanded,
                  onDismissRequest = { branchMenuExpanded = false },
                  containerColor = DarkGrayCard,
                ) {
                  uiState.branches.forEach { branch ->
                    DropdownMenuItem(
                      text = {
                        Text(
                          text = branch.name,
                          style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                          color = TextPrimary,
                        )
                      },
                      onClick = {
                        branchMenuExpanded = false
                        viewModel.selectBranch(branch.name)
                      },
                    )
                  }
                }
              }

              uiState.latestCommit?.let { commit ->
                Text(
                  text = commit.sha.take(7),
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = JetBrainsMono,
                  color = GitHubGreenBright,
                )
              }
            }

            uiState.latestCommit?.let { commit ->
              Spacer(Modifier.height(6.dp))
              Text(
                text = commit.message.lineSequence().firstOrNull() ?: commit.message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = "Latest commit by ${commit.authorName}",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
              )
            }
          }
        }

        TabRow(
          selectedTabIndex = selectedTab,
          containerColor = NearBlackNav,
          contentColor = TextPrimary,
          indicator = { tabPositions ->
            TabRowDefaults.SecondaryIndicator(
              modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
              color = GitHubGreenBright,
            )
          },
        ) {
          Tab(
            selected = selectedTab == 0,
            onClick = { selectedTab = 0 },
            text = { Text("Files") },
            modifier = Modifier.testTag("tab_explorer_files"),
          )
          Tab(
            selected = selectedTab == 1,
            onClick = { selectedTab = 1 },
            text = { Text("Pending (${uiState.pendingChanges.size})") },
            modifier = Modifier.testTag("tab_pending_changes"),
          )
        }

        uiState.errorMessage?.let { err ->
          Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
            StatusBannerCard(
              message = err,
              accentColor = DeleteRed,
              actionLabel = "Retry",
              onAction = viewModel::refreshTree,
            )
          }
        }

        if (uiState.isLoadingTree) {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = GitHubGreenBright)
          }
        } else if (selectedTab == 0) {
          LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
          ) {
            if (uiState.treeNodes.isEmpty()) {
              item {
                Box(
                  modifier = Modifier.fillMaxWidth().padding(32.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = "No files on this branch yet. Tap + to create or upload files.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                  )
                }
              }
            } else {
              item {
                FolderTreeList(
                  nodes = uiState.treeNodes,
                  expandedFolders = uiState.expandedFolders,
                  onToggleFolder = viewModel::toggleFolder,
                  onFileClick = viewModel::openFile,
                  onRequestDeleteFile = { file ->
                    pendingDelete = PendingDeleteTarget.FileTarget(file)
                  },
                  onRequestDeleteFolder = { folder ->
                    val count =
                      TreeBuilder.collectAllFilePathsUnderFolder(uiState.treeNodes, folder.path).size
                    pendingDelete = PendingDeleteTarget.FolderTarget(folder, count)
                  },
                  onUndoNode = viewModel::undoChange,
                )
              }
            }
          }
        } else {
          PendingChangesTab(
            changes = uiState.pendingChanges,
            onUndo = viewModel::undoChange,
            onDiscardAll = { showDiscardAllDialog = true },
          )
        }
      }
    }
  }
}

@Composable
private fun PendingChangesTab(
  changes: List<PendingChange>,
  onUndo: (String) -> Unit,
  onDiscardAll: () -> Unit,
) {
  if (changes.isEmpty()) {
    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
      Text(
        text = "Working tree clean. No pending local changes.",
        style = MaterialTheme.typography.bodyLarge,
        color = TextSecondary,
      )
    }
    return
  }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "${changes.size} staged change(s)",
          style = MaterialTheme.typography.titleMedium,
          color = TextPrimary,
        )
        OutlinedButton(
          onClick = onDiscardAll,
          border = BorderStroke(1.dp, DeleteRed),
          modifier = Modifier.testTag("discard_all_pending_button"),
        ) {
          Icon(
            Icons.Default.DeleteSweep,
            contentDescription = null,
            tint = DeleteRed,
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text("Discard All", color = DeleteRed)
        }
      }
    }

    items(changes, key = { it.filePath }) { change ->
      Card(
        colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
        border = BorderStroke(1.dp, SubtleBorder),
        shape = RoundedCornerShape(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = change.filePath,
              style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
              color = TextPrimary,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            ChangeStatusBadge(change.changeType)
          }
          IconButton(
            onClick = { onUndo(change.filePath) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("undo_pending_${change.filePath}"),
          ) {
            Icon(Icons.Default.Undo, contentDescription = "Undo change", tint = FileBlue)
          }
        }
      }
    }
  }
}

@Composable
private fun NewTextFileDialog(
  onDismiss: () -> Unit,
  onCreate: (String, String) -> Unit,
) {
  var path by remember { mutableStateOf("") }
  var content by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = DarkGrayCard,
    title = { Text("Create New File", color = TextPrimary) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
          value = path,
          onValueChange = { path = it },
          label = { Text("Relative path") },
          placeholder = { Text("src/example.kt") },
          singleLine = true,
          colors = darkInputColors(),
          modifier = Modifier.fillMaxWidth().testTag("new_file_path_input"),
        )
        OutlinedTextField(
          value = content,
          onValueChange = { content = it },
          label = { Text("File content") },
          minLines = 4,
          maxLines = 8,
          colors = darkInputColors(),
          modifier = Modifier.fillMaxWidth().testTag("new_file_content_input"),
        )
      }
    },
    confirmButton = {
      Button(
        onClick = { onCreate(path, content) },
        enabled = path.isNotBlank(),
        colors = ButtonDefaults.buttonColors(containerColor = GitHubGreen, contentColor = TextPrimary),
        modifier = Modifier.testTag("confirm_new_file_button"),
      ) {
        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(4.dp))
        Text("Stage File")
      }
    },
    dismissButton = {
      OutlinedButton(onClick = onDismiss) { Text("Back", color = TextPrimary) }
    },
  )
}

@Composable
private fun PushFlowDialog(
  repoFullName: String,
  branch: String,
  pendingChanges: List<PendingChange>,
  commitMessage: String,
  onCommitMessageChange: (String) -> Unit,
  pushPhase: PushPhase,
  onDismiss: () -> Unit,
  onConfirmPush: () -> Unit,
  onRefreshAfterConflict: () -> Unit,
  onOpenCommitUrl: (String) -> Unit,
) {
  val addedCount = pendingChanges.count { it.changeType == ChangeStatus.ADDED }
  val modifiedCount = pendingChanges.count { it.changeType == ChangeStatus.MODIFIED }
  val deletedCount = pendingChanges.count { it.changeType == ChangeStatus.DELETED }

  AlertDialog(
    onDismissRequest = { if (pushPhase !is PushPhase.Pushing) onDismiss() },
    containerColor = DarkGrayCard,
    title = {
      Text(
        text =
          when (pushPhase) {
            PushPhase.Confirming -> "Push Changes to GitHub"
            is PushPhase.Pushing -> "Pushing to GitHub..."
            is PushPhase.Success -> "Push Succeeded"
            is PushPhase.Failure -> "Push Failed"
            PushPhase.Idle -> ""
          },
        color = TextPrimary,
      )
    },
    text = {
      when (pushPhase) {
        PushPhase.Confirming -> {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
              text = "Target: $repoFullName ($branch)",
              style = MaterialTheme.typography.labelSmall,
              fontFamily = JetBrainsMono,
              color = FileBlue,
            )
            Text(
              text =
                "Summary: $addedCount added, $modifiedCount modified, $deletedCount deleted.",
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
            OutlinedTextField(
              value = commitMessage,
              onValueChange = onCommitMessageChange,
              label = { Text("Commit message") },
              minLines = 2,
              maxLines = 3,
              colors = darkInputColors(),
              modifier = Modifier.fillMaxWidth().testTag("push_commit_message_input"),
            )
          }
        }

        is PushPhase.Pushing -> {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val pct =
              if (pushPhase.total > 0) pushPhase.completed.toFloat() / pushPhase.total.toFloat()
              else 0f
            LinearProgressIndicator(
              progress = { pct },
              modifier = Modifier.fillMaxWidth(),
              color = GitHubGreenBright,
              trackColor = ElevatedCard,
            )
            Text(
              text = pushPhase.statusText,
              style = MaterialTheme.typography.bodyMedium,
              color = TextSecondary,
            )
          }
        }

        is PushPhase.Success -> {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.Default.CheckCircle,
                contentDescription = null,
                tint = GitHubGreenBright,
                modifier = Modifier.size(22.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text =
                  "Committed ${pushPhase.result.updatedCount} update(s) and ${pushPhase.result.deletedCount} deletion(s).",
                color = TextPrimary,
              )
            }
            Text(
              text = "Commit: ${pushPhase.result.commitSha.take(10)}",
              style = MaterialTheme.typography.labelSmall,
              fontFamily = JetBrainsMono,
              color = FileBlue,
            )
            OutlinedButton(
              onClick = { onOpenCommitUrl(pushPhase.result.commitUrl) },
              border = BorderStroke(1.dp, FileBlue),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Icon(Icons.Default.OpenInBrowser, contentDescription = null, tint = FileBlue)
              Spacer(Modifier.width(6.dp))
              Text("View Commit on GitHub", color = FileBlue)
            }
          }
        }

        is PushPhase.Failure -> {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(
                Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = if (pushPhase.isConflict) ModifiedAmber else DeleteRed,
                modifier = Modifier.size(22.dp),
              )
              Spacer(Modifier.width(8.dp))
              Text(
                text = pushPhase.errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
              )
            }
            Text(
              text = "Your local pending changes have been safely preserved.",
              style = MaterialTheme.typography.labelMedium,
              color = TextSecondary,
            )
          }
        }

        PushPhase.Idle -> Unit
      }
    },
    confirmButton = {
      when (pushPhase) {
        PushPhase.Confirming -> {
          Button(
            onClick = onConfirmPush,
            enabled = commitMessage.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = GitHubGreen, contentColor = TextPrimary),
            modifier = Modifier.testTag("confirm_push_button"),
          ) {
            Text("Push Now")
          }
        }

        is PushPhase.Failure -> {
          Button(
            onClick = if (pushPhase.isConflict) onRefreshAfterConflict else onConfirmPush,
            colors = ButtonDefaults.buttonColors(containerColor = GitHubGreen, contentColor = TextPrimary),
          ) {
            Text(if (pushPhase.isConflict) "Refresh Branch" else "Retry")
          }
        }

        is PushPhase.Success -> {
          Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(containerColor = GitHubGreen, contentColor = TextPrimary),
          ) {
            Text("Done")
          }
        }

        is PushPhase.Pushing,
        PushPhase.Idle -> Unit
      }
    },
    dismissButton = {
      if (pushPhase is PushPhase.Confirming || pushPhase is PushPhase.Failure) {
        OutlinedButton(onClick = onDismiss) { Text("Back", color = TextPrimary) }
      }
    },
  )
}
