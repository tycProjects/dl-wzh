package com.hoangsub.core.backend

import com.hoangsub.core.json.JsonExt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BackendParsingTest {

    @Test
    fun `normalizes statuses used by the backend`() {
        assertEquals("completed", BackendParsing.normalizeStatus("SUCCESS"))
        assertEquals("completed", BackendParsing.normalizeStatus("done"))
        assertEquals("failed", BackendParsing.normalizeStatus("cancelled"))
        assertEquals("processing", BackendParsing.normalizeStatus("translating"))
        assertEquals("queued", BackendParsing.normalizeStatus("pending"))
        assertEquals("unknown", BackendParsing.normalizeStatus(null))
    }

    @Test
    fun `parses segments with millisecond fields`() {
        val root = JsonExt.parse(
            """
            {"segments":[
              {"id":1,"start_ms":1000,"end_ms":3500,"text":"Xin chào"},
              {"id":2,"start_ms":4000,"end_ms":6000,"translated_text":"Tạm biệt"}
            ]}
            """.trimIndent(),
        )!!
        val cues = BackendParsing.parseSegments(root)
        assertEquals(2, cues.size)
        assertEquals(1000L, cues[0].startMs)
        assertEquals(3500L, cues[0].endMs)
        assertEquals("Tạm biệt", cues[1].text)
    }

    @Test
    fun `parses segments with seconds and timecode strings`() {
        val root = JsonExt.parse(
            """
            {"result":{"subtitles":[
              {"start":1.5,"end":3.0,"text":"A"},
              {"start":"00:00:04,000","end":"00:00:05.500","text":"B"}
            ]}}
            """.trimIndent(),
        )!!
        val cues = BackendParsing.parseSegments(root)
        assertEquals(2, cues.size)
        assertEquals(1500L, cues[0].startMs)
        assertEquals(3000L, cues[0].endMs)
        assertEquals(4000L, cues[1].startMs)
        assertEquals(5500L, cues[1].endMs)
    }

    @Test
    fun `treats a payload with segments but no status as completed`() {
        val job = BackendParsing.parseJob(
            JsonExt.parse("""{"job_id":"j1","segments":[{"start_ms":0,"end_ms":1000,"text":"Hi"}]}""")!!,
        )
        assertEquals("completed", job.status)
        assertEquals("j1", job.jobId)
    }

    @Test
    fun `parses progress in percent and decimal`() {
        val job = BackendParsing.parseJob(JsonExt.parse("""{"status":"processing","progress":0.42}""")!!)
        assertEquals(42, job.progress)
        assertEquals("processing", job.status)
        assertNull(job.jobId)
    }

    @Test
    fun `extracts backend error messages`() {
        val message = BackendParsing.parseErrorText(
            """{"error":{"code":"unauthorized","message":"Token không đúng hoặc chưa nhập."}}""",
        )
        assertEquals("Token không đúng hoặc chưa nhập.", message)

        val validation = BackendParsing.parseErrorText(
            """{"detail":[{"loc":["body","file_id"],"msg":"field required","type":"value_error"}]}""",
        )
        assertNotNull(validation)
        assertTrue(validation!!.contains("field required"))
    }

    @Test
    fun `parses voices from list of objects`() {
        val voices = BackendParsing.parseVoices(
            JsonExt.parse(
                """{"voices":[
                  {"id":"vi_female","name":"Nữ miền Bắc","language":"vi","provider":"vbee"},
                  {"voice_id":"en_male","display_name":"English Male","lang":"en"}
                ]}""",
            )!!,
        )
        assertEquals(2, voices.size)
        assertEquals("vi_female", voices[0].id)
        assertEquals("Nữ miền Bắc", voices[0].name)
        assertEquals("en", voices[1].language)
    }

    @Test
    fun `parses providers grouped by kind`() {
        val providers = BackendParsing.parseProviders(
            JsonExt.parse(
                """{"tts":["vbee","edge"],"asr":[{"id":"faster-whisper","name":"Faster Whisper"}]}""",
            )!!,
        )
        assertEquals(3, providers.size)
        assertTrue(providers.any { it.id == "vbee" && it.kind == "tts" })
        assertTrue(providers.any { it.id == "faster-whisper" && it.kind == "asr" })
    }

    @Test
    fun `parses upload init with chunk size`() {
        val init = BackendParsing.parseUploadInit(
            JsonExt.parse(
                """{"upload_id":"u1","chunk_size":4194304,"file_id":"aabbccddeeff00112233445566778899"}""",
            )!!,
        )
        assertEquals("u1", init.uploadId)
        assertEquals(4_194_304L, init.chunkSize)
        assertEquals("aabbccddeeff00112233445566778899", init.fileId)
    }
}
