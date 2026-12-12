package com.example.domain.usecase

import com.example.data.zip.ZipProcessor
import com.example.domain.model.ChangeStatus
import com.example.domain.model.ExtractedZipFile
import com.example.domain.model.PendingChange
import com.example.domain.model.RepoTreeNode

object TreeBuilder {

  data class RawTreeEntry(
    val path: String,
    val sizeBytes: Long,
    val remoteSha: String? = null,
    val localStagingPath: String? = null,
    val changeStatus: ChangeStatus = ChangeStatus.UNCHANGED,
    val isTextFile: Boolean = ZipProcessor.isTextExtension(path),
  )

  fun fromExtractedFiles(
    files: List<ExtractedZipFile>,
    deletedPaths: Set<String> = emptySet(),
  ): List<RepoTreeNode> {
    val entries =
      files.map { file ->
        RawTreeEntry(
          path = file.relativePath,
          sizeBytes = file.sizeBytes,
          localStagingPath = file.stagingPath,
          changeStatus = if (file.relativePath in deletedPaths) ChangeStatus.DELETED else ChangeStatus.ADDED,
          isTextFile = file.isTextFile,
        )
      }
    return buildHierarchy(entries)
  }

  fun mergeRemoteWithPendingChanges(
    remoteEntries: List<RawTreeEntry>,
    pendingChanges: List<PendingChange>,
  ): List<RepoTreeNode> {
    val pendingByPath = pendingChanges.associateBy { it.filePath }
    val merged = linkedMapOf<String, RawTreeEntry>()

    for (remote in remoteEntries) {
      val pending = pendingByPath[remote.path]
      if (pending != null) {
        merged[remote.path] =
          remote.copy(
            sizeBytes = if (pending.changeType == ChangeStatus.DELETED) remote.sizeBytes else pending.sizeBytes,
            localStagingPath = pending.localStagingPath,
            changeStatus = pending.changeType,
          )
      } else {
        merged[remote.path] = remote
      }
    }

    for (pending in pendingChanges) {
      if (!merged.containsKey(pending.filePath)) {
        merged[pending.filePath] =
          RawTreeEntry(
            path = pending.filePath,
            sizeBytes = pending.sizeBytes,
            remoteSha = pending.originalSha,
            localStagingPath = pending.localStagingPath,
            changeStatus = pending.changeType,
            isTextFile = ZipProcessor.isTextExtension(pending.filePath),
          )
      }
    }

    return buildHierarchy(merged.values.toList())
  }

  fun buildHierarchy(entries: List<RawTreeEntry>): List<RepoTreeNode> {
    class MutableFolder(val path: String, val name: String, val depth: Int) {
      val subfolders = linkedMapOf<String, MutableFolder>()
      val files = mutableListOf<RepoTreeNode.FileNode>()
    }

    val root = MutableFolder(path = "", name = "", depth = -1)

    for (entry in entries.sortedBy { it.path.lowercase() }) {
      val parts = entry.path.split('/').filter { it.isNotEmpty() }
      if (parts.isEmpty()) continue
      var cursor = root
      for (i in 0 until parts.size - 1) {
        val folderName = parts[i]
        val folderPath = parts.subList(0, i + 1).joinToString("/")
        cursor =
          cursor.subfolders.getOrPut(folderName) {
            MutableFolder(path = folderPath, name = folderName, depth = i)
          }
      }
      val fileName = parts.last()
      cursor.files.add(
        RepoTreeNode.FileNode(
          path = entry.path,
          name = fileName,
          depth = parts.size - 1,
          changeStatus = entry.changeStatus,
          sizeBytes = entry.sizeBytes,
          remoteSha = entry.remoteSha,
          localStagingPath = entry.localStagingPath,
          isTextFile = entry.isTextFile,
        )
      )
    }

    fun freeze(folder: MutableFolder): Pair<List<RepoTreeNode>, Int> {
      val children = mutableListOf<RepoTreeNode>()
      var count = 0
      for (sub in folder.subfolders.values.sortedBy { it.name.lowercase() }) {
        val (subChildren, subCount) = freeze(sub)
        val allDeleted = subChildren.isNotEmpty() && subChildren.all { it.changeStatus == ChangeStatus.DELETED }
        val allAdded = subChildren.isNotEmpty() && subChildren.all { it.changeStatus == ChangeStatus.ADDED }
        val folderStatus =
          when {
            allDeleted -> ChangeStatus.DELETED
            allAdded -> ChangeStatus.ADDED
            subChildren.any { it.changeStatus != ChangeStatus.UNCHANGED } -> ChangeStatus.MODIFIED
            else -> ChangeStatus.UNCHANGED
          }
        children.add(
          RepoTreeNode.FolderNode(
            path = sub.path,
            name = sub.name,
            depth = sub.depth,
            changeStatus = folderStatus,
            children = subChildren,
            fileCount = subCount,
          )
        )
        count += subCount
      }
      val sortedFiles = folder.files.sortedBy { it.name.lowercase() }
      children.addAll(sortedFiles)
      count += sortedFiles.size
      return children to count
    }

    return freeze(root).first
  }

  fun collectAllFilePathsUnderFolder(nodes: List<RepoTreeNode>, folderPath: String): List<RepoTreeNode.FileNode> {
    val result = mutableListOf<RepoTreeNode.FileNode>()
    fun walk(list: List<RepoTreeNode>) {
      for (node in list) {
        when (node) {
          is RepoTreeNode.FolderNode -> walk(node.children)
          is RepoTreeNode.FileNode -> {
            if (node.path == folderPath || node.path.startsWith("$folderPath/")) {
              result.add(node)
            }
          }
        }
      }
    }
    walk(nodes)
    return result
  }
}
