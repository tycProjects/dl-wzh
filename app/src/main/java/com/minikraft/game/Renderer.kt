package com.minikraft.game

import android.opengl.GLES20.*
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.*

class Renderer(private val g: Game) : GLSurfaceView.Renderer {
    private var prog = 0
    private var aPos = 0; private var aUV = 0; private var aShade = 0
    private var uMvp = 0; private var uCam = 0; private var uFog = 0; private var uFogCol = 0; private var uTex = 0; private var uLight = 0
    private val proj = FloatArray(16); private val view = FloatArray(16); private val mvp = FloatArray(16)
    private var aspect = 1.7f
    private var last = System.nanoTime()
    private val fb = FB()
    private var dbuf: FloatBuffer? = null
    private val tmp = floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)

    private val vs = """
        uniform mat4 uMVP; uniform vec3 uCam;
        attribute vec3 aPos; attribute vec2 aUV; attribute float aShade;
        varying vec2 vUV; varying float vShade; varying float vD;
        void main(){ gl_Position = uMVP * vec4(aPos,1.0); vUV = aUV; vShade = aShade; vD = distance(aPos, uCam); }
    """
    private val fs = """
        precision mediump float;
        uniform sampler2D uTex; uniform vec3 uFogCol; uniform vec2 uFog; uniform float uLight;
        varying vec2 vUV; varying float vShade; varying float vD;
        void main(){
            vec4 t = texture2D(uTex, vUV);
            if (t.a < 0.5) discard;
            float f = clamp((vD-uFog.x)/(uFog.y-uFog.x),0.0,1.0);
            gl_FragColor = vec4(mix(t.rgb * vShade * uLight, uFogCol, f), 1.0);
        }
    """

    private fun shader(type: Int, src: String): Int {
        val s = glCreateShader(type); glShaderSource(s, src); glCompileShader(s); return s
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        prog = glCreateProgram()
        glAttachShader(prog, shader(GL_VERTEX_SHADER, vs))
        glAttachShader(prog, shader(GL_FRAGMENT_SHADER, fs))
        glLinkProgram(prog)
        aPos = glGetAttribLocation(prog, "aPos"); aUV = glGetAttribLocation(prog, "aUV"); aShade = glGetAttribLocation(prog, "aShade")
        uMvp = glGetUniformLocation(prog, "uMVP"); uCam = glGetUniformLocation(prog, "uCam")
        uFog = glGetUniformLocation(prog, "uFog"); uFogCol = glGetUniformLocation(prog, "uFogCol")
        uTex = glGetUniformLocation(prog, "uTex"); uLight = glGetUniformLocation(prog, "uLight")

        val bmp = Tex.build()
        val ids = IntArray(1); glGenTextures(1, ids, 0)
        glBindTexture(GL_TEXTURE_2D, ids[0])
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_S, GL_CLAMP_TO_EDGE)
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_WRAP_T, GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()

        glEnable(GL_DEPTH_TEST)
        for (c in g.world.chunks.values) { c.vbo = 0; c.count = 0; c.pending.set(null); c.meshed = false }
        last = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, w: Int, h: Int) {
        glViewport(0, 0, w, h); aspect = w.toFloat() / h
    }

    private fun upload(c: Chunk, m: FloatArray) {
        if (c.dead) return
        if (c.vbo == 0) { val id = IntArray(1); glGenBuffers(1, id, 0); c.vbo = id[0] }
        val b = ByteBuffer.allocateDirect(m.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
        b.put(m).position(0)
        glBindBuffer(GL_ARRAY_BUFFER, c.vbo)
        glBufferData(GL_ARRAY_BUFFER, m.size * 4, b, GL_STATIC_DRAW)
        c.count = m.size / 6
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = min(0.05f, (now - last) / 1e9f); last = now
        g.update(dt)
        while (true) { val id = g.world.deleteQueue.poll() ?: break; glDeleteBuffers(1, intArrayOf(id), 0) }

        val p = g.player
        val ex = p.x; val ey = p.y + p.eye; val ez = p.z
        val dl = g.daylight()
        val uw = g.world.getBlock(fl(ex), fl(ey), fl(ez)) == B.WATER
        var sr = 0.03f + (0.53f - 0.03f) * dl; var sg = 0.04f + (0.81f - 0.04f) * dl; var sb = 0.10f + (0.92f - 0.10f) * dl
        if (uw) { sr = 0.08f; sg = 0.25f; sb = 0.5f }
        glClearColor(sr, sg, sb, 1f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)

        val d = g.lookDir()
        Matrix.perspectiveM(proj, 0, 70f, aspect, 0.1f, 400f)
        Matrix.setLookAtM(view, 0, ex, ey, ez, ex + d[0], ey + d[1], ez + d[2], 0f, 1f, 0f)
        Matrix.multiplyMM(mvp, 0, proj, 0, view, 0)

        glUseProgram(prog)
        glUniformMatrix4fv(uMvp, 1, false, mvp, 0)
        glUniform3f(uCam, ex, ey, ez)
        val fogEnd = if (uw) 22f else (RENDER_DIST - 1) * 16f
        glUniform2f(uFog, fogEnd * 0.6f, fogEnd)
        glUniform3f(uFogCol, sr, sg, sb)
        glUniform1f(uLight, 0.32f + 0.68f * dl)
        glActiveTexture(GL_TEXTURE0); glUniform1i(uTex, 0)
        glEnableVertexAttribArray(aPos); glEnableVertexAttribArray(aUV); glEnableVertexAttribArray(aShade)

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
            glVertexAttribPointer(aUV, 2, GL_FLOAT, false, 24, 12)
            glVertexAttribPointer(aShade, 1, GL_FLOAT, false, 24, 20)
            glDrawArrays(GL_TRIANGLES, 0, c.count)
        }

        // entitas, partikel, outline & retakan
        fb.n = 0
        for (m in g.mobs) {
            val dx = m.x - ex; val dz = m.z - ez
            if (dx * dx + dz * dz < 64f * 64f) m.render(fb)
        }
        for (q in g.particles) {
            tmp[0] = 0f; tmp[1] = 0f; tmp[2] = 0f; tmp[3] = 0.07f; tmp[4] = 0.07f; tmp[5] = 0.07f; tmp[6] = q.tile.toFloat(); tmp[7] = 0f
            Geo.box(fb, q.x, q.y, q.z, 0f, 1f, tmp, 0f, 1f)
        }
        if (g.hasT) {
            tmp[3] = 0.503f; tmp[4] = 0.503f; tmp[5] = 0.503f; tmp[6] = Tex.OUTLINE.toFloat()
            Geo.box(fb, g.tx + 0.5f, g.ty + 0.5f, g.tz + 0.5f, 0f, 1f, tmp, 0f, 1f)
        }
        if (g.mineProg > 0.02f && g.mx != Int.MIN_VALUE) {
            tmp[3] = 0.506f; tmp[4] = 0.506f; tmp[5] = 0.506f
            tmp[6] = (Tex.CRACK + min(4, (g.mineProg * 5f).toInt())).toFloat()
            Geo.box(fb, g.mx + 0.5f, g.my + 0.5f, g.mz + 0.5f, 0f, 1f, tmp, 0f, 1f)
        }
        if (fb.n > 0) {
            var b = dbuf
            if (b == null || b.capacity() < fb.n) {
                b = ByteBuffer.allocateDirect(max(fb.n * 2, 65536) * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()
                dbuf = b
            }
            b!!.clear(); b.put(fb.a, 0, fb.n)
            glBindBuffer(GL_ARRAY_BUFFER, 0)
            b.position(0); glVertexAttribPointer(aPos, 3, GL_FLOAT, false, 24, b)
            b.position(3); glVertexAttribPointer(aUV, 2, GL_FLOAT, false, 24, b)
            b.position(5); glVertexAttribPointer(aShade, 1, GL_FLOAT, false, 24, b)
            glDrawArrays(GL_TRIANGLES, 0, fb.n / 6)
        }
    }
}
