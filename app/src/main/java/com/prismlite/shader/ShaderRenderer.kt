package com.prismlite.shader

import android.graphics.SurfaceTexture
import android.opengl.GLES11Ext
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.view.Surface
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

class ShaderRenderer(
    private val capW: Int,
    private val capH: Int,
    private val onSurface: (Surface) -> Unit,
    private val requestRender: () -> Unit,
) : GLSurfaceView.Renderer {

    private var tex = 0
    private var st: SurfaceTexture? = null
    private var program = 0
    private val texMatrix = FloatArray(16)
    private val loc = HashMap<String, Int>()

    private val quad = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
        put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0)
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        st?.release()
        val t = IntArray(1)
        GLES30.glGenTextures(1, t, 0)
        tex = t[0]
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE)
        GLES30.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE)

        val s = SurfaceTexture(tex)
        s.setDefaultBufferSize(capW, capH)
        s.setOnFrameAvailableListener { requestRender() }
        st = s

        val vs = compile(GLES30.GL_VERTEX_SHADER, ShaderSource.VERT)
        val fs = compile(GLES30.GL_FRAGMENT_SHADER, ShaderSource.FRAG)
        program = GLES30.glCreateProgram().also {
            GLES30.glAttachShader(it, vs)
            GLES30.glAttachShader(it, fs)
            GLES30.glLinkProgram(it)
        }
        loc.clear()
        onSurface(Surface(s))
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
    }

    override fun onDrawFrame(gl: GL10?) {
        val s = st ?: return
        try { s.updateTexImage() } catch (_: Exception) { return }
        s.getTransformMatrix(texMatrix)
        val p = ShaderState.current ?: return

        GLES30.glUseProgram(program)
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0)
        GLES30.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex)
        GLES30.glUniform1i(u("uTex"), 0)
        GLES30.glUniformMatrix4fv(u("uTexMatrix"), 1, false, texMatrix, 0)
        GLES30.glUniform2f(u("uTexel"), 1f / capW, 1f / capH)
        GLES30.glUniform1f(u("uStrength"), ShaderState.strength)
        GLES30.glUniform1f(u("uAmbient"), p.ambient)
        GLES30.glUniform1f(u("uRadius"), p.ambientRadius)
        GLES30.glUniform1f(u("uAmbThr"), p.ambientThreshold)
        GLES30.glUniform1f(u("uGlow"), p.glow)
        GLES30.glUniform1f(u("uGlowThr"), p.glowThreshold)
        GLES30.glUniform1f(u("uDepthCue"), p.depthCue)
        GLES30.glUniform1f(u("uSharpen"), p.sharpen)
        GLES30.glUniform1f(u("uExposure"), p.exposure)
        GLES30.glUniform1f(u("uContrast"), p.contrast)
        GLES30.glUniform1f(u("uSat"), p.saturation)
        GLES30.glUniform1f(u("uVib"), p.vibrance)
        GLES30.glUniform1f(u("uWarmth"), p.warmth)
        GLES30.glUniform1f(u("uVignette"), p.vignette)
        GLES30.glUniform3fv(u("uShadowTint"), 1, p.shadowTint, 0)
        GLES30.glUniform3fv(u("uHighTint"), 1, p.highlightTint, 0)

        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 0, quad)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
    }

    fun release() {
        st?.release()
        st = null
    }

    private fun u(name: String): Int = loc.getOrPut(name) { GLES30.glGetUniformLocation(program, name) }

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
}
