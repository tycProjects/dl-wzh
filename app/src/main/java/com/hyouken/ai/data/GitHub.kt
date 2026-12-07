package com.hyouken.ai.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URLEncoder

object GitHub {
    private val http = OkHttpClient()
    private val JSON = "application/json; charset=utf-8".toMediaType()
    private var cachedLogin: String? = null

    private fun call(
        method: String,
        path: String,
        body: JSONObject? = null,
        okCodes: Set<Int> = emptySet(),
    ): Pair<Int, String> {
        if (Store.githubToken.isBlank()) {
            throw IllegalStateException("GitHub belum terhubung. Buka menu, Plugin, GitHub, lalu tempel token.")
        }
        val rb = Request.Builder()
            .url("https://api.github.com$path")
            .header("Authorization", "Bearer ${Store.githubToken}")
            .header("Accept", "application/vnd.github+json")
            .header("X-GitHub-Api-Version", "2022-11-28")
        val rbody = when {
            body != null -> body.toString().toRequestBody(JSON)
            method == "GET" -> null
            else -> "".toRequestBody(JSON)
        }
        rb.method(method, rbody)
        return http.newCall(rb.build()).execute().use { r ->
            val t = r.body?.string().orEmpty()
            if (!r.isSuccessful && r.code !in okCodes) throw IOException("GitHub ${r.code}: ${t.take(200)}")
            r.code to t
        }
    }

    private fun enc(path: String) =
        path.split("/").joinToString("/") { URLEncoder.encode(it, "UTF-8").replace("+", "%20") }

    suspend fun login(): String = withContext(Dispatchers.IO) {
        JSONObject(call("GET", "/user").second).getString("login").also { cachedLogin = it }
    }

    private suspend fun full(repo: String): String =
        if ("/" in repo) repo else "${cachedLogin ?: login()}/$repo"

    suspend fun repos(): List<String> = withContext(Dispatchers.IO) {
        val a = JSONArray(call("GET", "/user/repos?per_page=40&sort=updated").second)
        List(a.length()) { a.getJSONObject(it).getString("full_name") }
    }

    suspend fun createRepo(name: String, private: Boolean): String = withContext(Dispatchers.IO) {
        val (code, _) = call(
            "POST", "/user/repos",
            JSONObject().put("name", name).put("private", private).put("auto_init", true),
            okCodes = setOf(422)
        )
        val me = cachedLogin ?: login()
        if (code == 422) "Repo $me/$name sudah ada, dipakai ulang" else "Repo $me/$name dibuat"
    }

    suspend fun readFile(repo: String, path: String): String = withContext(Dispatchers.IO) {
        val f = full(repo)
        val j = JSONObject(call("GET", "/repos/$f/contents/${enc(path)}").second)
        String(Base64.decode(j.getString("content"), Base64.DEFAULT))
    }

    suspend fun putFile(repo: String, path: String, content: ByteArray, message: String) =
        withContext(Dispatchers.IO) {
            val f = full(repo)
            val (c, t) = call("GET", "/repos/$f/contents/${enc(path)}", okCodes = setOf(404))
            val body = JSONObject()
                .put("message", message)
                .put("content", Base64.encodeToString(content, Base64.NO_WRAP))
            if (c == 200) body.put("sha", JSONObject(t).getString("sha"))
            call("PUT", "/repos/$f/contents/${enc(path)}", body)
        }

    suspend fun pushWorkspace(repo: String, message: String): String = withContext(Dispatchers.IO) {
        val ws = Store.workspace
        val files = ws.walkTopDown().filter { it.isFile }.toList()
        if (files.isEmpty()) return@withContext "Workspace kosong, tidak ada yang didorong."
        for (f in files) putFile(repo, f.relativeTo(ws).path.replace('\\', '/'), f.readBytes(), message)
        "${files.size} berkas didorong ke ${full(repo)}"
    }

    /** Publikasi satu halaman HTML lewat GitHub Pages. Mengembalikan URL. */
    suspend fun publishPage(name: String, html: String): String = withContext(Dispatchers.IO) {
        createRepo(name, false)
        putFile(name, "index.html", html.toByteArray(), "Publikasi dari Hyouken AI")
        val f = full(name)
        call(
            "POST", "/repos/$f/pages",
            JSONObject().put("source", JSONObject().put("branch", "main").put("path", "/")),
            okCodes = setOf(409, 422)
        )
        val owner = f.substringBefore("/")
        "https://$owner.github.io/$name/"
    }
}
