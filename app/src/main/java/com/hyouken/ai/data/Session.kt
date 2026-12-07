package com.hyouken.ai.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Satu sesi chat yang dipakai bersama oleh layar utama dan gelembung melayang. */
object Session {
    val messages = mutableStateListOf<ChatMsg>()
    val images = mutableStateListOf<String>()

    var busy by mutableStateOf(false)
        private set
    var generating by mutableStateOf(0)
        private set
    var error by mutableStateOf<String?>(null)
    var draft by mutableStateOf("")
    var models by mutableStateOf<List<String>>(emptyList())
    /** null = Auto (model gratis, atau model visi bila ada foto). */
    var model by mutableStateOf<String?>(null)
    var attached by mutableStateOf<Bitmap?>(null)
        private set
    private var attachedB64: String? = null

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null

    fun init() {
        messages.addAll(Store.loadChat())
        Store.imagesDir.listFiles()?.sortedByDescending { it.lastModified() }
            ?.forEach { images.add(it.absolutePath) }
        scope.launch {
            models = try { RcApi.models() } catch (e: Exception) { emptyList() }
        }
    }

    // ---- foto lampiran ----
    fun attach(ctx: Context, uri: Uri) {
        scope.launch {
            try {
                val (bmp, b64) = withContext(Dispatchers.IO) {
                    val src = ctx.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it) }
                    val s = 1024f / maxOf(src.width, src.height)
                    val b = if (s < 1f) Bitmap.createScaledBitmap(src, (src.width * s).toInt(), (src.height * s).toInt(), true) else src
                    val bo = ByteArrayOutputStream()
                    b.compress(Bitmap.CompressFormat.JPEG, 85, bo)
                    b to Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP)
                }
                attached = bmp
                attachedB64 = b64
            } catch (e: Exception) {
                error = "Gagal membaca foto: ${e.message}"
            }
        }
    }

    fun clearAttachment() { attached = null; attachedB64 = null }

    // ---- chat ----
    fun effectiveModel(hasImage: Boolean): String {
        model?.let { return it }
        if (hasImage) models.firstOrNull { it.contains("vl", true) }?.let { return it }
        return RcApi.FREE_MODEL
    }

    private fun systemPrompt(): String = buildString {
        append("Kamu adalah Hyouken AI, agen AI di Android. Jawab dalam bahasa pengguna (default Indonesia), ringkas dan jelas karena layar kecil.\n\n")
        Store.skills.filter { it.enabled }.forEach { append("## Skill: ${it.name}\n${it.prompt}\n\n") }
        append(Skills.TOOLS)
    }

    private fun buildApi(): List<ApiMsg> {
        val out = ArrayList<ApiMsg>()
        out.add(ApiMsg("system", systemPrompt()))
        val lastImg = messages.indexOfLast { it.imageB64 != null }
        messages.forEachIndexed { i, m ->
            if (m.text.isBlank()) return@forEachIndexed
            when (m.kind) {
                Kind.TOOL -> out.add(ApiMsg("user", "[Hasil alat: ${m.title}]\n${m.text.take(6000)}"))
                Kind.TEXT -> out.add(ApiMsg(m.role, m.text, if (i == lastImg) m.imageB64 else null))
            }
        }
        return out
    }

    fun send(text: String) {
        val t = text.trim()
        if ((t.isEmpty() && attachedB64 == null) || busy) return
        messages.add(ChatMsg("user", t.ifEmpty { "(foto)" }, imageB64 = attachedB64))
        draft = ""
        clearAttachment()
        runLoop()
    }

    private fun runLoop() {
        job = scope.launch {
            busy = true
            var cur: ChatMsg? = null
            try {
                var step = 0
                while (step++ < 8) {
                    val reply = ChatMsg("assistant", "")
                    cur = reply
                    messages.add(reply)
                    val api = buildApi()
                    val mdl = effectiveModel(api.any { it.imageB64 != null })
                    RcApi.streamChat(mdl, api).collect { reply.text += it }
                    val call = Tools.parse(reply.text) ?: break
                    val res = Tools.exec(call)
                    messages.add(ChatMsg("tool", res.text, Kind.TOOL, title = res.title, file = res.file))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (cur != null && cur.text.isBlank()) messages.remove(cur)
                messages.add(ChatMsg("assistant", "Gagal: ${e.message}"))
            } finally {
                busy = false
                Store.saveChat(messages)
            }
        }
    }

    fun stop() { job?.cancel() }

    fun newChat() {
        stop()
        messages.clear()
        Store.saveChat(messages)
    }

    // ---- gambar ----
    fun generateImage(prompt: String) {
        val p = prompt.trim()
        if (p.isEmpty()) return
        scope.launch {
            generating++
            try {
                val m = models.firstOrNull { it.contains("imagine", true) }
                    ?: models.firstOrNull { it.contains("image", true) }
                    ?: throw IOException("Model gambar tidak ditemukan di akun Runcomputer")
                val f = RcApi.image(p, m, Store.imagesDir)
                images.add(0, f.absolutePath)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.message
            } finally {
                generating--
            }
        }
    }
}
