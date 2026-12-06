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
    @Volatile var optimized = false     // modo otimização (menos passos nos efeitos)
    @Volatile var fogStrength = 0.5f   // sem depth buffer o fog usa estimativa: 0.5 evita névoa pesada
}

/**
 * Passe 1: textura externa (captura do Roblox) -> textura 2D (FBO), com y = 0 na base.
 * Passe 2: shader_roblox.frag (assets, ou a cópia embutida em ShaderSources) na tela.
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

    private var capW = initialW
    private var capH = initialH
    @Volatile private var pendingW = 0
    @Volatile private var pendingH = 0
    private var oesTex = 0
    private var sceneTex = 0
    private var fbo = 0
    private var st: SurfaceTexture? = null
    private var copyProg = 0
    // estimativa do horizonte (1x1, ping-pong): acompanha a inclinação da câmera do Roblox
    private val hTex = IntArray(2)
    private val hFbo = IntArray(2)
    private var hProg = 0
    private var hCur = 0
    private var hFirst = true
    private var hValid = false
    private var hOk = false
    private var frameCount = 0
    private var mainProg = 0
    private var viewW = 1
    private var viewH = 1
    private var failed = false
    private var gotFrame = false
    private var firstFrameSent = false
    private val t0 = SystemClock.uptimeMillis()
    private val texMatrix = FloatArray(16)
    private val locs = HashMap<String, Int>()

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

            GLES30.glGenTextures(1, t, 0)
            sceneTex = t[0]
            GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex)
            GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, capW, capH, 0,
                GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
            setupTex(GLES30.GL_TEXTURE_2D)

            val f = IntArray(1)
            GLES30.glGenFramebuffers(1, f, 0)
            fbo = f[0]
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
            GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                GLES30.GL_TEXTURE_2D, sceneTex, 0)
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)

            copyProg = link(VERT_COPY, FRAG_COPY)
            mainProg = link(VERT_MAIN, loadMainFragment())
            locs.clear()
            failed = false
            setupHorizon()
        } catch (e: Exception) {
            Log.e("VMshader", "Falha ao iniciar o shader", e)
            failed = true
            onError(e.message ?: "erro desconhecido")
        }

        val s = SurfaceTexture(oesTex)
        s.setDefaultBufferSize(capW, capH)
        s.setOnFrameAvailableListener {
            gotFrame = true
            requestRender()
        }
        st = s
        onSurface(Surface(s))
    }

    /** Cria as texturas 1x1 e o programa que estima o horizonte; se falhar, usa o horizonte fixo. */
    private fun setupHorizon() {
        hOk = false
        hValid = false
        hFirst = true
        try {
            val t = IntArray(2)
            GLES30.glGenTextures(2, t, 0)
            val f = IntArray(2)
            GLES30.glGenFramebuffers(2, f, 0)
            for (i in 0..1) {
                hTex[i] = t[i]
                hFbo[i] = f[i]
                GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, hTex[i])
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_NEAREST)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_NEAREST)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
                GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)
                GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, 1, 1, 0,
                    GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
                GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, hFbo[i])
                GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_COLOR_ATTACHMENT0,
                    GLES30.GL_TEXTURE_2D, hTex[i], 0)
            }
            GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
            hProg = link(VERT_MAIN, loadHorizonFragment())
            hOk = true
        } catch (e: Exception) {
            Log.w("VMshader", "Horizonte dinâmico indisponível: usando o horizonte fixo", e)
            hOk = false
        }
    }

    private fun runHorizonPass() {
        val nxt = 1 - hCur
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, hFbo[nxt])
        GLES30.glViewport(0, 0, 1, 1)
        GLES30.glUseProgram(hProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex)
        GLES30.glUniform1i(u(hProg, "uSceneTex"), 0)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, hTex[hCur])
        GLES30.glUniform1i(u(hProg, "uPrevTex"), 1)
        GLES30.glUniform1f(u(hProg, "uFirst"), if (hFirst) 1f else 0f)
        drawQuad()
        hFirst = false
        hCur = nxt
        hValid = true
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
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

    private fun applyPendingResize() {
        val w = pendingW
        val h = pendingH
        if (w <= 0 || h <= 0 || (w == capW && h == capH)) return
        capW = w
        capH = h
        st?.setDefaultBufferSize(w, h)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex)
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_RGBA, w, h, 0,
            GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null)
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, viewW, viewH)
        GLES30.glClearColor(0f, 0f, 0f, 0f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT)

        val s = st ?: return
        if (failed) return
        applyPendingResize()
        try { s.updateTexImage() } catch (_: Exception) { return }
        if (!gotFrame) return                 // ainda não chegou nenhum quadro do Roblox: fica transparente
        s.getTransformMatrix(texMatrix)

        // ---- passe 1: captura -> FBO ----
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo)
        GLES30.glViewport(0, 0, capW, capH)
        GLES30.glUseProgram(copyProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, oesTex)
        GLES30.glUniform1i(u(copyProg, "uTex"), 0)
        GLES30.glUniformMatrix4fv(u(copyProg, "uTexMatrix"), 1, false, texMatrix, 0)
        drawQuad()

        // ---- passe do horizonte (1x1): só quando algum efeito usa profundidade ----
        val c0 = ShaderConfig
        frameCount++
        if (hOk && (c0.ssr || c0.fog || c0.mxao) && (!c0.optimized || frameCount % 3 == 0 || !hValid)) {
            runHorizonPass()
        }

        // ---- passe 2: shader do projeto -> tela ----
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0)
        GLES30.glViewport(0, 0, viewW, viewH)
        GLES30.glUseProgram(mainProg)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, sceneTex)
        val c = ShaderConfig
        fun b(name: String, v: Boolean) = GLES30.glUniform1i(u(mainProg, name), if (v) 1 else 0)
        fun f(name: String, v: Float) = GLES30.glUniform1f(u(mainProg, name), v)
        GLES30.glUniform1i(u(mainProg, "uSceneTex"), 0)
        GLES30.glUniform1i(u(mainProg, "uDepthTex"), 0)
        f("uHasDepth", 0f)
        GLES30.glUniform2f(u(mainProg, "uResolution"), capW.toFloat(), capH.toFloat())
        f("uTime", (SystemClock.uptimeMillis() - t0) / 1000f)
        f("uResolutionScale", c.resolutionScale)
        b("uEnableSSR", c.ssr)
        b("uEnableMXAO", c.mxao)
        b("uEnableVibrance", c.vibrance)
        b("uEnableAdaptiveFog", c.fog)
        b("uEnableFXAA", c.fxaa)
        b("uEnableSMAA", c.smaa)
        b("uEnableBloom", c.bloom)
        b("uEnableSharpen", c.sharpen)
        b("uEnableColorGrading", c.colorGrading)
        b("uEnableTonemap", c.tonemap)
        b("uEnableVignette", c.vignette)
        b("uEnableClarity", c.clarity)
        b("uEnableAmbientLight", c.ambientLight)
        f("uBrightness", c.brightness)
        f("uContrast", c.contrast)
        f("uSaturation", c.saturation)
        f("uWarmth", c.warmth)
        f("uSsrStrength", c.ssrStrength)
        f("uMxaoStrength", c.mxaoStrength)
        f("uMxaoRadius", c.mxaoRadius)
        f("uSsrReach", c.ssrReach)
        f("uVibranceStrength", c.vibranceStrength)
        f("uFogStrength", c.fogStrength)
        f("uOverlayAlpha", OVERLAY_ALPHA)
        f("uOptimized", if (c.optimized) 1f else 0f)
        val useHorizon = hOk && hValid && (c.ssr || c.fog || c.mxao)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1)
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, if (hOk) hTex[hCur] else sceneTex)
        GLES30.glUniform1i(u(mainProg, "uHorizonTex"), 1)
        f("uHorizonOn", if (useHorizon) 1f else 0f)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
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

    private fun loadMainFragment(): String {
        return try {
            context.assets.open("shader_roblox.frag").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            Log.w("VMshader", "shader_roblox.frag não está nos assets; usando a cópia embutida")
            ShaderSources.FRAG_MAIN
        }
    }

    private fun loadHorizonFragment(): String {
        return try {
            context.assets.open("horizon_estimate.frag").bufferedReader().use { it.readText() }
        } catch (e: Exception) {
            ShaderSources.FRAG_HORIZON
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
        /** Alpha da janela do overlay (< 0.8 para o toque atravessar no Android 12+; 0.5 deixa folga para outros overlays da ROM). */
        const val OVERLAY_ALPHA = 0.5f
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
