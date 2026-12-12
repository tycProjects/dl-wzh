package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.ChangeStatusBadge
import com.example.ui.components.StatusBannerCard
import com.example.ui.components.formatBytes
import com.example.ui.theme.CharcoalBg
import com.example.ui.theme.DarkGrayCard
import com.example.ui.theme.DeleteRed
import com.example.ui.theme.FileBlue
import com.example.ui.theme.GitHubGreen
import com.example.ui.theme.GitHubGreenBright
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NearBlackNav
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.ActiveFileContentState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileViewerEditorScreen(
  activeFile: ActiveFileContentState,
  onBack: () -> Unit,
  onSaveEdit: (String) -> Unit,
  onDownloadToUri: (android.net.Uri) -> Unit,
) {
  BackHandler { onBack() }

  var isEditMode by remember(activeFile.fileNode.path) { mutableStateOf(false) }
  var editedText by
    remember(activeFile.fileNode.path, activeFile.textContent) {
      mutableStateOf(activeFile.textContent ?: "")
    }
  var savedNotice by remember { mutableStateOf(false) }

  val downloadLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
      if (uri != null) {
        onDownloadToUri(uri)
      }
    }

  Scaffold(
    containerColor = CharcoalBg,
    topBar = {
      TopAppBar(
        colors = TopAppBarDefaults.topAppBarColors(containerColor = NearBlackNav),
        title = {
          Column {
            Text(
              text = activeFile.fileNode.name,
              style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMono),
              color = TextPrimary,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = activeFile.fileNode.path,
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
            modifier = Modifier.minimumInteractiveComponentSize().testTag("file_viewer_back"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Filled.ArrowBack,
              contentDescription = "Back",
              tint = TextPrimary,
            )
          }
        },
        actions = {
          if (activeFile.rawBytes != null) {
            IconButton(
              onClick = { downloadLauncher.launch(activeFile.fileNode.name) },
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("download_file_button"),
            ) {
              Icon(
                imageVector = Icons.Default.Download,
                contentDescription = "Download file",
                tint = FileBlue,
              )
            }
          }
          if (activeFile.isEditable && activeFile.textContent != null) {
            IconButton(
              onClick = {
                isEditMode = !isEditMode
                savedNotice = false
              },
              modifier =
                Modifier.minimumInteractiveComponentSize().testTag("toggle_edit_mode_button"),
            ) {
              Icon(
                imageVector = if (isEditMode) Icons.Default.Visibility else Icons.Default.Edit,
                contentDescription = if (isEditMode) "Switch to viewer" else "Edit file",
                tint = if (isEditMode) GitHubGreenBright else TextPrimary,
              )
            }
          }
        },
      )
    },
  ) { innerPadding ->
    Column(
      modifier = Modifier.fillMaxSize().padding(innerPadding).padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text =
            "${formatBytes(activeFile.rawBytes?.size?.toLong() ?: activeFile.fileNode.sizeBytes)} • ${if (isEditMode) "Editing" else "Read-only"}",
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary,
        )
        ChangeStatusBadge(activeFile.fileNode.changeStatus)
      }

      if (savedNotice) {
        StatusBannerCard(
          message = "Changes staged locally. Push to GitHub to commit remotely.",
          accentColor = GitHubGreenBright,
        )
      }

      when {
        activeFile.isLoading -> {
          Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = GitHubGreenBright)
          }
        }

        activeFile.errorMessage != null -> {
          StatusBannerCard(message = activeFile.errorMessage, accentColor = DeleteRed)
        }

        activeFile.textContent == null -> {
          Card(
            colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
            border = BorderStroke(1.dp, SubtleBorder),
            shape = RoundedCornerShape(14.dp),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(24.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Text(
                text = "Binary or Large File Preview Unavailable",
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
              )
              Spacer(Modifier.height(8.dp))
              Text(
                text = "Download this file to inspect it with an external viewer.",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
              )
              if (activeFile.rawBytes != null) {
                Spacer(Modifier.height(16.dp))
                OutlinedButton(
                  onClick = { downloadLauncher.launch(activeFile.fileNode.name) },
                  border = BorderStroke(1.dp, FileBlue),
                ) {
                  Icon(Icons.Default.Download, contentDescription = null, tint = FileBlue)
                  Spacer(Modifier.width(8.dp))
                  Text("Download File", color = FileBlue)
                }
              }
            }
          }
        }

        isEditMode -> {
          OutlinedTextField(
            value = editedText,
            onValueChange = {
              editedText = it
              savedNotice = false
            },
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
            colors = darkInputColors(),
            modifier = Modifier.fillMaxWidth().weight(1f).testTag("file_editor_textfield"),
          )
          Button(
            onClick = {
              onSaveEdit(editedText)
              savedNotice = true
              isEditMode = false
            },
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("save_file_edit_button"),
            colors = ButtonDefaults.buttonColors(containerColor = GitHubGreen, contentColor = TextPrimary),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Stage File Changes")
          }
        }

        else -> {
          Card(
            modifier = Modifier.fillMaxWidth().weight(1f),
            colors = CardDefaults.cardColors(containerColor = DarkGrayCard),
            border = BorderStroke(1.dp, SubtleBorder),
            shape = RoundedCornerShape(12.dp),
          ) {
            Box(
              modifier =
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(14.dp)
            ) {
              Text(
                text = activeFile.textContent.ifEmpty { "(Empty file)" },
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                color = TextPrimary,
              )
            }
          }
        }
      }
    }
  }
}
