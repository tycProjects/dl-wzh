package com.example.engine

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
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

object ZipAnalyzer {

    private const val MAX_SINGLE_ENTRY_BYTES = 24 * 1024 * 1024L // 24 MB cap per entry
    private const val MAX_TOTAL_BYTES = 96 * 1024 * 1024L // 96 MB safety cap

    fun analyze(
        context: Context,
        uri: Uri,
        maxSingleEntryBytes: Long = MAX_SINGLE_ENTRY_BYTES,
        maxTotalBytes: Long = MAX_TOTAL_BYTES,
        bufferSizeBytes: Int = 8192
    ): AnalyzedZip {
        val fileName = resolveFileName(context, uri)
        val paths = mutableListOf<ZipEntryPreview>()
        var totalBytes = 0L
        var indexHtmlData: ByteArray? = null
        var binaryManifestData: ByteArray? = null
        var gradleBuildText: String? = null
        var stringsXmlText: String? = null
        var sourceManifestText: String? = null

        context.contentResolver.openInputStream(uri)?.use { raw ->
            readZipEntries(raw, maxSingleEntryBytes, maxTotalBytes, bufferSizeBytes) { entryName, bytes ->
                paths.add(ZipEntryPreview(entryName, bytes.size.toLong()))
                totalBytes += bytes.size
                val lower = entryName.lowercase()
                if (lower.endsWith("index.html") && (indexHtmlData == null || entryName.length < 40)) {
                    indexHtmlData = bytes
                }
                if (entryName == "AndroidManifest.xml" && isBinaryXml(bytes)) {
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

    fun readAllZipEntries(
        context: Context,
        uri: Uri,
        maxSingleEntryBytes: Long = MAX_SINGLE_ENTRY_BYTES,
        maxTotalBytes: Long = MAX_TOTAL_BYTES,
        bufferSizeBytes: Int = 8192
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
        bufferSizeBytes: Int = 8192,
        onEntry: (String, ByteArray) -> Unit
    ) {
        ZipInputStream(rawStream).use { zis ->
            var totalRead = 0L
            val buf = ByteArray(bufferSizeBytes)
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
                                val limitMb = maxTotalBytes / (1024L * 1024L)
                                throw IllegalStateException("Ukuran arsip ZIP melebihi batas aman perangkat ($limitMb MB) agar tidak lag/force close.")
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
