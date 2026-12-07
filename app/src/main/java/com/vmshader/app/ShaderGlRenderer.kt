package com.vmshader.app

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/** Configuração lida pelo renderer a cada frame (preenchida pelo ShaderOverlayService). */
object ShaderConfig {
    @Volatile var ssr = false
    @Volatile var mxao = false
    @Volatile var vibrance = false
    @Volatile var fog = false
    @Volatile var fxaa = false
    @Volatile var smaa = false
    @Volatile var bloom = false
    @Volatile var sharpen = false
    @Volatile var colorGrading = false
    @Volatile var tonemap = false
    @Volatile var vignette = false
    @Volatile var clarity = false
    @Volatile var ambientLight = false
    @Volatile var resolutionScale = 1f
    @Volatile var brightness = 0f
    @Volatile var contrast = 1f
    @Volatile var saturation = 1f
    @Volatile var warmth = 0f
    @Volatile var ssrStrength = 1f
    @Volatile var mxaoStrength = 1f
    @Volatile var mxaoRadius = 1f
    @Volatile var ssrReach = 0.42f
    @Volatile var vibranceStrength = 1f
    @Volatile var fogStrength = 0.5f   // sem depth buffer o fog usa estimativa: 0.5 evita névoa pesada
    @Volatile var overlayAlpha = ShaderGlRenderer.OVERLAY_ALPHA   // alpha da janela do overlay (o serviço mantém igual)
}

/**
 * v23 - passes por quadro:
 *  1. captura (textura externa) -> sceneRt, com y = 0 na base.
 *  2. depth_roblox.frag  -> depthRt (meia resolução): R = profundidade, G = personagem, A = não é chão.
 *  3. lift_roblox.frag   -> stateRt (1x1, ping-pong): estado suavizado da "câmera levantada". Só com qUINT_ssr.
 *  4. ssr_roblox.frag    -> ssrRt (ping-pong, resolução reduzida pela opção Resolução). Só com qUINT_ssr.
 *  5. mxao_roblox.frag   -> aoRt (meia resolução). Só com qUINT_mxao.
 *  6. shader_roblox.frag -> tela, lendo tudo acima e aplicando os demais efeitos.
 *
 * Geometria (v23): o passe final desenha a captura num retângulo do tamanho do CONTEÚDO capturado
 * posicionado a partir do canto da TELA (não da janela). Assim o overlay fica alinhado com o jogo mesmo
 * que a janela do overlay seja menor/maior que a tela (barra de navegação, recorte, etc.). A v22
 * esticava a captura sobre a janela e, quando os tamanhos diferiam, o "layout" aparecia deslocado para
 * cima (visível principalmente com vibrance, que muda a cor de quase todos os pixels).
 *
 * onFirstFrame: chamado depois que o primeiro quadro REAL foi desenhado (antes disso o overlay
 * fica transparente, nunca preto). onError: shader não compilou / sem captura.
 */
class ShaderGlRenderer(
    private val context: Context,
    initialW: Int,
    initialH: Int,
    private val onSurface: (Surface) -> Unit,
    private val requestRender: () -> Unit,
    private val onFirstFrame: () -> Unit,
    private val onError: (String) -> Unit,
) : GLSurfaceView.Renderer {

    /** Textura RGBA8 + framebuffer. */
    private class Rt(var tex: Int = 0, var fbo: Int = 0, var w: Int = 2, var h: Int = 2)

    private var capW = initialW
    private var capH = initialH
    @Volatile private var pendingW = 0
    @Volatile private var pendingH = 0
    private var oesTex = 0
    private var sceneRt = Rt()
    private var depthRt = Rt()
    private var aoRt = Rt()
    private val ssrRt = arrayOf(Rt(), Rt())
    private val stateRt = arrayOf(Rt(), Rt())
    private var ssrCur = 0
    private var stateCur = 0
    private var ssrHist = false
    private var depthProg = 0
    private var liftProg = 0
    private var ssrProg = 0
    private var aoProg = 0
    private val pendingFrames = AtomicInteger(0)
    private var st: SurfaceTexture? = null
    private var copyProg = 0
    private var mainProg = 0
    private var viewW = 1
    private var viewH = 1
    private var failed = false
    private var gotFrame = false
    private var firstFrameSent = false
    private val t0 = SystemClock.uptimeMillis()
    private val texMatrix = FloatArray(16)
    private val locs = HashMap<String, Int>()

    // posição da janela na tela e tamanho do conteúdo capturado (px da tela); 0 = desconhecido
    @Volatile private var winX = 0
    @Volatile private var winY = 0
    @Volatile private var contW = 0
    @Volatile private var contH = 0

    private val quad = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
        put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        st?.release()
        gotFrame = false
        firstFrameSent = false
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        try {
            val t = IntArray(1)
            GLES30.glGenTextures(1, t, 0)
            oesTex = t[0]
            GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
            setupTex(GLES11Ext.GL_TEXTURE_EXTERNAL_OES)

            sceneRt = newRt(capW, capH)
            depthRt = newRt(maxOf(capW / 2, 2), maxOf(capH / 2, 2))
            aoRt = newRt(maxOf(capW / 2, 2), maxOf(capH / 2, 2))
            val sc = ssrScaleFor(ShaderConfig.resolutionScale)
            ssrRt[0] = newRt(maxOf((capW * sc).toInt(), 2), maxOf((capH * sc).toInt(), 2))
            ssrRt[1] = newRt(maxOf((capW * sc).toInt(), 2), maxOf((capH * sc).toInt(), 2))
            stateRt[0] = newRt(1, 1)
            stateRt[1] = newRt(1, 1)
            clearRt(ssrRt[0]); clearRt(ssrRt[1]); clearRt(stateRt[0]); clearRt(stateRt[1])
            ssrCur = 0
            stateCur = 0
            ssrHist = false

            copyProg = link(VERT_COPY, FRAG_COPY)
            depthProg = link(VERT_MAIN, loadFragment("depth_roblox.frag", ShaderSources.FRAG_DEPTH))
            liftProg = link(VERT_MAIN, loadFragment("lift_roblox.frag", ShaderSources.FRAG_LIFT))
            ssrProg = link(VERT_MAIN, loadFragment("ssr_roblox.frag", ShaderSources.FRAG_SSR))
            aoProg = link(VERT_MAIN, loadFragment("mxao_roblox.frag", ShaderSources.FRAG_MXAO))
            mainProg = link(VERT_MAIN, loadFragment("shader_roblox.frag", ShaderSources.FRAG_MAIN))
            locs.clear()
            failed = false
        } catch (e: Exception) {
            Log.e("VMshader", "Falha ao iniciar o shader", e)
            failed = true
            onError(e.message ?: "erro desconhecido")
        }

        val s = SurfaceTexture(oesTex)
        s.setDefaultBufferSize(capW, capH)
        pendingFrames.set(0)
        s.setOnFrameAvailableListener {
            gotFrame = true
            pendingFrames.incrementAndGet()
            requestRender()
        }
        st = s
        onSurface(Surface(s))
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewW = width
        viewH = height
    }

    /** Chamado quando o Roblox muda de tamanho/orientação (ex.: retrato <-> paisagem). */
    fun requestResize(w: Int, h: Int) {
        pendingW = w
        pendingH = h
        requestRender()
    }

    /**
     * Posição da janela do overlay na tela (getLocationOnScreen) e tamanho do conteúdo capturado em
     * pixels da tela (0 = ainda não sei: usa a janela inteira).
     */
    fun setLayout(windowX: Int, windowY: Int, contentW: Int, contentH: Int) {
        winX = windowX
        winY = windowY
        contW = contentW
        contH = contentH
        requestRender()
    }

    private fun applyPendingResize() {
        val w = pendingW
        val h = pendingH
        if (w <= 0 || h <= 0 || (w == capW && h == capH)) return
        capW = w
        capH = h
        st?.setDefaultBufferSize(w, h)
        resizeRt(sceneRt, w, h)
        resizeRt(depthRt, maxOf(w / 2, 2), maxOf(h / 2, 2))
        resizeRt(aoRt, maxOf(w / 2, 2), maxOf(h / 2, 2))
        ssrHist = false
    }

    /** Resolução (Full 100% / Half 75% / Low 50%) -> tamanho da textura do reflexo, como fração da captura. */
    private fun ssrScaleFor(res: Float): Float = if (res >= 0.90f) 0.5f else if (res >= 0.62f) 0.35f else 0.25f

    private fun ensureSsrSize(res: Float) {
        val sc = ssrScaleFor(res)
        val sw = maxOf((capW * sc).toInt(), 2)
        val sh = maxOf((capH * sc).toInt(), 2)
        if (ssrRt[0].w != sw || ssrRt[0].h != sh) {
            resizeRt(ssrRt[0], sw, sh)
            resizeRt(ssrRt[1], sw, sh)
            clearRt(ssrRt[0])
            clearRt(ssrRt[1])
            ssrHist = false
        }
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, viewW, viewH)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        val s = st ?: return
        if (failed) return
        applyPendingResize()
        // descarta quadros atrasados: cada updateTexImage() pega UM quadro da fila; se a GPU demorou e
        // acumulou vários, mostrar o mais antigo deixava o overlay atrasado em relação ao jogo.
        val n = pendingFrames.getAndSet(0).coerceIn(1, 8)
        try { repeat(n) { s.updateTexImage() } } catch (_: Exception) { return }
        if (!gotFrame) return                 // ainda não chegou nenhum quadro do Roblox: fica transparente
        s.getTransformMatrix(texMatrix)

        val c = ShaderConfig
        val res = c.resolutionScale
        val needDepth = c.ssr || c.mxao || c.fog

        // ---- passe 1: captura -> sceneRt ----
        bindTarget(sceneRt)
        GLES30.glUseProgram(copyProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
        GLES30.glUniform1i(u(copyProg, "uTex"), 0)
        GLES30.glUniformMatrix4fv(u(copyProg, "uTexMatrix"), 1, false, texMatrix, 0)
        drawQuad()

        // ---- passe 2: mapa de profundidade (meia resolução) ----
        if (needDepth) {
            bindTarget(depthRt)
            GLES30.glUseProgram(depthProg)
            bindTex(0, sceneRt.tex)
            uni1i(depthProg, "uSceneTex", 0)
            uni2f(depthProg, "uResolution", capW.toFloat(), capH.toFloat())
            drawQuad()
        }

        // ---- passes 3 e 4: estado da câmera + reflexo (resolução reduzida, com histórico) ----
        if (c.ssr) {
            ensureSsrSize(res)

            val prevState = stateCur
            val nextState = 1 - stateCur
            bindTarget(stateRt[nextState])
            GLES30.glUseProgram(liftProg)
            bindTex(0, sceneRt.tex)
            bindTex(1, stateRt[prevState].tex)
            uni1i(liftProg, "uSceneTex", 0)
            uni1i(liftProg, "uPrevState", 1)
            drawQuad()
            stateCur = nextState

            val prevSsr = ssrCur
            val nextSsr = 1 - ssrCur
            bindTarget(ssrRt[nextSsr])
            GLES30.glUseProgram(ssrProg)
            bindTex(0, sceneRt.tex)
            bindTex(1, depthRt.tex)
            bindTex(2, ssrRt[prevSsr].tex)
            bindTex(3, stateRt[stateCur].tex)
            uni1i(ssrProg, "uSceneTex", 0)
            uni1i(ssrProg, "uDepthTex", 1)
            uni1i(ssrProg, "uPrevSsr", 2)
            uni1i(ssrProg, "uState", 3)
            uni2f(ssrProg, "uResolution", capW.toFloat(), capH.toFloat())
            uni1f(ssrProg, "uQuality", res)
            uni1f(ssrProg, "uSsrStrength", c.ssrStrength)
            uni1f(ssrProg, "uSsrReach", c.ssrReach)
            uni1f(ssrProg, "uHistory", if (ssrHist) 0.5f else 0f)
            drawQuad()
            ssrCur = nextSsr
            ssrHist = true
        } else {
            ssrHist = false
        }

        // ---- passe 5: oclusão ambiente (meia resolução) ----
        if (c.mxao) {
            bindTarget(aoRt)
            GLES30.glUseProgram(aoProg)
            bindTex(0, depthRt.tex)
            uni1i(aoProg, "uDepthTex", 0)
            uni2f(aoProg, "uResolution", capW.toFloat(), capH.toFloat())
            uni1f(aoProg, "uMxaoStrength", c.mxaoStrength)
            uni1f(aoProg, "uMxaoRadius", c.mxaoRadius)
            uni1f(aoProg, "uQuality", res)
            drawQuad()
        }

        // ---- passe 6: shader do projeto -> tela ----
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        // retângulo do conteúdo capturado, em coordenadas da janela (origem embaixo à esquerda)
        val vw = if (contW > 0) contW else viewW
        val vh = if (contH > 0) contH else viewH
        GLES30.glViewport(-winX, viewH + winY - vh, vw, vh)
        GLES30.glUseProgram(mainProg)
        bindTex(0, sceneRt.tex)
        bindTex(1, depthRt.tex)
        bindTex(2, ssrRt[ssrCur].tex)
        bindTex(3, aoRt.tex)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        uni1i(mainProg, "uSceneTex", 0)
        uni1i(mainProg, "uDepthTex", 1)
        uni1i(mainProg, "uSsrTex", 2)
        uni1i(mainProg, "uAoTex", 3)
        uni2f(mainProg, "uResolution", capW.toFloat(), capH.toFloat())
        uni2f(mainProg, "uSsrTexel", 1f / ssrRt[ssrCur].w.toFloat(), 1f / ssrRt[ssrCur].h.toFloat())
        uni1f(mainProg, "uTime", (SystemClock.uptimeMillis() - t0) / 1000f)
        uni1f(mainProg, "uResolutionScale", res)
        uni1i(mainProg, "uEnableSSR", if (c.ssr) 1 else 0)
        uni1i(mainProg, "uEnableMXAO", if (c.mxao) 1 else 0)
        uni1i(mainProg, "uEnableVibrance", if (c.vibrance) 1 else 0)
        uni1i(mainProg, "uEnableAdaptiveFog", if (c.fog) 1 else 0)
        uni1i(mainProg, "uEnableFXAA", if (c.fxaa) 1 else 0)
        uni1i(mainProg, "uEnableSMAA", if (c.smaa) 1 else 0)
        uni1i(mainProg, "uEnableBloom", if (c.bloom) 1 else 0)
        uni1i(mainProg, "uEnableSharpen", if (c.sharpen) 1 else 0)
        uni1i(mainProg, "uEnableColorGrading", if (c.colorGrading) 1 else 0)
        uni1i(mainProg, "uEnableTonemap", if (c.tonemap) 1 else 0)
        uni1i(mainProg, "uEnableVignette", if (c.vignette) 1 else 0)
        uni1i(mainProg, "uEnableClarity", if (c.clarity) 1 else 0)
        uni1i(mainProg, "uEnableAmbientLight", if (c.ambientLight) 1 else 0)
        uni1f(mainProg, "uBrightness", c.brightness)
        uni1f(mainProg, "uContrast", c.contrast)
        uni1f(mainProg, "uSaturation", c.saturation)
        uni1f(mainProg, "uWarmth", c.warmth)
        uni1f(mainProg, "uVibranceStrength", c.vibranceStrength)
        uni1f(mainProg, "uFogStrength", c.fogStrength)
        uni1f(mainProg, "uOverlayAlpha", c.overlayAlpha)
        drawQuad()

        if (!firstFrameSent) {
            firstFrameSent = true
            onFirstFrame()
        }
    }

    fun release() {
        st?.release()
        st = null
    }

    private fun loadFragment(asset: String, fallback: String): String {
        return try {
            context.assets.open(asset).bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            Log.w("VMshader", "$asset não está nos assets; usando a cópia embutida")
            fallback
        }
    }

    private fun drawQuad() {
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 0, quad)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun setupTex(target: Int) {
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(target, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
    }

    private fun newRt(w: Int, h: Int): Rt {
        val rt = Rt()
        rt.w = maxOf(w, 1)
        rt.h = maxOf(h, 1)
        val t = IntArray(1)
        GLES30.glGenTextures(1, t, 0)
        rt.tex = t[0]
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, rt.tex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, rt.w, rt.h, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
        setupTex(GLES30.GL_TEXTURE_2D)
        val f = IntArray(1)
        GLES30.glGenFramebuffers(1, f, 0)
        rt.fbo = f[0]
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, rt.fbo)
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
            GLES30.GL_TEXTURE_2D, rt.tex, 0)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        return rt
    }

    private fun resizeRt(rt: Rt, w: Int, h: Int) {
        val nw = maxOf(w, 1)
        val nh = maxOf(h, 1)
        if (rt.w == nw && rt.h == nh) return
        rt.w = nw
        rt.h = nh
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, rt.tex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, nw, nh, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
    }

    private fun clearRt(rt: Rt) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, rt.fbo)
        GLES30.glViewport(0, 0, rt.w, rt.h)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
    }

    private fun bindTarget(rt: Rt) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, rt.fbo)
        GLES30.glViewport(0, 0, rt.w, rt.h)
    }

    private fun bindTex(unit: Int, tex: Int) {
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0 + unit)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, tex)
    }

    private fun uni1i(prog: Int, name: String, v: Int) = GLES30.glUniform1i(u(prog, name), v)
    private fun uni1f(prog: Int, name: String, v: Float) = GLES30.glUniform1f(u(prog, name), v)
    private fun uni2f(prog: Int, name: String, a: Float, b: Float) = GLES30.glUniform2f(u(prog, name), a, b)

    private fun u(prog: Int, name: String): Int = locs.getOrPut("$prog:$name") { GLES30.glGetUniformLocation(prog, name) }

    private fun compile(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src)
        GLES30.glCompileShader(s)
        val ok = IntArray(1)
        GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) {
            val log = GLES30.glGetShaderInfoLog(s)
            GLES30.glDeleteShader(s)
            throw RuntimeException("Erro no shader: $log")
        }
        return s
    }

    private fun link(vs: String, fs: String): Int {
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, compile(GLES30.GL_VERTEX_SHADER, vs))
        GLES30.glAttachShader(p, compile(GLES30.GL_FRAGMENT_SHADER, fs))
        GLES30.glLinkProgram(p)
        val ok = IntArray(1)
        GLES30.glGetProgramiv(p, GLES30.GL_LINK_STATUS, ok, 0)
        if (ok[0] == 0) throw RuntimeException("Erro ao ligar o shader: " + GLES30.glGetProgramInfoLog(p))
        return p
    }

    companion object {
        /**
         * Alpha padrão da janela do overlay. Android 12+: o toque só atravessa se a opacidade somada dos
         * overlays sobre o ponto for <= 0.8 (algumas ROMs usam limite menor). Dá para trocar em
         * Ajustes > "Intensidade x toque". Quanto menor, mais seguro o toque e mais suave o efeito.
         */
        const val OVERLAY_ALPHA = 0.35f
        private const val VERT_COPY = """#version 300 es
layout(location = 0) in vec2 aPos;
uniform mat4 uTexMatrix;
out vec2 vUv;
void main() {
    vUv = (uTexMatrix * vec4(aPos * 0.5 + 0.5, 0.0, 1.0)).xy;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""
        private const val FRAG_COPY = """#version 300 es
#extension GL_OES_EGL_image_external_essl3 : require
precision mediump float;
uniform samplerExternalOES uTex;
in vec2 vUv;
out vec4 o;
void main() { o = vec4(texture(uTex, vUv).rgb, 1.0); }
"""
        private const val VERT_MAIN = """#version 300 es
layout(location = 0) in vec2 aPos;
out vec2 vTexCoord;
void main() {
    vTexCoord = aPos * 0.5 + 0.5;
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""
    }
}
