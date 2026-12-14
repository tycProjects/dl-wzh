package com.faris.island.service

import android.annotation.SuppressLint
import android.app.Dialog
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewTreeObserver
import android.view.Window
import android.view.WindowManager
import com.faris.island.R
import com.faris.island.core.MusicCardBackdropGeometry
import com.faris.island.core.backdropHorizontalInset
import com.faris.island.core.musicBlurRadiusDp
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Blur latar belakang gaya baru: sub-window kosong di belakang kartu musik yang memakai
 * blur sistem (`setBackgroundBlurRadius`). Blur dikerjakan compositor di GPU, bukan di app.
 *
 * Sub-window dilekatkan ke token window overlay, lalu posisinya diselaraskan terus lewat
 * pre-draw listener. Blur baru aktif setelah posisi frame benar-benar cocok dengan kartu.
 * Di bawah Android 12 atau saat blur silang window dimatikan, kelas ini tidak melakukan apa pun.
 */
@SuppressLint("RtlHardcoded")
internal class MusicCardBackdrop(private val context: Context, private val parent: View) : AutoCloseable {
    private val manager = context.getSystemService(WindowManager::class.java)
    private var dialog: Dialog? = null
    private val background = GradientDrawable().apply { setColor(Color.argb(1, 255, 255, 255)) }
    private val bounds = Rect()
    private var corner = 0f
    private var topCorner = 0f
    private var blurStrength = 0
    private var wanted = false
    private var failed = false
    private var closed = false
    private var appliedBlurRadius = -1
    private var positionBiasX = 0
    private var positionBiasY = 0
    private var corrections = 0

    private fun requestedBlurRadius(): Int =
        (musicBlurRadiusDp(blurStrength) * context.resources.displayMetrics.density).toInt()

    private fun setBlurRadius(window: Window, radius: Int) {
        if (Build.VERSION.SDK_INT >= 31 && appliedBlurRadius != radius) {
            window.setBackgroundBlurRadius(radius)
            appliedBlurRadius = radius
        }
    }

    // WindowManager can apply a different origin to an accessibility sub-window. Blur stays off
    // until the real frame matches the card's measured bounds; otherwise the blur would shift.
    private val align = ViewTreeObserver.OnPreDrawListener {
        val w = dialog?.window
        if (w != null && wanted && !closed && Build.VERSION.SDK_INT >= 31) {
            val screen = IntArray(2)
            val local = IntArray(2)
            val actual = IntArray(2)
            parent.getLocationOnScreen(screen)
            parent.getLocationInWindow(local)
            w.decorView.getLocationOnScreen(actual)
            positionBiasX = actual[0] - (screen[0] - local[0]) - w.attributes.x
            positionBiasY = actual[1] - (screen[1] - local[1]) - w.attributes.y
            val dx = screen[0] - local[0] + bounds.left - actual[0]
            val dy = screen[1] - local[1] + bounds.top - actual[1]
            val sized = w.decorView.width == bounds.width() && w.decorView.height == bounds.height()
            if (dx == 0 && dy == 0 && sized) {
                setBlurRadius(w, requestedBlurRadius())
            } else {
                setBlurRadius(w, 0)
                if (corrections++ < 2) w.attributes = w.attributes.apply {
                    x += dx
                    y += dy
                    width = bounds.width()
                    height = bounds.height()
                }
            }
        }
        true
    }

    private val attach = object : View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) = render()
        override fun onViewDetachedFromWindow(v: View) {
            runCatching { dialog?.dismiss() }
            dialog = null
        }
    }

    init {
        // Support is read in update(), after this class is fully initialized.
        parent.addOnAttachStateChangeListener(attach)
    }

    // Cached: reading the system flag is an IPC call, so it is refreshed only when a window is created.
    private var crossBlurOn = false

    private fun refreshSupport() {
        crossBlurOn = Build.VERSION.SDK_INT >= 31 && !failed &&
            runCatching { manager.isCrossWindowBlurEnabled }.getOrDefault(false)
    }

    /** Dismisses the window so its surface and GPU buffers are released while the card is closed. */
    private fun dismissWindow() {
        wanted = false
        runCatching { dialog?.dismiss() }
        dialog = null
        appliedBlurRadius = -1
    }

    /** Applies the latest card geometry. Null, empty or zero-strength geometry hides the blur. */
    fun update(g: MusicCardBackdropGeometry?) {
        if (closed) return
        // Re-check platform support only when no window exists, so a system toggle takes effect on next open.
        if (dialog == null && g != null) refreshSupport()
        if (g == null || g.blurStrength <= 0 || g.isEmpty || !crossBlurOn) {
            dismissWindow()
            return
        }
        val left = floor(g.left).toInt()
        val top = floor(g.top).toInt()
        val right = ceil(g.right).toInt()
        val bottom = ceil(g.bottom).toInt()
        val target = Rect(left, top, right, bottom)
        val horizontalInset = backdropHorizontalInset(target.width(), target.height(), g.cornerPx, g.topCornerPx)
        target.inset(horizontalInset, 0)
        val clippedBottom = if (horizontalInset > 0) 0f else g.cornerPx.coerceAtLeast(0f)
        val clippedTop = if (horizontalInset > 0) 0f else g.topCornerPx.coerceAtLeast(0f)
        val strength = g.blurStrength.coerceIn(0, 100)
        if (bounds == target && corner == clippedBottom && topCorner == clippedTop && wanted && blurStrength == strength) return
        bounds.set(target)
        corner = clippedBottom
        topCorner = clippedTop
        wanted = true
        blurStrength = strength
        render()
    }

    private fun render() {
        if (closed) return
        if (!wanted || blurStrength == 0 || bounds.isEmpty || !crossBlurOn || !parent.isAttachedToWindow) {
            dismissWindow()
            return
        }
        runCatching {
            val d = dialog ?: Dialog(context, R.style.MusicCardBackdrop).also {
                appliedBlurRadius = -1
                val w = checkNotNull(it.window)
                w.setType(WindowManager.LayoutParams.TYPE_APPLICATION_MEDIA)
                w.setBackgroundDrawable(background)
                w.setDecorFitsSystemWindows(false)
                w.decorView.setPadding(0, 0, 0, 0)
                w.attributes = w.attributes.apply {
                    gravity = Gravity.TOP or Gravity.LEFT
                    format = PixelFormat.TRANSLUCENT
                    title = "AetherMusicBackdrop"
                    setFitInsetsTypes(0)
                    layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                }
                w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                w.addFlags(
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                        WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED
                )
                it.setContentView(View(context).apply {
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                })
                w.decorView.viewTreeObserver.addOnPreDrawListener(align)
                dialog = it
            }
            val w = checkNotNull(d.window)
            // Native blur accepts only one round-rect radius. The larger corner keeps the blur
            // inside the card silhouette.
            val radius = maxOf(topCorner, corner)
            if (background.cornerRadius != radius) background.cornerRadius = radius
            corrections = 0
            val attributes = w.attributes
            val targetX = bounds.left - positionBiasX
            val targetY = bounds.top - positionBiasY
            if (attributes.token != parent.windowToken || attributes.width != bounds.width() ||
                attributes.height != bounds.height() || attributes.x != targetX || attributes.y != targetY
            ) {
                w.attributes = attributes.apply {
                    token = parent.windowToken
                    width = bounds.width()
                    height = bounds.height()
                    x = targetX
                    y = targetY
                }
            }
            setBlurRadius(w, requestedBlurRadius())
            if (!d.isShowing) d.show()
        }.onFailure {
            failed = true
            crossBlurOn = false
            runCatching { dialog?.dismiss() }
            dialog = null
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        parent.removeOnAttachStateChangeListener(attach)
        runCatching { dialog?.dismiss() }
        dialog = null
    }
}
