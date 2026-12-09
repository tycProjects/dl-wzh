package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.ai.AiGeneratedFile
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream

enum class RawZipKind(val labelId: String) {
    HTML_WEB_BUNDLE("Paket Web / HTML5"),
    RAW_APK_BUNDLE("Raw APK Bundle (Siap Sign)"),
    GRADLE_ANDROID_PROJECT("Proyek Gradle Android"),
    GENERIC_ARCHIVE("Arsip ZIP Umum")
}

data class ZipEntryPreview(
    val path: String,
    val sizeBytes: Long
)

data class AnalyzedZip(
    val sourceName: String,
    val sourceUri: Uri,
    val kind: RawZipKind,
    val totalFiles: Int,
    val totalUncompressedBytes: Long,
    val entriesPreview: List<ZipEntryPreview>,
    val commonRootPrefix: String,
    val entryHtmlPath: String?,
    val hasGradleFiles: Boolean,
    val hasBinaryManifestAndDex: Boolean,
    val detectedAppName: String?,
    val detectedPackageName: String?,
    val detectedVersionName: String?
)

data class StagedZipWorkspace(
    val rootDir: File,
    val allRelativePaths: List<String>,
    val editableFiles: List<AiGeneratedFile>,
    val totalBytes: Long,
    val skippedLargeTextCount: Int
)

object ZipAnalyzer {

    private const val MAX_SINGLE_ENTRY_BYTES = Long.MAX_VALUE
    private const val MAX_TOTAL_BYTES = Long.MAX_VALUE
    private const val MAX_METADATA_CAPTURE_BYTES = 2L * 1024L * 1024L

    /**
     * Streams through the ZIP archive without holding binary payloads in heap memory,
     * making analysis safe for 50 MB - 200 MB+ archives.
     */
    fun analyze(
        context: Context,
        uri: Uri,
        maxSingleEntryBytes: Long = MAX_SINGLE_ENTRY_BYTES,
        maxTotalBytes: Long = MAX_TOTAL_BYTES,
        bufferSizeBytes: Int = 32768
    ): AnalyzedZip {
        val fileName = resolveFileName(context, uri)
        val paths = mutableListOf<ZipEntryPreview>()
        var totalBytes = 0L
        var indexHtmlData: ByteArray? = null
        var binaryManifestData: ByteArray? = null
        var gradleBuildText: String? = null
        var stringsXmlText: String? = null
        var sourceManifestText: String? = null

        val bufSize = bufferSizeBytes.coerceIn(8192, 65536)
        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                val buf = ByteArray(bufSize)
                var totalRead = 0L
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory) {
                        val cleanName = sanitizeZipPath(entry.name)
                        if (cleanName.isNotEmpty()) {
                            val lower = cleanName.lowercase()
                            val needsMetadataCapture =
                                (lower.endsWith("index.html") && (indexHtmlData == null || cleanName.length < 40)) ||
                                    cleanName == "AndroidManifest.xml" ||
                                    (lower.endsWith("app/build.gradle.kts") || lower.endsWith("app/build.gradle") || lower == "build.gradle.kts" || lower == "build.gradle") ||
                                    lower.endsWith("res/values/strings.xml") ||
                                    lower.endsWith("src/main/androidmanifest.xml")

                            val metaOut = if (needsMetadataCapture) ByteArrayOutputStream() else null
                            var entryRead = 0L
                            var metaOverflow = false

                            while (true) {
                                val r = zis.read(buf)
                                if (r <= 0) break
                                entryRead += r
                                totalRead += r
                                if (entryRead > maxSingleEntryBytes || totalRead > maxTotalBytes) {
                                    throw IllegalStateException("Ukuran arsip ZIP melebihi batas kapasitas penyimpanan.")
                                }
                                if (metaOut != null && !metaOverflow) {
                                    if (entryRead <= MAX_METADATA_CAPTURE_BYTES) {
                                        metaOut.write(buf, 0, r)
                                    } else {
                                        metaOverflow = true
                                    }
                                }
                            }

                            paths.add(ZipEntryPreview(cleanName, entryRead))
                            totalBytes += entryRead

                            if (metaOut != null && !metaOverflow) {
                                val bytes = metaOut.toByteArray()
                                if (lower.endsWith("index.html") && (indexHtmlData == null || cleanName.length < 40)) {
                                    indexHtmlData = bytes
                                }
                                if (cleanName == "AndroidManifest.xml" && isBinaryXml(bytes)) {
                                    binaryManifestData = bytes
                                }
                                if ((lower.endsWith("app/build.gradle.kts") || lower.endsWith("app/build.gradle") || lower == "build.gradle.kts" || lower == "build.gradle") && gradleBuildText == null) {
                                    gradleBuildText = bytes.toString(Charsets.UTF_8)
                                }
                                if (lower.endsWith("res/values/strings.xml") && stringsXmlText == null) {
                                    stringsXmlText = bytes.toString(Charsets.UTF_8)
                                }
                                if (lower.endsWith("src/main/androidmanifest.xml") && sourceManifestText == null) {
                                    sourceManifestText = bytes.toString(Charsets.UTF_8)
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
        } ?: throw IllegalStateException("Tidak dapat membuka file ZIP yang dipilih.")

        if (paths.isEmpty()) {
            throw IllegalStateException("File ZIP kosong atau tidak valid.")
        }

        val allNames = paths.map { it.path }
        val hasBinaryManifest = binaryManifestData != null
        val hasDex = allNames.any { it.equals("classes.dex", ignoreCase = true) || it.matches(Regex("classes\\d+\\.dex", RegexOption.IGNORE_CASE)) }
        val hasGradle = allNames.any {
            val l = it.lowercase()
            l.endsWith("build.gradle") || l.endsWith("build.gradle.kts") || l.endsWith("settings.gradle") || l.endsWith("settings.gradle.kts")
        }

        val commonPrefix = findCommonRootPrefix(allNames)
        val strippedNames = allNames.map { it.removePrefix(commonPrefix) }

        val htmlCandidates = strippedNames.filter {
            val l = it.lowercase()
            l.endsWith("index.html") || l.endsWith("index.htm")
        }.sortedBy { it.length }
        val fallbackHtml = strippedNames.filter { it.lowercase().endsWith(".html") || it.lowercase().endsWith(".htm") }.minByOrNull { it.length }
        val entryHtml = htmlCandidates.firstOrNull() ?: fallbackHtml

        val kind = when {
            hasBinaryManifest && hasDex -> RawZipKind.RAW_APK_BUNDLE
            hasGradle -> RawZipKind.GRADLE_ANDROID_PROJECT
            entryHtml != null -> RawZipKind.HTML_WEB_BUNDLE
            else -> RawZipKind.GENERIC_ARCHIVE
        }

        var detectedAppName: String? = null
        var detectedPackage: String? = null
        var detectedVersion: String? = null

        if (kind == RawZipKind.HTML_WEB_BUNDLE && indexHtmlData != null) {
            val htmlStr = indexHtmlData!!.toString(Charsets.UTF_8)
            val titleMatch = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)).find(htmlStr)
            detectedAppName = titleMatch?.groupValues?.getOrNull(1)?.trim()?.take(28)?.ifBlank { null }
        }

        if (kind == RawZipKind.RAW_APK_BUNDLE && binaryManifestData != null) {
            val strings = AxmlEmitter.extractStringsFromBinaryXml(binaryManifestData!!)
            detectedPackage = strings.firstOrNull { it.contains('.') && !it.startsWith("android.") && !it.startsWith("http") && !it.contains('/') && !it.contains(' ') }
            detectedVersion = strings.firstOrNull { it.matches(Regex("\\d+\\.\\d+(\\.\\d+)?")) }
        }

        if (kind == RawZipKind.GRADLE_ANDROID_PROJECT) {
            gradleBuildText?.let { gradle ->
                val appIdMatch = Regex("""applicationId\s*=?\s*["']([^"']+)["']""").find(gradle)
                val nsMatch = Regex("""namespace\s*=?\s*["']([^"']+)["']""").find(gradle)
                val verMatch = Regex("""versionName\s*=?\s*["']([^"']+)["']""").find(gradle)
                detectedPackage = appIdMatch?.groupValues?.getOrNull(1) ?: nsMatch?.groupValues?.getOrNull(1)
                detectedVersion = verMatch?.groupValues?.getOrNull(1)
            }
            if (detectedPackage == null && sourceManifestText != null) {
                detectedPackage = Regex("""package\s*=\s*["']([^"']+)["']""").find(sourceManifestText!!)?.groupValues?.getOrNull(1)
            }
            stringsXmlText?.let { sxml ->
                detectedAppName = Regex("""<string\s+name=["']app_name["'][^>]*>([^<]+)</string>""").find(sxml)?.groupValues?.getOrNull(1)?.trim()
            }
        }

        return AnalyzedZip(
            sourceName = fileName,
            sourceUri = uri,
            kind = kind,
            totalFiles = paths.size,
            totalUncompressedBytes = totalBytes,
            entriesPreview = paths.take(60),
            commonRootPrefix = commonPrefix,
            entryHtmlPath = entryHtml,
            hasGradleFiles = hasGradle,
            hasBinaryManifestAndDex = hasBinaryManifest && hasDex,
            detectedAppName = detectedAppName,
            detectedPackageName = detectedPackage,
            detectedVersionName = detectedVersion
        )
    }

    /**
     * Extracts all ZIP entries directly to disk via buffered streaming I/O so 50 MB - 200 MB+
     * projects and assets never live on JVM heap, while loading small text files for the editor.
     */
    fun extractArchiveToDirectory(
        context: Context,
        uri: Uri,
        destDir: File,
        commonRootPrefix: String = "",
        maxEditorChars: Int = 45_000,
        bufferSizeBytes: Int = 32768,
        maxEditableFiles: Int = 150
    ): StagedZipWorkspace {
        if (destDir.exists()) destDir.deleteRecursively()
        destDir.mkdirs()
        val canonicalRoot = destDir.canonicalFile
        val buf = ByteArray(bufferSizeBytes.coerceIn(8192, 65536))

        val allRelativePaths = mutableListOf<String>()
        val editableFiles = mutableListOf<AiGeneratedFile>()
        var totalBytes = 0L
        var skippedLargeTextCount = 0

        context.contentResolver.openInputStream(uri)?.use { raw ->
            ZipInputStream(raw).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory) {
                        val cleanRaw = sanitizeZipPath(entry.name)
                        val rel = if (commonRootPrefix.isNotEmpty() && cleanRaw.startsWith(commonRootPrefix)) {
                            cleanRaw.removePrefix(commonRootPrefix).trimStart('/')
                        } else {
                            cleanRaw
                        }
                        val safeRel = sanitizeZipPath(rel)
                        if (safeRel.isNotEmpty()) {
                            val target = File(canonicalRoot, safeRel).canonicalFile
                            if (target.path.startsWith(canonicalRoot.path + File.separator)) {
                                target.parentFile?.mkdirs()
                                var entryRead = 0L
                                BufferedOutputStream(FileOutputStream(target), buf.size).use { out ->
                                    while (true) {
                                        val r = zis.read(buf)
                                        if (r <= 0) break
                                        out.write(buf, 0, r)
                                        entryRead += r
                                        totalBytes += r
                                    }
                                }
                                allRelativePaths.add(safeRel)

                                if (isTextSourcePath(safeRel)) {
                                    if (entryRead <= maxEditorChars.toLong() * 3L && editableFiles.size < maxEditableFiles) {
                                        val text = runCatching { target.readText(Charsets.UTF_8) }.getOrNull()
                                        if (text != null && text.length <= maxEditorChars) {
                                            editableFiles.add(AiGeneratedFile(safeRel, text))
                                        } else {
                                            skippedLargeTextCount++
                                        }
                                    } else {
                                        skippedLargeTextCount++
                                    }
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
        } ?: throw IllegalStateException("Gagal mengekstrak arsip ZIP ke disk.")

        return StagedZipWorkspace(
            rootDir = canonicalRoot,
            allRelativePaths = allRelativePaths,
            editableFiles = editableFiles,
            totalBytes = totalBytes,
            skippedLargeTextCount = skippedLargeTextCount
        )
    }

    /**
     * Streams a single picked document directly to disk so even 50-200 MB+ files stage cleanly
     * without exhausting heap memory. Returns relative path, file on disk, size, and optional editor text.
     */
    fun stageSingleDocumentToDirectory(
        context: Context,
        uri: Uri,
        destDir: File,
        maxEditorChars: Int = 45_000,
        bufferSizeBytes: Int = 32768
    ): Triple<String, File, AiGeneratedFile?> {
        destDir.mkdirs()
        val rawName = resolveFileName(context, uri)
        val safeRel = sanitizeZipPath(rawName).substringAfterLast('/').ifBlank { "file.txt" }
        val target = File(destDir, safeRel)
        target.parentFile?.mkdirs()

        val buf = ByteArray(bufferSizeBytes.coerceIn(8192, 65536))
        var total = 0L
        context.contentResolver.openInputStream(uri)?.use { inp ->
            BufferedOutputStream(FileOutputStream(target), buf.size).use { out ->
                while (true) {
                    val r = inp.read(buf)
                    if (r <= 0) break
                    out.write(buf, 0, r)
                    total += r
                }
            }
        } ?: throw IllegalStateException("Gagal membaca stream file '$rawName'.")

        val editorFile = if (isTextSourcePath(safeRel) || looksLikeTextFileHead(target)) {
            if (total <= maxEditorChars.toLong() * 3L) {
                val content = runCatching { target.readText(Charsets.UTF_8) }.getOrNull()
                if (content != null) AiGeneratedFile(safeRel, content.take(maxEditorChars)) else null
            } else {
                // Keep full file on disk for packaging, expose bounded preview snippet in editor
                val previewBytes = ByteArray(minOf(total, maxEditorChars.toLong()).toInt())
                target.inputStream().use { it.read(previewBytes) }
                AiGeneratedFile(safeRel, previewBytes.toString(Charsets.UTF_8))
            }
        } else null

        return Triple(safeRel, target, editorFile)
    }

    private fun looksLikeTextFileHead(file: File): Boolean {
        if (!file.exists() || file.length() == 0L) return false
        val len = minOf(file.length(), 4096L).toInt()
        val buf = ByteArray(len)
        file.inputStream().use { it.read(buf) }
        var printable = 0
        for (b in buf) {
            val v = b.toInt() and 0xFF
            if (v == 0) return false
            if (v in 0x20..0x7E || v == 0x09 || v == 0x0A || v == 0x0D || v >= 0x80) {
                printable++
            }
        }
        return (printable.toDouble() / buf.size.toDouble()) >= 0.85
    }

    fun readAllZipEntries(
        context: Context,
        uri: Uri,
        maxSingleEntryBytes: Long = MAX_SINGLE_ENTRY_BYTES,
        maxTotalBytes: Long = MAX_TOTAL_BYTES,
        bufferSizeBytes: Int = 32768
    ): List<ApkPackager.ZipEntryInput> {
        val list = mutableListOf<ApkPackager.ZipEntryInput>()
        context.contentResolver.openInputStream(uri)?.use { raw ->
            readZipEntries(raw, maxSingleEntryBytes, maxTotalBytes, bufferSizeBytes) { entryName, bytes ->
                val lower = entryName.lowercase()
                val stored = lower == "resources.arsc" || lower.endsWith(".png") || lower.endsWith(".webp") || lower.endsWith(".so")
                list.add(ApkPackager.ZipEntryInput(entryName, bytes, stored = stored))
            }
        } ?: throw IllegalStateException("Gagal membaca stream ZIP.")
        return list
    }

    private fun readZipEntries(
        rawStream: InputStream,
        maxSingleEntryBytes: Long = MAX_SINGLE_ENTRY_BYTES,
        maxTotalBytes: Long = MAX_TOTAL_BYTES,
        bufferSizeBytes: Int = 32768,
        onEntry: (String, ByteArray) -> Unit
    ) {
        ZipInputStream(rawStream).use { zis ->
            var totalRead = 0L
            val buf = ByteArray(bufferSizeBytes.coerceIn(4096, 65536))
            while (true) {
                val entry = zis.nextEntry ?: break
                if (!entry.isDirectory) {
                    val cleanName = sanitizeZipPath(entry.name)
                    if (cleanName.isNotEmpty()) {
                        val out = ByteArrayOutputStream()
                        var entryRead = 0L
                        while (true) {
                            val r = zis.read(buf)
                            if (r <= 0) break
                            entryRead += r
                            totalRead += r
                            if (entryRead > maxSingleEntryBytes || totalRead > maxTotalBytes) {
                                throw IllegalStateException("Ukuran arsip ZIP melebihi batas kapasitas penyimpanan.")
                            }
                            out.write(buf, 0, r)
                        }
                        onEntry(cleanName, out.toByteArray())
                    }
                }
                zis.closeEntry()
            }
        }
    }

    fun isTextSourcePath(path: String): Boolean {
        val ext = path.substringAfterLast('.', "").lowercase()
        val name = path.substringAfterLast('/').lowercase()
        return ext in setOf(
            "html", "htm", "css", "js", "mjs", "ts", "jsx", "tsx",
            "json", "xml", "kt", "kts", "java", "gradle", "properties",
            "md", "txt", "svg", "yml", "yaml", "pro", "sql", "csv"
        ) || name in setOf("proguard-rules.pro", "dockerfile", "makefile")
    }

    fun sanitizeZipPath(name: String): String {
        return name.replace('\\', '/')
            .split('/')
            .filter { it.isNotEmpty() && it != "." && it != ".." }
            .joinToString("/")
    }

    private fun findCommonRootPrefix(paths: List<String>): String {
        if (paths.isEmpty()) return ""
        val firstSlash = paths.mapNotNull {
            val idx = it.indexOf('/')
            if (idx > 0) it.substring(0, idx + 1) else null
        }
        if (firstSlash.size != paths.size) return ""
        val candidate = firstSlash.first()
        return if (firstSlash.all { it == candidate }) candidate else ""
    }

    private fun isBinaryXml(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
            bytes[0] == 0x03.toByte() &&
            bytes[1] == 0x00.toByte() &&
            bytes[2] == 0x08.toByte() &&
            bytes[3] == 0x00.toByte()
    }

    fun resolveFileName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return c.getString(idx) ?: "archive.zip"
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "archive.zip"
    }
}
