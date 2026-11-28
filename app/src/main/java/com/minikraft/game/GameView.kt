package com.minikraft.game

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import kotlin.math.abs

class GameView(ctx: Context, private val g: Game) : GLSurfaceView(ctx) {
    private var movId = -1; private var movX = 0f; private var movY = 0f
    private var lookId = -1; private var lastX = 0f; private var lastY = 0f
    private var travel = 0f
    private val radius = resources.displayMetrics.density * 55f

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        setRenderer(Renderer(g))
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    // Layar kanan: TAHAN = hancurkan blok, TAP = pasang / pakai / serang / naiki, GESER = lihat sekitar
    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val id = e.getPointerId(i); val x = e.getX(i); val y = e.getY(i)
                if (x < width / 2f) {
                    if (movId == -1) { movId = id; movX = x; movY = y }
                } else if (lookId == -1) {
                    lookId = id; lastX = x; lastY = y; travel = 0f; g.holding = true
                }
            }
            MotionEvent.ACTION_MOVE -> for (i in 0 until e.pointerCount) {
                val id = e.getPointerId(i); val x = e.getX(i); val y = e.getY(i)
                if (id == movId) {
                    g.jx = ((x - movX) / radius).coerceIn(-1f, 1f)
                    g.jz = (-(y - movY) / radius).coerceIn(-1f, 1f)
                } else if (id == lookId) {
                    val dx = x - lastX; val dy = y - lastY
                    g.player.yaw += dx * 0.005f
                    g.player.pitch = (g.player.pitch - dy * 0.005f).coerceIn(-1.5f, 1.5f)
                    travel += abs(dx) + abs(dy); lastX = x; lastY = y
                    if (travel > 40f) g.holding = false
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                if (id == movId) { movId = -1; g.jx = 0f; g.jz = 0f }
                if (id == lookId) {
                    g.holding = false
                    if (travel < 20f && e.eventTime - e.downTime < 300) g.actions.add(1)
                    lookId = -1
                }
            }
            MotionEvent.ACTION_CANCEL -> { g.holding = false; movId = -1; lookId = -1; g.jx = 0f; g.jz = 0f }
        }
        return true
    }
}
