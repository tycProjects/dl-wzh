package com.faris.island.system

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Mencari elemen layar secara dinamis lewat [AccessibilityNodeInfo], lalu menekan titik tengahnya.
 *
 * Tidak memakai koordinat statis. Setiap tap dihitung ulang dari batas elemen yang sedang tampil,
 * sehingga tetap tepat ketika tata letak berubah (ukuran layar, posisi tombol, atau notch).
 *
 * Eksekusi tap memakai [AccessibilityService.dispatchGesture] (tanpa shell). Jika gagal dan
 * [shellFallback] diberikan, koordinat dikirim sebagai `input tap x y` lewat Shizuku.
 */
class AdaptiveTouchController(
    private val service: AccessibilityService,
    /** Cadangan bila dispatchGesture gagal; isinya perintah shell (mis. ShizukuShell.exec). */
    private val shellFallback: ((String) -> Boolean)? = null
) {

    /** Hasil pencarian: node dan titik tengahnya dalam piksel layar. */
    data class Target(val centerX: Int, val centerY: Int, val bounds: Rect, val label: String)

    /**
     * Cari node pertama yang teks atau content description-nya cocok [query].
     * [exact] = true: harus sama persis (tanpa memperhatikan huruf besar/kecil); false: mengandung.
     * Hanya node yang terlihat (isVisibleToUser) yang dipertimbangkan.
     */
    fun findTarget(query: String, exact: Boolean = false): Target? {
        val root = service.rootInActiveWindow ?: return null
        val node = findNodeRecursive(root, query, exact) ?: return null
        return try {
            toTarget(node, query)
        } finally {
            recycleCompat(node)
        }
    }

    /** Tekan koordinat tertentu. Mencoba dispatchGesture dulu, lalu cadangan shell. */
    suspend fun tapAt(x: Int, y: Int): Boolean {
        if (dispatchTap(x, y)) return true
        return shellFallback?.invoke("input tap $x $y") ?: false
    }

    // ---- internal -----------------------------------------------------------

    /** DFS rekursif: periksa node sekarang, lalu turun ke anak-anaknya. */
    private fun findNodeRecursive(node: AccessibilityNodeInfo, query: String, exact: Boolean): AccessibilityNodeInfo? {
        if (node.isVisibleToUser && matches(node.text, query, exact) ||
            node.isVisibleToUser && matches(node.contentDescription, query, exact)
        ) {
            return AccessibilityNodeInfo.obtain(node)
        }
        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = findNodeRecursive(child, query, exact)
            recycleCompat(child)
            if (found != null) return found
        }
        return null
    }

    private fun matches(value: CharSequence?, query: String, exact: Boolean): Boolean {
        val v = value?.toString()?.trim() ?: return false
        if (v.isEmpty()) return false
        return if (exact) v.equals(query, ignoreCase = true) else v.contains(query, ignoreCase = true)
    }

    private fun toTarget(node: AccessibilityNodeInfo, label: String): Target? {
        val rect = Rect()
        node.getBoundsInScreen(rect)
        if (rect.isEmpty) return null
        return Target(
            centerX = rect.exactCenterX().toInt(),
            centerY = rect.exactCenterY().toInt(),
            bounds = Rect(rect),
            label = label
        )
    }

    /** Satu tap pendek: gestur 50 ms di titik (x, y). */
    private suspend fun dispatchTap(x: Int, y: Int): Boolean = suspendCancellableCoroutine { cont ->
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, TAP_DURATION_MS)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        val accepted = service.dispatchGesture(
            gesture,
            object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    if (cont.isActive) cont.resume(false)
                }
            },
            null
        )
        if (!accepted && cont.isActive) cont.resume(false)
    }

    /** Sejak API 33 recycle() tidak diperlukan (dan tidak dianjurkan). */
    @Suppress("DEPRECATION")
    private fun recycleCompat(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) node.recycle()
    }

    private companion object {
        const val TAP_DURATION_MS = 50L
    }
}
