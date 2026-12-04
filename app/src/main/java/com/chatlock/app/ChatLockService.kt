package com.chatlock.app

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ChatLockService : AccessibilityService() {

    companion object {
        val unlocked = mutableSetOf<String>()
        @Volatile var showing = false
        private val WA = setOf("com.whatsapp", "com.whatsapp.w4b")
    }

    private var lastDbg = ""

    /** Screen ke upar wale hisse (header) ke saare text jama karta hai */
    private fun collectTop(n: AccessibilityNodeInfo?, limit: Int, out: MutableList<String>, depth: Int = 0) {
        if (n == null || depth > 30) return
        val r = Rect(); n.getBoundsInScreen(r)
        if (r.top in 0 until limit) {
            n.text?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
            n.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        }
        for (i in 0 until n.childCount) collectTop(n.getChild(i), limit, out, depth + 1)
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent) {
        val pkg = e.packageName?.toString() ?: return
        if (pkg !in WA) {
            if (pkg != packageName) unlocked.clear()
            return
        }
        if (showing) return
        val root = rootInActiveWindow ?: return

        val cands = mutableListOf<String>()
        for (id in listOf("conversation_contact_name", "conversation_contact", "name"))
            root.findAccessibilityNodeInfosByViewId("$pkg:id/$id")
                .forEach { t -> t.text?.toString()?.let { cands.add(it) } }
        val limit = (resources.displayMetrics.heightPixels * 0.17).toInt()
        collectTop(root, limit, cands)

        val dbg = cands.distinct().take(8).joinToString(" | ")
        if (dbg != lastDbg) { lastDbg = dbg; Store.setDebug(this, dbg) }

        val chats = Store.chats(this)
        val match = chats.firstOrNull { saved -> cands.any { Store.matches(saved, it) } }
        if (match == null) { unlocked.clear(); return }
        if (match in unlocked) return
        showing = true
        startActivity(
            Intent(this, LockActivity::class.java)
                .putExtra("chat", match)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        )
    }

    override fun onInterrupt() {}
}
