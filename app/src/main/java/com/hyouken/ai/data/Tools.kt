package com.hyouken.ai.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Alat yang bisa dipanggil agen lewat blok ```tool {json}```. */
object Tools {
    data class Call(val name: String, val args: JSONObject, val error: String? = null)
    data class Result(val title: String, val text: String, val file: String? = null)

    private val re = Regex("```tool\\s*\\n(.*?)```", RegexOption.DOT_MATCHES_ALL)

    fun parse(t: String): Call? {
        val m = re.find(t) ?: return null
        return try {
            val j = JSONObject(m.groupValues[1].trim())
            Call(j.getString("name"), j.optJSONObject("args") ?: JSONObject())
        } catch (e: Exception) {
            Call("error", JSONObject(), "JSON alat tidak valid: ${e.message}")
        }
    }

    private fun safe(path: String): File {
        val ws = Store.workspace.canonicalFile
        val f = File(ws, path).canonicalFile
        require(f.path.startsWith(ws.path + File.separator)) { "Path di luar workspace ditolak" }
        return f
    }

    fun zipWorkspace(): Pair<File, Int> {
        val ws = Store.workspace
        val out = File(Store.context.cacheDir, "exports/hyouken-project.zip")
        out.parentFile?.mkdirs()
        var n = 0
        ZipOutputStream(out.outputStream().buffered()).use { z ->
            ws.walkTopDown().filter { it.isFile }.forEach {
                z.putNextEntry(ZipEntry(it.relativeTo(ws).path.replace('\\', '/')))
                it.inputStream().use { i -> i.copyTo(z) }
                z.closeEntry()
                n++
            }
        }
        return out to n
    }

    suspend fun exec(c: Call): Result = withContext(Dispatchers.IO) {
        try {
            val a = c.args
            when (c.name) {
                "error" -> Result("Alat", c.error ?: "error")
                "write_file" -> {
                    val path = a.getString("path")
                    val content = a.getString("content")
                    val f = safe(path)
                    f.parentFile?.mkdirs()
                    f.writeText(content)
                    Result("Menulis $path", "${content.length} karakter ditulis")
                }
                "read_file" -> {
                    val path = a.getString("path")
                    Result("Membaca $path", safe(path).readText().take(8000))
                }
                "list_files" -> {
                    val ws = Store.workspace
                    val l = ws.walkTopDown().filter { it.isFile }.map { it.relativeTo(ws).path }.toList()
                    Result("Daftar berkas", if (l.isEmpty()) "(kosong)" else l.joinToString("\n"))
                }
                "clear_workspace" -> {
                    Store.workspace.deleteRecursively()
                    Store.workspace
                    Result("Workspace dikosongkan", "Selesai")
                }
                "export_zip" -> {
                    val (f, n) = zipWorkspace()
                    Result("ZIP siap", "$n berkas dikemas", f.absolutePath)
                }
                "github_list_repos" -> Result("Repo GitHub", GitHub.repos().joinToString("\n").ifEmpty { "(tidak ada)" })
                "github_create_repo" -> Result(
                    "Buat repo",
                    GitHub.createRepo(a.getString("name"), a.optBoolean("private", true))
                )
                "github_read_file" -> Result(
                    "Baca ${a.getString("path")}",
                    GitHub.readFile(a.getString("repo"), a.getString("path")).take(8000)
                )
                "github_push" -> Result(
                    "Dorong ke GitHub",
                    GitHub.pushWorkspace(a.getString("repo"), a.optString("message", "Update dari Hyouken AI"))
                )
                else -> Result("Alat", "Alat tidak dikenal: ${c.name}")
            }
        } catch (e: Exception) {
            Result(c.name, "Error: ${e.message}")
        }
    }
}
