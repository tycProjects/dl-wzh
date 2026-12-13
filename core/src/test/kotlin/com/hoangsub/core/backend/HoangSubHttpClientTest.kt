package com.hoangsub.core.backend

import com.hoangsub.core.json.JsonExt
import com.hoangsub.core.model.Cue
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.util.concurrent.TimeUnit

class HoangSubHttpClientTest {

    private lateinit var server: MockWebServer
    private var tokenStyle = TokenStyle.BEARER
    private lateinit var client: HoangSubHttpClient
    private val requestedAuth = mutableListOf<String?>()

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        tokenStyle = TokenStyle.BEARER
        requestedAuth.clear()
        client = HoangSubHttpClient(
            baseUrl = server.url("/").toString(),
            tokenProvider = { "secret-token" },
            tokenStyle = { tokenStyle },
            sleeper = { },
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    private fun json(body: String, code: Int = 200): MockResponse =
        MockResponse()
            .setResponseCode(code)
            .setHeader("Content-Type", "application/json")
            .setBody(body)

    @Test
    fun `status does not require token`() {
        server.enqueue(json("""{"service":"hoang-sub","version":"1.0.0","authorized":false}"""))
        val result = client.status()
        assertTrue(result is ApiResult.Ok)
        val status = result.valueOrNull()!!
        assertEquals("hoang-sub", status.service)
        assertEquals("1.0.0", status.version)
        assertEquals(false, status.authorized)
        val request = server.takeRequest()
        assertEquals("/api/status", request.path)
        assertEquals(null, request.getHeader("Authorization"))
    }

    @Test
    fun `providers use bearer token and parse kinds`() {
        server.enqueue(
            json("""{"tts":[{"id":"vbee","name":"Vbee"}],"asr":["faster-whisper"]}"""),
        )
        val providers = client.providers().valueOrNull()!!
        assertEquals(2, providers.size)
        assertTrue(providers.any { it.id == "vbee" && it.kind == "tts" })
        val request = server.takeRequest()
        assertEquals("Bearer secret-token", request.getHeader("Authorization"))
    }

    @Test
    fun `maps 401 into unauthorized error with backend message`() {
        server.enqueue(
            json(
                """{"error":{"code":"unauthorized","message":"Token không đúng hoặc chưa nhập."}}""",
                code = 401,
            ),
        )
        val result = client.projects()
        val error = result.errorOrNull()!!
        assertEquals(ErrorKind.UNAUTHORIZED, error.kind)
        assertEquals("Token không đúng hoặc chưa nhập.", error.message)
        assertEquals(false, error.retryable)
    }

    @Test
    fun `retries server errors then succeeds`() {
        server.enqueue(json("""{"error":{"message":"cold start"}}""", code = 503))
        server.enqueue(json("""{"voices":[{"id":"v1","name":"Giọng 1"}]}"""))
        val result = client.voices("vbee", "vi")
        assertEquals(1, result.valueOrNull()!!.size)
        assertEquals(2, server.requestCount)
        val first = server.takeRequest()
        val second = server.takeRequest()
        assertEquals("/api/tts/voices?provider=vbee&language=vi", first.path)
        assertEquals("/api/tts/voices?provider=vbee&language=vi", second.path)
    }

    @Test
    fun `detects working token header`() {
        tokenStyle = TokenStyle.BEARER
        server.enqueue(json("""{"error":{"message":"Token không đúng"}}""", code = 401))
        server.enqueue(json("""[]"""))
        val style = client.detectTokenStyle("abc").valueOrNull()!!
        assertEquals(TokenStyle.X_API_TOKEN, style)
        assertEquals("Bearer abc", server.takeRequest().getHeader("Authorization"))
        assertEquals("abc", server.takeRequest().getHeader("X-API-Token"))
    }

    @Test
    fun `translate sends expected json body`() {
        server.enqueue(json("""{"job_id":"job-1","status":"queued"}""", code = 202))
        val cues = listOf(
            Cue(1, 0, 1500, "Xin chào"),
            Cue(2, 1500, 3000, "Thế giới"),
        )
        val result = client.translate(
            projectId = "p1",
            targetLang = "en",
            sourceLang = "vi",
            style = "natural",
            segments = cues,
        )
        assertEquals("job-1", result.valueOrNull()!!.jobId)
        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/translate", request.path)
        val body = JsonExt.parse(request.body.readUtf8())!!
        assertEquals("p1", JsonExt.run { body.stringAny("project_id") })
        assertEquals("en", JsonExt.run { body.stringAny("target_lang") })
        val segments = JsonExt.run { body.arrayAny("segments") }
        assertNotNull(segments)
        assertEquals(2, segments!!.size)
    }

    @Test
    fun `rejects empty translate before calling network`() {
        val result = client.translate("p1", "en", "vi", "natural", emptyList())
        assertEquals(ErrorKind.CLIENT, result.errorOrNull()!!.kind)
        assertEquals(0, server.requestCount)
    }

    @Test
    fun `parses job status and segments`() {
        server.enqueue(
            json(
                """
                {"job_id":"j9","status":"completed","progress":100,
                 "result":{"language":"zh","segments":[
                   {"start_ms":0,"end_ms":1200,"text":"你好"}]}}
                """.trimIndent(),
            ),
        )
        val job = client.job("j9").valueOrNull()!!
        assertTrue(job.completed)
        assertEquals("zh", job.language)
        assertEquals("你好", job.segments.first().text)
        assertEquals("/api/jobs/j9", server.takeRequest().path)
    }

    @Test
    fun `upload chunk sends offset and bytes`() {
        server.enqueue(json("""{"received":1024,"total":2048,"file_id":"f1"}"""))
        val bytes = ByteArray(1024) { (it % 251).toByte() }
        val result = client.uploadChunk("upload-1", 1024, bytes, knownTotal = 2048)
        val progress = result.valueOrNull()!!
        assertEquals(2048L, progress.uploadedBytes)
        assertEquals(2048L, progress.totalBytes)
        assertEquals("f1", progress.fileId)
        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/api/upload/upload-1?offset=1024", request.path)
        assertEquals(1024, request.bodySize)
        assertEquals("application/octet-stream", request.getHeader("Content-Type"))
    }

    @Test
    fun `download writes file with progress`() {
        val content = ByteArray(64 * 1024) { (it % 250).toByte() }
        server.enqueue(
            MockResponse()
                .setResponseCode(200)
                .setHeader("Content-Type", "video/mp4")
                .setBody(okio.Buffer().write(content)),
        )
        val dir = createTempDir()
        val target = File(dir, "video.mp4")
        val updates = mutableListOf<Long>()
        val result = client.download(
            "file-1",
            target,
            onProgress = { downloaded, _ -> updates += downloaded },
        )
        assertTrue(result is ApiResult.Ok)
        assertEquals(content.size.toLong(), target.length())
        assertTrue(updates.isNotEmpty())
        assertEquals("/api/files/file-1", server.takeRequest().path)
        dir.deleteRecursively()
    }

    @Test
    fun `poll job stops on completed`() {
        server.enqueue(json("""{"job_id":"p","status":"processing","progress":10}"""))
        server.enqueue(json("""{"job_id":"p","status":"processing","progress":70}"""))
        server.enqueue(json("""{"job_id":"p","status":"completed","segments":[{"start_ms":0,"end_ms":1000,"text":"ok"}]}"""))
        val seen = mutableListOf<Int?>()
        val result = client.pollJob("p", initialIntervalMs = 1, maxIntervalMs = 2, onUpdate = { seen += it.progress })
        assertTrue(result.valueOrNull()!!.completed)
        assertEquals(3, seen.size)
        assertEquals(10, seen[0])
        assertEquals(70, seen[1])
        assertEquals(3, server.requestCount)
    }

    @Test
    fun `timeout maps to retryable error`() {
        server.enqueue(MockResponse().setSocketPolicy(okhttp3.mockwebserver.SocketPolicy.NO_RESPONSE))
        val fastClient = HoangSubHttpClient(
            baseUrl = server.url("/").toString(),
            tokenProvider = { "t" },
            tokenStyle = { TokenStyle.BEARER },
            client = okhttp3.OkHttpClient.Builder()
                .readTimeout(150, TimeUnit.MILLISECONDS)
                .build(),
            sleeper = { },
        )
        val result = fastClient.projects()
        assertEquals(ErrorKind.TIMEOUT, result.errorOrNull()!!.kind)
        assertEquals(true, result.errorOrNull()!!.retryable)
    }
}
