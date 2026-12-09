package com.aisolver.floating

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object SolverState {
    @Volatile
    var isRunning: Boolean = false
}

class SolverAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var solveJob: Job? = null

    companion object {
        var instance: SolverAccessibilityService? = null
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    }

    override fun onInterrupt() {
        SolverState.isRunning = false
    }

    fun triggerSolveCurrentScreen() {
        solveJob?.cancel()
        solveJob = scope.launch {
            val prefs = getSharedPreferences("ai_solver_prefs", Context.MODE_PRIVATE)
            val apiKey = prefs.getString("groq_api_key", "") ?: ""
            if (apiKey.isEmpty()) {
                FloatingOverlayService.instance?.updateStatus("API Key kosong.")
                SolverState.isRunning = false
                FloatingOverlayService.instance?.refreshSolverStateUI()
                return@launch
            }

            val collectedLines = LinkedHashSet<String>()
            var scrollStep = 0
            val maxScrolls = 12

            while (SolverState.isRunning && scrollStep < maxScrolls) {
                val rootNode = rootInActiveWindow ?: break
                val beforeCount = collectedLines.size
                extractVisibleTexts(rootNode, collectedLines)

                FloatingOverlayService.instance?.updateStatus(
                    "Membaca semua soal di layar (bagian ${scrollStep + 1})..."
                )

                val scrollable = findScrollableContainer(rootNode)
                if (scrollable != null) {
                    val didScroll = scrollable.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                    delay(700)
                    val afterRoot = rootInActiveWindow
                    if (afterRoot != null) {
                        extractVisibleTexts(afterRoot, collectedLines)
                    }
                    if (!didScroll || collectedLines.size == beforeCount) {
                        break
                    }
                } else {
                    break
                }
                scrollStep++
            }

            if (!SolverState.isRunning) return@launch

            if (collectedLines.isEmpty()) {
                FloatingOverlayService.instance?.updateStatus("Tidak ditemukan teks soal di layar.")
                SolverState.isRunning = false
                FloatingOverlayService.instance?.refreshSolverStateUI()
                return@launch
            }

            FloatingOverlayService.instance?.updateStatus("Menyusun kunci jawaban untuk semua soal...")

            try {
                val combinedText = collectedLines.joinToString("\n")
                val answerKeys = withContext(Dispatchers.IO) {
                    GroqApiClient.generateAllAnswerKeys(apiKey, combinedText)
                }

                if (SolverState.isRunning) {
                    FloatingOverlayService.instance?.showAllAnswerKeys(answerKeys)
                }
            } catch (e: Exception) {
                FloatingOverlayService.instance?.updateStatus("Gagal: ${e.message}")
                SolverState.isRunning = false
                FloatingOverlayService.instance?.refreshSolverStateUI()
            }
        }
    }

    private fun extractVisibleTexts(root: AccessibilityNodeInfo?, outLines: LinkedHashSet<String>) {
        if (root == null) return
        traverseTree(root) { node ->
            val pkg = node.packageName?.toString() ?: ""
            if (pkg == packageName) return@traverseTree

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val label = text.ifEmpty { desc }

            if (label.length >= 2) {
                outLines.add(label)
            }
        }
    }

    private fun findScrollableContainer(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (root == null) return null
        var found: AccessibilityNodeInfo? = null
        traverseTree(root) { node ->
            if (found != null) return@traverseTree
            val pkg = node.packageName?.toString() ?: ""
            if (pkg == packageName) return@traverseTree
            if (node.isScrollable) {
                found = node
            }
        }
        return found
    }

    private fun traverseTree(node: AccessibilityNodeInfo?, visitor: (AccessibilityNodeInfo) -> Unit) {
        if (node == null) return
        visitor(node)
        for (i in 0 until node.childCount) {
            traverseTree(node.getChild(i), visitor)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }
}
