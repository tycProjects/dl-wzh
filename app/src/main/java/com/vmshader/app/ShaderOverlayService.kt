package com.vmshader.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

/**
 * v34 - janela flutuante "painel de controle" do VMshader.
 *
 * NÃO desenha mais nada por cima do Roblox (sem captura de tela, sem GL, sem acessibilidade de toque).
 * É só um botão redondo que se arrasta e um painel (abas "Pastas" e "Ajustes") para escolher quais
 * pastas de shaders ficam ligadas e ajustar os parâmetros de cada uma. A cada mudança, grava um arquivo
 * público (active_shaders.json, com o texto de cada shader já pronto) que o shader injetado DENTRO do
 * processo do Roblox (ver tools/roblox-injector/) deve ler para aplicar de verdade. Essa leitura e a
 * aplicação em si ainda não existem no injetor (ele só prova, no logcat, que achou o Vulkan) - ver README.
 */
class ShaderOverlayService : Service() {

    companion object {
        const val EXTRA_CONFIG_JSON = "vmshader_config_json"
        const val ACTION_STOP = "com.vmshader.app.STOP"
        const val ACTION_SHOW = "com.vmshader.app.SHOW"
        private const val CHANNEL_ID = "vmshader_overlay_channel"
        private const val NOTIF_ID = 1042
        @Volatile var running = false
    }

    // ---------------- estado ----------------
    private lateinit var windowManager: WindowManager
    private val main = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("vmshader_ui", Context.MODE_PRIVATE) }

    private var rootOverlayView: LinearLayout? = null
    private lateinit var hudParams: WindowManager.LayoutParams

    private var minimized = false         // abre com o painel fechado; fechar = botão redondo com a logo
    private var dockRight = true
    private var stopping = false
    private var cardAdded = false
    private var foregroundStarted = false

    private var page = 0                  // 0 Pastas, 1 Ajustes
    private var btnSizeDp = 58
    private var btnAlpha = 1.0f
    private var panelScale = 1.0f
    private var panelAlpha = 0.96f
    private var showPill = true
    private var contentHolder: LinearLayout? = null

    // cores (tema azul do VMshader)
    private val cAccent = Color.parseColor("#5A99E0")
    private val cText = Color.parseColor("#2B4A73")
    private val cSoft = Color.parseColor("#6B8FBF")
    private val cBorder = Color.parseColor("#C7E1FC")
    private val cOn = Color.parseColor("#47B81D")
    private val cOff = Color.parseColor("#E03A3E")

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        btnSizeDp = prefs.getInt("btn_size", 58)
        btnAlpha = prefs.getFloat("btn_alpha", 1.0f)
        panelScale = prefs.getFloat("panel_scale", 1.0f)
        panelAlpha = prefs.getFloat("panel_alpha", 0.96f)
        showPill = prefs.getBoolean("show_pill", true)
        ExtraShaders.load(prefs)
        rescanExtras()
        running = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent.action == ACTION_SHOW) {
            if (cardAdded) expandCard()
            return START_NOT_STICKY
        }
        // EXTRA_CONFIG_JSON (resolução/efeitos escolhidos na home) ainda não tem um destino: os efeitos
        // embutidos (qUINT_ssr etc.) dependiam do renderer antigo, removido nesta versão. Só "Pastas" é
        // aplicado de verdade (quando o injetor estiver pronto). Ver README.
        if (!foregroundStarted) {
            startForegroundNotification()
            foregroundStarted = true
        }
        if (!cardAdded) createFloatingCardWindow()
        rebuildCardUi()
        return START_NOT_STICKY
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // ---------------- notificação / serviço em primeiro plano ----------------
    private fun startForegroundNotification() {
        val channel = NotificationChannel(CHANNEL_ID, "VMshader Sobreposicao", NotificationManager.IMPORTANCE_LOW)
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)

        fun action(code: Int, act: String) = PendingIntent.getService(
            this, code,
            Intent(this, ShaderOverlayService::class.java).setAction(act),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("VMshader ativo")
            .setContentText("Toque em \"Abrir\" para mostrar a janela flutuante")
            .setSmallIcon(android.R.drawable.ic_menu_view)
            .setOngoing(true)
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_view), "Abrir", action(1, ACTION_SHOW)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    Icon.createWithResource(this, android.R.drawable.ic_menu_close_clear_cancel), "Parar", action(2, ACTION_STOP)
                ).build()
            )
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    // ---------------- geometria da janela flutuante ----------------
    private fun screenW() = windowManager.maximumWindowMetrics.bounds.width()
    private fun screenH() = windowManager.maximumWindowMetrics.bounds.height()
    private fun btnPx() = dp(btnSizeDp)
    private fun pillH() = if (showPill) dp(28) else 0
    private fun bubbleW() = maxOf(btnPx(), if (showPill) dp(96) else 0)
    private fun bubbleH() = btnPx() + pillH()

    private fun panelW(): Int {
        val w = screenW()
        val frac = if (w > screenH()) 0.52f else 0.9f
        return ((w * frac).toInt().coerceAtMost(dp(380)).coerceAtLeast(dp(260)) * panelScale).toInt()
    }

    private fun panelH(): Int =
        (((screenH() - dp(16)).coerceAtMost(dp(460)).coerceAtLeast(dp(240))) * panelScale).toInt()

    private fun createFloatingCardWindow() {
        if (cardAdded && rootOverlayView != null) return
        val container = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        hudParams = WindowManager.LayoutParams(
            bubbleW(),
            bubbleH(),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or   // toque fora do painel SEMPRE vai pro jogo
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = screenW() - bubbleW()
            y = screenH() / 3
        }

        rootOverlayView = container
        container.setOnTouchListener { v, e ->
            if (e.action == MotionEvent.ACTION_OUTSIDE) {
                hideKeyboard(v)
                setPanelFocusable(false)
            }
            false
        }
        rebuildCardUi()
        if (!minimized) {
            hudParams.x = ((screenW() - panelW()) / 2).coerceAtLeast(0)
            hudParams.y = dp(24)
        }
        windowManager.addView(container, hudParams)
        cardAdded = true
    }

    /** Encosta a janela (botão ou painel) na lateral e mantém dentro da tela. */
    private fun applyDockedPosition() {
        val container = rootOverlayView ?: return
        val pw = if (minimized) bubbleW() else panelW()
        val ph = if (minimized) bubbleH() else panelH()
        hudParams.x = if (dockRight) screenW() - pw else 0
        hudParams.y = hudParams.y.coerceIn(0, (screenH() - ph).coerceAtLeast(0))
        if (cardAdded) windowManager.updateViewLayout(container, hudParams)
    }

    private fun expandCard() {
        minimized = false
        rebuildCardUi()
        applyDockedPosition()
    }

    private fun collapseToBubble() {
        setPanelFocusable(false)
        dockRight = (hudParams.x + panelW() / 2) > screenW() / 2
        minimized = true
        rebuildCardUi()
        applyDockedPosition()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (cardAdded) main.post { rebuildCardUi(); applyDockedPosition() }
    }

    /** Janela focável só enquanto digita (busca / nome do preset), para o teclado aparecer. */
    private fun setPanelFocusable(focusable: Boolean) {
        val container = rootOverlayView ?: return
        val notFocusable = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        val watchOutside = WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        val notModal = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        val base = hudParams.flags or notModal
        val wanted = if (focusable) (base and notFocusable.inv()) or watchOutside
        else (base or notFocusable) and watchOutside.inv()
        if (wanted != hudParams.flags) {
            hudParams.flags = wanted
            if (cardAdded) windowManager.updateViewLayout(container, hudParams)
        }
    }

    private fun hideKeyboard(v: View) {
        runCatching { getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(v.windowToken, 0) }
    }

    // ---------------- blocos de interface ----------------
    private fun rounded(color: Int, radiusDp: Int, strokeColor: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radiusDp).toFloat()
            if (strokeColor != null) setStroke(dp(1), strokeColor)
        }

    private fun label(text: String, sizeSp: Float, color: Int, bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = sizeSp
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun lp(w: Int, h: Int, weight: Float = 0f, top: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(w, h, weight).apply { topMargin = top }

    private fun chip(text: String, selected: Boolean, onClick: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(if (selected) Color.WHITE else cAccent)
            background = if (selected) rounded(cAccent, 999) else rounded(Color.WHITE, 999, cBorder)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            setOnClickListener { onClick() }
        }

    private fun switchView(isOn: Boolean, onToggle: (Boolean) -> Unit): View {
        val track = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(46), dp(26))
            background = rounded(if (isOn) cOn else Color.parseColor("#B8C7DA"), 13)
        }
        val thumb = View(this).apply {
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(Color.WHITE) }
            layoutParams = FrameLayout.LayoutParams(dp(20), dp(20)).apply {
                gravity = Gravity.CENTER_VERTICAL or (if (isOn) Gravity.END else Gravity.START)
                marginStart = dp(3)
                marginEnd = dp(3)
            }
        }
        track.addView(thumb)
        track.setOnClickListener { onToggle(!isOn) }
        return track
    }

    private fun sliderRow(
        title: String, lo: Float, hi: Float, value: Float,
        fmt: (Float) -> String, onChange: (Float) -> Unit
    ): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(2))
        }
        val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val valueTv = label(fmt(value), 13f, cAccent, true)
        head.addView(label(title, 13f, cSoft).apply { layoutParams = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) })
        head.addView(valueTv)
        val bar = SeekBar(this).apply {
            this.max = 1000
            progress = (((value - lo) / (hi - lo)) * 1000f).toInt().coerceIn(0, 1000)
            progressTintList = ColorStateList.valueOf(cAccent)
            thumbTintList = ColorStateList.valueOf(cAccent)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = lo + (hi - lo) * p / 1000f
                    valueTv.text = fmt(v)
                    if (fromUser) onChange(v)
                }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
            setOnTouchListener { v, _ -> v.parent.requestDisallowInterceptTouchEvent(true); false }
        }
        col.addView(head)
        col.addView(bar)
        return col
    }

    private fun logoImage(sizePx: Int, round: Boolean): ImageView =
        ImageView(this).apply {
            setImageResource(R.drawable.vmshader_logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                if (round) shape = GradientDrawable.OVAL else cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor("#C5E0FF"))
                setStroke(dp(2), Color.WHITE)
            }
            clipToOutline = true
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
        }

    // ---------------- arrastar ----------------
    private fun attachBubbleTouch(target: View, container: View) {
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        var startX = 0
        var startY = 0
        var downX = 0f
        var downY = 0f
        var moved = false

        target.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = hudParams.x
                    startY = hudParams.y
                    downX = e.rawX
                    downY = e.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - downX).toInt()
                    val dy = (e.rawY - downY).toInt()
                    if (abs(dx) > slop || abs(dy) > slop) moved = true
                    if (moved) {
                        hudParams.x = (startX + dx).coerceIn(0, (screenW() - bubbleW()).coerceAtLeast(0))
                        hudParams.y = (startY + dy).coerceIn(0, (screenH() - bubbleH()).coerceAtLeast(0))
                        if (cardAdded) windowManager.updateViewLayout(container, hudParams)
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        expandCard()
                    } else {
                        dockRight = (hudParams.x + bubbleW() / 2) > screenW() / 2
                        applyDockedPosition()
                    }
                    true
                }
                else -> false
            }
        }
    }

    private fun attachDragListener(target: View, container: View) {
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        target.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = hudParams.x
                    initialY = hudParams.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    hudParams.x = initialX + (event.rawX - initialTouchX).toInt()
                    hudParams.y = initialY + (event.rawY - initialTouchY).toInt()
                    if (cardAdded) windowManager.updateViewLayout(container, hudParams)
                    true
                }
                else -> false
            }
        }
    }

    // ---------------- montagem do painel ----------------
    private fun anyPastaAtiva() = ExtraShaders.order.isNotEmpty()

    private fun rebuildCardUi() {
        val container = rootOverlayView ?: return
        container.removeAllViews()
        contentHolder = null

        if (minimized) {
            hudParams.width = bubbleW()
            hudParams.height = bubbleH()
            container.setPadding(0, 0, 0, 0)
            container.background = null
            container.gravity = Gravity.CENTER_HORIZONTAL
            val bubble = logoImage(btnPx(), round = true)
            bubble.alpha = btnAlpha
            attachBubbleTouch(bubble, container)
            container.addView(bubble)
            if (showPill) {
                val active = anyPastaAtiva()
                val pill = TextView(this).apply {
                    text = if (active) "Shaders: On" else "Shaders: Off"
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setTextColor(if (active) cOn else cOff)
                    background = rounded(Color.WHITE, 999, if (active) cOn else cOff)
                    alpha = btnAlpha
                    setPadding(dp(10), dp(3), dp(10), dp(3))
                    layoutParams = lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(4))
                    setOnClickListener { expandCard() }
                }
                container.addView(pill)
            }
            if (cardAdded) windowManager.updateViewLayout(container, hudParams)
            return
        }

        hudParams.width = panelW()
        hudParams.height = panelH()
        container.gravity = Gravity.START
        container.setPadding(dp(14), dp(12), dp(14), dp(12))
        container.background = GradientDrawable().apply {
            setColor(Color.argb((panelAlpha * 255).toInt(), 0xE6, 0xF1, 0xFF))
            cornerRadius = dp(28).toFloat()
            setStroke(dp(2), Color.WHITE)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        header.addView(logoImage(dp(40), round = false))
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(10) }
        }
        titleCol.addView(label("VMshader", 17f, cText, true))
        titleCol.addView(label(if (anyPastaAtiva()) "Shaders: On" else "Shaders: Off", 12f, if (anyPastaAtiva()) cOn else cOff, true))
        header.addView(titleCol)
        header.addView(chip("×", false) { collapseToBubble() })
        attachDragListener(header, container)
        container.addView(header)

        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val names = listOf("Pastas", "Ajustes")
        names.forEachIndexed { i, n ->
            val t = chip(n, page == i) {
                page = i
                rebuildCardUi()
            }
            t.layoutParams = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (i > 0) marginStart = dp(6)
            }
            tabs.addView(t)
        }
        container.addView(tabs)

        val scroller = android.widget.ScrollView(this).apply {
            layoutParams = lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f, dp(8))
            isVerticalScrollBarEnabled = false
        }
        val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroller.addView(holder)
        container.addView(scroller)
        contentHolder = holder
        renderPage()
    }

    private fun renderPage() {
        val holder = contentHolder ?: return
        holder.removeAllViews()
        when (page) {
            0 -> foldersPage(holder)
            else -> settingsPage(holder)
        }
    }

    private fun renderPageSafe() { runCatching { renderPage() } }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Color.WHITE, 16)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(8))
    }

    // ---------------- aba Pastas (pastas de shaders) ----------------
    private val extraExpanded = HashSet<String>()
    private val saveExtraRunnable = Runnable {
        ExtraShaders.save(prefs)
        writeSharedState()
    }

    private fun saveExtraSoon() {
        main.removeCallbacks(saveExtraRunnable)
        main.postDelayed(saveExtraRunnable, 600)
    }

    private fun rescanExtras() {
        val appCtx = applicationContext
        Thread {
            try { ExtraShaders.scan(appCtx) } catch (_: Exception) { }
            try { ExtraShaders.enableDefaultsIfFirstRun(prefs) } catch (_: Exception) { }
            main.post {
                if (!stopping) {
                    saveExtraSoon()
                    renderPageSafe()
                }
            }
        }.start()
    }

    /**
     * Grava /sdcard/VMshader/active_shaders.json com o texto GLSL já pronto (ExtraShaders.prepare) de cada
     * pasta ligada e os valores dos ajustes. É o que o injetor (rodando dentro do processo do Roblox,
     * ver tools/roblox-injector/) precisa ler para aplicar de verdade - leitura e aplicação ainda não
     * implementadas no injetor. Fica num caminho público porque o injetor roda num APK diferente deste.
     */
    private fun writeSharedState() {
        try {
            val dir = java.io.File(Environment.getExternalStorageDirectory(), "VMshader")
            dir.mkdirs()
            val arr = JSONArray()
            for (id in ExtraShaders.order) {
                if (ExtraShaders.errors.containsKey(id)) continue
                val entry = ExtraShaders.entries.firstOrNull { it.id == id } ?: continue
                val params = JSONObject()
                for (p in entry.params) params.put(p.uniform, ExtraShaders.valueOf(id, p))
                val item = JSONObject()
                item.put("title", entry.title)
                item.put("pack", entry.pack)
                item.put("source", ExtraShaders.prepare(entry.source))
                item.put("params", params)
                arr.put(item)
            }
            val obj = JSONObject()
            obj.put("updatedAt", System.currentTimeMillis())
            obj.put("activeShaders", arr)
            java.io.File(dir, "active_shaders.json").writeText(obj.toString())
        } catch (_: Exception) {
        }
    }

    private fun foldersPage(holder: LinearLayout) {
        val info = card()
        info.addView(label("Pastas de shaders", 14f, cText, true))
        info.addView(label(
            "Ligue as pastas que devem ser aplicadas dentro do Roblox pelo injetor. Para importar (inclusive " +
                "ReShade com .fx), toque em \"importar pasta de shaders\" na tela inicial do app, ou copie a pasta para:\n" +
                ExtraShaders.userRoot(this).absolutePath,
            11f, cSoft))
        val refresh = chip("Atualizar lista", false) { rescanExtras() }
        refresh.layoutParams = lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(8))
        info.addView(refresh)
        holder.addView(info)

        val list = ExtraShaders.entries
        if (list.isEmpty()) {
            val empty = card()
            empty.addView(label("Nenhum shader encontrado ainda. Importe uma pasta e toque em Atualizar lista.", 12f, cSoft))
            holder.addView(empty)
            return
        }
        var lastPack = ""
        for (e in list) {
            if (e.pack != lastPack) {
                lastPack = e.pack
                holder.addView(label(e.pack, 13f, cAccent, true).apply { setPadding(dp(4), dp(8), 0, dp(2)) })
            }
            holder.addView(extraCard(e))
        }
    }

    private fun extraCard(e: ExtraShaders.Entry): View {
        val isOn = ExtraShaders.isOn(e.id)
        val open = extraExpanded.contains(e.id)
        val err = ExtraShaders.errors[e.id]
        val card = card()
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            if (e.params.isNotEmpty()) {
                setOnClickListener {
                    if (open) extraExpanded.remove(e.id) else extraExpanded.add(e.id)
                    renderPage()
                }
            }
        }
        col.addView(label(e.title + (if (e.params.isNotEmpty()) (if (open) "  ▲" else "  ▼") else ""), 13f, cText, true))
        if (err != null) {
            col.addView(label("Erro: " + err.take(220), 11f, cOff))
        } else {
            val n = e.params.size
            col.addView(label((if (isOn) "Ligado · " else "") + (if (n > 0) "$n ajustes" else "sem ajustes"), 11f, cSoft))
        }
        row.addView(col)
        row.addView(switchView(isOn) { v ->
            ExtraShaders.setOn(e.id, v)
            saveExtraSoon()
            renderPage()
            if (v) main.postDelayed({ if (!stopping && page == 0) renderPageSafe() }, 1500)   // mostra erro de compilação, se houver
        })
        card.addView(row)

        if (open) {
            for (p in e.params.take(60)) {
                val fmt: (Float) -> String =
                    if (p.kind == 'f') { v -> String.format("%.2f", v) } else { v -> Math.round(v).toString() }
                card.addView(sliderRow(p.label, p.min, p.max, ExtraShaders.valueOf(e.id, p), fmt) { v ->
                    ExtraShaders.setValue(e.id, p, v)
                    saveExtraSoon()
                })
            }
        }
        return card
    }

    // ---------------- aba Ajustes ----------------
    private fun settingsPage(holder: LinearLayout) {
        val btn = card()
        btn.addView(label("Botão do menu", 14f, cText, true))
        btn.addView(sliderRow("Tamanho", 40f, 80f, btnSizeDp.toFloat(), { v -> "${v.toInt()} dp" }) { v ->
            btnSizeDp = v.toInt()
            prefs.edit().putInt("btn_size", btnSizeDp).apply()
        })
        btn.addView(sliderRow("Opacidade", 0.4f, 1.0f, btnAlpha, { v -> "${(v * 100).toInt()}%" }) { v ->
            btnAlpha = v
            prefs.edit().putFloat("btn_alpha", btnAlpha).apply()
        })
        btn.addView(label("O tamanho e a opacidade valem quando o painel fecha.", 11f, cSoft).apply { setPadding(0, dp(4), 0, 0) })
        val pillRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(8))
        }
        pillRow.addView(label("Mostrar a pílula \"Shaders: On\"", 13f, cText).apply {
            layoutParams = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        })
        pillRow.addView(switchView(showPill) { v ->
            showPill = v
            prefs.edit().putBoolean("show_pill", v).apply()
            renderPage()
        })
        btn.addView(pillRow)
        holder.addView(btn)

        val pan = card()
        pan.addView(label("Painel", 14f, cText, true))
        pan.addView(sliderRow("Tamanho", 0.7f, 1.0f, panelScale, { v -> "${(v * 100).toInt()}%" }) { v ->
            panelScale = v
            prefs.edit().putFloat("panel_scale", panelScale).apply()
        })
        pan.addView(sliderRow("Opacidade do fundo", 0.6f, 1.0f, panelAlpha, { v -> "${(v * 100).toInt()}%" }) { v ->
            panelAlpha = v
            prefs.edit().putFloat("panel_alpha", panelAlpha).apply()
        })
        pan.addView(label("Fecha e abre o painel para aplicar.", 11f, cSoft).apply { setPadding(0, dp(4), 0, 0) })
        holder.addView(pan)

        val stop = card()
        stop.addView(chip("Parar o VMshader", false) { stopSelf() })
        stop.addView(label("Fecha a janela flutuante. Para abrir de novo, use \"launch\" no app.", 11f, cSoft)
            .apply { setPadding(0, dp(6), 0, 0) })
        holder.addView(stop)
    }

    override fun onDestroy() {
        stopping = true
        running = false
        main.removeCallbacks(saveExtraRunnable)
        ExtraShaders.save(prefs)
        writeSharedState()
        rootOverlayView?.let { runCatching { windowManager.removeView(it) } }
        rootOverlayView = null
        cardAdded = false
        super.onDestroy()
    }
}
