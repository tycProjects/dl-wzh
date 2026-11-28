package com.minikraft.game

import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

class Renderer(private val g: Game) : GLSurfaceView.Renderer {
    private var prog = 0
    private var aPos = 0; private var aCol = 0
    private var uMvp = 0; private var uCam = 0; private var uFog = 0; private var uFogCol = 0
    private val proj = FloatArray(16); private val view = FloatArray(16); private val mvp = FloatArray(16)
    private var aspect = 1.7f
    private var last = System.nanoTime()
    private val sky = floatArrayOf(0.53f, 0.81f, 0.92f)

    private val vs = """
        uniform mat4 uMVP; uniform vec3 uCam;
        attribute vec3 aPos; attribute vec3 aCol;
        varying vec3 vCol; varying float vD;
        void main(){ gl_Position = uMVP * vec4(aPos,1.0); vCol = aCol; vD = distance(aPos, uCam); }
    """
    private val fs = """
        precision mediump float;
        uniform vec3 uFogCol; uniform vec2 uFog;
        varying vec3 vCol; varying float vD;
        void main(){ float f = clamp((vD-uFog.x)/(uFog.y-uFog.x),0.0,1.0);
            gl_FragColor = vec4(mix(vCol,uFogCol,f),1.0); }
    """

    private fun shader(type: Int, src: String): Int {
        val s = glCreateShader(type); glShaderSource(s, src); glCompileShader(s); return s
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        prog = glCreateProgram()
        glAttachShader(prog, shader(GL_VERTEX_SHADER, vs))
        glAttachShader(prog, shader(GL_FRAGMENT_SHADER, fs))
        glLinkProgram(prog)
        aPos = glGetAttribLocation(prog, "aPos"); aCol = glGetAttribLocation(prog, "aCol")
        uMvp = glGetUniformLocation(prog, "uMVP"); uCam = glGetUniformLocation(prog, "uCam")
        uFog = glGetUniformLocation(prog, "uFog"); uFogCol = glGetUniformLocation(prog, "uFogCol")
        glEnable(GL_DEPTH_TEST)
        glClearColor(sky[0], sky[1], sky[2], 1f)
        // GL context baru -> semua VBO lama tidak valid, paksa upload ulang
        for (c in g.world.chunks.values) { c.vbo = 0; c.count = 0; if (c.meshed) c.pending.set(null); c.meshed = false }
        last = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        glViewport(0, 0, w, h); aspect = w.toFloat() / h
    }

    private fun upload(c: Chunk, m: FloatArray) {
        if (c.dead) return
        if (c.vbo == 0) { val id = IntArray(1); glGenBuffers(1, id, 0); c.vbo = id[0] }
        val fb = ByteBuffer.allocateDirect(m.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        fb.put(m).position(0)
        glBindBuffer(GL_ARRAY_BUFFER, c.vbo)
        glBufferData(GL_ARRAY_BUFFER, m.size * 4, fb, GL_STATIC_DRAW)
        c.count = m.size / 6
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = min(0.05f, (now - last) / 1e9f); last = now
        g.update(dt)

        while (true) { val id = g.world.deleteQueue.poll() ?: break; glDeleteBuffers(1, intArrayOf(id), 0) }

        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        val p = g.player
        val ex = p.x; val ey = p.y + p.eye; val ez = p.z
        val d = g.lookDir()
        Matrix.perspectiveM(proj, 0, 70f, aspect, 0.1f, 400f)
        Matrix.setLookAtM(view, 0, ex, ey, ez, ex + d[0], ey + d[1], ez + d[2], 0f, 1f, 0f)
        Matrix.multiplyMM(mvp, 0, proj, 0, view, 0)

        glUseProgram(prog)
        glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
        glUniform3f(uCam, ex, ey, ez)
        val fogEnd = (RENDER_DIST - 1) * 16f
        glUniform2f(uFog, fogEnd * 0.6f, fogEnd)
        glUniform3f(uFogCol, sky[0], sky[1], sky[2])
        glEnableVertexAttribArray(aPos); glEnableVertexAttribArray(aCol)

        var uploads = 0
        for (c in g.world.chunks.values) {
            if (uploads < 3) {
                val m = c.pending.getAndSet(null)
                if (m != null) { upload(c, m); uploads++ }
            }
            if (c.vbo == 0 || c.count == 0) continue
            val vx = c.cx * CS + 8f - ex; val vz = c.cz * CS + 8f - ez
            val dist = sqrt(vx * vx + vz * vz)
            if (dist > 30f && (vx * d[0] + vz * d[2]) / dist < 0.3f * sqrt(d[0] * d[0] + d[2] * d[2])) continue
            glBindBuffer(GL_ARRAY_BUFFER, c.vbo)
            glVertexAttribPointer(aPos, 3, GL_FLOAT, false, 24, 0)
            glVertexAttribPointer(aCol, 3, GL_FLOAT, false, 24, 12)
            glDrawArrays(GL_TRIANGLES, 0, c.count)
        }
    }
}
