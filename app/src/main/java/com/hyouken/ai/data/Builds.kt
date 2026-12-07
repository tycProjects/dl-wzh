package com.hyouken.ai.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File

class BuildItem(val id: String, title: String, val file: File) {
    var title by mutableStateOf(title)
    var generating by mutableStateOf(false)
    var chars by mutableIntStateOf(0)
    var url by mutableStateOf<String?>(null)
    var publishing by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    val kind: Int get() = (id.hashCode() and 0x7fffffff) % 6
}

/** Tab Build: AI merakit satu berkas HTML (app/game), bisa dimainkan, dibagikan, dan dipublikasikan ke GitHub Pages. */
object Builds {
    val items = mutableStateListOf<BuildItem>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    fun load() {
        items.clear()
        Store.buildsDir.listFiles { f -> f.extension == "html" }
            ?.sortedByDescending { it.lastModified() }
            ?.forEach { f ->
                val id = f.nameWithoutExtension
                items.add(BuildItem(id, titleOf(f.readText()), f).also { it.url = Store.pref("pub_$id") })
            }
    }

    private fun titleOf(html: String): String =
        Regex("<title>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html)?.groupValues?.get(1)?.trim()?.takeIf { it.isNotEmpty() } ?: "Tanpa judul"

    private fun extractHtml(s: String): String {
        Regex("```html\\s*(.*?)```", RegexOption.DOT_MATCHES_ALL).find(s)?.let { return it.groupValues[1].trim() }
        Regex("```html\\s*(.*)\$", RegexOption.DOT_MATCHES_ALL).find(s)?.let { return it.groupValues[1].trim() }
        val i = s.indexOf("<!DOCTYPE", ignoreCase = true).takeIf { it >= 0 } ?: s.indexOf("<html", ignoreCase = true)
        return if (i >= 0) s.substring(i).trim() else s.trim()
    }

    fun generate(prompt: String) {
        val p = prompt.trim()
        if (p.isEmpty()) return
        val id = "b${System.currentTimeMillis()}"
        val item = BuildItem(id, "Merakit...", File(Store.buildsDir, "$id.html"))
        item.generating = true
        items.add(0, item)
        scope.launch {
            try {
                val sb = StringBuilder()
                val msgs = listOf(ApiMsg("system", Skills.BUILDER), ApiMsg("user", p))
                RcApi.streamChat(Session.effectiveModel(false), msgs).collect {
                    sb.append(it)
                    item.chars = sb.length
                }
                val html = extractHtml(sb.toString())
                if (html.length < 40) throw IllegalStateException("Hasil kosong, coba lagi dengan deskripsi lain")
                item.file.writeText(html)
                item.title = titleOf(html)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                item.error = e.message
                items.remove(item)
                Session.error = "Build gagal: ${e.message}"
            } finally {
                item.generating = false
            }
        }
    }

    fun publish(item: BuildItem) {
        if (item.publishing) return
        item.publishing = true
        scope.launch {
            try {
                val url = GitHub.publishPage("hyouken-${item.id}", item.file.readText())
                item.url = url
                Store.setPref("pub_${item.id}", url)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Session.error = e.message
            } finally {
                item.publishing = false
            }
        }
    }

    fun delete(item: BuildItem) {
        item.file.delete()
        items.remove(item)
    }
}
