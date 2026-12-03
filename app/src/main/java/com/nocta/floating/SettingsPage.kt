package com.nocta.floating

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.net.Uri
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog

/** Setelan: Gemini API (dengan tutorial), jawab otomatis, tampilan, isi dock, jendela aplikasi. */
object SettingsPage {
    private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    private fun dp(v: Int) = Fx.dp(v)

    fun build(act: Activity, onLowChanged: () -> Unit): View {
        val ctx: Context = act
        val sv = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(2), dp(16), dp(20))
        }
        sv.addView(col)

        fun section(t: String) {
            col.addView(Fx.tv(ctx, t, 13f, Fx.RED_TEXT, true).apply { setPadding(dp(2), dp(18), 0, dp(8)) })
        }
        fun card(): LinearLayout {
            val c = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; background = Fx.panelBg(12)
                setPadding(dp(16), dp(10), dp(16), dp(14))
                layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
            }
            col.addView(c)
            return c
        }
        fun live() { NoctaService.instance?.rebuildBubble() }

        fun switchRow(c: LinearLayout, title: String, sub: String, get: () -> Boolean, set: (Boolean) -> Unit) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(52)
            }
            val tc = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
                setPadding(0, dp(6), dp(12), dp(6))
            }
            tc.addView(Fx.tv(ctx, title, 15f, Fx.TEXT))
            if (sub.isNotEmpty()) tc.addView(Fx.tv(ctx, sub, 12f, Fx.MUTED))
            row.addView(tc)
            row.addView(Fx.toggle(ctx, get(), set))
            c.addView(row)
        }

        fun sliderRow(c: LinearLayout, title: String, key: String, def: Int, min: Int, max: Int, suffix: String) {
            val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(12), 0, 0) }
            val v = Fx.tv(ctx, "${Fx.getI(key, def)}$suffix", 14f, Fx.MUTED)
            head.addView(Fx.tv(ctx, title, 15f, Fx.TEXT).apply { layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f) })
            head.addView(v)
            val sb = SeekBar(ctx).apply {
                this.max = max - min
                progress = Fx.getI(key, def) - min
                progressTintList = ColorStateList.valueOf(Fx.RED_TEXT)
                thumbTintList = ColorStateList.valueOf(Fx.RED_TEXT)
                progressBackgroundTintList = ColorStateList.valueOf(Fx.EDGE)
                setPadding(dp(16), dp(8), dp(16), dp(8))
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) { v.text = "${p + min}$suffix" }
                    override fun onStartTrackingTouch(s: SeekBar?) {}
                    override fun onStopTrackingTouch(s: SeekBar?) { Fx.putI(key, (s?.progress ?: 0) + min); live() }
                })
            }
            c.addView(head); c.addView(sb)
        }

        fun clickRow(c: LinearLayout, title: String, value: () -> String, onClick: (TextView) -> Unit) {
            val row = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; setPadding(0, dp(10), 0, dp(10)); minimumHeight = dp(52)
                isClickable = true
            }
            val vt = Fx.tv(ctx, value(), 13f, Fx.MUTED)
            row.addView(Fx.tv(ctx, title, 15f, Fx.TEXT)); row.addView(vt)
            row.setOnClickListener { onClick(vt) }
            c.addView(row)
        }

        // ================= Gemini API =================
        section("Gemini API")
        val c1 = card()
        fun keyStatus(): String {
            val k = Fx.getS("apiKey").trim()
            return if (k.isEmpty()) "Belum ada key tersimpan." else "Key tersimpan: ${k.take(4)}…${k.takeLast(4)}"
        }
        val status = Fx.tv(ctx, keyStatus(), 13f, if (Fx.getS("apiKey").isBlank()) Fx.RED_TEXT else Fx.MUTED)
        c1.addView(status)
        val et = EditText(ctx).apply {
            hint = "Tempel API key di sini"; setHintTextColor(Fx.MUTED); setTextColor(Fx.TEXT); textSize = 14f
            setSingleLine(); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            background = Fx.fill(Fx.SURFACE2, 6, Fx.EDGE)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        c1.addView(et, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        val btns = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(10), 0, 0) }
        btns.addView(Fx.secondary(ctx, "Tempel") {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val t = cm.primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()?.trim().orEmpty()
            if (t.isEmpty()) Toast.makeText(ctx, "Clipboard kosong. Salin key dulu.", Toast.LENGTH_SHORT).show()
            else et.setText(t)
        }.apply { layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(8) } })
        btns.addView(Fx.primary(ctx, "Simpan") {
            val k = et.text.toString().trim()
            if (k.isEmpty()) Toast.makeText(ctx, "Key masih kosong", Toast.LENGTH_SHORT).show()
            else {
                Fx.putS("apiKey", k); et.setText("")
                status.text = keyStatus(); status.setTextColor(Fx.MUTED)
                val warn = if (!k.startsWith("AIza")) " Key Gemini biasanya diawali AIza, cek lagi." else ""
                Toast.makeText(ctx, "Key disimpan.$warn", Toast.LENGTH_LONG).show()
            }
        }.apply { layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f) })
        c1.addView(btns)

        val testResult = Fx.tv(ctx, "", 13f, Fx.TEXT).apply { setPadding(0, dp(10), 0, 0); visibility = View.GONE }
        c1.addView(Fx.secondary(ctx, "Tes koneksi") {
            val k = Fx.getS("apiKey").trim()
            testResult.visibility = View.VISIBLE
            if (k.isEmpty()) { testResult.text = "Simpan key dulu sebelum tes."; return@secondary }
            testResult.text = "Menguji…"
            Ai.test(k) { ok, msg -> testResult.text = msg; testResult.setTextColor(if (ok) Fx.TEXT else Fx.RED_TEXT) }
        }, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        c1.addView(testResult)

        // tutorial
        c1.addView(Fx.tv(ctx, "Cara dapat API key (gratis)", 15f, Fx.TEXT, true).apply { setPadding(0, dp(20), 0, dp(6)) })
        c1.addView(Fx.tv(ctx,
            "1. Tekan \"Buka AI Studio\" di bawah (alamat: aistudio.google.com/apikey).\n" +
            "2. Masuk dengan akun Google.\n" +
            "3. Tekan tombol buat API key (\"Create API key\"). Pilih project kalau diminta.\n" +
            "4. Salin key yang muncul. Biasanya diawali AIza.\n" +
            "5. Kembali ke Nocta, tekan Tempel, lalu Simpan.\n" +
            "6. Tekan Tes koneksi. Kalau muncul \"Berhasil\", key siap dipakai.", 13f, Fx.TEXT).apply { setLineSpacing(0f, 1.15f) })
        c1.addView(Fx.tv(ctx,
            "Pemakaian gratis ada batas per menit dan per hari; kalau kena batas, app menunggu lalu mencoba lagi. " +
            "Jangan bagikan key ke orang lain. Key disimpan di HP ini saja. Saat menjawab, teks dari layar dikirim ke Google (Gemini).",
            12f, Fx.MUTED).apply { setPadding(0, dp(10), 0, 0) })
        c1.addView(Fx.secondary(ctx, "Buka AI Studio") {
            try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))) }
            catch (_: Exception) { Toast.makeText(ctx, "Tidak ada browser", Toast.LENGTH_SHORT).show() }
        }, LinearLayout.LayoutParams(MATCH, WRAP).apply { topMargin = dp(12) })

        // ================= Jawab otomatis =================
        section("Jawab otomatis")
        val c2 = card()
        clickRow(c2, "Model Gemini", { Fx.getS("model", Ai.DEFAULT_MODEL).ifBlank { Ai.DEFAULT_MODEL } }) { vt ->
            val m = EditText(ctx).apply { setText(Fx.getS("model", Ai.DEFAULT_MODEL)); setSingleLine(); hint = Ai.DEFAULT_MODEL }
            val box = LinearLayout(ctx).apply { setPadding(dp(22), dp(8), dp(22), 0); addView(m, MATCH, WRAP) }
            AlertDialog.Builder(ctx).setTitle("Nama model")
                .setMessage("Kalau tes koneksi gagal 404, nama model ini sudah tidak tersedia. Cek daftar terbaru di ai.google.dev.")
                .setView(box)
                .setPositiveButton("Simpan") { _, _ ->
                    Fx.putS("model", m.text.toString().trim().ifBlank { Ai.DEFAULT_MODEL })
                    vt.text = Fx.getS("model", Ai.DEFAULT_MODEL)
                }.setNegativeButton("Batal", null).show()
        }
        switchRow(c2, "Ketuk jawaban otomatis", "Mati: hanya menandai jawaban di layar.",
            { Fx.getB("autoTap", false) }, { Fx.putB("autoTap", it) })
        sliderRow(c2, "Maksimal layar", "maxScreens", 20, 3, 60, " layar")

        // ================= Tampilan =================
        section("Tampilan")
        val c3 = card()
        switchRow(c3, "Mode hemat", "Matikan animasi. Cocok untuk HP RAM kecil.",
            { Fx.low }, { v -> Fx.low = v; NoctaService.instance?.closePanels(); onLowChanged() })
        sliderRow(c3, "Ukuran logo", "bubbleSize", 52, 36, 80, " dp")
        sliderRow(c3, "Tinggi tombol dock", "dockItem", 56, 44, 64, " dp")
        sliderRow(c3, "Kepekatan saat disembunyikan", "hideAlpha", 15, 5, 60, " %")

        // ================= Isi dock =================
        section("Isi dock")
        val c4 = card()
        listOf(
            Triple("d_scan", "Scan", "Pilih area layar lalu kirim ke Google, Gemini, atau ChatGPT"),
            Triple("d_answer", "Jawab", "Jawab otomatis lewat Gemini API"),
            Triple("d_apps", "Aplikasi", "Buka aplikasi di jendela kecil"),
            Triple("d_settings", "Setelan", "Pintasan ke halaman ini"),
            Triple("d_hide", "Sembunyi", "Taruh logo di tepi layar"),
            Triple("d_close", "Tutup", "Matikan logo melayang")
        ).forEach { (k, t, s) -> switchRow(c4, t, s, { Fx.getB(k, true) }, { v -> Fx.putB(k, v) }) }

        // ================= Jendela aplikasi =================
        section("Jendela aplikasi")
        val c5 = card()
        fun winLabel(): String {
            val id = Fx.getI("winMode", 5)
            return "$id" + if (id == 5) " (standar Android)" else ""
        }
        clickRow(c5, "Windowing Mode ID", { winLabel() }) { vt ->
            val et2 = EditText(ctx).apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                setText(Fx.getI("winMode", 5).toString()); hint = "Masukkan ID"
            }
            val box = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(22), dp(8), dp(22), 0) }
            box.addView(et2, MATCH, WRAP)
            box.addView(TextView(ctx).apply {
                textSize = 13f
                text = "\nID yang umum:\n• Android standar (AOSP): 5\n• Xiaomi / HyperOS: 12\n" +
                    "• Vivo / iQOO / Oppo / Realme / OnePlus: 100\n• Nothing OS: 102\n\n" +
                    "Kalau aplikasi tetap terbuka penuh layar, coba ID lain dari daftar ini."
            })
            AlertDialog.Builder(ctx).setTitle("Windowing Mode ID").setView(box)
                .setPositiveButton("Simpan") { _, _ ->
                    val v = et2.text.toString().toIntOrNull()
                    if (v != null) { Fx.putI("winMode", v); vt.text = winLabel() }
                }.setNegativeButton("Batal", null).show()
        }
        switchRow(c5, "Pakai shell root", "Jalankan am start --windowingMode lewat su. Butuh HP root.",
            { Fx.getB("useRoot", false) }, { Fx.putB("useRoot", it) })

        return sv
    }
}
