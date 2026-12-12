package com.example

import android.content.Context
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.security.CryptoManager
import com.example.core.security.KeystoreCryptoManager
import com.example.core.security.TokenStorage
import com.example.data.local.RepoBranchSnapshotEntity
import com.example.data.local.ZipExplorerDatabase
import com.example.data.remote.AppErrorException
import com.example.data.remote.GitHubApiService
import com.example.data.remote.GitHubAuthInterceptor
import com.example.data.remote.OAuthBackendService
import com.example.data.repository.AuthRepositoryImpl
import com.example.data.repository.GitHubProjectRepositoryImpl
import com.example.data.repository.PendingChangesRepositoryImpl
import com.example.domain.model.AppError
import com.example.domain.model.AuthSession
import com.example.domain.model.GitHubUser
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubIntegrationMockWebServerTest {

  private lateinit var server: MockWebServer
  private lateinit var db: ZipExplorerDatabase
  private lateinit var fakeTokenStorage: InMemoryTokenStorage
  private lateinit var gitHubApi: GitHubApiService
  private lateinit var oAuthBackend: OAuthBackendService
  private lateinit var projectRepo: GitHubProjectRepositoryImpl
  private lateinit var pendingRepo: PendingChangesRepositoryImpl
  private lateinit var authRepo: AuthRepositoryImpl

  private class InMemoryTokenStorage : TokenStorage {
    private val _session = MutableStateFlow<AuthSession?>(null)
    override val sessionFlow: Flow<AuthSession?> = _session
    private var pendingAttempt: Pair<String, String>? = null
    private val branches = mutableMapOf<String, String>()

    override suspend fun getAccessToken(): String? = _session.value?.accessToken

    override suspend fun getCurrentSession(): AuthSession? = _session.value

    override suspend fun saveSession(session: AuthSession) {
      _session.value = session
    }

    override suspend fun clearSession() {
      _session.value = null
      pendingAttempt = null
    }

    override suspend fun savePendingOAuthAttempt(state: String, codeVerifier: String) {
      pendingAttempt = state to codeVerifier
    }

    override suspend fun consumePendingOAuthAttempt(): Pair<String, String>? =
      pendingAttempt.also { pendingAttempt = null }

    override suspend fun saveLastSelectedBranch(repoFullName: String, branch: String) {
      branches[repoFullName] = branch
    }

    override suspend fun getLastSelectedBranch(repoFullName: String): String? =
      branches[repoFullName]
  }

  @Before
  fun setup() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    server = MockWebServer()
    server.start()

    db = Room.inMemoryDatabaseBuilder(context, ZipExplorerDatabase::class.java).allowMainThreadQueries().build()
    fakeTokenStorage = InMemoryTokenStorage()

    val json = Json {
      ignoreUnknownKeys = true
      isLenient = true
      encodeDefaults = true
    }

    val client =
      OkHttpClient.Builder().addInterceptor(GitHubAuthInterceptor(fakeTokenStorage)).build()

    val retrofit =
      Retrofit.Builder()
        .baseUrl(server.url("/"))
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()

    gitHubApi = retrofit.create(GitHubApiService::class.java)
    oAuthBackend = retrofit.create(OAuthBackendService::class.java)
    projectRepo =
      GitHubProjectRepositoryImpl(gitHubApi, db.projectDao(), db.pendingChangeDao())
    pendingRepo = PendingChangesRepositoryImpl(context, db.pendingChangeDao())
    authRepo = AuthRepositoryImpl(fakeTokenStorage, KeystoreCryptoManager(), gitHubApi, oAuthBackend)
  }

  @After
  fun tearDown() {
    server.shutdown()
    db.close()
  }

  @Test
  fun `create repository and push pending add and delete changes via Git Data API`() = runTest {
    fakeTokenStorage.saveSession(
      AuthSession(
        accessToken = "gho_mock_token",
        tokenType = "bearer",
        scope = "repo",
        expiresAtMs = 0L,
        user = GitHubUser(1L, "alice", "Alice", "", "https://github.com/alice"),
      )
    )

    // 1. Create repository response
    server.enqueue(
      MockResponse()
        .setResponseCode(201)
        .setBody(
          """{"id":101,"name":"demo-zip","full_name":"alice/demo-zip","description":"test","private":true,"default_branch":"main","updated_at":"2026-12-11T00:00:00Z","html_url":"https://github.com/alice/demo-zip","owner":{"login":"alice"},"size":1}"""
        )
    )

    val created = projectRepo.createRepository("demo-zip", "test", isPrivate = true).getOrThrow()
    assertEquals("alice/demo-zip", created.fullName)
    assertTrue(created.isPrivate)

    val createReq = server.takeRequest()
    assertEquals("POST", createReq.method)
    assertEquals("/user/repos", createReq.path)
    assertEquals("Bearer gho_mock_token", createReq.getHeader("Authorization"))

    // 2. Stage local addition and deletion against snapshot head1
    db.pendingChangeDao()
      .upsertBranchSnapshot(
        RepoBranchSnapshotEntity(
          key = "alice|alice/demo-zip|main",
          accountLogin = "alice",
          repoFullName = "alice/demo-zip",
          branch = "main",
          baseCommitSha = "head1",
        )
      )
    pendingRepo.stageAddedFile("alice", "alice/demo-zip", "main", "src/new.txt", "hello".toByteArray())
    pendingRepo.stageDeletedFile("alice", "alice/demo-zip", "main", "old.txt", "oldsha")

    val changes = pendingRepo.getChangesForRepoBranch("alice", "alice/demo-zip", "main")

    // Enqueue Git Data API sequence: getBranchRef -> getCommit -> getGitTree -> createBlob -> createTree -> createCommit -> updateBranchRef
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
      MockResponse()
        .setBody("""{"sha":"commit2","html_url":"https://github.com/alice/demo-zip/commit/commit2"}""")
    )
    server.enqueue(MockResponse().setBody("""{"ref":"refs/heads/main","object":{"sha":"commit2"}}"""))

    val pushResult =
      projectRepo
        .pushPendingChanges("alice", "alice", "demo-zip", "main", "Add new and remove old", changes)
        .getOrThrow()

    assertEquals("commit2", pushResult.commitSha)
    assertEquals(1, pushResult.updatedCount)
    assertEquals(1, pushResult.deletedCount)

    // Verify requests: specifically inspect createTree payload to ensure old.txt was omitted and src/new.txt included
    repeat(4) { server.takeRequest() } // ref, commit, tree, createBlob
    val createTreeBody = server.takeRequest().body.readUtf8()
    assertTrue(createTreeBody.contains("src/new.txt"))
    assertTrue(createTreeBody.contains("README.md"))
    assertFalse(createTreeBody.contains("old.txt"))
  }

  @Test
  fun `detects remote push conflict when head sha changed`() = runTest {
    db.pendingChangeDao()
      .upsertBranchSnapshot(
        RepoBranchSnapshotEntity(
          key = "alice|alice/demo|main",
          accountLogin = "alice",
          repoFullName = "alice/demo",
          branch = "main",
          baseCommitSha = "expected_sha_1",
        )
      )
    pendingRepo.stageAddedFile("alice", "alice/demo", "main", "a.txt", "1".toByteArray())
    val changes = pendingRepo.getChangesForRepoBranch("alice", "alice/demo", "main")

    server.enqueue(MockResponse().setBody("""{"ref":"refs/heads/main","object":{"sha":"remote_moved_sha_2"}}"""))

    val result = projectRepo.pushPendingChanges("alice", "alice", "demo", "main", "msg", changes)
    assertTrue(result.isFailure)
    val ex = result.exceptionOrNull() as AppErrorException
    assertTrue(ex.appError is AppError.PushConflict)
  }

  @Test
  fun `rejects oauth callback with mismatched state and preserves other account changes on switch`() = runTest {
    fakeTokenStorage.savePendingOAuthAttempt("expected_state_123", "verifier_12345678901234567890123456789012")
    val badUri = Uri.parse("zipexplorer://oauth/callback?code=abc&state=tampered_state")
    val res = authRepo.handleOAuthCallback(badUri)
    assertTrue(res.isFailure)
    assertTrue((res.exceptionOrNull() as AppErrorException).appError is AppError.Unauthorized)

    // Account switching clears active session while preserving Alice's pending changes in Room
    fakeTokenStorage.saveSession(
      AuthSession("tok1", "bearer", "repo", 0L, GitHubUser(1L, "alice", "Alice", "", ""))
    )
    pendingRepo.stageAddedFile("alice", "alice/r", "main", "keep.txt", "x".toByteArray())
    authRepo.signOut()
    assertNull(fakeTokenStorage.getCurrentSession())
    assertEquals(1, pendingRepo.getPendingCount("alice"))
  }

  @Test
  fun `maps 401 unauthorized and 403 rate limit responses accurately`() = runTest {
    server.enqueue(MockResponse().setResponseCode(401).setBody("""{"message":"Bad credentials"}"""))
    val r1 = projectRepo.refreshRepositories("alice")
    assertTrue((r1.exceptionOrNull() as AppErrorException).appError is AppError.Unauthorized)

    server.enqueue(
      MockResponse()
        .setResponseCode(403)
        .addHeader("X-RateLimit-Remaining", "0")
        .setBody("""{"message":"API rate limit exceeded"}""")
    )
    val r2 = projectRepo.refreshRepositories("alice")
    assertTrue((r2.exceptionOrNull() as AppErrorException).appError is AppError.RateLimited)
  }
}
