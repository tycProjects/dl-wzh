package com.nocta.floating

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

class MainActivity : AppCompatActivity() {

    private val ctx: Context get() = this
    private lateinit var content: FrameLayout
    private var tabs: List<Pair<View, TextView>> = emptyList()
    private var tab = 0

    private fun dp(v: Int) = Fx.dp(v)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tab = intent.getIntExtra("tab", 0)
        window.statusBarColor = Fx.BG
        window.navigationBarColor = Fx.SURFACE

        val root = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Fx.BG) }
        root.addView(header())
        content = FrameLayout(ctx)
        root.addView(content, LinearLayout.LayoutParams(MATCH, 0, 1f))
        root.addView(tabBar())
        setContentView(root)
        show(tab)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        tab = intent.getIntExtra("tab", tab)
        show(tab)
    }

    override fun onResume() {
        super.onResume()
        if (::content.isInitialized) show(tab)
    }

    // ---------------- kerangka ----------------
    private fun header(): View {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(10))
        }
        val logo = ImageView(ctx).apply {
            setImageResource(R.drawable.logo); contentDescription = "Logo Nocta Floating"
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
        }
        Fx.round(logo, 10)
        val t = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }
        t.addView(Fx.tv(ctx, "NOCTA", 19f, Fx.TEXT).apply { setTypeface(Typeface.DEFAULT_BOLD); letterSpacing = 0.12f })
        t.addView(Fx.tv(ctx, "FLOATING", 11f, Fx.RED_TEXT).apply { letterSpacing = 0.3f })
        row.addView(logo); row.addView(t)
        row.addView(Fx.tv(ctx, "v1.0.0", 12f, Fx.MUTED))
        return row
    }

    private fun tabBar(): View {
        val bar = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; setBackgroundColor(Fx.SURFACE)
        }
        val names = listOf("Beranda", "Aplikasi", "Setelan")
        tabs = names.mapIndexed { i, n ->
            val cell = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(0, dp(54), 1f)
                isClickable = true
                setOnClickListener { show(i) }
            }
            val indicator = View(ctx).apply { layoutParams = LinearLayout.LayoutParams(MATCH, dp(2)) }
            val label = Fx.tv(ctx, n, 14f, Fx.MUTED).apply {
                gravity = Gravity.CENTER; layoutParams = LinearLayout.LayoutParams(MATCH, 0, 1f)
            }
            cell.addView(indicator); cell.addView(label)
            bar.addView(cell)
            Pair(indicator, label)
        }
        val wrap = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        wrap.addView(View(ctx).apply { setBackgroundColor(Fx.LINE) }, LinearLayout.LayoutParams(MATCH, dp(1)))
        wrap.addView(bar)
        return wrap
    }

    private fun show(i: Int) {
        tab = i
        content.removeAllViews()
        tabs.forEachIndexed { k, (ind, lab) ->
            ind.setBackgroundColor(if (k == i) Fx.RED else Color.TRANSPARENT)
            lab.setTextColor(if (k == i) Fx.RED_TEXT else Fx.MUTED)
        }
        content.addView(
            when (i) { 0 -> home(); 1 -> appsPage(); else -> SettingsPage.build(this) { recreate() } },
            FrameLayout.LayoutParams(MATCH, MATCH)
        )
    }

    private fun card(): LinearLayout = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL; background = Fx.panelBg(12)
        setPadding(dp(16), dp(14), dp(16), dp(16))
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(12) }
    }

    private fun gap(c: LinearLayout, h: Int = 10) { c.addView(View(ctx), LinearLayout.LayoutParams(MATCH, dp(h))) }

    // ---------------- Beranda ----------------
    private fun a11yOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return s.split(':').any { it.startsWith("$packageName/") && it.endsWith("NoctaService") }
    }

    private fun home(): View {
        val sv = ScrollView(ctx).apply { isVerticalScrollBarEnabled = false }
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(6), dp(16), dp(10))
        }
        sv.addView(col)

        val on = a11yOn()
        val notRunning = on && NoctaService.instance == null
        if (notRunning) {
            val w = card()
            w.addView(Fx.tv(ctx, "Aksesibilitas tercentang tapi layanan belum berjalan", 16f, Fx.RED_TEXT, true))
            w.addView(Fx.tv(ctx,
                "Di pengaturan HP ini tampil \"Tidak berfungsi\". Biasanya karena habis update aplikasi atau dimatikan sistem.\n\n" +
                "1. Matikan Nocta di Aksesibilitas, lalu nyalakan lagi.\n" +
                "2. Baterai: Tanpa batasan. Nyalakan juga Autostart.\n" +
                "3. Di layar aplikasi terbaru, kunci Nocta (tahan kartunya, pilih kunci).", 13f, Fx.TEXT).apply {
                setPadding(0, dp(6), 0, 0); setLineSpacing(0f, 1.15f)
            })
            gap(w)
            w.addView(Fx.primary(ctx, "Buka pengaturan aksesibilitas") {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            })
            col.addView(w)
        }
        val crash = CrashLog.last()
        if (crash.isNotBlank()) {
            val cc = card()
            cc.addView(Fx.tv(ctx, "Laporan crash terakhir", 15f, Fx.TEXT, true))
            cc.addView(Fx.tv(ctx, "Kirim teks ini ke pengembang supaya penyebabnya bisa diperbaiki.", 12f, Fx.MUTED).apply { setPadding(0, dp(2), 0, dp(6)) })
            cc.addView(Fx.tv(ctx, crash.take(700), 11f, Fx.MUTED).apply { typeface = Typeface.MONOSPACE })
            gap(cc)
            val r = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            r.addView(Fx.secondary(ctx, "Salin") {
                (getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager)
                    .setPrimaryClip(android.content.ClipData.newPlainText("crash", crash))
                android.widget.Toast.makeText(ctx, "Disalin", android.widget.Toast.LENGTH_SHORT).show()
            }.apply { layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply { rightMargin = dp(8) } })
            r.addView(Fx.secondary(ctx, "Hapus") { CrashLog.clear(); show(0) }
                .apply { layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f) })
            cc.addView(r)
            col.addView(cc)
        }
        val c1 = card()
        c1.addView(Fx.tv(ctx, if (on) "Aksesibilitas aktif" else "Aksesibilitas belum aktif", 17f,
            if (on) Fx.TEXT else Fx.RED_TEXT, true))
        c1.addView(Fx.tv(ctx,
            if (on) "Logo Nocta menyala otomatis setiap HP hidup."
            else "Tanpa ini logo tidak bisa tampil di atas aplikasi lain dan tidak bisa membaca layar.", 13f, Fx.MUTED).apply {
            setPadding(0, dp(4), 0, 0)
        })
        gap(c1)
        c1.addView(if (on) Fx.secondary(ctx, "Buka pengaturan aksesibilitas") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        } else Fx.primary(ctx, "Aktifkan di pengaturan") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        if (!on) {
            gap(c1, 8)
            c1.addView(Fx.tv(ctx, "Opsinya abu-abu? Buka Info aplikasi, tekan ⋮ di kanan atas, pilih \"Izinkan setelan terbatas\", lalu coba lagi.", 12f, Fx.MUTED))
            gap(c1, 8)
            c1.addView(Fx.secondary(ctx, "Buka info aplikasi") {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
            })
        }
        col.addView(c1)

        val c2 = card()
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(48) }
        val tc = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f) }
        tc.addView(Fx.tv(ctx, "Logo melayang", 15f, Fx.TEXT))
        tc.addView(Fx.tv(ctx, "Tampilkan atau sembunyikan logo", 12f, Fx.MUTED))
        row.addView(tc)
        row.addView(Fx.toggle(ctx, Fx.bubbleOn) { v ->
            Fx.bubbleOn = v
            val s = NoctaService.instance
            if (s == null && v) android.widget.Toast.makeText(ctx, "Aktifkan aksesibilitas dulu", android.widget.Toast.LENGTH_SHORT).show()
            s?.setBubbleEnabled(v)
        })
        c2.addView(row)
        col.addView(c2)

        val hasKey = Fx.getS("apiKey").isNotBlank()
        val c3 = card()
        c3.addView(Fx.tv(ctx, "Mulai dalam 3 langkah", 15f, Fx.TEXT, true))
        c3.addView(Fx.tv(ctx,
            "1. Aktifkan aksesibilitas Nocta (kartu di atas).\n" +
            "2. Isi API key Gemini di tab Setelan. Tutorialnya ada di sana.\n" +
            "3. Ketuk logo di layar, pilih Jawab, lalu buka halaman soal.", 13f, Fx.TEXT).apply {
            setPadding(0, dp(8), 0, 0); setLineSpacing(0f, 1.15f)
        })
        gap(c3)
        c3.addView(if (hasKey) Fx.secondary(ctx, "Ubah API key") { show(2) } else Fx.primary(ctx, "Isi API key Gemini") { show(2) })
        col.addView(c3)

        val c4 = card()
        c4.addView(Fx.tv(ctx, "Agar tidak dimatikan sistem", 15f, Fx.TEXT, true))
        c4.addView(Fx.tv(ctx, "Set baterai ke \"Tanpa batasan\" dan nyalakan Autostart (Xiaomi, Oppo, Vivo, Realme).", 12f, Fx.MUTED).apply {
            setPadding(0, dp(4), 0, 0)
        })
        gap(c4)
        c4.addView(Fx.secondary(ctx, "Pengaturan baterai") {
            try { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
            catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        })
        col.addView(c4)
        return sv
    }

    // ---------------- Aplikasi ----------------
    private fun appsPage(): View {
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(6), dp(12), dp(8)) }
        val st = AppLauncher.status(ctx)
        val c = card()
        c.addView(Fx.tv(ctx, "Buka di jendela kecil", 16f, Fx.TEXT, true))
        c.addView(Fx.tv(ctx, "Windowing Mode ID: ${AppLauncher.windowMode()} (ubah di Setelan). Freeform sistem: " +
            (if (st.ready) "terdeteksi" else "belum terdeteksi") + ".", 12f, Fx.MUTED).apply { setPadding(0, dp(4), 0, 0) })
        gap(c, 8)
        c.addView(Fx.secondary(ctx, "Aplikasi masih penuh layar?") { guide(st) })
        col.addView(c)
        col.addView(AppLauncher.buildGrid(ctx, 4) { }, LinearLayout.LayoutParams(MATCH, 0, 1f))
        return col
    }

    private fun yn(b: Boolean) = if (b) "ya" else "tidak"

    private fun guide(st: AppLauncher.Status) {
        AlertDialog.Builder(ctx)
            .setTitle("Aplikasi masih penuh layar")
            .setMessage(
                "Biasanya Windowing Mode ID belum cocok dengan HP kamu.\n\n" +
                "1. Buka tab Setelan, bagian Jendela aplikasi, lalu isi Windowing Mode ID:\n" +
                "   Xiaomi/HyperOS 12, Vivo/iQOO/Oppo/Realme/OnePlus 100, Nothing 102, Android standar 5.\n" +
                "2. Di Opsi Pengembang nyalakan \"Aktifkan jendela freeform\" dan \"Paksa aktivitas dapat diubah ukurannya\", lalu restart HP.\n\n" +
                "Status HP kamu:\n" +
                "Fitur freeform bawaan: ${yn(st.feature)}\n" +
                "Opsi jendela freeform: ${yn(st.devFlag)}\n" +
                "Paksa ubah ukuran: ${yn(st.forceResizable)}"
            )
            .setPositiveButton("Buka Opsi Pengembang") { _, _ ->
                try { startActivity(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }
                catch (_: Exception) { startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
            .setNegativeButton("Tutup", null)
            .show()
    }
}
