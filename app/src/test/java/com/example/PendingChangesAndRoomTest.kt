package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ZipExplorerDatabase
import com.example.data.repository.PendingChangesRepositoryImpl
import com.example.domain.model.ChangeStatus
import com.example.domain.model.RepoTreeNode
import com.example.domain.usecase.TreeBuilder
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PendingChangesAndRoomTest {

  private lateinit var context: Context
  private lateinit var db: ZipExplorerDatabase
  private lateinit var repo: PendingChangesRepositoryImpl

  @Before
  fun setup() {
    context = ApplicationProvider.getApplicationContext()
    db = Room.inMemoryDatabaseBuilder(context, ZipExplorerDatabase::class.java).allowMainThreadQueries().build()
    repo = PendingChangesRepositoryImpl(context, db.pendingChangeDao())
  }

  @After
  fun tearDown() {
    db.close()
  }

  @Test
  fun `tracks added modified deleted changes and isolates accounts`() = runTest {
    repo.stageAddedFile("alice", "alice/demo", "main", "src/new.kt", "fun ok() = 1".toByteArray())
    repo.stageModifiedTextFile("alice", "alice/demo", "main", "README.md", "sha1", "Updated")
    repo.stageDeletedFile("alice", "alice/demo", "main", "old.js", "sha2")
    repo.stageAddedFile("bob", "bob/other", "main", "bob.txt", "hi".toByteArray())

    val aliceChanges = repo.getChangesForRepoBranch("alice", "alice/demo", "main")
    assertEquals(3, aliceChanges.size)
    assertEquals(ChangeStatus.ADDED, aliceChanges.first { it.filePath == "src/new.kt" }.changeType)
    assertEquals(ChangeStatus.MODIFIED, aliceChanges.first { it.filePath == "README.md" }.changeType)
    assertEquals(ChangeStatus.DELETED, aliceChanges.first { it.filePath == "old.js" }.changeType)

    assertEquals(1, repo.getPendingCount("bob"))

    // Undo deletion restores file
    repo.undoChange("alice", "alice/demo", "main", "old.js")
    assertEquals(2, repo.getPendingCount("alice"))
  }

  @Test
  fun `folder deletion marks all nested files as deleted and merges into tree`() = runTest {
    val remote =
      listOf(
        TreeBuilder.RawTreeEntry("src/a.kt", 10, remoteSha = "s1"),
        TreeBuilder.RawTreeEntry("src/nested/b.kt", 20, remoteSha = "s2"),
        TreeBuilder.RawTreeEntry("README.md", 30, remoteSha = "s3"),
      )
    val initialTree = TreeBuilder.mergeRemoteWithPendingChanges(remote, emptyList())
    val srcFolder = initialTree.filterIsInstance<RepoTreeNode.FolderNode>().first { it.name == "src" }
    val nestedFiles = TreeBuilder.collectAllFilePathsUnderFolder(initialTree, srcFolder.path)

    repo.stageDeletedFolder("alice", "alice/demo", "main", nestedFiles)
    val pending = repo.getChangesForRepoBranch("alice", "alice/demo", "main")
    assertEquals(2, pending.size)
    assertTrue(pending.all { it.changeType == ChangeStatus.DELETED })

    val merged = TreeBuilder.mergeRemoteWithPendingChanges(remote, pending)
    val mergedSrc = merged.filterIsInstance<RepoTreeNode.FolderNode>().first { it.name == "src" }
    assertEquals(ChangeStatus.DELETED, mergedSrc.changeStatus)
  }
}
