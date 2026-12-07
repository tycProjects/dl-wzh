package com.vmshader.app

import android.app.Activity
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
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.Surface
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.IntentCompat
import kotlin.math.abs
import org.json.JSONArray
import org.json.JSONObject

/**
 * Janela flutuante do VMshader no estilo do painel do PrismShade:
 *  - botão redondo (a logo do app) que se arrasta e encosta na lateral, com a pílula "Shaders: On/Off" embaixo;
 *  - painel com abas Efeitos | Presets | Ajustes, busca, cartões com chave liga/desliga e sliders;
 *  - o overlay captura SÓ o Roblox (MediaProjection, "compartilhar um app", Android 14+), aplica
 *    shader_roblox.frag em OpenGL e desenha por cima, deixando os toques passarem.
 */
class ShaderOverlayService : Service() {

    companion object {
        const val EXTRA_CONFIG_JSON = "vmshader_config_json"
        const val EXTRA_RESULT_CODE = "vmshader_result_code"
        const val EXTRA_RESULT_DATA = "vmshader_result_data"
        const val ACTION_STOP = "com.vmshader.app.STOP"
        const val ACTION_SHOW = "com.vmshader.app.SHOW"
        private const val CHANNEL_ID = "vmshader_overlay_channel"
        private const val NOTIF_ID = 1042
        // Android 12+: o toque só atravessa se a opacidade somada dos overlays sobre o ponto for <= 0.8.
        // Com 0.78 qualquer outro overlay do sistema/ROM estourava o limite e o personagem não andava.
        // 0.5 deixa folga; o shader compensa a mistura (uOverlayAlpha) e o efeito continua forte.
        private const val OVERLAY_ALPHA = ShaderGlRenderer.OVERLAY_ALPHA
        @Volatile var running = false
    }

    // ---------------- catálogo de efeitos ----------------
    private class Param(val id: String, val label: String, val min: Float, val max: Float, val def: Float)
    private class Fx(val key: String, val title: String, val desc: String, val params: List<Param> = emptyList())
    private class PresetDef(val name: String, val on: Set<String>)

    private val catalog = listOf(
        Fx("qUINT_ssr", "qUINT_ssr · Reflexos de tela", "Reflexos no chão por raio em tela, guiados pelo mapa de profundidade.",
            listOf(Param("ssr.strength", "Intensidade", 0.3f, 2.0f, 1.25f), Param("ssr.reach", "Alcance", 0.15f, 0.6f, 0.42f))),
        Fx("qUINT_mxao", "qUINT_mxao · Oclusão ambiente", "Sombreamento por profundidade em cantos, bases e sob o personagem.",
            listOf(Param("mxao.strength", "Intensidade", 0.3f, 2.5f, 1.35f), Param("mxao.radius", "Raio", 0.4f, 2.5f, 1.0f))),
        Fx("vibrance", "vibrance · Cores vivas", "Satura mais as cores apagadas sem estourar as vivas."),
        Fx("Adaptivefog", "Adaptivefog · Névoa", "Névoa pela distância (mapa de profundidade calibrado pela captura de referência).",
            listOf(Param("fog.strength", "Intensidade", 0.2f, 1.2f, 0.75f))),
        Fx("FXAA", "FXAA · Suavização", "Suaviza serrilhado nas bordas (FXAA 3.11)."),
        Fx("SMAA", "SMAA · Suavização", "Suaviza serrilhado por detecção de bordas."),
        Fx("AmbientLight", "Ambient light · Luz ambiente", "Levanta as sombras com a luz que já existe no quadro."),
        Fx("Bloom", "Bloom · Brilho", "Halo e brilho de luzes fortes."),
        Fx("Sharpen", "Sharpen · Nitidez", "Nitidez para detalhes finos."),
        Fx("Clarity", "Clarity · Contraste local", "Realça o contraste de texturas e bordas."),
        Fx("ColorGrading", "Color grading · Cor", "Tom de cor nas sombras e nas luzes."),
        Fx("Tonemap", "Tonemap · Curva de cinema", "Curva de tons suave, estilo filme."),
        Fx("Vignette", "Vignette · Bordas", "Escurece levemente as bordas da tela.")
    )
    private val coreKeys = listOf("qUINT_ssr", "qUINT_mxao", "vibrance", "Adaptivefog", "FXAA", "SMAA")

    private val builtinPresets = listOf(
        PresetDef("Tudo desligado", emptySet()),
        PresetDef("Leve", setOf("FXAA", "vibrance")),
        PresetDef("Realista", setOf("qUINT_ssr", "qUINT_mxao", "FXAA", "vibrance", "AmbientLight")),
        PresetDef("Cinematográfico", setOf("qUINT_ssr", "qUINT_mxao", "Adaptivefog", "Bloom", "Vignette", "Tonemap", "ColorGrading", "FXAA")),
        PresetDef("Completo", setOf("qUINT_ssr", "qUINT_mxao", "vibrance", "Adaptivefog", "FXAA", "Sharpen", "Clarity"))
    )

    // cadeia atual: efeito -> ligado
    private val chain = linkedMapOf<String, Boolean>().apply { coreKeys.forEach { put(it, false) } }
    private val paramValues = HashMap<String, Float>()
    private val expanded = HashSet<String>()

    // ---------------- estado ----------------
    private lateinit var windowManager: WindowManager
    private val main = Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("vmshader_ui", Context.MODE_PRIVATE) }

    private var rootOverlayView: LinearLayout? = null
    private var glView: GLSurfaceView? = null
    private var glParams: WindowManager.LayoutParams? = null
    private var renderer: ShaderGlRenderer? = null
    private var projection: MediaProjection? = null
    private var display: VirtualDisplay? = null
    private var lastSurface: Surface? = null
    private lateinit var hudParams: WindowManager.LayoutParams

    private var shaderActive = false
    private var minimized = false         // abre com o painel aberto; fechar = botão redondo com a logo
    private var dockRight = true
    private var resolutionScale = 1.0
    private var captureVisible = true
    private var stopping = false
    private var cardAdded = false
    private var glAdded = false
    private var foregroundStarted = false
    private var fgHasProjection = false
    private var lastAppliedShowGl: Boolean? = null
    private var contentW = 0
    private var contentH = 0
    private var contentKnown = false      // true depois que o Android informou o tamanho real do conteúdo capturado

    // interface
    private var page = 0                  // 0 efeitos, 1 presets, 2 ajustes
    private var query = ""
    private var addOpen = false
    private var activeFirst = false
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
        ShaderConfig.overlayAlpha = prefs.getFloat("overlay_alpha", ShaderGlRenderer.OVERLAY_ALPHA).coerceIn(0.1f, 0.6f)
        running = true
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null || intent.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent.action == ACTION_SHOW) {
            if (cardAdded) {
                captureVisible = true
                applyVisibility()
                expandCard()
            }
            return START_NOT_STICKY
        }

        val rawJson = intent.getStringExtra(EXTRA_CONFIG_JSON)
        if (!rawJson.isNullOrBlank()) {
            try {
                val obj = JSONObject(rawJson)
                resolutionScale = obj.optDouble("resolutionScale", 1.0)
                val eff = obj.optJSONObject("effects")
                if (eff != null) {
                    chain["qUINT_ssr"] = eff.optBoolean("quint_ssr", false)
                    chain["qUINT_mxao"] = eff.optBoolean("quint_mxao", false)
                    chain["vibrance"] = eff.optBoolean("vibrance", false)
                    chain["Adaptivefog"] = eff.optBoolean("adaptive_fog", false)
                    chain["FXAA"] = eff.optBoolean("fxaa", false)
                    chain["SMAA"] = eff.optBoolean("smaa", false)
                }
            } catch (_: Exception) {
            }
        }

        val code = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
        val data = IntentCompat.getParcelableExtra(intent, EXTRA_RESULT_DATA, Intent::class.java)
        val canCapture = data != null && code == Activity.RESULT_OK && Build.VERSION.SDK_INT >= 34

        if (!foregroundStarted) {
            startForegroundWithType(canCapture)
            foregroundStarted = true
            fgHasProjection = canCapture
        } else if (canCapture && !fgHasProjection) {
            startForegroundWithType(true)          // consentimento chegou depois: sobe para mediaProjection
            fgHasProjection = true
        }

        var captureJustStarted = false
        if (canCapture && projection == null && !glAdded) {
            try {
                setupCapture(code, data!!)          // overlay do shader (fica por baixo do painel)
                captureJustStarted = true
            } catch (_: Exception) {
                Toast.makeText(this, "Não consegui iniciar a captura: só a janela flutuante.", Toast.LENGTH_LONG).show()
            }
        }
        if (!cardAdded) {
            createFloatingCardWindow()
        } else if (captureJustStarted) {
            bringCardToFront()                      // o painel volta para cima do overlay do shader
        }

        rebuildCardUi()
        updateTintOverlay()
        return START_NOT_STICKY
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    /** Remove e adiciona de novo o painel para ele ficar ACIMA do overlay do shader. */
    private fun bringCardToFront() {
        val card = rootOverlayView ?: return
        if (!cardAdded) return
        runCatching { windowManager.removeView(card) }
        cardAdded = false
        windowManager.addView(card, hudParams)
        cardAdded = true
    }

    // ---------------- notificação / serviço em primeiro plano ----------------
    private fun startForegroundWithType(withProjection: Boolean) {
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
            // mediaProjection só é permitido depois do consentimento; sem ele usa specialUse
            val type = if (withProjection) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            else ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            startForeground(NOTIF_ID, notification, type)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun overlayLayoutType(): Int = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY

    // ---------------- captura + shader ----------------
    private fun setupCapture(code: Int, data: Intent) {
        if (glAdded && glView != null) return
        val mpm = getSystemService(MediaProjectionManager::class.java)
        val mp = mpm.getMediaProjection(code, data)
        // Android 14+: registrar o callback ANTES de criar o VirtualDisplay
        mp.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                if (!stopping) main.post { stopSelf() }
            }

            override fun onCapturedContentVisibilityChanged(isVisible: Boolean) {
                main.post { captureVisible = isVisible; applyVisibility() }
            }

            override fun onCapturedContentResize(width: Int, height: Int) {
                main.post {
                    contentW = width
                    contentH = height
                    contentKnown = true
                    resizeCapture(width, height)
                    glView?.let { pushOverlayLayout(it) }
                }
            }
        }, main)
        projection = mp

        val bounds = windowManager.maximumWindowMetrics.bounds
        // Roblox roda em paisagem; se mudar, onCapturedContentResize ajusta o tamanho
        contentW = maxOf(bounds.width(), bounds.height())
        contentH = minOf(bounds.width(), bounds.height())
        val scale = resolutionScale.coerceIn(0.4, 1.0).toFloat()
        val capW = (contentW * scale).toInt() and 1.inv()
        val capH = (contentH * scale).toInt() and 1.inv()
        val dpi = resources.displayMetrics.densityDpi

        val view = GLSurfaceView(this)
        view.setEGLContextClientVersion(3)
        view.setEGLConfigChooser(8, 8, 8, 8, 0, 0)          // com alfa: transparente até o 1º quadro
        view.holder.setFormat(PixelFormat.TRANSLUCENT)
        view.preserveEGLContextOnPause = true
        val r = ShaderGlRenderer(
            applicationContext, capW, capH,
            onSurface = { surface -> main.post { createDisplay(surface, capW, capH, dpi) } },
            requestRender = {
                if (shaderActive && captureVisible) view.requestRender()
            },
            onFirstFrame = { main.post { revealGlOverlay() } },
            onError = { msg -> main.post { onShaderError(msg) } },
        )
        view.setRenderer(r)
        view.renderMode = GLSurfaceView.RENDERMODE_WHEN_DIRTY
        view.isClickable = false
        view.isFocusable = false
        view.isFocusableInTouchMode = false
        view.visibility = View.GONE          // só aparece com os efeitos ligados
        glView = view
        renderer = r

        // v23: tamanho EXATO da tela (não MATCH_PARENT) e sem insets: com MATCH_PARENT a janela podia
        // ficar menor que a tela (sem a barra de navegação) e a captura era esticada sobre ela, o que
        // deslocava o "layout" para cima.
        val lp = WindowManager.LayoutParams(
            screenW(),
            screenH(),
            overlayLayoutType(),
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
            x = 0
            y = 0
            alpha = 0f                        // invisível até chegar o primeiro quadro real (nunca preto)
        }
        glParams = lp
        // informa ao renderer onde a janela está na tela (o renderer alinha a captura pela TELA)
        view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ -> main.post { pushOverlayLayout(v) } }
        windowManager.addView(view, lp)
        glAdded = true
    }

    private fun revealGlOverlay() {
        val v = glView ?: return
        val lp = glParams ?: return
        val a = ShaderConfig.overlayAlpha
        if (lp.alpha != a && glAdded) {
            lp.alpha = a
            runCatching { windowManager.updateViewLayout(v, lp) }
        }
        pushOverlayLayout(v)
    }

    /** Posição da janela na tela + tamanho do conteúdo capturado -> renderer. */
    private fun pushOverlayLayout(v: View) {
        val loc = IntArray(2)
        runCatching { v.getLocationOnScreen(loc) }
        val known = contentKnown && contentW > 0 && contentH > 0
        renderer?.setLayout(loc[0], loc[1], if (known) contentW else 0, if (known) contentH else 0)
    }

    /** Muda o alpha da janela do overlay (Ajustes > Intensidade x toque). */
    private fun setOverlayAlpha(a: Float) {
        ShaderConfig.overlayAlpha = a
        prefs.edit().putFloat("overlay_alpha", a).apply()
        val v = glView ?: return
        val lp = glParams ?: return
        if (glAdded && lp.alpha > 0f) {
            lp.alpha = a
            runCatching { windowManager.updateViewLayout(v, lp) }
        }
        updateTintOverlay()
    }

    private fun onShaderError(msg: String) {
        Toast.makeText(this, "Erro no shader: $msg", Toast.LENGTH_LONG).show()
        shaderActive = false
        applyVisibility()
        rebuildCardUi()
    }

    private fun resizeCapture(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val scale = resolutionScale.coerceIn(0.4, 1.0)
        val cw = (w * scale).toInt() and 1.inv()
        val ch = (h * scale).toInt() and 1.inv()
        if (cw <= 0 || ch <= 0) return
        renderer?.requestResize(cw, ch)
        display?.resize(cw, ch, resources.displayMetrics.densityDpi)
    }

    private fun createDisplay(surface: Surface, w: Int, h: Int, dpi: Int) {
        lastSurface = surface
        val live = shaderActive && captureVisible
        val existing = display
        if (existing != null) {            // Android 14+: um VirtualDisplay por projeção
            existing.surface = if (live) surface else null
            return
        }
        display = projection?.createVirtualDisplay(
            "VMshader", w, h, dpi,
            DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
            if (live) surface else null, null, null
        )
    }

    private fun on(key: String) = chain[key] == true

    private fun paramDef(id: String): Float =
        catalog.flatMap { it.params }.firstOrNull { it.id == id }?.def ?: 1f

    private fun param(id: String): Float = paramValues[id] ?: paramDef(id)

    /** Envia os efeitos/ajustes do painel para o renderer e mostra/esconde o overlay. */
    private fun updateTintOverlay() {
        val c = ShaderConfig
        c.ssr = on("qUINT_ssr")
        c.mxao = on("qUINT_mxao")
        c.vibrance = on("vibrance")
        c.fog = on("Adaptivefog")
        c.fxaa = on("FXAA")
        c.smaa = on("SMAA")
        c.bloom = on("Bloom")
        c.sharpen = on("Sharpen")
        c.colorGrading = on("ColorGrading")
        c.tonemap = on("Tonemap")
        c.vignette = on("Vignette")
        c.clarity = on("Clarity")
        c.ambientLight = on("AmbientLight")
        c.resolutionScale = resolutionScale.toFloat()

        c.vibranceStrength = if (c.vibrance) 1.45f else 1.0f          // vibrance: mantido como estava
        c.ssrStrength = if (c.ssr) param("ssr.strength") else 1.0f
        c.ssrReach = param("ssr.reach")
        c.mxaoStrength = if (c.mxao) param("mxao.strength") else 1.0f
        c.mxaoRadius = param("mxao.radius")
        c.fogStrength = if (c.fog) param("fog.strength") else 0.5f
        c.contrast = 1.0f                  // v23: sem contraste global (mudava a cor de TODOS os pixels)
        c.overlayAlpha = ShaderConfig.overlayAlpha
        applyVisibility()
        if (shaderActive && captureVisible && glAdded) {
            glView?.requestRender()
        }
    }

    private fun applyVisibility() {
        val showGl = shaderActive && captureVisible && glView != null && glAdded
        if (lastAppliedShowGl != showGl) {
            lastAppliedShowGl = showGl
            glView?.let { v ->
                val target = if (showGl) View.VISIBLE else View.GONE
                if (v.visibility != target) v.visibility = target
                if (showGl) {
                    v.onResume()
                    v.requestRender()
                } else {
                    v.onPause()
                }
            }
            lastSurface?.let { surf ->
                runCatching { display?.surface = if (showGl) surf else null }
            }
        }
        // botão/painel: somem quando o Roblox não está na tela (só quando há captura)
        rootOverlayView?.visibility = if (projection == null || captureVisible) View.VISIBLE else View.GONE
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
            overlayLayoutType(),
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
        // se o painel ficou focável (teclado aberto) e o jogador toca fora, devolve o foco ao jogo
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
        // a janela do shader tem o tamanho exato da tela: acompanha a rotação
        main.post {
            val v = glView
            val lp = glParams
            if (v != null && lp != null && glAdded) {
                lp.width = screenW()
                lp.height = screenH()
                runCatching { windowManager.updateViewLayout(v, lp) }
            }
        }
    }

    /** Janela focável só enquanto digita (busca / nome do preset), para o teclado aparecer. */
    private fun setPanelFocusable(focusable: Boolean) {
        val container = rootOverlayView ?: return
        val notFocusable = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        val watchOutside = WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
        val notModal = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        // NOT_TOUCH_MODAL fica sempre ligado: sem ele uma janela focável engole TODOS os toques da tela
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
    /** Botão redondo: arrastar move; soltar encosta na lateral mais próxima; um toque abre o painel. */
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

    /** Arrastar o painel pelo cabeçalho. */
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

    // ---------------- presets ----------------
    private fun userPresets(): JSONObject =
        try { JSONObject(prefs.getString("user_presets", "{}") ?: "{}") } catch (_: Exception) { JSONObject() }

    private fun applyPreset(keys: Set<String>) {
        for (k in keys) if (!chain.containsKey(k)) chain[k] = false
        for (k in chain.keys.toList()) chain[k] = keys.contains(k)
        shaderActive = keys.isNotEmpty()
        updateTintOverlay()
        renderPage()
    }

    private fun saveCurrentAsPreset(name: String) {
        val clean = name.trim()
        if (clean.isEmpty()) {
            Toast.makeText(this, "O preset precisa de um nome", Toast.LENGTH_SHORT).show()
            return
        }
        val arr = JSONArray()
        chain.filter { it.value }.keys.forEach { arr.put(it) }
        val all = userPresets()
        all.put(clean, arr)
        prefs.edit().putString("user_presets", all.toString()).apply()
        Toast.makeText(this, "Preset salvo: $clean", Toast.LENGTH_SHORT).show()
        renderPage()
    }

    private fun deletePreset(name: String) {
        val all = userPresets()
        all.remove(name)
        prefs.edit().putString("user_presets", all.toString()).apply()
        renderPage()
    }

    // ---------------- montagem do painel ----------------
    private fun rebuildCardUi() {
        val container = rootOverlayView ?: return
        container.removeAllViews()
        contentHolder = null

        // ---------- botão redondo + pílula ----------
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
                val pill = TextView(this).apply {
                    text = if (shaderActive) "Shaders: On" else "Shaders: Off"
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    setTextColor(if (shaderActive) cOn else cOff)
                    background = rounded(Color.WHITE, 999, if (shaderActive) cOn else cOff)
                    alpha = btnAlpha
                    setPadding(dp(10), dp(3), dp(10), dp(3))
                    layoutParams = lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(4))
                    setOnClickListener {
                        shaderActive = !shaderActive
                        updateTintOverlay()
                        rebuildCardUi()
                    }
                }
                container.addView(pill)
            }
            if (cardAdded) windowManager.updateViewLayout(container, hudParams)
            return
        }

        // ---------- painel aberto ----------
        hudParams.width = panelW()
        hudParams.height = panelH()
        container.gravity = Gravity.START
        container.setPadding(dp(14), dp(12), dp(14), dp(12))
        container.background = GradientDrawable().apply {
            setColor(Color.argb((panelAlpha * 255).toInt(), 0xE6, 0xF1, 0xFF))
            cornerRadius = dp(28).toFloat()
            setStroke(dp(2), Color.WHITE)
        }

        // cabeçalho (arrasta o painel)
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
        titleCol.addView(label(if (shaderActive) "Shaders: On" else "Shaders: Off", 12f, if (shaderActive) cOn else cOff, true))
        header.addView(titleCol)
        header.addView(chip("×", false) { collapseToBubble() })
        attachDragListener(header, container)
        container.addView(header)

        // abas
        val tabs = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val names = listOf("Efeitos", "Presets", "Ajustes")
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

        // busca (só na aba Efeitos)
        if (page == 0) {
            val search = EditText(this).apply {
                hint = "Buscar efeitos"
                setText(query)
                textSize = 14f
                setTextColor(cText)
                setHintTextColor(cSoft)
                setSingleLine(true)
                imeOptions = EditorInfo.IME_ACTION_DONE
                background = rounded(Color.WHITE, 14, cBorder)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(8))
                setOnTouchListener { _, e ->
                    if (e.action == MotionEvent.ACTION_DOWN) setPanelFocusable(true)
                    false
                }
                setOnEditorActionListener { v, _, _ ->
                    hideKeyboard(v)
                    v.clearFocus()
                    setPanelFocusable(false)
                    true
                }
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        query = s?.toString() ?: ""
                        renderPage()
                    }
                })
            }
            container.addView(search)
        }

        val scroll = ScrollView(this).apply {
            layoutParams = lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f, dp(8))
            isVerticalScrollBarEnabled = false
        }
        val holder = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(holder)
        container.addView(scroll)
        contentHolder = holder
        renderPage()

        if (cardAdded) windowManager.updateViewLayout(container, hudParams)
    }

    private fun renderPage() {
        val holder = contentHolder ?: return
        holder.removeAllViews()
        when (page) {
            0 -> effectsPage(holder)
            1 -> presetsPage(holder)
            else -> settingsPage(holder)
        }
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(Color.WHITE, 16)
        setPadding(dp(12), dp(10), dp(12), dp(10))
        layoutParams = lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(8))
    }

    private fun matches(fx: Fx) =
        query.isBlank() || fx.title.contains(query, true) || fx.key.contains(query, true) || fx.desc.contains(query, true)

    private fun effectsPage(holder: LinearLayout) {
        // chave geral: roda a cadeia de efeitos
        val master = card()
        val mrow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val mcol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        mcol.addView(label("Rodar a cadeia de efeitos", 14f, cText, true))
        mcol.addView(label(if (shaderActive) "Efeitos ligados" else "Desligado: o jogo passa sem alteração", 12f, cSoft))
        mrow.addView(mcol)
        mrow.addView(switchView(shaderActive) { v ->
            shaderActive = v
            updateTintOverlay()
            rebuildCardUi()
        })
        master.addView(mrow)
        if (projection == null) {
            master.addView(label(
                "Sem captura de tela: os efeitos não são aplicados (precisa de Android 14+ e escolher \"Compartilhar um app\" > Roblox).",
                11f, cOff
            ).apply { setPadding(0, dp(6), 0, 0) })
        }
        if (projection != null) {
            master.addView(label(
                "Se a tela aparecer repetida ou esticada para cima, a captura está em \"Tela inteira\" e o overlay captura a si mesmo. Pare e abra de novo escolhendo \"Compartilhar um app\" > Roblox.",
                11f, cSoft
            ).apply { setPadding(0, dp(6), 0, 0) })
        }
        holder.addView(master)

        // barra de ferramentas
        val tools = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(8))
        }
        tools.addView(chip("Recolher tudo", false) { expanded.clear(); renderPage() })
        tools.addView(chip("Ativos primeiro", activeFirst) { activeFirst = !activeFirst; renderPage() }.apply {
            layoutParams = lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(6) }
        })
        holder.addView(tools)

        // cadeia
        var keys = chain.keys.toList()
        if (activeFirst) keys = keys.sortedByDescending { chain[it] == true }
        var shown = 0
        for (key in keys) {
            val fx = catalog.firstOrNull { it.key == key } ?: continue
            if (!matches(fx)) continue
            shown++
            holder.addView(effectCard(fx))
        }
        if (shown == 0) {
            holder.addView(label(
                if (query.isBlank()) "Nenhum efeito na cadeia. Abra \"Adicionar efeito\" abaixo." else "Nenhum efeito encontrado.",
                13f, cSoft
            ).apply { setPadding(dp(4), dp(8), dp(4), dp(8)) })
        }

        // adicionar efeito
        val addHeader = chip(if (addOpen) "Adicionar efeito  ▲" else "Adicionar efeito  ▼", addOpen) {
            addOpen = !addOpen
            renderPage()
        }
        addHeader.layoutParams = lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(10))
        holder.addView(addHeader)
        if (addOpen) {
            val free = catalog.filter { !chain.containsKey(it.key) && matches(it) }
            if (free.isEmpty()) {
                holder.addView(label("Todos os efeitos já estão na cadeia.", 12f, cSoft).apply { setPadding(dp(4), dp(8), 0, 0) })
            }
            for (fx in free) {
                val row = card()
                val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                val col = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                col.addView(label(fx.title, 13f, cText, true))
                col.addView(label(fx.desc, 11f, cSoft))
                r.addView(col)
                r.addView(chip("+", true) {
                    chain[fx.key] = true
                    shaderActive = true
                    updateTintOverlay()
                    rebuildCardUi()
                })
                row.addView(r)
                holder.addView(row)
            }
        }
    }

    private fun effectCard(fx: Fx): View {
        val isOn = chain[fx.key] == true
        val open = expanded.contains(fx.key)
        val expandable = fx.params.isNotEmpty() || !coreKeys.contains(fx.key)
        val card = card()
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            if (expandable) {
                setOnClickListener {
                    if (open) expanded.remove(fx.key) else expanded.add(fx.key)
                    renderPage()
                }
            }
        }
        col.addView(label(fx.title + if (expandable) (if (open) "  ▲" else "  ▼") else "", 13f, cText, true))
        col.addView(label(fx.desc, 11f, cSoft))
        row.addView(col)
        row.addView(switchView(isOn) { v ->
            chain[fx.key] = v
            if (v) shaderActive = true
            updateTintOverlay()
            renderPage()
        })
        card.addView(row)

        if (open) {
            for (p in fx.params) {
                card.addView(sliderRow(p.label, p.min, p.max, param(p.id), { v -> String.format("%.2f", v) }) { v ->
                    paramValues[p.id] = v
                    updateTintOverlay()
                })
            }
            if (!coreKeys.contains(fx.key)) {
                card.addView(chip("Remover da cadeia", false) {
                    chain.remove(fx.key)
                    expanded.remove(fx.key)
                    updateTintOverlay()
                    renderPage()
                }.apply {
                    layoutParams = lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(8))
                })
            }
        }
        return card
    }

    private fun presetsPage(holder: LinearLayout) {
        val newCard = card()
        newCard.addView(label("Novo preset", 14f, cText, true))
        newCard.addView(label("Guarda os efeitos ligados agora como um preset.", 11f, cSoft))
        val nameBox = EditText(this).apply {
            hint = "Nome do preset"
            textSize = 14f
            setTextColor(cText)
            setHintTextColor(cSoft)
            setSingleLine(true)
            imeOptions = EditorInfo.IME_ACTION_DONE
            background = rounded(Color.parseColor("#F3F8FF"), 12, cBorder)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(6))
            setOnTouchListener { _, e ->
                if (e.action == MotionEvent.ACTION_DOWN) setPanelFocusable(true)
                false
            }
            setOnEditorActionListener { v, _, _ ->
                hideKeyboard(v)
                v.clearFocus()
                setPanelFocusable(false)
                true
            }
        }
        newCard.addView(nameBox)
        newCard.addView(chip("Salvar preset", true) {
            hideKeyboard(nameBox)
            setPanelFocusable(false)
            saveCurrentAsPreset(nameBox.text.toString())
        }.apply { layoutParams = lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(8)) })
        holder.addView(newCard)

        val mine = userPresets()
        holder.addView(label("Seus presets", 13f, cSoft, true).apply { setPadding(dp(4), dp(12), 0, 0) })
        if (mine.length() == 0) {
            holder.addView(label("Nenhum preset ainda. Salve a cadeia atual acima.", 12f, cSoft).apply { setPadding(dp(4), dp(6), 0, 0) })
        }
        val names = mine.keys().asSequence().toList().sorted()
        for (name in names) {
            val arr = mine.optJSONArray(name) ?: continue
            val keys = (0 until arr.length()).map { arr.getString(it) }.toSet()
            holder.addView(presetRow(name, keys, deletable = true))
        }

        holder.addView(label("Incluídos", 13f, cSoft, true).apply { setPadding(dp(4), dp(12), 0, 0) })
        for (p in builtinPresets) holder.addView(presetRow(p.name, p.on, deletable = false))
    }

    private fun presetRow(name: String, keys: Set<String>, deletable: Boolean): View {
        val row = card()
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        col.addView(label(name, 14f, cText, true))
        col.addView(label("${keys.size} efeito(s)", 11f, cSoft))
        r.addView(col)
        if (deletable) {
            r.addView(chip("×", false) { deletePreset(name) }.apply {
                layoutParams = lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { marginEnd = dp(6) }
            })
        }
        r.addView(chip("Carregar", true) { applyPreset(keys) })
        row.addView(r)
        return row
    }

    private fun settingsPage(holder: LinearLayout) {
        // resolução dos efeitos
        val res = card()
        res.addView(label("Resolução dos efeitos", 14f, cText, true))
        res.addView(label("Controla o reflexo (qUINT_ssr) e a oclusão: menos resolução = reflexo mais borrado e leve, mais FPS.", 11f, cSoft))
        val chips = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(8))
        }
        listOf("Full" to 1.0, "Half" to 0.75, "Low" to 0.5).forEachIndexed { i, (n, v) ->
            val t = chip("$n ${(v * 100).toInt()}%", abs(resolutionScale - v) < 0.01) {
                resolutionScale = v
                updateTintOverlay()
                if (contentW > 0) resizeCapture(contentW, contentH)
                renderPage()
            }
            t.layoutParams = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (i > 0) marginStart = dp(6) }
            chips.addView(t)
        }
        res.addView(chips)
        holder.addView(res)

        // intensidade x toque
        val ov = card()
        ov.addView(label("Intensidade x toque", 14f, cText, true))
        ov.addView(label("Se o toque no jogo falhar com o shader ligado, escolha Seguro. Forte deixa o efeito mais marcado.", 11f, cSoft))
        val ovChips = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT, 0f, dp(8))
        }
        listOf("Forte" to 0.5f, "Médio" to 0.35f, "Seguro" to 0.2f).forEachIndexed { i, (n, v) ->
            val t = chip("$n ${(v * 100).toInt()}%", abs(ShaderConfig.overlayAlpha - v) < 0.01f) {
                setOverlayAlpha(v)
                renderPage()
            }
            t.layoutParams = lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (i > 0) marginStart = dp(6) }
            ovChips.addView(t)
        }
        ov.addView(ovChips)
        holder.addView(ov)

        // botão do menu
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

        // painel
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

        // parar
        val stop = card()
        stop.addView(chip("Parar o VMshader", false) { stopSelf() })
        stop.addView(label("Fecha a janela flutuante e a captura. Para abrir de novo, use \"launch\" no app.", 11f, cSoft)
            .apply { setPadding(0, dp(6), 0, 0) })
        holder.addView(stop)
    }

    override fun onDestroy() {
        stopping = true
        running = false
        display?.release()
        display = null
        projection?.stop()
        projection = null
        glView?.let { runCatching { windowManager.removeView(it) } }
        rootOverlayView?.let { runCatching { windowManager.removeView(it) } }
        renderer?.release()
        glView = null
        rootOverlayView = null
        cardAdded = false
        glAdded = false
        renderer = null
        super.onDestroy()
    }
}
