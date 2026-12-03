package com.nocta.floating

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.GestureResultCallback
import android.accessibilityservice.AccessibilityService.ScreenshotResult
import android.accessibilityservice.AccessibilityService.TakeScreenshotCallback
import android.accessibilityservice.GestureDescription
import android.animation.ValueAnimator
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.net.URLEncoder
import kotlin.math.abs

private class DockItem(val pref: String, val icon: Int, val label: String, val panel: String?, val act: () -> Unit)
private class DockCell(val cell: View, val bar: View, val icon: ImageView, val label: TextView)

/**
 * Service aksesibilitas = rumah semua jendela melayang Nocta.
 * Hidup otomatis saat HP menyala, bisa screenshot, ketuk dan scroll tanpa dialog tambahan.
 */
class NoctaService : AccessibilityService() {

    companion object {
        @Volatile var instance: NoctaService? = null
        val SWATCHES = listOf("#FF4D57", "#FFFFFF", "#22C55E", "#3B82F6", "#FACC15", "#F97316", "#EC4899", "#06B6D4")
    }

    private val ctx: Context get() = this
    private lateinit var wm: WindowManager
    private val handler = Handler(Looper.getMainLooper())
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    private var bubble: ImageView? = null
    private var bubbleP: WindowManager.LayoutParams? = null
    private var bubbleHidden = false

    private var dock: View? = null
    private var dockP: WindowManager.LayoutParams? = null
    private val dockCells = HashMap<String, DockCell>()
    private var panel: View? = null
    private var panelKey: String? = null

    private var box: View? = null
    private var boxP: WindowManager.LayoutParams? = null
    private var result: View? = null
    private var web: View? = null
    private var webView: WebView? = null

    // jawab otomatis
    private var autoRun = false
    private var autoPanel: View? = null
    private var autoP: WindowManager.LayoutParams? = null
    private var autoStatus: TextView? = null
    private var autoBtn: TextView? = null
    private var autoSpin: View? = null
    private val marks = mutableListOf<View>()
    private val autoSeen = HashSet<String>()
    private var autoScreens = 0
    private var autoRetry = 0
    private var noQ = 0
    private var lastSig: String? = null
    private var lastShot = 0L
    private var shotErr = 0

    private fun dp(v: Int) = Fx.dp(v)
    private val bs: Int get() = dp(Fx.getI("bubbleSize", 52))
    private val sw: Int get() = wm.currentWindowMetrics.bounds.width()
    private val sh: Int get() = wm.currentWindowMetrics.bounds.height()
    private fun hideAlpha(): Float = Fx.getI("hideAlpha", 15) / 100f

    // ---------------- lifecycle ----------------
    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        try {
            wm = getSystemService(WINDOW_SERVICE) as WindowManager
            if (Fx.bubbleOn) showBubble()
        } catch (e: Throwable) {
            CrashLog.record(e)
            // coba sekali lagi setelah sistem selesai menyiapkan layanan
            handler.postDelayed({
                try { if (Fx.bubbleOn && bubble == null) showBubble() } catch (e2: Throwable) { CrashLog.record(e2) }
            }, 1500)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onUnbind(intent: Intent?): Boolean {
        removeAll(); instance = null
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        removeAll(); instance = null
        super.onDestroy()
    }

    private fun removeAll() {
        if (!::wm.isInitialized) return
        autoRun = false
        closeAuto()
        closePanels()
        rm(bubble); bubble = null; bubbleP = null
    }

    // ---------------- API untuk aplikasi ----------------
    fun setBubbleEnabled(on: Boolean) {
        if (!::wm.isInitialized) return
        if (on) showBubble() else { closePanels(); rm(bubble); bubble = null; bubbleP = null }
    }

    fun rebuildBubble() {
        if (!::wm.isInitialized) return
        closePanels(); rm(bubble); bubble = null; bubbleP = null
        if (Fx.bubbleOn && !autoRun) showBubble()
    }

    fun closePanels() {
        closeDock(); rm(box); box = null
        closeResult(); closeWeb()
    }

    // ---------------- helper window ----------------
    /** Semua jendela lewat sini: gagal menambah jendela tidak boleh mematikan service. */
    private fun addWin(v: View, p: WindowManager.LayoutParams) {
        try { wm.addView(v, p) } catch (e: Exception) { CrashLog.record(e) }
    }

    private fun rm(v: View?) { if (v != null) try { wm.removeView(v) } catch (_: Exception) {} }

    private fun lp(w: Int, h: Int, focusable: Boolean = false): WindowManager.LayoutParams {
        var flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        flags = if (focusable) flags or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        else flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        val p = WindowManager.LayoutParams(w, h, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY, flags, PixelFormat.TRANSLUCENT)
        p.gravity = Gravity.TOP or Gravity.START
        if (focusable) p.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        return p
    }

    private fun drag(
        handle: View, root: View, p: WindowManager.LayoutParams,
        onDown: () -> Unit = {}, onMoveStart: () -> Unit = {}, onUp: (Boolean) -> Unit = {}
    ) {
        var dx = 0f; var dy = 0f; var sx = 0; var sy = 0; var moved = false
        handle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; sx = p.x; sy = p.y; moved = false; onDown() }
                MotionEvent.ACTION_MOVE -> {
                    if (!moved && (abs(e.rawX - dx) > dp(6) || abs(e.rawY - dy) > dp(6))) { moved = true; onMoveStart() }
                    if (moved) {
                        p.x = sx + (e.rawX - dx).toInt(); p.y = sy + (e.rawY - dy).toInt()
                        try { wm.updateViewLayout(root, p) } catch (_: Exception) {}
                    }
                }
                MotionEvent.ACTION_UP -> onUp(moved)
            }
            true
        }
    }

    private fun resizer(handle: View, root: View, p: WindowManager.LayoutParams, minW: Int, minH: Int) {
        var rx = 0f; var ry = 0f; var rw = 0; var rh = 0
        handle.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { rx = e.rawX; ry = e.rawY; rw = p.width; rh = p.height }
                MotionEvent.ACTION_MOVE -> {
                    p.width = (rw + (e.rawX - rx)).toInt().coerceIn(minW, maxOf(minW, sw - p.x))
                    p.height = (rh + (e.rawY - ry)).toInt().coerceIn(minH, maxOf(minH, sh - p.y))
                    try { wm.updateViewLayout(root, p) } catch (_: Exception) {}
                }
            }
            true
        }
    }

    private fun toast(s: String) = Toast.makeText(ctx, s, Toast.LENGTH_SHORT).show()
    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

    private fun openApp(tab: Int) {
        closeDock()
        startActivity(
            Intent(ctx, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra("tab", tab)
        )
    }

    // ---------------- logo melayang ----------------
    private fun showBubble() {
        if (bubble != null) return
        val iv = ImageView(ctx).apply {
            setImageResource(R.drawable.logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            contentDescription = "Buka menu Nocta"
        }
        Fx.round(iv, (Fx.getI("bubbleSize", 52) * 0.22f).toInt())
        val p = lp(bs, bs).apply { x = sw - bs - dp(6); y = sh / 3 }
        drag(iv, iv, p,
            onDown = { iv.animate().cancel(); iv.alpha = 1f },
            onMoveStart = { closeDock() },
            onUp = { moved ->
                if (moved) settleBubble()
                else if (bubbleHidden) { reveal(); handler.postDelayed({ openDock() }, 220) }
                else openDock()
            })
        addWin(iv, p)
        bubble = iv; bubbleP = p; bubbleHidden = false
    }

    /** Dekat sisi layar -> hide: setengah logo menempel, transparan. */
    private fun settleBubble() {
        val p = bubbleP ?: return
        val iv = bubble ?: return
        val edge = dp(20)
        p.y = p.y.coerceIn(dp(24), sh - bs - dp(24))
        val nearLeft = p.x < edge
        val nearRight = p.x + bs > sw - edge
        if (nearLeft || nearRight) hideBubble(nearLeft)
        else { bubbleHidden = false; iv.alpha = 1f; try { wm.updateViewLayout(iv, p) } catch (_: Exception) {} }
    }

    private fun hideBubble(left: Boolean = (bubbleP?.x ?: 0) + bs / 2 < sw / 2) {
        val p = bubbleP ?: return
        val iv = bubble ?: return
        bubbleHidden = true
        slideX(iv, p, if (left) -bs / 2 else sw - bs / 2)
        if (Fx.low) iv.alpha = hideAlpha() else iv.animate().alpha(hideAlpha()).setDuration(200).start()
    }

    private fun reveal() {
        val p = bubbleP ?: return
        val iv = bubble ?: return
        bubbleHidden = false
        iv.animate().cancel(); iv.alpha = 1f
        slideX(iv, p, if (p.x < sw / 2) dp(6) else sw - bs - dp(6))
    }

    private fun slideX(v: View, p: WindowManager.LayoutParams, to: Int) {
        if (Fx.low) { p.x = to; try { wm.updateViewLayout(v, p) } catch (_: Exception) {}; return }
        ValueAnimator.ofInt(p.x, to).apply {
            duration = 160
            addUpdateListener { p.x = it.animatedValue as Int; try { wm.updateViewLayout(v, p) } catch (_: Exception) {} }
            start()
        }
    }

    private fun ghostBubble(on: Boolean) {
        val v = bubble ?: return
        val p = bubbleP ?: return
        p.flags = if (on) p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        v.alpha = if (on) 0f else if (bubbleHidden) hideAlpha() else 1f
        try { wm.updateViewLayout(v, p) } catch (_: Exception) {}
    }

    // ---------------- dock menu ----------------
    private fun dockItems(): List<DockItem> = listOf(
        DockItem("d_scan", R.drawable.ic_scan, "Scan", "scan") {},
        DockItem("d_answer", R.drawable.ic_answer, "Jawab", "answer") {},
        DockItem("d_apps", R.drawable.ic_apps, "Aplikasi", "apps") {},
        DockItem("d_settings", R.drawable.ic_sliders, "Setelan", null) { openApp(2) },
        DockItem("d_hide", R.drawable.ic_hide, "Sembunyi", null) { closeDock(); hideBubble() },
        DockItem("d_close", R.drawable.ic_close, "Tutup", null) { Fx.bubbleOn = false; setBubbleEnabled(false) }
    )

    private fun closeDock() {
        closePanel()
        rm(dock); dock = null; dockP = null; dockCells.clear()
        if (!autoRun) ghostBubble(false)
    }

    private fun closePanel() {
        rm(panel); panel = null; panelKey = null
        setActive(null)
    }

    private fun setActive(key: String?) {
        for ((k, c) in dockCells) {
            val on = k == key
            c.bar.visibility = if (on) View.VISIBLE else View.INVISIBLE
            c.cell.setBackgroundColor(if (on) Fx.RED_DIM else Color.TRANSPARENT)
            c.icon.setColorFilter(if (on) Fx.RED_TEXT else Fx.TEXT)
            c.label.setTextColor(if (on) Fx.RED_TEXT else Fx.MUTED)
        }
    }

    private fun openDock() {
        val bp = bubbleP ?: return
        closeDock()
        val items = dockItems().filter { Fx.getB(it.pref, true) }
        val dockW = dp(68)
        val logoH = dp(56)
        val itemH = minOf(dp(Fx.getI("dockItem", 56)), maxOf(dp(44), (sh - dp(64) - logoH) / maxOf(1, items.size)))
        val dockH = logoH + items.size * itemH + dp(4)

        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; background = Fx.panelBg(12); setPadding(0, 0, 0, dp(4))
        }
        val logo = ImageView(ctx).apply {
            setImageResource(R.drawable.logo); scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Tutup menu Nocta"
            setPadding(dp(10), dp(10), dp(10), dp(6))
            layoutParams = LinearLayout.LayoutParams(dockW, logoH)
            setOnClickListener { closeDock() }
        }
        col.addView(logo)
        for (it in items) {
            val bar = View(ctx).apply {
                setBackgroundColor(Fx.RED); visibility = View.INVISIBLE
                layoutParams = FrameLayout.LayoutParams(dp(3), itemH - dp(16), Gravity.START or Gravity.CENTER_VERTICAL)
            }
            val ic = Fx.icon(ctx, it.icon, Fx.TEXT, 22)
            val lb = Fx.tv(ctx, it.label, 10f, Fx.MUTED).apply { gravity = Gravity.CENTER; maxLines = 1 }
            val inner = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
                layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            }
            inner.addView(ic); inner.addView(lb)
            val cell = FrameLayout(ctx).apply {
                layoutParams = LinearLayout.LayoutParams(dockW, itemH)
                contentDescription = it.label
                isClickable = true
                addView(inner); addView(bar)
                setOnClickListener { _ ->
                    if (it.panel != null) togglePanel(it.panel) else { closePanel(); it.act() }
                }
            }
            dockCells[it.panel ?: it.pref] = DockCell(cell, bar, ic, lb)
            col.addView(cell)
        }

        val p = lp(dockW, dockH).apply {
            x = (bp.x + bs / 2 - dockW / 2).coerceIn(dp(4), maxOf(dp(4), sw - dockW - dp(4)))
            y = bp.y.coerceIn(dp(24), maxOf(dp(24), sh - dockH - dp(24)))
        }
        addWin(col, p)
        Fx.appear(col)
        dock = col; dockP = p
        ghostBubble(true)
    }

    private fun togglePanel(key: String) { if (panelKey == key) closePanel() else openPanel(key) }

    private fun openPanel(key: String) {
        closePanel()
        val d = dockP ?: return
        val dockW = d.width
        val onRight = d.x + dockW / 2 > sw / 2
        val avail = if (onRight) d.x - dp(12) else sw - (d.x + dockW) - dp(12)
        val want = if (key == "apps") dp(300) else dp(290)
        val pw = minOf(want, avail).coerceAtLeast(minOf(dp(220), avail))
        val px = if (onRight) d.x - dp(8) - pw else d.x + dockW + dp(8)

        val title = when (key) { "scan" -> "Scan"; "answer" -> "Jawab otomatis"; else -> "Aplikasi" }
        val box0 = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; background = Fx.panelBg(12)
            setPadding(dp(14), dp(6), dp(6), dp(14))
        }
        val head = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        head.addView(Fx.tv(ctx, title, 15f, Fx.TEXT, true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        head.addView(Fx.iconButton(ctx, R.drawable.ic_close, "Tutup panel", Fx.MUTED) { closePanel() })
        box0.addView(head)
        val body = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(0, 0, dp(8), 0) }
        box0.addView(body)

        var fixedH = ViewGroup.LayoutParams.WRAP_CONTENT
        when (key) {
            "scan" -> scanContent(body)
            "answer" -> answerContent(body)
            else -> {
                val cols = ((pw - dp(40)) / dp(66)).coerceAtLeast(3)
                body.addView(AppLauncher.buildGrid(ctx, cols) { closeDock() },
                    LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
                fixedH = d.height
            }
        }
        if (fixedH == ViewGroup.LayoutParams.WRAP_CONTENT) {
            box0.measure(View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
            fixedH = box0.measuredHeight
        }
        val p = lp(pw, fixedH, focusable = key == "scan").apply {
            x = px; y = d.y.coerceAtMost(sh - fixedH - dp(24)).coerceAtLeast(dp(24))
        }
        addWin(box0, p)
        Fx.appear(box0)
        panel = box0; panelKey = key
        setActive(key)
    }

    private fun label(c: LinearLayout, s: String) {
        c.addView(Fx.tv(ctx, s, 12f, Fx.MUTED).apply { setPadding(0, dp(14), 0, dp(6)) })
    }

    private fun row(c: LinearLayout, title: String, right: View) {
        val r = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; minimumHeight = dp(48) }
        r.addView(Fx.tv(ctx, title, 14f).apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        r.addView(right)
        c.addView(r)
    }

    // ---- panel Scan ----
    private fun boxColor(): Int = try { Color.parseColor(Fx.getS("boxColor", SWATCHES[0])) } catch (_: Exception) { Color.parseColor(SWATCHES[0]) }

    private fun boxBg(): Drawable = GradientDrawable().apply {
        setColor((boxColor() and 0x00FFFFFF) or 0x14000000)
        setStroke(dp(2), boxColor()); cornerRadius = dp(6).toFloat()
    }

    private fun scanContent(c: LinearLayout) {
        row(c, "Pilih area layar", Fx.toggle(ctx, box != null) { on ->
            if (on) showBox() else { rm(box); box = null }
        })

        label(c, "Warna kotak")
        val sw0 = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val hex = EditText(ctx).apply {
            setText(Fx.getS("boxColor", SWATCHES[0])); setSingleLine(); textSize = 14f
            setTextColor(Fx.TEXT); setHintTextColor(Fx.MUTED); hint = "#RRGGBB"
            background = Fx.fill(Fx.SURFACE2, 6, Fx.EDGE)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
        }
        fun applyColor(h: String) {
            try { Color.parseColor(h) } catch (_: Exception) { toast("Kode warna tidak valid"); return }
            Fx.putS("boxColor", h)
            box?.background = boxBg()
        }
        fun buildSwatches() {
            sw0.removeAllViews()
            for (s in SWATCHES) {
                val sel = s.equals(Fx.getS("boxColor", SWATCHES[0]), true)
                sw0.addView(View(ctx).apply {
                    contentDescription = "Warna $s" + if (sel) ", dipilih" else ""
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL; setColor(Color.parseColor(s))
                        if (sel) setStroke(dp(3), Fx.TEXT) else setStroke(dp(1), Fx.LINE)
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(26), dp(26)).apply { rightMargin = dp(6) }
                    setOnClickListener { applyColor(s); hex.setText(s); buildSwatches() }
                })
            }
        }
        buildSwatches()
        c.addView(sw0)
        hex.setOnEditorActionListener { _, _, _ -> applyColor(hex.text.toString().trim()); buildSwatches(); true }
        label(c, "Kode hex")
        c.addView(hex, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))

        label(c, "Kirim ke")
        val seg = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        fun buildSeg() {
            seg.removeAllViews()
            for ((v, t) in listOf("google" to "Google", "gemini" to "Gemini", "chatgpt" to "ChatGPT")) {
                val sel = Fx.getS("target", "google") == v
                seg.addView(TextView(ctx).apply {
                    text = t; textSize = 13f; gravity = Gravity.CENTER
                    setTextColor(if (sel) Color.WHITE else Fx.TEXT)
                    background = if (sel) Fx.fill(Fx.RED) else Fx.fill(Fx.SURFACE2, 6, Fx.EDGE)
                    layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(6) }
                    isClickable = true
                    setOnClickListener { Fx.putS("target", v); buildSeg() }
                })
            }
        }
        buildSeg()
        c.addView(seg)
        c.addView(View(ctx), LinearLayout.LayoutParams(1, dp(6)))
        row(c, "Edit teks sebelum kirim", Fx.toggle(ctx, Fx.getB("editBefore", false)) { Fx.putB("editBefore", it) })
    }

    // ---- panel Jawab otomatis ----
    private fun answerContent(c: LinearLayout) {
        val key = Fx.getS("apiKey").trim()
        if (key.isEmpty()) {
            c.addView(Fx.tv(ctx, "API key Gemini belum diisi. Tanpa key, jawaban otomatis tidak bisa jalan.", 13f, Fx.RED_TEXT).apply {
                setPadding(0, dp(8), 0, dp(10))
            })
            c.addView(Fx.secondary(ctx, "Isi di Setelan (ada tutorial)") { openApp(2) })
            return
        }
        c.addView(Fx.tv(ctx, "API key terpasang (…${key.takeLast(4)})", 13f, Fx.MUTED).apply { setPadding(0, dp(8), 0, dp(4)) })
        row(c, "Ketuk jawaban otomatis", Fx.toggle(ctx, Fx.getB("autoTap", false)) { Fx.putB("autoTap", it) })

        var n = Fx.getI("maxScreens", 20)
        val value = Fx.tv(ctx, "$n", 15f, Fx.TEXT, true).apply { gravity = Gravity.CENTER; minWidth = dp(40) }
        val stepper = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        fun step(delta: Int) { n = (n + delta).coerceIn(3, 60); Fx.putI("maxScreens", n); value.text = "$n" }
        fun stepBtn(sym: String, desc: String, d: Int) = Fx.secondary(ctx, sym) { step(d) }.apply {
            contentDescription = desc; setPadding(0, 0, 0, 0); textSize = 18f
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
        }
        stepper.addView(stepBtn("−", "Kurangi 5 layar", -5))
        stepper.addView(value)
        stepper.addView(stepBtn("+", "Tambah 5 layar", 5))
        row(c, "Maksimal layar", stepper)

        c.addView(View(ctx), LinearLayout.LayoutParams(1, dp(10)))
        c.addView(Fx.primary(ctx, "Mulai jawab") { closeDock(); startAuto() })
        c.addView(Fx.tv(ctx, "Buka halaman soal dulu. Berhenti sendiri saat soal habis.", 12f, Fx.MUTED).apply {
            setPadding(0, dp(8), 0, 0)
        })
    }

    // ---------------- kotak scan ----------------
    private fun showBox() {
        closeResult(); rm(box)
        val root = FrameLayout(ctx).apply { background = boxBg() }
        val p = lp(sw - dp(48), dp(220)).apply { x = dp(24); y = sh / 3 }

        val ok = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_check); setColorFilter(Color.WHITE); scaleType = ImageView.ScaleType.CENTER
            background = Fx.fill(Fx.RED, 8); contentDescription = "Kirim area ini"
            layoutParams = FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.END).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }
            setOnClickListener { confirmScan() }
        }
        val no = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_close); setColorFilter(Fx.TEXT); scaleType = ImageView.ScaleType.CENTER
            background = Fx.fill(Fx.SURFACE, 8, Fx.EDGE); contentDescription = "Tutup kotak"
            layoutParams = FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.START).apply { setMargins(dp(4), dp(4), dp(4), dp(4)) }
            setOnClickListener { rm(box); box = null }
        }
        val grip = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_grip); setColorFilter(boxColor()); scaleType = ImageView.ScaleType.CENTER
            contentDescription = "Ubah ukuran"
        }
        root.addView(ok); root.addView(no)
        root.addView(grip, FrameLayout.LayoutParams(dp(48), dp(48), Gravity.BOTTOM or Gravity.END))
        resizer(grip, root, p, dp(120), dp(100))
        drag(root, root, p)

        addWin(root, p)
        box = root; boxP = p
    }

    private fun confirmScan() {
        val b = box ?: return
        val p = boxP ?: return
        val r = Rect(p.x, p.y, p.x + p.width, p.y + p.height)
        closeDock()
        b.visibility = View.INVISIBLE
        bubble?.visibility = View.INVISIBLE
        handler.postDelayed({
            grab { full ->
                box?.visibility = View.VISIBLE; bubble?.visibility = View.VISIBLE
                if (full == null) {
                    toast("Gagal menangkap layar (kode $shotErr). Tunggu 1-2 detik lalu coba lagi.")
                } else {
                    var out: Bitmap? = null
                    try {
                        val sc = full.width.toFloat() / sw
                        val l = (r.left * sc).toInt().coerceIn(0, full.width - 1)
                        val t = (r.top * sc).toInt().coerceIn(0, full.height - 1)
                        val w = (r.width() * sc).toInt().coerceIn(1, full.width - l)
                        val h = (r.height() * sc).toInt().coerceIn(1, full.height - t)
                        out = Bitmap.createBitmap(full, l, t, w, h)
                    } catch (_: Exception) {}
                    if (out == null) toast("Gagal membaca layar") else ocr(out)
                }
            }
        }, 300)
    }

    /** Screenshot seluruh layar (Android 11+, tanpa dialog rekam layar). */
    private fun grab(done: (Bitmap?) -> Unit) {
        lastShot = System.currentTimeMillis()
        takeScreenshot(Display.DEFAULT_DISPLAY, mainExecutor, object : TakeScreenshotCallback {
            override fun onSuccess(s: ScreenshotResult) {
                var out: Bitmap? = null
                try {
                    val hw = Bitmap.wrapHardwareBuffer(s.hardwareBuffer, s.colorSpace)
                    out = hw?.copy(Bitmap.Config.ARGB_8888, false)
                    hw?.recycle()
                } catch (_: Exception) {
                } finally {
                    try { s.hardwareBuffer.close() } catch (_: Exception) {}
                }
                done(out)
            }

            override fun onFailure(errorCode: Int) { shotErr = errorCode; done(null) }
        })
    }

    private fun ocr(b: Bitmap) {
        recognizer.process(InputImage.fromBitmap(b, 0))
            .addOnSuccessListener { deliver(it.text.trim().replace(Regex("\\s+"), " ")) }
            .addOnFailureListener { showResult("") }
    }

    private fun deliver(text: String) {
        if (text.isBlank()) { showResult(""); return }
        if (Fx.getB("editBefore", false)) showResult(text) else openWeb(Fx.getS("target", "google"), text)
    }

    // ---------------- hasil scan (editor) ----------------
    private fun closeResult() { rm(result); result = null }

    private fun showResult(text: String) {
        closeResult()
        val col = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL; background = Fx.panelBg(12)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        col.addView(Fx.tv(ctx, if (text.isEmpty()) "Teks tidak terbaca" else "Hasil scan", 12f, Fx.MUTED))
        val et = EditText(ctx).apply {
            setText(text); hint = "Geser kotaknya atau ketik soalnya di sini"
            setHintTextColor(Fx.MUTED); setTextColor(Fx.TEXT); textSize = 15f
            maxLines = 6; background = null; setPadding(0, dp(8), 0, dp(8))
        }
        col.addView(et)
        val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(6), 0, 0) }
        fun go(kind: String) {
            val q = et.text.toString().trim()
            if (q.isEmpty()) toast("Teks masih kosong") else { closeResult(); openWeb(kind, q) }
        }
        fun b(label: String, kind: String) {
            val sel = Fx.getS("target", "google") == kind
            row.addView((if (sel) Fx.primary(ctx, label) { go(kind) } else Fx.secondary(ctx, label) { go(kind) }).apply {
                textSize = 13f; setPadding(0, 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(6) }
            })
        }
        b("Google", "google"); b("Gemini", "gemini"); b("ChatGPT", "chatgpt")
        row.addView(Fx.iconButton(ctx, R.drawable.ic_close, "Tutup", Fx.MUTED) { closeResult() })
        col.addView(row)

        val p = lp(sw - dp(32), ViewGroup.LayoutParams.WRAP_CONTENT, focusable = true).apply { x = dp(16); y = dp(70) }
        addWin(col, p)
        Fx.appear(col)
        result = col
    }

    // ---------------- Google / Gemini / ChatGPT melayang ----------------
    private fun closeWeb() {
        rm(web); web = null
        try { webView?.destroy() } catch (_: Exception) {}
        webView = null
    }

    private fun openWeb(kind: String, q: String) {
        closeWeb()
        val (title, url) = when (kind) {
            "google" -> "Google" to "https://www.google.com/search?q=" + enc(q)
            "chatgpt" -> "ChatGPT" to "https://chatgpt.com/?q=" + enc("Jawab soal ini: $q")
            else -> "Gemini" to "https://gemini.google.com/app"
        }
        if (kind == "gemini") {
            (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("soal", q))
            toast("Teks disalin. Tempel di kolom Gemini.")
        }
        val wv = try {
            WebView(ctx).apply {
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webViewClient = WebViewClient()
                loadUrl(url)
            }
        } catch (e: Throwable) {
            // HP tanpa Android System WebView: buka di browser biasa
            CrashLog.record(e)
            toast("WebView tidak tersedia, dibuka di browser")
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
            return
        }
        webView = wv

        val w = sw - dp(16)
        val h = maxOf(dp(320), sh * 52 / 100)
        val p = lp(w, h, focusable = true).apply { x = dp(8); y = sh - h - dp(24) }
        val outer = FrameLayout(ctx).apply { background = Fx.panelBg(12) }
        val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(2), dp(6), dp(10)) }
        val header = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(Fx.tv(ctx, title, 15f, Fx.TEXT, true).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        header.addView(Fx.iconButton(ctx, R.drawable.ic_hide, "Kembali", Fx.TEXT) { wv.goBack() })
        header.addView(Fx.iconButton(ctx, R.drawable.ic_open, "Buka di browser", Fx.TEXT) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(wv.url ?: url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Exception) {}
            closeWeb()
        })
        header.addView(Fx.iconButton(ctx, R.drawable.ic_close, "Tutup", Fx.TEXT) { closeWeb() })
        col.addView(header)
        col.addView(wv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        outer.addView(col, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val grip = ImageView(ctx).apply {
            setImageResource(R.drawable.ic_grip); setColorFilter(Fx.MUTED); scaleType = ImageView.ScaleType.CENTER
            contentDescription = "Ubah ukuran"
        }
        outer.addView(grip, FrameLayout.LayoutParams(dp(40), dp(40), Gravity.BOTTOM or Gravity.END))
        resizer(grip, outer, p, dp(240), dp(200))
        drag(header, outer, p)
        addWin(outer, p)
        Fx.appear(outer)
        web = outer
    }

    // ================= JAWAB OTOMATIS =================
    private class Pick(val box: Rect, val label: String)

    private fun normQ(q: String) = q.lowercase().filter { it.isLetterOrDigit() }.take(30)

    private fun ghost(v: View?, p: WindowManager.LayoutParams?, on: Boolean) {
        if (v == null || p == null) return
        p.flags = if (on) p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        else p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        v.alpha = if (on) 0f else 1f
        try { wm.updateViewLayout(v, p) } catch (_: Exception) {}
    }

    private fun startAuto() {
        if (autoRun) return
        if (Fx.getS("apiKey").isBlank()) { toast("Isi API key Gemini dulu di Setelan"); return }
        closePanels()
        autoRun = true; autoScreens = 0; autoRetry = 0; noQ = 0; lastSig = null
        autoSeen.clear()
        showAutoPanel()
        ghostBubble(true)
        autoStep()
    }

    /** Satu pil kecil: loading, status, Stop. Jawaban muncul sebagai tanda di samping opsi. */
    private fun showAutoPanel() {
        rm(autoPanel)
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            background = Fx.panelBg(12); setPadding(dp(14), dp(6), dp(6), dp(6))
        }
        val spin = ProgressBar(ctx).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(Fx.RED_TEXT)
            layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
        }
        val st = Fx.tv(ctx, "Memulai…", 13f, Fx.TEXT).apply {
            maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(10); rightMargin = dp(8)
            }
        }
        val btn = Fx.primary(ctx, "Stop") { if (autoRun) stopAuto("Dihentikan") else closeAuto() }
            .apply { minHeight = dp(44); setPadding(dp(16), 0, dp(16), 0) }
        row.addView(spin); row.addView(st); row.addView(btn)
        autoStatus = st; autoBtn = btn; autoSpin = spin

        val w = minOf(sw - dp(24), dp(330))
        row.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
        val p = lp(w, row.measuredHeight).apply { x = (sw - w) / 2; y = sh - row.measuredHeight - dp(96) }
        addWin(row, p)
        Fx.appear(row)
        autoPanel = row; autoP = p
    }

    private fun setAutoStatus(s: String) { autoStatus?.text = s }

    private fun clearMarks() { marks.forEach { rm(it) }; marks.clear() }

    /** Tanda jawaban di tepi kanan, sejajar dengan opsi. Teks "B" + merah; tidak bergantung warna saja. */
    private fun addMark(y: Int, label: String) {
        val t = TextView(ctx).apply {
            text = label; textSize = 14f; setTextColor(Color.WHITE)
            setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL))
            setPadding(dp(10), dp(4), dp(10), dp(4))
            background = Fx.fill(Fx.RED, 6)
        }
        t.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        val p = lp(t.measuredWidth, t.measuredHeight).apply {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            x = sw - t.measuredWidth - dp(8)
            this.y = y.coerceIn(0, maxOf(0, sh - t.measuredHeight))
        }
        try { addWin(t, p); marks.add(t) } catch (_: Exception) {}
    }

    private fun stopAuto(msg: String) {
        autoRun = false
        clearMarks()
        setAutoStatus(msg)
        autoBtn?.text = "Tutup"
        autoSpin?.visibility = View.GONE
        ghost(autoPanel, autoP, false)
        ghostBubble(false)
    }

    private fun closeAuto() {
        autoRun = false
        clearMarks()
        rm(autoPanel); autoPanel = null; autoP = null
        ghostBubble(false)
    }

    private fun autoStep() {
        if (!autoRun) return
        if (autoScreens >= Fx.getI("maxScreens", 20)) { stopAuto("Selesai: batas $autoScreens layar tercapai"); return }
        clearMarks()
        setAutoStatus("Membaca layar ${autoScreens + 1}…")
        ghost(autoPanel, autoP, true)
        val wait = maxOf(400L, 1300L - (System.currentTimeMillis() - lastShot))
        handler.postDelayed({
            if (!autoRun) { ghost(autoPanel, autoP, false); return@postDelayed }
            grab { bmp ->
                ghost(autoPanel, autoP, false)
                if (!autoRun) return@grab
                if (bmp == null) { stopAuto("Gagal screenshot (kode $shotErr)"); return@grab }
                autoRead(bmp)
            }
        }, wait)
    }

    private fun noQuestions() {
        noQ++
        if (noQ >= 2) stopAuto("Soal habis, selesai") else { autoScreens++; autoScroll() }
    }

    private fun autoRead(bmp: Bitmap) {
        recognizer.process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { vt ->
                if (!autoRun) return@addOnSuccessListener
                val lines = vt.textBlocks.flatMap { it.lines }
                    .filter { it.boundingBox != null }
                    .sortedBy { it.boundingBox!!.top }
                val sig = lines.joinToString("|") { it.text }
                if (lastSig != null && sig == lastSig) { stopAuto("Selesai: sudah paling bawah"); return@addOnSuccessListener }
                lastSig = sig
                if (lines.isEmpty()) { noQuestions(); return@addOnSuccessListener }
                askAi(lines.map { it.text }, lines.map { it.boundingBox!! }, bmp.width)
            }
            .addOnFailureListener { stopAuto("OCR gagal") }
    }

    private fun askAi(texts: List<String>, boxes: List<Rect>, bmpW: Int) {
        setAutoStatus("Menjawab layar ${autoScreens + 1}…")
        Ai.solve(texts) { answers, err ->
            if (!autoRun) return@solve
            if (err != null) {
                if (err.startsWith("429") && autoRetry < 3) {
                    autoRetry++
                    setAutoStatus("Kena batas API, tunggu 20 detik ($autoRetry/3)…")
                    handler.postDelayed({ if (autoRun) askAi(texts, boxes, bmpW) }, 20000)
                    return@solve
                }
                stopAuto("Gagal: $err")
                return@solve
            }
            autoRetry = 0
            val fresh = (answers ?: emptyList()).filter { autoSeen.add(normQ(it.q)) }
            if (fresh.isEmpty()) { noQuestions(); return@solve }
            noQ = 0
            autoScreens++
            val picks = fresh.filter { it.line in boxes.indices }.map { Pick(boxes[it.line], it.answer.take(12)) }
            showAnswers(picks, bmpW.toFloat() / sw)
        }
    }

    private fun showAnswers(picks: List<Pick>, sc: Float) {
        if (!autoRun) return
        for (p in picks) addMark((p.box.top / sc).toInt(), p.label)
        setAutoStatus(if (picks.isEmpty()) "Layar $autoScreens: tidak ada jawaban" else "Jawaban: " + picks.joinToString(", ") { it.label })
        if (Fx.getB("autoTap", false) && picks.isNotEmpty()) {
            tapAll(picks.map { it.box }, sc, 0) { clearMarks(); autoScroll() }
        } else {
            handler.postDelayed({ if (autoRun) { clearMarks(); autoScroll() } }, 2200)
        }
    }

    private fun tapAll(boxes: List<Rect>, sc: Float, i: Int, done: () -> Unit) {
        if (!autoRun || i >= boxes.size) { done(); return }
        ghost(autoPanel, autoP, true)
        val b = boxes[i]
        tap(b.exactCenterX() / sc, b.exactCenterY() / sc) {
            handler.postDelayed({ tapAll(boxes, sc, i + 1, done) }, 450)
        }
    }

    private fun autoScroll() {
        if (!autoRun) return
        setAutoStatus("Scroll ke bawah…")
        ghost(autoPanel, autoP, true)
        val x = sw / 2f
        swipe(x, sh * 0.78f, x, sh * 0.30f, 500) { handler.postDelayed({ autoStep() }, 900) }
    }

    private fun gesture(path: Path, dur: Long, done: () -> Unit) {
        val g = GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, dur)).build()
        val ok = dispatchGesture(g, object : GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { done() }
            override fun onCancelled(gestureDescription: GestureDescription?) { done() }
        }, null)
        if (!ok) done()
    }

    private fun tap(x: Float, y: Float, done: () -> Unit) =
        gesture(Path().apply { moveTo(x, y) }, 60, done)

    private fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, dur: Long, done: () -> Unit) =
        gesture(Path().apply { moveTo(x1, y1); lineTo(x2, y2) }, dur, done)
}
