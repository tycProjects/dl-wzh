package com.example.export

import android.content.Context
import android.net.Uri
import com.example.model.NovaErrorItem
import com.example.model.NovaProject
import com.example.model.ProjectFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object NovaExportManager {

    private val SECRET_PATTERNS = listOf(
        Regex("""AIza[0-9A-Za-z\-_]{20,}"""),
        Regex("""sk-[0-9A-Za-z]{20,}"""),
        Regex("""GEMINI_API_KEY\s*=\s*["']?[A-Za-z0-9\-_]{10,}["']?""")
    )

    fun sanitizeZipPath(rawPath: String): String? {
        val normalized = rawPath.replace('\\', '/').trim().trimStart('/')
        if (normalized.isBlank()) return null
        val segments = normalized.split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return null
        if (segments.any { it == "." || it == ".." }) return null
        return segments.joinToString("/")
    }

    fun redactSecrets(content: String): String {
        var sanitized = content
        SECRET_PATTERNS.forEach { pattern ->
            sanitized = sanitized.replace(pattern, "[REDACTED_SECRET]")
        }
        return sanitized
    }

    fun buildReadmeMarkdown(project: NovaProject): String = buildString {
        appendLine("# ${project.name.ifBlank { "Nova Generated App" }}")
        appendLine()
        appendLine(project.description.ifBlank { project.analysis.summary.ifBlank { "Generated with Nova Builder." } })
        appendLine()
        appendLine("## Category")
        appendLine("- **Type:** ${project.category}")
        appendLine("- **AI Model:** ${project.activeModel}")
        appendLine()
        if (project.analysis.mainFeatures.isNotEmpty()) {
            appendLine("## Key Features")
            project.analysis.mainFeatures.forEach { appendLine("- $it") }
            appendLine()
        }
        if (project.architecture.folderTree.isNotBlank()) {
            appendLine("## Project Structure")
            appendLine("```")
            appendLine(project.architecture.folderTree)
            appendLine("```")
            appendLine()
        }
        appendLine("## Local Usage")
        appendLine("Open `index.html` in any modern desktop or mobile browser. No backend build step is required for static web components.")
        appendLine()
        appendLine("## Security Note")
        appendLine("API secrets are never embedded in exported archives. Configure server-side proxies for production external API calls.")
    }

    fun buildArchitectureMarkdown(project: NovaProject): String = buildString {
        val arch = project.architecture
        appendLine("# Architecture Plan — ${project.name}")
        appendLine()
        appendLine("## Pattern")
        appendLine(arch.pattern.ifBlank { "Modular Client-Side MVC" })
        appendLine()
        appendLine("## Folder Tree")
        appendLine("```")
        appendLine(arch.folderTree.ifBlank { project.files.joinToString("\n") { it.path } })
        appendLine("```")
        appendLine()
        if (arch.fileResponsibilities.isNotEmpty()) {
            appendLine("## File Responsibilities")
            arch.fileResponsibilities.forEach { (file, resp) ->
                appendLine("- **$file**: $resp")
            }
            appendLine()
        }
        appendLine("## Data Flow")
        appendLine(arch.dataFlow.ifBlank { "Unidirectional state updates with local persistence." })
        appendLine()
        appendLine("## State Management")
        appendLine(arch.stateManagementPlan.ifBlank { "Centralized state store + reactive DOM updates." })
        appendLine()
        appendLine("## Error Handling & Testing")
        appendLine(arch.errorHandlingStrategy.ifBlank { "Try/catch boundaries with user-facing recovery alerts." })
        appendLine()
        appendLine(arch.testingStrategy.ifBlank { "Manual responsive viewport verification & automated syntax validation." })
    }

    fun buildProjectConfigJson(project: NovaProject): String = JSONObject().apply {
        put("name", project.name)
        put("category", project.category)
        put("model", project.activeModel)
        put("stage", project.generationStage)
        put("filesCount", project.files.size)
        put("filePaths", JSONArray(project.files.map { it.path }))
    }.toString(2)

    fun buildErrorReportText(errors: List<NovaErrorItem>): String = buildString {
        appendLine("# NOVA AI BUILDER — ERROR REPORT")
        appendLine("Total Errors: ${errors.size}")
        appendLine()
        errors.forEachIndexed { idx, err ->
            appendLine("## ${idx + 1}. ${err.title}")
            appendLine(err.formatFullReport())
            appendLine()
        }
    }

    fun bundleStandaloneHtml(project: NovaProject): String {
        val htmlFile = project.files.firstOrNull { it.path.equals("index.html", ignoreCase = true) }
            ?: project.files.firstOrNull { it.path.endsWith(".html", ignoreCase = true) }

        if (htmlFile == null) {
            return """
                <!DOCTYPE html>
                <html lang="en">
                <head><meta charset="UTF-8"><meta name="viewport" content="width=device-width, initial-scale=1.0"><title>${escapeHtml(project.name)}</title></head>
                <body style="font-family:sans-serif;background:#070B14;color:#F1F5F9;padding:24px;">
                  <h1>${escapeHtml(project.name.ifBlank { "No Preview Available" })}</h1>
                  <p>No index.html file was found in this project.</p>
                </body>
                </html>
            """.trimIndent()
        }

        val cssContent = project.files
            .filter { it.path.endsWith(".css", ignoreCase = true) }
            .joinToString("\n\n") { "/* ${it.path} */\n${redactSecrets(it.content)}" }

        val jsContent = project.files
            .filter { it.path.endsWith(".js", ignoreCase = true) }
            .joinToString("\n\n") { "// ${it.path}\n${redactSecrets(it.content)}" }

        var html = redactSecrets(htmlFile.content)
        // Strip external relative stylesheet/script links that we inline
        html = html.replace(Regex("""<link[^>]+rel=["']stylesheet["'][^>]*href=["'](?!https?://)[^"']+["'][^>]*>""", RegexOption.IGNORE_CASE), "")
        html = html.replace(Regex("""<script[^>]+src=["'](?!https?://)[^"']+["'][^>]*>\s*</script>""", RegexOption.IGNORE_CASE), "")

        if (cssContent.isNotBlank()) {
            val styleTag = "<style>\n$cssContent\n</style>"
            html = if (html.contains("</head>", ignoreCase = true)) {
                html.replaceFirst(Regex("</head>", RegexOption.IGNORE_CASE), "$styleTag\n</head>")
            } else {
                "$styleTag\n$html"
            }
        }
        if (jsContent.isNotBlank()) {
            val scriptTag = "<script>\n$jsContent\n</script>"
            html = if (html.contains("</body>", ignoreCase = true)) {
                html.replaceFirst(Regex("</body>", RegexOption.IGNORE_CASE), "$scriptTag\n</body>")
            } else {
                "$html\n$scriptTag"
            }
        }
        return html
    }

    fun buildZipBytes(
        project: NovaProject,
        selectedPaths: Set<String>?,
        includeReadme: Boolean,
        includeArchitecture: Boolean,
        errors: List<NovaErrorItem> = emptyList(),
        includeErrorReport: Boolean = false
    ): Result<ByteArray> = runCatching {
        val baos = ByteArrayOutputStream()
        val filesToExport: List<ProjectFile> = if (selectedPaths.isNullOrEmpty()) {
            project.files
        } else {
            project.files.filter { it.path in selectedPaths }
        }
        require(filesToExport.isNotEmpty()) { "No project files selected for ZIP export." }

        val rootFolder = project.name
            .lowercase()
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .ifBlank { "nova-project" }

        val writtenPaths = mutableSetOf<String>()

        ZipOutputStream(baos).use { zos ->
            filesToExport.forEach { file ->
                val cleanPath = sanitizeZipPath(file.path)
                    ?: throw IllegalArgumentException("Blocked unsafe file path during ZIP export: ${file.path}")
                val entryPath = "$rootFolder/$cleanPath"
                if (writtenPaths.add(entryPath)) {
                    zos.putNextEntry(ZipEntry(entryPath))
                    zos.write(redactSecrets(file.content).toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }

            if (includeReadme && writtenPaths.add("$rootFolder/README.md")) {
                zos.putNextEntry(ZipEntry("$rootFolder/README.md"))
                zos.write(buildReadmeMarkdown(project).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            if (includeArchitecture && writtenPaths.add("$rootFolder/ARCHITECTURE.md")) {
                zos.putNextEntry(ZipEntry("$rootFolder/ARCHITECTURE.md"))
                zos.write(buildArchitectureMarkdown(project).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            val configPath = "$rootFolder/nova.config.json"
            if (writtenPaths.add(configPath)) {
                zos.putNextEntry(ZipEntry(configPath))
                zos.write(buildProjectConfigJson(project).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            if (includeErrorReport && errors.isNotEmpty()) {
                val errPath = "$rootFolder/ERROR_REPORT.md"
                if (writtenPaths.add(errPath)) {
                    zos.putNextEntry(ZipEntry(errPath))
                    zos.write(buildErrorReportText(errors).toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }
            }
        }

        val bytes = baos.toByteArray()
        require(bytes.size >= 22) { "Generated ZIP archive was empty or corrupt." }
        bytes
    }

    fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream: OutputStream ->
            stream.write(bytes)
            stream.flush()
        } ?: error("Unable to open output destination.")
    }

    fun createShareableCacheFile(context: Context, fileName: String, bytes: ByteArray): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
        return File(exportDir, safeName).apply {
            writeBytes(bytes)
        }
    }

    fun loadAssetBytes(context: Context, assetName: String): Result<ByteArray> = runCatching {
        context.assets.open(assetName).use { it.readBytes() }
    }

    private fun escapeHtml(text: String): String =
        text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
}
