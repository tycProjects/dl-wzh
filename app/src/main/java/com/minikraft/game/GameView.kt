package com.minikraft.game

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import kotlin.math.abs

class GameView(ctx: Context, private val g: Game) : GLSurfaceView(ctx) {
    private var movId = -1; private var movX = 0f; private var movY = 0f
    private var lookId = -1; private var lastX = 0f; private var lastY = 0f
    private var travel = 0f; private var longDone = false
    private val radius = resources.displayMetrics.density * 55f

    private val longPress = Runnable {
        if (lookId != -1 && travel < 20f && !longDone) { longDone = true; g.actions.add(2) }
    }

    init {
        setEGLContextClientVersion(2)
        setRenderer(Renderer(g))
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    override fun onTouchEvent(e: MotionEvent): Boolean {
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val i = e.actionIndex; val id = e.getPointerId(i); val x = e.getX(i); val y = e.getY(i)
                if (x < width / 2f) {
                    if (movId == -1) { movId = id; movX = x; movY = y }
                } else if (lookId == -1) {
                    lookId = id; lastX = x; lastY = y; travel = 0f; longDone = false
                    postDelayed(longPress, 400)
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
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val id = e.getPointerId(e.actionIndex)
                if (id == movId) { movId = -1; g.jx = 0f; g.jz = 0f }
                if (id == lookId) {
                    removeCallbacks(longPress)
                    if (!longDone && travel < 20f && e.eventTime - e.downTime < 400) g.actions.add(1)
                    lookId = -1
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                removeCallbacks(longPress); movId = -1; lookId = -1; g.jx = 0f; g.jz = 0f
            }
        }
        return true
    }
}
