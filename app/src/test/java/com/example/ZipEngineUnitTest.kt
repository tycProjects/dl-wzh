package com.example

import com.example.core.config.AppConfig
import com.example.data.local.CachedProjectEntity
import com.example.data.local.PendingChangeDao
import com.example.data.local.PendingChangeEntity
import com.example.data.local.ProjectDao
import com.example.data.local.RepoBranchSnapshotEntity
import com.example.data.remote.AppErrorException
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubAuthInterceptor
import com.example.data.repository.GitHubProjectRepositoryImpl
import com.example.data.zip.ZipProcessor
import com.example.data.zip.ZipSecurityLimits
import com.example.domain.model.AppError
import com.example.domain.model.ChangeStatus
import com.example.domain.model.PendingChange
import com.example.domain.model.RepoTreeNode
import com.example.domain.usecase.TreeBuilder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

class ZipEngineUnitTest {

  private lateinit var tempDir: File

  @Before
  fun setup() {
    tempDir = Files.createTempDirectory("zip_unit_test").toFile()
  }

  @After
  fun tearDown() {
    tempDir.deleteRecursively()
  }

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
  fun extractsNestedZipAndPreservesFolderHierarchy() = runTest {
    val staging = File(tempDir, "nested")
    val zipBytes =
      createZipBytes(
        listOf(
          "my-project/src/index.js" to "console.log('hi');".toByteArray(),
          "my-project/src/app.js" to "export const app = 1;".toByteArray(),
          "my-project/README.md" to "# Hello".toByteArray(),
        )
      )

    val extracted =
      com.example.data.zip.ZipStreamExtractor.extractStreamSafely(
        ByteArrayInputStream(zipBytes),
        staging,
      )
    assertEquals(3, extracted.size)

    val tree = TreeBuilder.fromExtractedFiles(extracted)
    val rootFolder = tree.single() as RepoTreeNode.FolderNode
    assertEquals("my-project", rootFolder.name)
    val srcFolder = rootFolder.children.filterIsInstance<RepoTreeNode.FolderNode>().single()
    assertEquals("src", srcFolder.name)
    assertEquals(2, srcFolder.children.size)
  }

  @Test
  fun blocksZipSlipPathTraversalAttacks() = runTest {
    val staging = File(tempDir, "slip")
    val traversalPaths = listOf("../evil.txt", "/etc/passwd", "C:\\Windows\\win.ini", "a/../../b.txt")
    for (badPath in traversalPaths) {
      val zipBytes = createZipBytes(listOf(badPath to "bad".toByteArray()))
      try {
        com.example.data.zip.ZipStreamExtractor.extractStreamSafely(
          ByteArrayInputStream(zipBytes),
          staging,
        )
        fail("Expected PathTraversalBlocked for $badPath")
      } catch (ex: AppErrorException) {
        assertTrue(ex.appError is AppError.PathTraversalBlocked)
      }
    }
  }

  @Test
  fun rejectsMalformedZipArchive() = runTest {
    val staging = File(tempDir, "malformed")
    try {
      com.example.data.zip.ZipStreamExtractor.extractStreamSafely(
        ByteArrayInputStream("NOT A ZIP".toByteArray()),
        staging,
      )
      fail("Expected InvalidZipArchive")
    } catch (ex: AppErrorException) {
      assertTrue(ex.appError is AppError.InvalidZipArchive)
    }
  }

  @Test
  fun enforcesDecompressionLimits() = runTest {
    val staging = File(tempDir, "bomb")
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
  }

  @Test
  fun validatesRepositoryNamesAccordingToGitHubRules() {
    assertNull(AppConfig.validateRepositoryName("my-repo_1.0"))
    assertNotNull(AppConfig.validateRepositoryName(""))
    assertNotNull(AppConfig.validateRepositoryName(".."))
    assertNotNull(AppConfig.validateRepositoryName("repo.git"))
    assertNotNull(AppConfig.validateRepositoryName("bad repo name!"))
  }

  @Test
  fun mergesRemoteTreeWithPendingAddModifyDeleteAndFolderDelete() {
    val remote =
      listOf(
        TreeBuilder.RawTreeEntry("src/a.kt", 10, remoteSha = "s1"),
        TreeBuilder.RawTreeEntry("src/nested/b.kt", 20, remoteSha = "s2"),
        TreeBuilder.RawTreeEntry("README.md", 30, remoteSha = "s3"),
      )
    val pending =
      listOf(
        PendingChange(1L, "alice", "alice/demo", "main", "src/a.kt", ChangeStatus.DELETED, "s1"),
        PendingChange(2L, "alice", "alice/demo", "main", "src/nested/b.kt", ChangeStatus.DELETED, "s2"),
        PendingChange(3L, "alice", "alice/demo", "main", "README.md", ChangeStatus.MODIFIED, "s3"),
        PendingChange(4L, "alice", "alice/demo", "main", "new.txt", ChangeStatus.ADDED, null),
      )

    val merged = TreeBuilder.mergeRemoteWithPendingChanges(remote, pending)
    val srcFolder = merged.filterIsInstance<RepoTreeNode.FolderNode>().first { it.name == "src" }
    assertEquals(ChangeStatus.DELETED, srcFolder.changeStatus)

    val readme = merged.filterIsInstance<RepoTreeNode.FileNode>().first { it.name == "README.md" }
    assertEquals(ChangeStatus.MODIFIED, readme.changeStatus)

    val added = merged.filterIsInstance<RepoTreeNode.FileNode>().first { it.name == "new.txt" }
    assertEquals(ChangeStatus.ADDED, added.changeStatus)
  }
}

class GitHubApiMockWebServerUnitTest {

  private lateinit var server: MockWebServer
  private lateinit var tempDir: File
  private lateinit var projectDao: InMemoryProjectDao
  private lateinit var pendingDao: InMemoryPendingChangeDao
  private lateinit var gitHubRepo: GitHubProjectRepositoryImpl

  private class InMemoryProjectDao : ProjectDao {
    private val items = MutableStateFlow<List<CachedProjectEntity>>(emptyList())

    override fun observeProjects(accountLogin: String): Flow<List<CachedProjectEntity>> =
      items.map { list -> list.filter { it.accountLogin == accountLogin } }

    override fun observeRecentProjects(accountLogin: String, limit: Int): Flow<List<CachedProjectEntity>> =
      items.map { list -> list.filter { it.accountLogin == accountLogin }.take(limit) }

    override suspend fun upsertProjects(projects: List<CachedProjectEntity>) {
      val map = items.value.associateBy { it.accountLogin to it.fullName }.toMutableMap()
      projects.forEach { map[it.accountLogin to it.fullName] = it }
      items.value = map.values.toList()
    }

    override suspend fun touchProject(accountLogin: String, fullName: String, timestamp: Long) {}

    override suspend fun clearForAccount(accountLogin: String) {
      items.value = items.value.filterNot { it.accountLogin == accountLogin }
    }
  }

  private class InMemoryPendingChangeDao : PendingChangeDao {
    private val changes = MutableStateFlow<List<PendingChangeEntity>>(emptyList())
    private val snapshots = mutableMapOf<String, RepoBranchSnapshotEntity>()

    override fun observeChangesForRepoBranch(
      accountLogin: String,
      repoFullName: String,
      branch: String,
    ): Flow<List<PendingChangeEntity>> =
      changes.map { list ->
        list.filter {
          it.accountLogin == accountLogin && it.repoFullName == repoFullName && it.branch == branch
        }
      }

    override fun observeAllChangesForAccount(accountLogin: String): Flow<List<PendingChangeEntity>> =
      changes.map { list -> list.filter { it.accountLogin == accountLogin } }

    override suspend fun getChangesForRepoBranch(
      accountLogin: String,
      repoFullName: String,
      branch: String,
    ): List<PendingChangeEntity> =
      changes.value.filter {
        it.accountLogin == accountLogin && it.repoFullName == repoFullName && it.branch == branch
      }

    override fun observePendingCount(accountLogin: String): Flow<Int> =
      changes.map { list -> list.count { it.accountLogin == accountLogin } }

    override suspend fun getPendingCount(accountLogin: String): Int =
      changes.value.count { it.accountLogin == accountLogin }

    override suspend fun upsertChange(entity: PendingChangeEntity): Long {
      changes.value = changes.value + entity
      return 1L
    }

    override suspend fun deleteChange(
      accountLogin: String,
      repoFullName: String,
      branch: String,
      filePath: String,
    ) {
      changes.value =
        changes.value.filterNot {
          it.accountLogin == accountLogin &&
            it.repoFullName == repoFullName &&
            it.branch == branch &&
            it.filePath == filePath
        }
    }

    override suspend fun clearRepoBranch(accountLogin: String, repoFullName: String, branch: String) {
      changes.value =
        changes.value.filterNot {
          it.accountLogin == accountLogin && it.repoFullName == repoFullName && it.branch == branch
        }
    }

    override suspend fun upsertBranchSnapshot(snapshot: RepoBranchSnapshotEntity) {
      snapshots[snapshot.key] = snapshot
    }

    override suspend fun getBranchSnapshot(key: String): RepoBranchSnapshotEntity? = snapshots[key]
  }

  @Before
  fun setup() {
    tempDir = Files.createTempDirectory("gh_mock_test").toFile()
    server = MockWebServer().apply { start() }
    projectDao = InMemoryProjectDao()
    pendingDao = InMemoryPendingChangeDao()

    val json = Json {
      ignoreUnknownKeys = true
      isLenient = true
      encodeDefaults = true
    }

    val tokenStorage =
      object : com.example.core.security.TokenStorage {
        override val sessionFlow: Flow<com.example.domain.model.AuthSession?> = MutableStateFlow(null)
        override suspend fun getAccessToken(): String = "gho_test_token"
        override suspend fun getCurrentSession() = null
        override suspend fun saveSession(session: com.example.domain.model.AuthSession) {}
        override suspend fun clearSession() {}
        override suspend fun savePendingOAuthAttempt(state: String, codeVerifier: String) {}
        override suspend fun consumePendingOAuthAttempt() = null
        override suspend fun saveLastSelectedBranch(repoFullName: String, branch: String) {}
        override suspend fun getLastSelectedBranch(repoFullName: String) = null
      }

    val client = OkHttpClient.Builder().addInterceptor(GitHubAuthInterceptor(tokenStorage)).build()
    val api =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(GitHubApiService::class.java)

    gitHubRepo = GitHubProjectRepositoryImpl(api, projectDao, pendingDao)
  }

  @After
  fun tearDown() {
    server.shutdown()
    tempDir.deleteRecursively()
  }

  @Test
  fun createsRepositoryAndUploadsAndDeletesViaGitDataApi() = runTest {
    server.enqueue(
      MockResponse()
        .setResponseCode(201)
        .setBody(
          """{"id":101,"name":"demo-zip","full_name":"alice/demo-zip","description":"test","private":true,"default_branch":"main","updated_at":"2026-12-11T00:00:00Z","html_url":"https://github.com/alice/demo-zip","owner":{"login":"alice"},"size":1}"""
        )
    )
    val created = gitHubRepo.createRepository("demo-zip", "test", isPrivate = true).getOrThrow()
    assertEquals("alice/demo-zip", created.fullName)
    assertTrue(created.isPrivate)
    val createReq = server.takeRequest()
    assertEquals("POST", createReq.method)
    assertEquals("/user/repos", createReq.path)
    assertEquals("Bearer gho_test_token", createReq.getHeader("Authorization"))

    pendingDao.upsertBranchSnapshot(
      RepoBranchSnapshotEntity("alice|alice/demo-zip|main", "alice", "alice/demo-zip", "main", "head1")
    )
    val stagedFile = File(tempDir, "new.txt").apply { writeText("hello") }
    val changes =
      listOf(
        PendingChange(
          1L,
          "alice",
          "alice/demo-zip",
          "main",
          "src/new.txt",
          ChangeStatus.ADDED,
          null,
          stagedFile.absolutePath,
          5L,
        ),
        PendingChange(2L, "alice", "alice/demo-zip", "main", "old.txt", ChangeStatus.DELETED, "oldsha"),
      )

    server.enqueue(MockResponse().setBody("""{"ref":"refs/heads/main","object":{"sha":"head1"}}"""))
    server.enqueue(MockResponse().setBody("""{"sha":"head1","commit":{"message":"init","tree":{"sha":"tree1"}}}"""))
    server.enqueue(
      MockResponse()
        .setBody(
          """{"sha":"tree1","tree":[{"path":"README.md","mode":"100644","type":"blob","sha":"readme_sha"},{"path":"old.txt","mode":"100644","type":"blob","sha":"oldsha"}]}"""
        )
    )
    server.enqueue(MockResponse().setBody("""{"sha":"new_blob_sha"}"""))
    server.enqueue(MockResponse().setBody("""{"sha":"new_tree_sha","tree":[]}"""))
    server.enqueue(
      MockResponse().setBody("""{"sha":"commit2","html_url":"https://github.com/alice/demo-zip/commit/commit2"}""")
    )
    server.enqueue(MockResponse().setBody("""{"ref":"refs/heads/main","object":{"sha":"commit2"}}"""))

    val pushRes =
      gitHubRepo
        .pushPendingChanges("alice", "alice", "demo-zip", "main", "Sync changes", changes)
        .getOrThrow()

    assertEquals("commit2", pushRes.commitSha)
    assertEquals(1, pushRes.updatedCount)
    assertEquals(1, pushRes.deletedCount)

    repeat(4) { server.takeRequest() }
    val createTreeBody = server.takeRequest().body.readUtf8()
    assertTrue(createTreeBody.contains("src/new.txt"))
    assertTrue(createTreeBody.contains("README.md"))
    assertFalse(createTreeBody.contains("old.txt"))
  }

  @Test
  fun detectsRemoteBranchConflictOnPush() = runTest {
    pendingDao.upsertBranchSnapshot(
      RepoBranchSnapshotEntity("alice|alice/demo|main", "alice", "alice/demo", "main", "expected_sha_1")
    )
    val stagedFile = File(tempDir, "a.txt").apply { writeText("1") }
    val changes =
      listOf(
        PendingChange(1L, "alice", "alice/demo", "main", "a.txt", ChangeStatus.ADDED, null, stagedFile.absolutePath, 1L)
      )

    server.enqueue(MockResponse().setBody("""{"ref":"refs/heads/main","object":{"sha":"remote_moved_sha_2"}}"""))
    val res = gitHubRepo.pushPendingChanges("alice", "alice", "demo", "main", "msg", changes)
    assertTrue(res.isFailure)
    assertTrue((res.exceptionOrNull() as AppErrorException).appError is AppError.PushConflict)
  }

  @Test
  fun mapsUnauthorizedAndRateLimitResponses() = runTest {
    server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"Bad credentials"}"""))
    val r1 = gitHubRepo.refreshRepositories("alice")
    assertTrue((r1.exceptionOrNull() as AppErrorException).appError is AppError.Unauthorized)

    server.enqueue(
      MockResponse()
        .setResponseCode(403)
        .addHeader("X-RateLimit-Remaining", "0")
        .setBody("""{"message":"API rate limit exceeded"}""")
    )
    val r2 = gitHubRepo.refreshRepositories("alice")
    assertTrue((r2.exceptionOrNull() as AppErrorException).appError is AppError.RateLimited)
  }
}

private object FakeContextStub {
  fun create(): android.content.Context {
    val loader = FakeContextStub::class.java.classLoader
    return java.lang.reflect.Proxy.newProxyInstance(
      loader,
      arrayOf(android.content.Context::class.java),
    ) { _, _, _ -> null } as android.content.Context
  }
}
