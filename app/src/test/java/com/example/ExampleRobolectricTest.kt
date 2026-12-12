package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.NovaTemplates
import com.example.export.NovaExportManager
import com.example.model.ChatMessage
import com.example.model.NovaErrorItem
import com.example.model.NovaJsonCodec
import com.example.model.NovaProject
import com.example.model.ProjectFile
import com.example.model.ProjectVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Nova Builder", appName)
    }

    @Test
    fun `bundled standalone HTML asset exists and exceeds 200 KiB minimum`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val bytes = NovaExportManager.loadAssetBytes(context, "NOVA-AI-BUILDER-ULTIMATE.html").getOrThrow()
        assertTrue("Expected >= 204800 bytes, got ${bytes.size}", bytes.size >= 204_800)
        val text = bytes.toString(Charsets.UTF_8)
        assertTrue(text.contains("NOVA AI BUILDER"))
    }

    @Test
    fun `zip export creates valid readable archive with redacted secrets`() {
        val tpl = NovaTemplates.allTemplates.first()
        val project = NovaProject(
            id = "proj_test",
            name = "Aether Chat",
            category = tpl.category,
            prompt = tpl.prompt,
            files = tpl.files + ProjectFile(
                path = "scripts/env.js",
                content = "const token = 'AIzaSyD9876543210abcdefghijklmno';",
                language = "javascript"
            )
        )
        val zipBytes = NovaExportManager.buildZipBytes(
            project = project,
            selectedPaths = null,
            includeReadme = true,
            includeArchitecture = true,
            errors = listOf(
                NovaErrorItem(id = "e1", title = "Sample", explanation = "Test explanation")
            ),
            includeErrorReport = true
        ).getOrThrow()

        val entries = mutableMapOf<String, String>()
        ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries[entry.name] = zis.readBytes().toString(Charsets.UTF_8)
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        assertTrue(entries.keys.any { it.endsWith("/index.html") })
        assertTrue(entries.keys.any { it.endsWith("/README.md") })
        assertTrue(entries.keys.any { it.endsWith("/ARCHITECTURE.md") })
        assertTrue(entries.keys.any { it.endsWith("/nova.config.json") })
        assertTrue(entries.keys.any { it.endsWith("/ERROR_REPORT.md") })

        val envContent = entries.entries.first { it.key.endsWith("/scripts/env.js") }.value
        assertFalse(envContent.contains("AIzaSyD"))
        assertTrue(envContent.contains("[REDACTED_SECRET]"))
    }

    @Test
    fun `NovaJsonCodec round-trips analysis, architecture, files, chat, and versions`() {
        val tpl = NovaTemplates.allTemplates[1]
        val analysisJson = NovaJsonCodec.encodeAnalysis(tpl.analysis)
        val decodedAnalysis = NovaJsonCodec.decodeAnalysis(analysisJson)
        assertEquals(tpl.analysis.summary, decodedAnalysis.summary)
        assertEquals(tpl.analysis.mainFeatures, decodedAnalysis.mainFeatures)

        val archJson = NovaJsonCodec.encodeArchitecture(tpl.architecture)
        val decodedArch = NovaJsonCodec.decodeArchitecture(archJson)
        assertEquals(tpl.architecture.pattern, decodedArch.pattern)

        val filesJson = NovaJsonCodec.encodeFiles(tpl.files)
        val decodedFiles = NovaJsonCodec.decodeFiles(filesJson)
        assertEquals(tpl.files.size, decodedFiles.size)

        val chat = listOf(ChatMessage("m1", "user", "modify", "Add dark mode", timestampLabel = "10:00"))
        val decodedChat = NovaJsonCodec.decodeChat(NovaJsonCodec.encodeChat(chat))
        assertEquals(1, decodedChat.size)
        assertEquals("Add dark mode", decodedChat.first().text)

        val versions = listOf(
            ProjectVersion(
                id = "v1",
                label = "Initial",
                timestampLabel = "now",
                changedFiles = listOf("index.html"),
                files = tpl.files
            )
        )
        val decodedVersions = NovaJsonCodec.decodeVersions(NovaJsonCodec.encodeVersions(versions))
        assertEquals(1, decodedVersions.size)
        assertEquals(tpl.files.size, decodedVersions.first().files.size)
    }
}
