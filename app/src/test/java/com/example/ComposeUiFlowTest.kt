package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.domain.model.ChangeStatus
import com.example.domain.model.RepoTreeNode
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.FolderTreeList
import com.example.ui.components.PendingDeleteTarget
import com.example.ui.screens.GitHubLoginScreen
import com.example.ui.theme.ZipExplorerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComposeUiFlowTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `login screen renders ZipExplorer and Continue with GitHub button`() {
    var clicked = false
    composeTestRule.setContent {
      ZipExplorerTheme {
        GitHubLoginScreen(
          isOAuthConfigured = true,
          isBusy = false,
          errorMessage = null,
          onContinueWithGitHub = { clicked = true },
          onDismissError = {},
        )
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("ZipExplorer").assertIsDisplayed()
    composeTestRule.onNodeWithTag("continue_with_github_button").performClick()
    assertTrue(clicked)
  }

  @Test
  fun `file delete X requires confirmation Back preserves and Delete marks deleted`() {
    var fileStatus by mutableStateOf(ChangeStatus.UNCHANGED)
    composeTestRule.setContent {
      ZipExplorerTheme {
        var target by remember { mutableStateOf<PendingDeleteTarget?>(null) }
        val fileNode =
          RepoTreeNode.FileNode(
            path = "index.js",
            name = "index.js",
            depth = 0,
            changeStatus = fileStatus,
            sizeBytes = 128,
            isTextFile = true,
          )
        FolderTreeList(
          nodes = listOf(fileNode),
          expandedFolders = emptySet(),
          onToggleFolder = {},
          onFileClick = {},
          onRequestDeleteFile = { target = PendingDeleteTarget.FileTarget(it) },
        )
        target?.let {
          DeleteConfirmationDialog(
            target = it,
            onDismissBack = { target = null },
            onConfirmDelete = {
              fileStatus = ChangeStatus.DELETED
              target = null
            },
          )
        }
      }
    }

    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("delete_file_index.js").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Delete this file?").assertIsDisplayed()
    composeTestRule.onNodeWithTag("cancel_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ChangeStatus.UNCHANGED, fileStatus)

    composeTestRule.onNodeWithTag("delete_file_index.js").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("confirm_delete_button").performClick()
    composeTestRule.waitForIdle()
    assertEquals(ChangeStatus.DELETED, fileStatus)
  }
}
