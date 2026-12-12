package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DataObject
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.ChangeStatus
import com.example.domain.model.RepoTreeNode
import com.example.ui.theme.AddedGreen
import com.example.ui.theme.DeleteRed
import com.example.ui.theme.FileBlue
import com.example.ui.theme.FolderYellow
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.ModifiedAmber
import com.example.ui.theme.SubtleBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun ChangeStatusBadge(status: ChangeStatus) {
  if (status == ChangeStatus.UNCHANGED) return
  val (label, color) =
    when (status) {
      ChangeStatus.ADDED -> "Added" to AddedGreen
      ChangeStatus.MODIFIED -> "Modified" to ModifiedAmber
      ChangeStatus.DELETED -> "Deleted" to DeleteRed
      ChangeStatus.UNCHANGED -> "" to TextSecondary
    }
  Surface(
    color = color.copy(alpha = 0.16f),
    shape = RoundedCornerShape(6.dp),
    border = BorderStroke(1.dp, color.copy(alpha = 0.5f)),
  ) {
    Text(
      text = label,
      color = color,
      style = MaterialTheme.typography.labelSmall,
      modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
    )
  }
}

@Composable
fun FolderTreeList(
  nodes: List<RepoTreeNode>,
  expandedFolders: Set<String>,
  onToggleFolder: (String) -> Unit,
  onFileClick: (RepoTreeNode.FileNode) -> Unit,
  onRequestDeleteFile: (RepoTreeNode.FileNode) -> Unit,
  onRequestDeleteFolder: ((RepoTreeNode.FolderNode) -> Unit)? = null,
  onUndoNode: ((String) -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxWidth()) {
    nodes.forEach { node ->
      TreeNodeBranch(
        node = node,
        expandedFolders = expandedFolders,
        onToggleFolder = onToggleFolder,
        onFileClick = onFileClick,
        onRequestDeleteFile = onRequestDeleteFile,
        onRequestDeleteFolder = onRequestDeleteFolder,
        onUndoNode = onUndoNode,
      )
    }
  }
}

@Composable
private fun TreeNodeBranch(
  node: RepoTreeNode,
  expandedFolders: Set<String>,
  onToggleFolder: (String) -> Unit,
  onFileClick: (RepoTreeNode.FileNode) -> Unit,
  onRequestDeleteFile: (RepoTreeNode.FileNode) -> Unit,
  onRequestDeleteFolder: ((RepoTreeNode.FolderNode) -> Unit)?,
  onUndoNode: ((String) -> Unit)?,
) {
  when (node) {
    is RepoTreeNode.FolderNode -> {
      val isExpanded = expandedFolders.contains(node.path)
      val indentDp = (node.depth * 16).dp
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable { onToggleFolder(node.path) }
            .padding(start = 8.dp + indentDp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            .testTag("tree_folder_${node.path}"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = if (isExpanded) Icons.Default.ExpandMore else Icons.Default.ExpandLess,
          contentDescription = if (isExpanded) "Collapse folder" else "Expand folder",
          tint = TextSecondary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(4.dp))
        Icon(
          imageVector = if (isExpanded) Icons.Default.FolderOpen else Icons.Default.Folder,
          contentDescription = "Folder",
          tint = FolderYellow,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = node.name,
          style = MaterialTheme.typography.bodyLarge,
          color = if (node.changeStatus == ChangeStatus.DELETED) TextSecondary else TextPrimary,
          textDecoration =
            if (node.changeStatus == ChangeStatus.DELETED) TextDecoration.LineThrough else null,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        ChangeStatusBadge(node.changeStatus)
        Spacer(Modifier.width(6.dp))
        Text(
          text = "${node.fileCount}",
          style = MaterialTheme.typography.labelSmall,
          color = TextSecondary,
        )
        if (onRequestDeleteFolder != null && node.changeStatus != ChangeStatus.DELETED) {
          IconButton(
            onClick = { onRequestDeleteFolder(node) },
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("delete_folder_${node.path}"),
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Delete folder ${node.name}",
              tint = DeleteRed,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
      AnimatedVisibility(visible = isExpanded) {
        Column {
          node.children.forEach { child ->
            TreeNodeBranch(
              node = child,
              expandedFolders = expandedFolders,
              onToggleFolder = onToggleFolder,
              onFileClick = onFileClick,
              onRequestDeleteFile = onRequestDeleteFile,
              onRequestDeleteFolder = onRequestDeleteFolder,
              onUndoNode = onUndoNode,
            )
          }
        }
      }
    }

    is RepoTreeNode.FileNode -> {
      val indentDp = (node.depth * 16).dp
      val isDeleted = node.changeStatus == ChangeStatus.DELETED
      Row(
        modifier =
          Modifier.fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(enabled = !isDeleted) { onFileClick(node) }
            .padding(start = 28.dp + indentDp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            .testTag("tree_file_${node.path}"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Icon(
          imageVector = fileIconForName(node.name),
          contentDescription = "File ${node.name}",
          tint = if (isDeleted) TextSecondary else FileBlue,
          modifier = Modifier.size(19.dp),
        )
        Spacer(Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = node.name,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
            color = if (isDeleted) TextSecondary else TextPrimary,
            textDecoration = if (isDeleted) TextDecoration.LineThrough else null,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (node.sizeBytes > 0L) {
            Text(
              text = formatBytes(node.sizeBytes),
              style = MaterialTheme.typography.labelSmall,
              color = TextSecondary,
            )
          }
        }
        ChangeStatusBadge(node.changeStatus)
        Spacer(Modifier.width(4.dp))
        if (isDeleted && onUndoNode != null) {
          IconButton(
            onClick = { onUndoNode(node.path) },
            modifier = Modifier.minimumInteractiveComponentSize().testTag("undo_file_${node.path}"),
          ) {
            Icon(
              imageVector = Icons.Default.Undo,
              contentDescription = "Undo delete ${node.name}",
              tint = FileBlue,
              modifier = Modifier.size(18.dp),
            )
          }
        } else {
          IconButton(
            onClick = { onRequestDeleteFile(node) },
            modifier =
              Modifier.minimumInteractiveComponentSize().testTag("delete_file_${node.path}"),
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Delete file ${node.name}",
              tint = DeleteRed,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }
  }
}

sealed interface PendingDeleteTarget {
  data class FileTarget(val file: RepoTreeNode.FileNode) : PendingDeleteTarget

  data class FolderTarget(val folder: RepoTreeNode.FolderNode, val affectedFileCount: Int) :
    PendingDeleteTarget

  data class ZipSelectionTarget(val selectionId: String, val fileName: String) : PendingDeleteTarget
}

@Composable
fun DeleteConfirmationDialog(
  target: PendingDeleteTarget,
  onDismissBack: () -> Unit,
  onConfirmDelete: () -> Unit,
) {
  val (title, body) =
    when (target) {
      is PendingDeleteTarget.FileTarget ->
        "Delete this file?" to
          "Are you sure you want to remove ${target.file.name}? Changes are staged locally until you push to GitHub."
      is PendingDeleteTarget.FolderTarget ->
        "Delete this folder?" to
          "Are you sure you want to remove folder ${target.folder.name} and mark all ${target.affectedFileCount} file(s) inside it for deletion?"
      is PendingDeleteTarget.ZipSelectionTarget ->
        "Remove ZIP archive?" to
          "Remove ${target.fileName} from this repository upload? Your original ZIP file on device storage will not be deleted."
    }

  AlertDialog(
    onDismissRequest = onDismissBack,
    containerColor = MaterialTheme.colorScheme.surface,
    titleContentColor = TextPrimary,
    textContentColor = TextSecondary,
    title = { Text(text = title, style = MaterialTheme.typography.titleLarge) },
    text = { Text(text = body, style = MaterialTheme.typography.bodyLarge) },
    confirmButton = {
      Button(
        onClick = onConfirmDelete,
        colors = ButtonDefaults.buttonColors(containerColor = DeleteRed, contentColor = TextPrimary),
        modifier = Modifier.testTag("confirm_delete_button"),
      ) {
        Text("Delete")
      }
    },
    dismissButton = {
      OutlinedButton(
        onClick = onDismissBack,
        border = BorderStroke(1.dp, SubtleBorder),
        modifier = Modifier.testTag("cancel_delete_button"),
      ) {
        Text("Back", color = TextPrimary)
      }
    },
  )
}

@Composable
fun StatusBannerCard(
  message: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
  actionLabel: String? = null,
  onAction: (() -> Unit)? = null,
) {
  Card(
    modifier = modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = accentColor.copy(alpha = 0.12f)),
    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
    shape = RoundedCornerShape(12.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = TextPrimary,
        modifier = Modifier.weight(1f),
      )
      if (actionLabel != null && onAction != null) {
        Spacer(Modifier.width(12.dp))
        OutlinedButton(onClick = onAction, border = BorderStroke(1.dp, accentColor)) {
          Text(actionLabel, color = accentColor)
        }
      }
    }
  }
}

fun fileIconForName(fileName: String): ImageVector {
  val lower = fileName.lowercase()
  return when {
    lower.endsWith(".kt") ||
      lower.endsWith(".java") ||
      lower.endsWith(".js") ||
      lower.endsWith(".ts") ||
      lower.endsWith(".py") ||
      lower.endsWith(".cpp") ||
      lower.endsWith(".c") ||
      lower.endsWith(".rs") -> Icons.Default.Code
    lower.endsWith(".json") || lower.endsWith(".xml") || lower.endsWith(".yaml") || lower.endsWith(".yml") ->
      Icons.Default.DataObject
    lower.endsWith(".md") || lower.endsWith(".txt") -> Icons.Default.Description
    lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".webp") || lower.endsWith(".svg") ->
      Icons.Default.Image
    lower.endsWith(".gradle") || lower.endsWith(".kts") || lower.endsWith(".properties") || lower.startsWith(".") ->
      Icons.Default.Settings
    else -> Icons.AutoMirrored.Filled.InsertDriveFile
  }
}

fun formatBytes(bytes: Long): String {
  if (bytes < 1024L) return "$bytes B"
  val kb = bytes / 1024.0
  if (kb < 1024.0) return String.format("%.1f KB", kb)
  val mb = kb / 1024.0
  return String.format("%.2f MB", mb)
}
