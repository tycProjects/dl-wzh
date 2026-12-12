package com.example

import com.example.ai.NovaAiEngine
import com.example.data.NovaTemplates
import com.example.export.NovaExportManager
import com.example.model.ErrorCategory
import com.example.model.NovaProject
import com.example.model.NovaSection
import com.example.model.ProjectFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NovaCoreUnitTest {

    @Test
    fun `studio exposes all 14 navigation sections and 12 error categories`() {
        assertEquals(14, NovaSection.entries.size)
        assertEquals(12, ErrorCategory.entries.size)
    }

    @Test
    fun `verified model catalog avoids deprecated gemini-2_5-pro`() {
        val engine = NovaAiEngine()
        val ids = engine.verifiedFirebaseModels.map { it.id }
        assertTrue(ids.contains("gemini-4-hydrogen"))
        assertTrue(ids.contains("gemini-3.5-flash-lite"))
        assertFalse(ids.any { it.contains("gemini-2.5-pro") || it.contains("1.5-") })
    }

    @Test
    fun `sanitizeZipPath blocks traversal attacks and normalizes valid paths`() {
        assertNull(NovaExportManager.sanitizeZipPath("../secret.txt"))
        assertNull(NovaExportManager.sanitizeZipPath("scripts/../../etc/passwd"))
        assertNull(NovaExportManager.sanitizeZipPath("."))
        assertNull(NovaExportManager.sanitizeZipPath("   "))
        assertEquals("styles/main.css", NovaExportManager.sanitizeZipPath("/styles\\main.css"))
    }

    @Test
    fun `redactSecrets strips API key patterns`() {
        val leaked = "const key = 'AIzaSyD9876543210abcdefghijklmno';\nGEMINI_API_KEY=my_secret_123456"
        val clean = NovaExportManager.redactSecrets(leaked)
        assertFalse(clean.contains("AIzaSyD"))
        assertFalse(clean.contains("my_secret_123456"))
        assertTrue(clean.contains("[REDACTED_SECRET]"))
    }

    @Test
    fun `all 12 starter templates include multi-file structure and pass validation`() {
        val engine = NovaAiEngine()
        val templates = NovaTemplates.allTemplates
        assertEquals(12, templates.size)
        templates.forEach { tpl ->
            assertTrue("Template ${tpl.title} should have >=3 files", tpl.files.size >= 3)
            assertTrue("Template ${tpl.title} missing index.html", tpl.files.any { it.path == "index.html" })
            val issues = engine.validateProjectFiles(tpl.files)
            val errors = issues.filter { it.severity == "ERROR" }
            assertTrue("Template ${tpl.title} had validation errors: $errors", errors.isEmpty())
        }
    }

    @Test
    fun `validator flags hardcoded keys and unbalanced CSS braces`() {
        val engine = NovaAiEngine()
        val badFiles = listOf(
            ProjectFile(path = "scripts/app.js", content = "const k = 'AIzaSyD9876543210abcdefghijklmno';", language = "javascript"),
            ProjectFile(path = "styles/main.css", content = "body { color: white;", language = "css")
        )
        val issues = engine.validateProjectFiles(badFiles)
        assertTrue(issues.any { it.severity == "ERROR" && it.filePath == "scripts/app.js" })
        assertTrue(issues.any { it.severity == "ERROR" && it.filePath == "styles/main.css" })
    }

    @Test
    fun `bundleStandaloneHtml inlines css and js and redacts secrets`() {
        val tpl = NovaTemplates.allTemplates.first()
        val project = NovaProject(
            id = "p1",
            name = tpl.title,
            category = tpl.category,
            prompt = tpl.prompt,
            files = tpl.files + ProjectFile(
                path = "scripts/leak.js",
                content = "const k='AIzaSyD9876543210abcdefghijklmno';",
                language = "javascript"
            )
        )
        val bundled = NovaExportManager.bundleStandaloneHtml(project)
        assertTrue(bundled.contains("<style>"))
        assertTrue(bundled.contains("<script>"))
        assertFalse(bundled.contains("AIzaSyD"))
    }
}
