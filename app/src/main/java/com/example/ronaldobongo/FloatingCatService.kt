package com.example.ronaldobongo

import android.app.Service
import android.content.Intent
import android.graphics.Canvas
import android.hardware.input.InputManager
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs

class FloatingCatService : Service() {
    private lateinit var manager: WindowManager
    private lateinit var avatar: BongoAvatarView
    private lateinit var params: WindowManager.LayoutParams
    private val handler = Handler(Looper.getMainLooper())
    private var scalePercent = 100
    private var lastMouseMove = 0L
    private var passThrough = true
    private var sensor: View? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        manager = getSystemService(WINDOW_SERVICE) as WindowManager
        scalePercent = getSharedPreferences("bongo", MODE_PRIVATE).getInt("size", 100)
        passThrough = !getSharedPreferences("bongo", MODE_PRIVATE).getBoolean("moveMode", false)
        avatar = BongoAvatarView(this).apply {
            onDrag = { dx, dy ->
                params.x += dx
                params.y += dy
                clampPosition()
                manager.updateViewLayout(this, params)
            }
            setOnTouchListener { view, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_OUTSIDE -> {
                        val side = if (event.rawX < resources.displayMetrics.widthPixels * 0.42f) 0 else 1
                        strike(side = side)
                        true
                    }
                    else -> false
                }
            }
        }
        val size = overlaySize()
        params = WindowManager.LayoutParams(
            size.first, size.second,
            if (android.os.Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                (if (passThrough) WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE else 0),
            android.graphics.PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = dp(16); y = dp(160)
            alpha = if (passThrough) passThroughAlpha() else 1f
        }
        manager.addView(avatar, params)
        if (getSharedPreferences("bongo", MODE_PRIVATE).getBoolean("mouseTracking", false)) setClickSensor(true)
        InputMonitorService.refresh()
    }

    /**
     * Click sensor: a 1x1 invisible window that is told (ACTION_OUTSIDE) whenever a mouse button or
     * finger goes down anywhere else. It observes only; the click still reaches the game normally.
     */
    fun setClickSensor(enabled: Boolean) {
        if (enabled && sensor == null) {
            val v = View(this)
            v.setOnTouchListener { _, e ->
                if (e.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                    if ((e.source and android.view.InputDevice.SOURCE_MOUSE) == android.view.InputDevice.SOURCE_MOUSE) strike(side = 0) else strike()
                }
                false
            }
            val lp = WindowManager.LayoutParams(
                1, 1,
                if (android.os.Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else WindowManager.LayoutParams.TYPE_PHONE,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                android.graphics.PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = 0; y = 0
                alpha = 0f // Keep the outside-click observer visually absent and non-obscuring.
            }
            manager.addView(v, lp)
            sensor = v
        } else if (!enabled) {
            sensor?.let { runCatching { manager.removeView(it) } }
            sensor = null
        }
    }


    private fun strike(keyCode: Int? = null, side: Int? = null) {
        avatar.strike(keyCode, side)
    }

    private fun overlaySize(): Pair<Int, Int> {
        val factor = scalePercent.coerceIn(30, 200) / 100f
        val maxWidth = (resources.displayMetrics.widthPixels - dp(8)).coerceAtLeast(dp(180))
        val desiredWidth = (dp(300) * factor).toInt().coerceAtMost(maxWidth)
        val appliedScale = desiredWidth / dp(300).toFloat()
        return desiredWidth to (dp(300) * appliedScale * 609f / 960f).toInt()
    }
    private fun passThroughAlpha(): Float {
        if (android.os.Build.VERSION.SDK_INT < 31) return 1f
        val max = runCatching {
            (getSystemService(INPUT_SERVICE) as InputManager).maximumObscuringOpacityForTouch
        }.getOrDefault(0.8f)
        // Leave headroom for the invisible click sensor when its 1 px window overlaps.
        return (max - 0.02f).coerceIn(0f, 1f)
    }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun clampPosition() {
        val metrics = resources.displayMetrics
        params.x = params.x.coerceIn(0, (metrics.widthPixels - params.width).coerceAtLeast(0))
        params.y = params.y.coerceIn(0, (metrics.heightPixels - params.height).coerceAtLeast(0))
    }

    override fun onDestroy() {
        setClickSensor(false)
        if (::avatar.isInitialized) manager.removeView(avatar)
        instance = null
        InputMonitorService.refresh()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** Pass-through (default): every touch/click goes straight to the game. Move mode lets you drag Ronaldo. */
    fun setMoveMode(enabled: Boolean) {
        passThrough = !enabled
        if (!::params.isInitialized || !::avatar.isInitialized) return
        params.flags = if (passThrough) params.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                       else params.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        params.alpha = if (passThrough) passThroughAlpha() else 1f
        manager.updateViewLayout(avatar, params)
    }

    fun setSize(percent: Int) {
        scalePercent = percent.coerceIn(30, 200)
        if (::params.isInitialized && ::avatar.isInitialized) {
            val size = overlaySize()
            params.width = size.first
            params.height = size.second
            clampPosition()
            manager.updateViewLayout(avatar, params)
            avatar.invalidate()
        }
    }

    fun mouseMoved(x: Float, y: Float) {
        val now = android.os.SystemClock.uptimeMillis()
        if (now - lastMouseMove < 45) return
        lastMouseMove = now
        avatar.followMouse(x / resources.displayMetrics.widthPixels.coerceAtLeast(1), y / resources.displayMetrics.heightPixels.coerceAtLeast(1))
    }

    fun mouseDelta(dx: Float, dy: Float) { avatar.nudgeMouse(dx, dy) }

    fun mouseClicked(x: Float, y: Float) {
        avatar.followMouse(x / resources.displayMetrics.widthPixels.coerceAtLeast(1), y / resources.displayMetrics.heightPixels.coerceAtLeast(1))
        strike(side = 0)
    }

    companion object {
        @Volatile private var instance: FloatingCatService? = null
        private const val SOURCE_ACCESSIBILITY = 1
        private const val SOURCE_BROADCAST = 2
        private val inputLock = Any()
        private var lastInputCode = KeyEvent.KEYCODE_UNKNOWN
        private var lastInputSource = 0
        private var lastInputAt = 0L
        private var lastInputWasPaired = false

        fun isRunning() = instance != null

        fun keyPressed(keyCode: Int) = routeKey(keyCode, SOURCE_ACCESSIBILITY)
        fun keyPressedFromBroadcast(keyCode: Int) = routeKey(keyCode, SOURCE_BROADCAST)
        fun typedInput() = routeKey(KeyEvent.KEYCODE_UNKNOWN, SOURCE_ACCESSIBILITY)

        private fun routeKey(keyCode: Int, source: Int) {
            val now = SystemClock.uptimeMillis()
            val isDuplicate = synchronized(inputLock) {
                val crossSourceMatch = keyCode != KeyEvent.KEYCODE_UNKNOWN &&
                    lastInputSource != 0 && source != lastInputSource && keyCode == lastInputCode &&
                    now - lastInputAt <= 180L && !lastInputWasPaired
                if (crossSourceMatch) {
                    lastInputWasPaired = true
                    true
                } else {
                    lastInputCode = keyCode
                    lastInputSource = source
                    lastInputAt = now
                    lastInputWasPaired = false
                    false
                }
            }
            if (!isDuplicate) instance?.handler?.post { instance?.strike(keyCode) }
        }
        fun clickSensor(enabled: Boolean) = instance?.handler?.post { instance?.setClickSensor(enabled) }
        fun mouseDelta(dx: Float, dy: Float) = instance?.handler?.post { instance?.mouseDelta(dx, dy) }
        fun clicked() = instance?.handler?.post { instance?.strike(side = 0) }
        fun moveMode(enabled: Boolean) = instance?.handler?.post { instance?.setMoveMode(enabled) }
        fun resize(percent: Int) = instance?.handler?.post { instance?.setSize(percent) }
    }
}

private class BongoAvatarView(context: android.content.Context) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun load(name: String) = context.assets.open(name).use { BitmapFactory.decodeStream(it) }
    private val baseBmp by lazy { load("ronaldo-base.png") }
    private val pawLBmp by lazy { load("ronaldo-pawL.png") }
    private val pawRBmp by lazy { load("ronaldo-pawR.png") }
    private var activeSide = 0
    private var activeKey: String? = null

    // Hand animation: raise the fist, hold a beat, slam it down, then rebound.
    // v = hand height: 1 fully raised, 0 resting on the surface, < 0 pressed in.
    private class Hand { var t0 = 0L; var from = 0f; var live = false; var tx = 0f; var ty = 0f }
    private val handL = Hand()
    private val handR = Hand()
    private val raiseMs = 65L
    private val holdMs = 5L
    private val slamMs = 45L
    private val rebMs = 85L
    private val impactMs = raiseMs + holdMs + slamMs
    private val totalMs = impactMs + rebMs
    private val press = .12f

    private fun liftOf(hd: Hand, now: Long): Float {
        if (!hd.live) return 0f
        val t = now - hd.t0
        return when {
            t < raiseMs -> { val u = t / raiseMs.toFloat(); hd.from + (1f - hd.from) * (1f - (1f - u) * (1f - u)) }
            t < raiseMs + holdMs -> 1f
            t < impactMs -> { val u = (t - raiseMs - holdMs) / slamMs.toFloat(); 1f - (1f + press) * u * u }
            t < totalMs -> { val u = (t - impactMs) / rebMs.toFloat(); -press * (1f - u) * (1f - u) }
            else -> 0f
        }
    }

    private fun startHand(hd: Hand, tx: Float, ty: Float, now: Long) {
        hd.from = if (hd.live) liftOf(hd, now) else 0f
        hd.t0 = now; hd.live = true; hd.tx = tx; hd.ty = ty
    }
    private var downX = 0f
    private var downY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var dragged = false
    var onDrag: ((Int, Int) -> Unit)? = null

    init { isClickable = true }

    fun strike(keyCode: Int? = null, side: Int? = null) {
        activeSide = side ?: if (keyCode != null) 1 else 1 - activeSide
        val now = SystemClock.uptimeMillis()
        if (activeSide == 0) {
            startHand(handL, handL.tx, handL.ty, now)
        } else {
            activeKey = keyCode?.let(::labelForKeyCode)
            val t = findKey(activeKey)
            val cx = t?.cx ?: .7f; val cy = t?.cy ?: .84f
            startHand(handR, ((cx - .71f) * .9f).coerceIn(-.3f, .2f), ((cy - .86f) * .9f).coerceIn(-.12f, .1f), now)
        }
        invalidate()
    }

    // The mouse hand glides with the pointer; it only slams down on a click.
    // FPS look: the pointer is hidden, so push the mouse hand around by the relative movement.
    fun nudgeMouse(dx: Float, dy: Float) {
        handL.tx = (handL.tx + dx * .00006f).coerceIn(-.035f, .035f)
        handL.ty = (handL.ty + dy * .00004f).coerceIn(-.02f, .02f)
        invalidate()
    }

    fun followMouse(x: Float, y: Float) {
        handL.tx = (x.coerceIn(0f, 1f) - .5f) * .07f
        handL.ty = (y.coerceIn(0f, 1f) - .5f) * .04f
        invalidate()
    }

    private fun labelForKeyCode(code: Int): String? = when {
        code in KeyEvent.KEYCODE_A..KeyEvent.KEYCODE_Z -> ('A'.code + code - KeyEvent.KEYCODE_A).toChar().toString()
        code == KeyEvent.KEYCODE_0 -> "0"
        code in KeyEvent.KEYCODE_1..KeyEvent.KEYCODE_9 -> ('1'.code + code - KeyEvent.KEYCODE_1).toChar().toString()
        code in KeyEvent.KEYCODE_F1..KeyEvent.KEYCODE_F12 -> "F${code - KeyEvent.KEYCODE_F1 + 1}"
        code == KeyEvent.KEYCODE_ESCAPE -> "Esc"
        code == KeyEvent.KEYCODE_GRAVE -> "~"
        code == KeyEvent.KEYCODE_MINUS -> "-"
        code == KeyEvent.KEYCODE_EQUALS -> "="
        code == KeyEvent.KEYCODE_DEL -> "Bksp"
        code == KeyEvent.KEYCODE_TAB -> "Tab"
        code == KeyEvent.KEYCODE_LEFT_BRACKET -> "["
        code == KeyEvent.KEYCODE_RIGHT_BRACKET -> "]"
        code == KeyEvent.KEYCODE_BACKSLASH -> "\\"
        code == KeyEvent.KEYCODE_CAPS_LOCK -> "Caps"
        code == KeyEvent.KEYCODE_SEMICOLON -> ";"
        code == KeyEvent.KEYCODE_APOSTROPHE -> "'"
        code == KeyEvent.KEYCODE_ENTER -> "Enter"
        code == KeyEvent.KEYCODE_SHIFT_LEFT || code == KeyEvent.KEYCODE_SHIFT_RIGHT -> "Shift"
        code == KeyEvent.KEYCODE_COMMA -> ","
        code == KeyEvent.KEYCODE_PERIOD -> "."
        code == KeyEvent.KEYCODE_SLASH -> "/"
        code == KeyEvent.KEYCODE_CTRL_LEFT || code == KeyEvent.KEYCODE_CTRL_RIGHT -> "Ctrl"
        code == KeyEvent.KEYCODE_META_LEFT || code == KeyEvent.KEYCODE_META_RIGHT -> "Win"
        code == KeyEvent.KEYCODE_ALT_LEFT || code == KeyEvent.KEYCODE_ALT_RIGHT -> "Alt"
        code == KeyEvent.KEYCODE_SPACE -> "Space"
        code == KeyEvent.KEYCODE_MENU -> "Menu"
        code == KeyEvent.KEYCODE_INSERT -> "Ins"
        code == KeyEvent.KEYCODE_MOVE_HOME -> "Home"
        code == KeyEvent.KEYCODE_PAGE_UP -> "PgUp"
        code == KeyEvent.KEYCODE_FORWARD_DEL -> "Del"
        code == KeyEvent.KEYCODE_MOVE_END -> "End"
        code == KeyEvent.KEYCODE_PAGE_DOWN -> "PgDn"
        code == KeyEvent.KEYCODE_DPAD_UP -> "↑"
        code == KeyEvent.KEYCODE_DPAD_LEFT -> "←"
        code == KeyEvent.KEYCODE_DPAD_DOWN -> "↓"
        code == KeyEvent.KEYCODE_DPAD_RIGHT -> "→"
        code == KeyEvent.KEYCODE_SYSRQ -> "Prt"
        code == KeyEvent.KEYCODE_SCROLL_LOCK -> "Scr"
        code == KeyEvent.KEYCODE_NUMPAD_0 -> "0"
        code in KeyEvent.KEYCODE_NUMPAD_1..KeyEvent.KEYCODE_NUMPAD_9 -> ('1'.code + code - KeyEvent.KEYCODE_NUMPAD_1).toChar().toString()
        code == KeyEvent.KEYCODE_NUMPAD_DIVIDE -> "/"
        code == KeyEvent.KEYCODE_NUMPAD_MULTIPLY -> "*"
        code == KeyEvent.KEYCODE_NUMPAD_SUBTRACT -> "-"
        code == KeyEvent.KEYCODE_NUMPAD_ADD -> "+"
        code == KeyEvent.KEYCODE_NUMPAD_DOT -> "."
        code == KeyEvent.KEYCODE_NUMPAD_ENTER -> "Ent"
        code == KeyEvent.KEYCODE_NUM_LOCK -> "Num"
        else -> null
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = event.rawX; downY = event.rawY; lastX = downX; lastY = downY; dragged = false; return true }
            MotionEvent.ACTION_MOVE -> {
                val dx = (event.rawX - lastX).toInt(); val dy = (event.rawY - lastY).toInt()
                if (abs(event.rawX - downX) + abs(event.rawY - downY) > 8) dragged = true
                if (dragged) onDrag?.invoke(dx, dy)
                lastX = event.rawX; lastY = event.rawY
                return true
            }
            MotionEvent.ACTION_UP -> { if (!dragged) strike(); performClick(); return true }
            MotionEvent.ACTION_OUTSIDE -> { strike(); return true }
        }
        return true
    }

    override fun performClick(): Boolean { super.performClick(); return true }

    private class Key(val label: String, val pts: FloatArray, val cx: Float, val cy: Float)

    private val plateC = arrayOf(.395f to .655f, .915f to .75f, .905f to .995f, .275f to .895f)
    private val keyC = arrayOf(.43f to .695f, .875f to .775f, .865f to .955f, .325f to .875f)

    private fun bil(c: Array<Pair<Float, Float>>, u: Float, v: Float): Pair<Float, Float> {
        fun l(a: Float, b: Float, t: Float) = a + (b - a) * t
        val tx = l(c[0].first, c[1].first, u); val ty = l(c[0].second, c[1].second, u)
        val bx = l(c[3].first, c[2].first, u); val by = l(c[3].second, c[2].second, u)
        return l(tx, bx, v) to l(ty, by, v)
    }

    private val layout: List<List<Pair<String, Float>>> by lazy {
        fun chars(t: String) = t.map { it.toString() to 1f }
        listOf(
            listOf("~" to 1f) + chars("1234567890-=") + listOf("Bksp" to 2f),
            listOf("Tab" to 1.5f) + chars("QWERTYUIOP[]") + listOf("\\" to 1.5f),
            listOf("Caps" to 1.75f) + chars("ASDFGHJKL;'") + listOf("Enter" to 2.25f),
            listOf("Shift" to 2.25f) + chars("ZXCVBNM,./") + listOf("Shift" to 2.75f),
            listOf("Ctrl" to 1.5f, "Win" to 1.25f, "Alt" to 1.25f, "Space" to 7f, "Alt" to 1.25f, "Fn" to 1.25f, "Ctrl" to 1.5f)
        )
    }

    private val keys: List<Key> by lazy {
        val out = mutableListOf<Key>()
        layout.forEachIndexed { r, row ->
            var x = 0f
            row.forEach { (label, w) ->
                val u0 = x / 15f + .004f; val u1 = (x + w) / 15f - .004f
                val v0 = r / 5f + .025f; val v1 = (r + 1) / 5f - .025f
                x += w
                val a = bil(keyC, u0, v0); val b = bil(keyC, u1, v0); val c = bil(keyC, u1, v1); val d = bil(keyC, u0, v1)
                val m = bil(keyC, (u0 + u1) / 2f, (v0 + v1) / 2f)
                out += Key(label, floatArrayOf(a.first, a.second, b.first, b.second, c.first, c.second, d.first, d.second), m.first, m.second)
            }
        }
        out
    }

    private val fAlias = mapOf("F1" to "1", "F2" to "2", "F3" to "3", "F4" to "4", "F5" to "5", "F6" to "6", "F7" to "7", "F8" to "8", "F9" to "9", "F10" to "0", "F11" to "-", "F12" to "=",
        "Esc" to "~", "Prt" to "Bksp", "Scr" to "Bksp", "Pau" to "Bksp", "Ins" to "Bksp", "Del" to "Bksp", "Home" to "Tab", "End" to "Enter", "PgUp" to "Tab", "PgDn" to "Enter", "Menu" to "Ctrl")

    private fun findKey(label: String?): Key? {
        if (label == null) return null
        val l = fAlias[label] ?: label
        return keys.firstOrNull { it.label == l }
    }

    private fun polyPath(k: Key, w: Float, h: Float) = android.graphics.Path().apply {
        moveTo(k.pts[0] * w, k.pts[1] * h); lineTo(k.pts[2] * w, k.pts[3] * h)
        lineTo(k.pts[4] * w, k.pts[5] * h); lineTo(k.pts[6] * w, k.pts[7] * h); close()
    }

    private fun glow(canvas: Canvas, cx: Float, cy: Float, r: Float, mid: Int) {
        paint.shader = RadialGradient(cx, cy, r, intArrayOf(Color.argb(240, 255, 255, 255), mid, Color.argb(0, 255, 255, 255)), floatArrayOf(0f, .38f, 1f), Shader.TileMode.CLAMP)
        canvas.drawCircle(cx, cy, r, paint)
        paint.shader = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        val dst = RectF(0f, 0f, w, h)
        paint.alpha = 255; paint.style = Paint.Style.FILL
        canvas.drawBitmap(baseBmp, null, dst, paint)

        // Keyboard with a letter on every key.
        val plate = android.graphics.Path().apply {
            val a = plateC; moveTo(a[0].first * w, a[0].second * h); lineTo(a[1].first * w, a[1].second * h)
            lineTo(a[2].first * w, a[2].second * h); lineTo(a[3].first * w, a[3].second * h); close()
        }
        paint.style = Paint.Style.FILL; paint.color = Color.rgb(233, 236, 239); canvas.drawPath(plate, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = .005f * w; paint.strokeJoin = Paint.Join.ROUND; paint.color = Color.rgb(37, 37, 44); canvas.drawPath(plate, paint)

        val now = SystemClock.uptimeMillis()
        val vL = liftOf(handL, now)
        val vR = liftOf(handR, now)
        val keyHit = handR.live && now - handR.t0 >= impactMs
        val mouseHit = handL.live && now - handL.t0 >= impactMs
        val target = if (keyHit) findKey(activeKey) else null
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create("sans-serif", Typeface.BOLD)
        for (k in keys) {
            val lit = target != null && k.label == target.label
            val path = polyPath(k, w, h)
            paint.style = Paint.Style.FILL; paint.color = if (lit) Color.rgb(166, 236, 255) else Color.WHITE; canvas.drawPath(path, paint)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = .002f * w; paint.color = Color.rgb(58, 58, 68); canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL; paint.color = Color.rgb(43, 43, 51)
            paint.textSize = (if (k.label.length > 1) .013f else .02f) * w
            val fm = paint.fontMetrics
            canvas.drawText(k.label, k.cx * w, k.cy * h - (fm.ascent + fm.descent) / 2f, paint)
        }

        if (mouseHit) glow(canvas, .25f * w, .69f * h, .055f * w, Color.argb(210, 71, 215, 255))

        // Mouse hand: lifts off the mouse, then slams down on the click.
        drawHand(canvas, pawLBmp, dst, handL, vL, -1f, w, h,
            restX = .203f, restY = .585f, anchorX = .2344f, anchorY = .4926f, lift = .12f, pivX = .20f, pivY = .50f,
            outline = Color.rgb(5, 3, 3), fill = Color.rgb(12, 5, 5), outlineW = .1083f, fillW = .0958f)

        // Keyboard hand: rises over the keys, then hammers the pressed key.
        drawHand(canvas, pawRBmp, dst, handR, vR, 1f, w, h,
            restX = .708f, restY = .70f, anchorX = .71875f, anchorY = .6108f, lift = .17f, pivX = .71f, pivY = .62f,
            outline = Color.rgb(5, 3, 3), fill = Color.rgb(179, 22, 34), outlineW = .1f, fillW = .0875f)

        // Glowing blue frame on top of the hand so the pressed key stays visible.
        if (target != null) {
            val path = polyPath(target, w, h)
            paint.style = Paint.Style.STROKE; paint.strokeWidth = .016f * w; paint.color = Color.argb(90, 16, 208, 255); canvas.drawPath(path, paint)
            paint.strokeWidth = .0055f * w; paint.color = Color.rgb(16, 208, 255); canvas.drawPath(path, paint)
            paint.style = Paint.Style.FILL
        }

        if (handL.live && now - handL.t0 >= totalMs) handL.live = false
        if (handR.live && now - handR.t0 >= totalMs) handR.live = false
        if (handL.live || handR.live) postInvalidateOnAnimation()
    }

    private fun drawHand(
        canvas: Canvas, bmp: android.graphics.Bitmap, dst: RectF, hd: Hand, vRaw: Float, sgn: Float, w: Float, h: Float,
        restX: Float, restY: Float, anchorX: Float, anchorY: Float, lift: Float, pivX: Float, pivY: Float,
        outline: Int, fill: Int, outlineW: Float, fillW: Float
    ) {
        val v = if (hd.live) vRaw else 0f
        val dx = (hd.tx + sgn * .011f * v) * w
        val dy = (hd.ty - lift * v + if (v < 0f) -v / press * .018f else 0f) * h
        val s = if (v >= 0f) 1f + .05f * v else 1f + .03f * (v / press)

        // Forearm that follows the fist, so the hand never floats free of the body.
        val arm = android.graphics.Path().apply { moveTo(anchorX * w, anchorY * h); lineTo(restX * w + dx, restY * h + dy) }
        paint.style = Paint.Style.STROKE; paint.strokeCap = Paint.Cap.ROUND; paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = outlineW * w; paint.color = outline; canvas.drawPath(arm, paint)
        paint.strokeWidth = fillW * w; paint.color = fill; canvas.drawPath(arm, paint)
        paint.style = Paint.Style.FILL; paint.strokeCap = Paint.Cap.BUTT

        canvas.save()
        canvas.translate(dx, dy)
        canvas.rotate(-sgn * 9f * v, pivX * w, pivY * h)
        canvas.scale(s, s, pivX * w, pivY * h)
        canvas.drawBitmap(bmp, null, dst, paint)
        canvas.restore()
    }
}
