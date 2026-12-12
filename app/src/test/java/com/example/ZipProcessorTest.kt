package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.AppErrorException
import com.example.data.zip.ZipProcessor
import com.example.data.zip.ZipSecurityLimits
import com.example.domain.model.AppError
import com.example.domain.model.RepoTreeNode
import com.example.domain.usecase.TreeBuilder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ZipProcessorTest {

  private fun createZipBytes(entries: List<Pair<String, ByteArray>>): ByteArray {
    val baos = ByteArrayOutputStream()
    ZipOutputStream(baos).use { zos ->
      for ((name, bytes) in entries) {
        zos.putNextEntry(ZipEntry(name))
        if (!name.endsWith("/")) {
          zos.write(bytes)
        }
        zos.closeEntry()
      }
    }
    return baos.toByteArray()
  }

  @Test
  fun `extracts nested zip and preserves folder hierarchy`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val processor = ZipProcessor(context)
    val staging = File(context.cacheDir, "zip_test_hierarchy").apply { deleteRecursively() }

    val zipBytes =
      createZipBytes(
        listOf(
          "my-project/src/index.js" to "console.log('hi');".toByteArray(),
          "my-project/src/app.js" to "export const app = 1;".toByteArray(),
          "my-project/README.md" to "# Hello".toByteArray(),
        )
      )

    val extracted = com.example.data.zip.ZipStreamExtractor.extractStreamSafely(ByteArrayInputStream(zipBytes), staging)
    assertEquals(3, extracted.size)

    val tree = TreeBuilder.fromExtractedFiles(extracted)
    val rootFolder = tree.single() as RepoTreeNode.FolderNode
    assertEquals("my-project", rootFolder.name)
    val srcFolder = rootFolder.children.filterIsInstance<RepoTreeNode.FolderNode>().single()
    assertEquals("src", srcFolder.name)
    assertEquals(2, srcFolder.children.size)

    staging.deleteRecursively()
  }

  @Test
  fun `blocks zip slip path traversal entries`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val processor = ZipProcessor(context)
    val staging = File(context.cacheDir, "zip_test_slip").apply { deleteRecursively() }

    val traversalPaths = listOf("../evil.txt", "/etc/passwd", "C:\\Windows\\win.ini", "a/../../b.txt")
    for (badPath in traversalPaths) {
      val zipBytes = createZipBytes(listOf(badPath to "bad".toByteArray()))
      try {
        com.example.data.zip.ZipStreamExtractor.extractStreamSafely(ByteArrayInputStream(zipBytes), staging)
        fail("Expected PathTraversalBlocked for $badPath")
      } catch (ex: AppErrorException) {
        assertTrue(ex.appError is AppError.PathTraversalBlocked)
      }
    }
    staging.deleteRecursively()
  }

  @Test
  fun `rejects malformed non-zip payload`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val processor = ZipProcessor(context)
    val staging = File(context.cacheDir, "zip_test_malformed").apply { deleteRecursively() }

    try {
      com.example.data.zip.ZipStreamExtractor.extractStreamSafely(ByteArrayInputStream("NOT A ZIP FILE".toByteArray()), staging)
      fail("Expected InvalidZipArchive")
    } catch (ex: AppErrorException) {
      assertTrue(ex.appError is AppError.InvalidZipArchive)
    }
    staging.deleteRecursively()
  }

  @Test
  fun `enforces decompression size limits`() = runTest {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val processor = ZipProcessor(context)
    val staging = File(context.cacheDir, "zip_test_bomb").apply { deleteRecursively() }

    val zipBytes = createZipBytes(listOf("big.txt" to ByteArray(2048) { 'A'.code.toByte() }))
    try {
      com.example.data.zip.ZipStreamExtractor.extractStreamSafely(
        ByteArrayInputStream(zipBytes),
        staging,
        ZipSecurityLimits(maxSingleFileBytes = 512L),
      )
      fail("Expected FileTooLarge")
    } catch (ex: AppErrorException) {
      assertTrue(ex.appError is AppError.FileTooLarge)
    }
    staging.deleteRecursively()
  }
}
