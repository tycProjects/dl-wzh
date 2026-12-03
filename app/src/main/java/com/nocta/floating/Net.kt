package com.nocta.floating

import android.os.Handler
import android.os.Looper
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

object Net {
    private val pool = Executors.newFixedThreadPool(3)
    private val main = Handler(Looper.getMainLooper())

    class HttpError(val code: Int, msg: String) : Exception(msg)

    fun io(block: () -> Unit) { pool.execute { try { block() } catch (_: Throwable) {} } }
    fun ui(block: () -> Unit) { main.post { block() } }

    /** POST JSON. Lempar HttpError bila status bukan 2xx. */
    fun post(url: String, body: String, headers: Map<String, String> = emptyMap()): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10000
            c.readTimeout = 40000
            c.requestMethod = "POST"
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json")
            for ((k, v) in headers) c.setRequestProperty(k, v)
            c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) throw HttpError(code, text.take(300))
            return text
        } finally {
            c.disconnect()
        }
    }
}
