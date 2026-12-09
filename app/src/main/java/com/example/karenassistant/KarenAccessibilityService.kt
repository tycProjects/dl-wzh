package com.example.karenassistant

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class KarenAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile var instance: KarenAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }

    fun bacaTeksLayar(): String {
        val root = rootInActiveWindow ?: return "Aku tidak bisa membaca layar saat ini."
        val hasil = mutableListOf<String>()
        kumpulkanTeks(root, hasil)
        return if (hasil.isEmpty()) "Tidak ada teks yang terbaca di layar ini."
        else hasil.distinct().take(15).joinToString(". ")
    }

    private fun kumpulkanTeks(node: AccessibilityNodeInfo?, out: MutableList<String>) {
        if (node == null) return
        val teks = node.text?.toString()?.trim()
        val deskripsi = node.contentDescription?.toString()?.trim()
        if (!teks.isNullOrEmpty()) out.add(teks)
        else if (!deskripsi.isNullOrEmpty()) out.add(deskripsi)
        for (i in 0 until node.childCount) kumpulkanTeks(node.getChild(i), out)
    }

    fun scrollLayar(keBawah: Boolean = true) {
        val metrics = resources.displayMetrics
        val x = metrics.widthPixels / 2f
        val startY = if (keBawah) metrics.heightPixels * 0.78f else metrics.heightPixels * 0.25f
        val endY = if (keBawah) metrics.heightPixels * 0.25f else metrics.heightPixels * 0.78f
        val path = Path().apply { moveTo(x, startY); lineTo(x, endY) }
        val gesture = GestureDescription.Builder()
            .addStroke(GestureDescription.StrokeDescription(path, 0, 350))
            .build()
        dispatchGesture(gesture, null, null)
    }
}
