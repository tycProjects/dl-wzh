package com.example.droidforge

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Patterns
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.util.UUID
import java.util.zip.ZipInputStream

class ImportException(message: String) : Exception(message)

data class Analysis(val type: ProjectType, val fileCount: Int, val htmlCount: Int)
data class ImportResult(val project: Project, val analysis: Analysis)

object ProjectImporter {
    private const val MAX_BYTES = 300L * 1024 * 1024
    private const val MAX_ENTRIES = 10_000
    private const val MAX_HTML_BYTES = 20L * 1024 * 1024

    fun analyze(dir: File): Analysis {
        val files = dir.walkTopDown().filter { it.isFile }.toList()
        val names = files.map { it.name }
        val hasGradle = names.any { it == "settings.gradle" || it == "settings.gradle.kts" ||
                it == "build.gradle" || it == "build.gradle.kts" }
        val html = files.filter { it.extension.lowercase() in setOf("html", "htm") }
        val type = when {
            hasGradle && names.contains("AndroidManifest.xml") -> ProjectType.GRADLE
            html.isNotEmpty() -> ProjectType.HTML
            else -> ProjectType.UNKNOWN
        }
        return Analysis(type, files.size, html.size)
    }

    fun importZip(context: Context, uri: Uri): ImportResult {
        val id = newId()
        val dest = ProjectStore.siteDir(id)
        dest.mkdirs()
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw ImportException("Не удалось открыть файл")
            input.use { unzip(it, dest) }
            flatten(dest)
            val analysis = analyze(dest)
            if (analysis.type == ProjectType.HTML) ensureIndex(dest)
            val name = displayName(context, uri)?.substringBeforeLast('.')?.ifBlank { null } ?: "Проект"
            return finish(id, name, analysis, "ZIP", null)
        } catch (e: Exception) {
            ProjectStore.projectDir(id).deleteRecursively()
            throw if (e is ImportException) e else ImportException("Не удалось распаковать архив: ${e.message}")
        }
    }

    fun importHtml(context: Context, uri: Uri): ImportResult {
        val id = newId()
        val dest = ProjectStore.siteDir(id)
        dest.mkdirs()
        try {
            val input = context.contentResolver.openInputStream(uri)
                ?: throw ImportException("Не удалось открыть файл")
            var total = 0L
            FileOutputStream(File(dest, "index.html")).use { out ->
                input.use { ins ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = ins.read(buf)
                        if (n < 0) break
                        total += n
                        if (total > MAX_HTML_BYTES) throw ImportException("HTML-файл больше 20 МБ")
                        out.write(buf, 0, n)
                    }
                }
            }
            val analysis = Analysis(ProjectType.HTML, 1, 1)
            val name = displayName(context, uri)?.substringBeforeLast('.')?.ifBlank { null } ?: "HTML-проект"
            return finish(id, name, analysis, "HTML", null)
        } catch (e: Exception) {
            ProjectStore.projectDir(id).deleteRecursively()
            throw if (e is ImportException) e else ImportException("Не удалось прочитать файл: ${e.message}")
        }
    }

    fun createSite(rawUrl: String): ImportResult {
        var url = rawUrl.trim()
        if (url.isEmpty()) throw ImportException("Введите адрес сайта")
        if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://$url"
        val uri = Uri.parse(url)
        val host = uri.host
        if (host.isNullOrBlank() || !Patterns.WEB_URL.matcher(url).matches()) {
            throw ImportException("Некорректный адрес сайта")
        }
        val id = newId()
        ProjectStore.projectDir(id).mkdirs()
        val analysis = Analysis(ProjectType.SITE, 0, 0)
        return finish(id, host.removePrefix("www."), analysis, "Сайт", url)
    }

    private fun finish(id: String, name: String, analysis: Analysis, source: String, url: String?): ImportResult {
        val now = System.currentTimeMillis()
        val project = Project(
            id = id, name = name, type = analysis.type, source = source, url = url,
            fileCount = analysis.fileCount, createdAt = now, updatedAt = now,
            lastStatus = "Импортирован"
        )
        ProjectStore.add(project)
        return ImportResult(project, analysis)
    }

    private fun newId() = UUID.randomUUID().toString()

    private fun displayName(context: Context, uri: Uri): String? =
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }

    /** Безопасная распаковка: защита от zip slip, лимиты на размер и число файлов. */
    private fun unzip(input: InputStream, dest: File) {
        val destPath = dest.canonicalPath + File.separator
        var entries = 0
        var total = 0L
        ZipInputStream(input).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (++entries > MAX_ENTRIES) throw ImportException("В архиве слишком много файлов")
                val out = File(dest, entry.name).canonicalFile
                if (!out.path.startsWith(destPath)) {
                    throw ImportException("Небезопасный путь в архиве: ${entry.name}")
                }
                if (entry.isDirectory) {
                    out.mkdirs()
                } else {
                    out.parentFile?.mkdirs()
                    FileOutputStream(out).use { fos ->
                        val buf = ByteArray(16 * 1024)
                        while (true) {
                            val n = zis.read(buf)
                            if (n < 0) break
                            total += n
                            if (total > MAX_BYTES) throw ImportException("Архив слишком большой после распаковки")
                            fos.write(buf, 0, n)
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        if (entries == 0) throw ImportException("Архив пустой или это не ZIP")
    }

    /** Если всё лежит в одной корневой папке, поднимаем содержимое на уровень выше. */
    private fun flatten(dir: File) {
        File(dir, "__MACOSX").deleteRecursively()
        val children = dir.listFiles() ?: return
        if (children.size == 1 && children[0].isDirectory) {
            val tmp = File(dir, "_flat_tmp_")
            if (!children[0].renameTo(tmp)) return
            tmp.listFiles()?.forEach { it.renameTo(File(dir, it.name)) }
            tmp.delete()
        }
    }

    private fun ensureIndex(dir: File) {
        if (File(dir, "index.html").exists()) return
        val first = dir.walkTopDown()
            .filter { it.isFile && it.extension.lowercase() in setOf("html", "htm") }
            .minByOrNull { it.relativeTo(dir).path.length }
        first?.copyTo(File(dir, "index.html"), overwrite = true)
    }
}
