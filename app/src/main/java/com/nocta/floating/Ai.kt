package com.nocta.floating

import org.json.JSONArray
import org.json.JSONObject

/** Klien Gemini API. Memakai API key milik pengguna (gratis dari Google AI Studio), tersimpan hanya di HP. */
object Ai {
    data class Ans(val q: String, val answer: String, val line: Int, val explain: String)

    const val DEFAULT_MODEL = "gemini-3.5-flash-lite"

    private fun model() = Fx.getS("model", DEFAULT_MODEL).ifBlank { DEFAULT_MODEL }

    fun hint(code: Int) = when (code) {
        400 -> "permintaan atau API key salah"
        401, 403 -> "API key ditolak, cek lagi key-nya"
        404 -> "model tidak tersedia, ganti nama model di Setelan"
        429 -> "kena batas pemakaian, tunggu sebentar"
        else -> "server Gemini bermasalah"
    }

    private fun endpoint(model: String) = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"

    private fun textOf(raw: String): String {
        val parts = JSONObject(raw).getJSONArray("candidates").getJSONObject(0)
            .getJSONObject("content").getJSONArray("parts")
        val sb = StringBuilder()
        for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
        return sb.toString()
    }

    private fun body(prompt: String, json: Boolean): String {
        val gen = JSONObject().put("temperature", 0.1)
        if (json) gen.put("responseMimeType", "application/json")
        return JSONObject()
            .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
            .put("generationConfig", gen).toString()
    }

    /** Tes koneksi untuk tombol "Tes koneksi" di Setelan. Callback di main thread: (berhasil, pesan). */
    fun test(key: String, cb: (Boolean, String) -> Unit) {
        val m = model()
        Net.io {
            var ok = false
            var msg: String
            try {
                val t = textOf(Net.post(endpoint(m), body("Balas satu kata saja: OK", false), mapOf("x-goog-api-key" to key.trim())))
                ok = t.isNotBlank()
                msg = if (ok) "Berhasil. Model $m merespons." else "Terhubung, tapi balasan kosong."
            } catch (e: Net.HttpError) {
                msg = "Gagal (${e.code}): ${hint(e.code)}."
            } catch (e: Throwable) {
                msg = "Gagal: tidak bisa terhubung. Cek internet."
            }
            Net.ui { cb(ok, msg) }
        }
    }

    /** Callback selalu di main thread. err berawalan kode HTTP bila gagal (mis. "429 ..."). */
    fun solve(lines: List<String>, cb: (List<Ans>?, String?) -> Unit) {
        val key = Fx.getS("apiKey").trim()
        val m = model()
        Net.io {
            var res: List<Ans>? = null
            var err: String? = null
            try {
                res = call(key, m, lines)
            } catch (e: Net.HttpError) {
                err = "${e.code} ${hint(e.code)}"
            } catch (e: Throwable) {
                err = e.message ?: "error"
            }
            Net.ui { cb(res, err) }
        }
    }

    private fun call(key: String, model: String, lines: List<String>): List<Ans> {
        val numbered = lines.mapIndexed { i, t -> "[$i] $t" }.joinToString("\n")
        val prompt = "Kamu asisten yang menjawab soal. Di bawah ini teks hasil OCR layar HP, setiap baris diberi nomor [n]. " +
            "Temukan SEMUA soal yang terlihat LENGKAP di layar (lewati soal yang terpotong di tepi layar). " +
            "Untuk tiap soal tentukan jawaban paling benar. " +
            "Balas HANYA JSON dengan format: " +
            "{\"answers\":[{\"q\":\"5-8 kata awal soal\",\"answer\":\"huruf opsi atau jawaban singkat\"," +
            "\"line\":nomor baris tempat opsi jawaban yang benar dimulai (atau -1 bila isian),\"explain\":\"maks 15 kata\"}]}. " +
            "Jika tidak ada soal, balas {\"answers\":[]}.\n\nTEKS LAYAR:\n$numbered"
        val raw = Net.post(endpoint(model), body(prompt, true), mapOf("x-goog-api-key" to key))
        val clean = textOf(raw).trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val arr = JSONObject(clean).getJSONArray("answers")
        val out = ArrayList<Ans>()
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            out.add(Ans(o.optString("q"), o.optString("answer"), o.optInt("line", -1), o.optString("explain")))
        }
        return out
    }
}
