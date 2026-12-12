package com.typhai.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.PointF
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.accessibility.AccessibilityNodeInfo
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.hypot

/** "Руки" TYPH: нажатия, свайпы, рисование, ввод текста, снимок экрана. Вызывать из фонового потока. */
class Hands(private val svc: TyphService) {

    // ---------- жесты ----------

    private fun gestureBlocking(path: Path, durMs: Long): Boolean {
        val dur = durMs.coerceIn(1L, 60_000L)
        val latch = CountDownLatch(1)
        var ok = false
        val g = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, dur))
            .build()
        svc.overlay.setGestureMode(true)
        val sent = svc.dispatchGesture(g, object : AccessibilityService.GestureResultCallback() {
            override fun onCompleted(gestureDescription: GestureDescription?) { ok = true; latch.countDown() }
            override fun onCancelled(gestureDescription: GestureDescription?) { ok = false; latch.countDown() }
        }, null)
        if (!sent) { svc.overlay.setGestureMode(false); return false }
        latch.await(dur + 3000, TimeUnit.MILLISECONDS)
        svc.overlay.setGestureMode(false)
        return ok
    }

    fun tap(x: Float, y: Float): Boolean {
        val p = Path().apply { moveTo(x, y) }
        return gestureBlocking(p, 60)
    }

    fun longPress(x: Float, y: Float): Boolean {
        val p = Path().apply { moveTo(x, y) }
        return gestureBlocking(p, 800)
    }

    fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long = 350): Boolean {
        val p = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
        return gestureBlocking(p, ms)
    }

    /** Один штрих кистью по списку точек. */
    fun drawStroke(pts: List<PointF>, smooth: Boolean): Boolean {
        if (pts.isEmpty()) return false
        var len = 0f
        for (i in 1 until pts.size) len += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
        if (pts.size < 2 || len < 3f) return tap(pts[0].x, pts[0].y)
        val path = Path()
        path.moveTo(pts[0].x, pts[0].y)
        if (smooth && pts.size > 2) {
            for (i in 1 until pts.size - 1) {
                val mx = (pts[i].x + pts[i + 1].x) / 2f
                val my = (pts[i].y + pts[i + 1].y) / 2f
                path.quadTo(pts[i].x, pts[i].y, mx, my)
            }
            path.lineTo(pts.last().x, pts.last().y)
        } else {
            for (i in 1 until pts.size) path.lineTo(pts[i].x, pts[i].y)
        }
        val dur = (len / 0.45f).toLong().coerceIn(120L, 5000L)
        return gestureBlocking(path, dur)
    }

    // ---------- системные кнопки и приложения ----------

    fun back() = svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
    fun home() = svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
    fun recents() = svc.performGlobalAction(AccessibilityService.GLOBAL_ACTION_RECENTS)

    fun openApp(name: String): Boolean {
        val pm = svc.packageManager
        val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val want = name.trim().lowercase()
        val match = pm.queryIntentActivities(q, 0).firstOrNull {
            it.loadLabel(pm).toString().lowercase().contains(want)
        } ?: return false
        val intent = pm.getLaunchIntentForPackage(match.activityInfo.packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        svc.startActivity(intent)
        return true
    }

    // ---------- текст ----------

    fun typeText(text: String): Boolean {
        val root = svc.rootInActiveWindow ?: return false
        val target = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) ?: findEditable(root) ?: return false
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return target.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun findEditable(n: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (n.isEditable && n.isVisibleToUser) return n
        for (i in 0 until n.childCount) {
            val c = n.getChild(i) ?: continue
            findEditable(c)?.let { return it }
        }
        return null
    }

    /** Короткий список видимых элементов с центрами (в координатах картинки = экран / scale). */
    fun screenText(scale: Float, maxNodes: Int = 70): String {
        val root = svc.rootInActiveWindow ?: return ""
        val sb = StringBuilder()
        var count = 0
        fun walk(node: AccessibilityNodeInfo) {
            if (count >= maxNodes) return
            val label = (node.text ?: node.contentDescription)?.toString()?.replace('\n', ' ')?.take(60)
            if (node.isVisibleToUser && (!label.isNullOrBlank() || node.isClickable || node.isEditable)) {
                val r = Rect()
                node.getBoundsInScreen(r)
                sb.append("- ").append(label ?: "")
                    .append(" [").append((r.centerX() / scale).toInt()).append(',')
                    .append((r.centerY() / scale).toInt()).append(']')
                if (node.isClickable) sb.append(" кнопка")
                if (node.isEditable) sb.append(" поле ввода")
                sb.append('\n')
                count++
            }
            for (i in 0 until node.childCount) {
                val c = node.getChild(i) ?: continue
                walk(c)
            }
        }
        walk(root)
        return sb.toString()
    }

    // ---------- снимок экрана (Android 11+) ----------

    fun screenshotBlocking(): Bitmap? {
        if (Build.VERSION.SDK_INT < 30) return null
        svc.overlay.hideForShot(true)
        try {
            Thread.sleep(180)
            repeat(2) { attempt ->
                val latch = CountDownLatch(1)
                var result: Bitmap? = null
                svc.takeScreenshot(Display.DEFAULT_DISPLAY, svc.mainExecutor,
                    object : AccessibilityService.TakeScreenshotCallback {
                        override fun onSuccess(r: AccessibilityService.ScreenshotResult) {
                            try {
                                val hb = r.hardwareBuffer
                                val hw = Bitmap.wrapHardwareBuffer(hb, r.colorSpace)
                                result = hw?.copy(Bitmap.Config.ARGB_8888, false)
                                hw?.recycle()
                                hb.close()
                            } catch (_: Exception) { }
                            latch.countDown()
                        }
                        override fun onFailure(errorCode: Int) { latch.countDown() }
                    })
                latch.await(5, TimeUnit.SECONDS)
                if (result != null) return result
                if (attempt == 0) Thread.sleep(1200) // системный лимит: 1 снимок в секунду
            }
            return null
        } finally {
            svc.overlay.hideForShot(false)
        }
    }
}
