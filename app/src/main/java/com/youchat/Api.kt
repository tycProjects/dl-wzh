package com.youchat

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

object Api {
    const val BASE = "https://qgfj4x6nf5q6.ample.run"
    private val http = OkHttpClient()
    private lateinit var prefs: android.content.SharedPreferences
    var token: String? = null
    var myId: Int = 0

    fun init(c: Context) {
        prefs = c.getSharedPreferences("auth", Context.MODE_PRIVATE)
        token = prefs.getString("token", null)
        myId = prefs.getInt("id", 0)
    }

    fun logout() { prefs.edit().clear().apply(); token = null }

    private suspend fun call(method: String, path: String, body: JSONObject? = null): String =
        withContext(Dispatchers.IO) {
            val rb = body?.toString()?.toRequestBody("application/json".toMediaType())
            val req = Request.Builder().url(BASE + path).method(method, rb ?: if (method == "GET") null else "".toRequestBody())
                .apply { token?.let { header("Authorization", "Bearer $it") } }.build()
            http.newCall(req).execute().use {
                val s = it.body?.string().orEmpty()
                if (!it.isSuccessful) throw IOException(JSONObject(s.ifBlank { "{}" }).optString("error", "Ошибка ${it.code}"))
                s
            }
        }

    /** Возвращает devCode, пока на сервере не подключена отправка SMS */
    suspend fun requestCode(phone: String): String? =
        JSONObject(call("POST", "/auth/request", JSONObject().put("phone", phone))).optString("devCode").ifBlank { null }

    suspend fun verify(phone: String, code: String, name: String) {
        val r = JSONObject(call("POST", "/auth/verify", JSONObject().put("phone", phone).put("code", code).put("name", name)))
        token = r.getString("token"); myId = r.getJSONObject("user").getInt("id")
        prefs.edit().putString("token", token).putInt("id", myId).apply()
    }

    suspend fun chats() = JSONArray(call("GET", "/chats"))
    suspend fun users(q: String) = JSONArray(call("GET", "/users?q=" + java.net.URLEncoder.encode(q, "UTF-8")))
    suspend fun messages(peer: Int) = JSONArray(call("GET", "/messages/$peer"))
    suspend fun send(to: Int, text: String) = call("POST", "/messages", JSONObject().put("to", to).put("text", text))

    fun listen(onMsg: (JSONObject) -> Unit): WebSocket =
        http.newWebSocket(Request.Builder().url(BASE.replace("https", "wss") + "/ws?token=$token").build(),
            object : WebSocketListener() {
                override fun onMessage(webSocket: WebSocket, text: String) = onMsg(JSONObject(text))
            })
}
