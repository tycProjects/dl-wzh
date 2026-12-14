package com.faris.island.security

import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Mengklaim kode v2 di server aktivasi (satu kali, saat kode dimasukkan). Sesudah itu aplikasi bekerja
 * offline; server tidak dihubungi lagi. Memblokir jaringan: panggil dari Dispatchers.IO.
 */
internal object ActivationClient {
    sealed class Outcome {
        object Ok : Outcome()
        data class Denied(val message: String) : Outcome()
    }

    fun claim(url: String, code: String, device: String): Outcome {
        if (!url.startsWith("https://")) return Outcome.Denied("Alamat server aktivasi tidak valid (harus https).")
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 8_000
                readTimeout = 8_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val body = JSONObject().put("code", code).put("device", device).toString().toByteArray(Charsets.UTF_8)
            conn.outputStream.use { it.write(body) }
            when (val status = conn.responseCode) {
                200 -> Outcome.Ok
                409 -> Outcome.Denied("Kode ini sudah dipakai di HP lain. Kalau Anda berganti HP, minta penjual mereset kode ini.")
                403 -> Outcome.Denied("Kode ini sudah dicabut. Hubungi penjual.")
                410 -> Outcome.Denied("Kode ini sudah kedaluwarsa. Minta kode baru ke penjual.")
                400, 422 -> Outcome.Denied("Kode tidak valid.")
                else -> Outcome.Denied("Server aktivasi sedang bermasalah (kode $status). Coba lagi nanti.")
            }
        } catch (e: IOException) {
            Outcome.Denied("Tidak ada koneksi internet. Aktivasi pertama kali butuh internet.")
        } finally {
            conn?.disconnect()
        }
    }
}
