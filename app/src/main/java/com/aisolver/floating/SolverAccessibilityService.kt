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

object SolverState {
    @Volatile
    var isRunning: Boolean = false
}

class SolverAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var solveJob: Job? = null

    companion object {
        var instance: SolverAccessibilityService? = null
        private val FORBIDDEN_SUBMIT_KEYWORDS = listOf(
            "kumpulkan", "kirim", "submit", "selesai", "finish", "turn in", "hand in"
        )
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
                return@launch
            }

            var pageCount = 0
            while (SolverState.isRunning && pageCount < 50) {
                pageCount++
                val rootNode = rootInActiveWindow ?: break
                val questionBlocks = extractQuestionBlocks(rootNode)

                if (questionBlocks.isEmpty()) {
                    FloatingOverlayService.instance?.updateStatus("Tidak ditemukan soal di layar ini.")
                    break
                }

                for ((index, block) in questionBlocks.withIndex()) {
                    if (!SolverState.isRunning) break

                    FloatingOverlayService.instance?.updateStatus("Mengerjakan soal #${index + 1}...")
                    try {
                        val chosenIdx = kotlinx.coroutines.withContext(Dispatchers.IO) {
                            GroqApiClient.solveMultipleChoice(
                                apiKey,
                                block.questionText,
                                block.options.map { it.label }
                            )
                        }

                        if (!SolverState.isRunning) break

                        val targetNode = block.options.getOrNull(chosenIdx)?.node
                        if (targetNode != null && !isForbiddenSubmitNode(targetNode)) {
                            performSafeClick(targetNode)
                            FloatingOverlayService.instance?.updateStatus("Soal #${index + 1} terjawab -> ${block.options[chosenIdx].label}")
                        }
                        delay(650)
                    } catch (e: Exception) {
                        FloatingOverlayService.instance?.updateStatus("Gagal: ${e.message}")
                        SolverState.isRunning = false
                        break
                    }
                }

                val nextBtn = findNextPageButton(rootInActiveWindow)
                if (SolverState.isRunning && nextBtn != null) {
                    FloatingOverlayService.instance?.updateStatus("Pindah ke halaman soal berikutnya...")
                    performSafeClick(nextBtn)
                    delay(1500)
                } else {
                    break
                }
            }

            if (SolverState.isRunning) {
                FloatingOverlayService.instance?.onSolverCompletedAllQuestions()
            }
        }
    }

    data class OptionNode(val label: String, val node: AccessibilityNodeInfo)
    data class QuestionBlock(val questionText: String, val options: List<OptionNode>)

    private fun extractQuestionBlocks(root: AccessibilityNodeInfo): List<QuestionBlock> {
        val allTexts = mutableListOf<String>()
        val clickableOptions = mutableListOf<OptionNode>()

        traverseTree(root) { node ->
            val pkg = node.packageName?.toString() ?: ""
            if (pkg == packageName) return@traverseTree

            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            val label = text.ifEmpty { desc }

            if (label.isNotEmpty() && !isForbiddenSubmitText(label)) {
                val isOptionWidget = node.isCheckable ||
                        node.className?.toString()?.contains("RadioButton", ignoreCase = true) == true ||
                        node.className?.toString()?.contains("CheckBox", ignoreCase = true) == true

                if (isOptionWidget) {
                    clickableOptions.add(OptionNode(label, node))
                } else {
                    allTexts.add(label)
                }
            }
        }

        if (clickableOptions.isEmpty()) return emptyList()

        val results = mutableListOf<QuestionBlock>()
        val combinedQuestionContext = allTexts.take(15).joinToString(" | ")
        val chunkSize = if (clickableOptions.size % 5 == 0) 5 else 4
        val chunks = clickableOptions.chunked(chunkSize)

        chunks.forEachIndexed { idx, opts ->
            val qPrompt = "Konteks Layar Soal Bagian ${idx + 1}: $combinedQuestionContext"
            results.add(QuestionBlock(qPrompt, opts))
        }
        return results
    }

    private fun traverseTree(node: AccessibilityNodeInfo?, visitor: (AccessibilityNodeInfo) -> Unit) {
        if (node == null) return
        visitor(node)
        for (i in 0 until node.childCount) {
            traverseTree(node.getChild(i), visitor)
        }
    }

    private fun isForbiddenSubmitText(text: String): Boolean {
        val lower = text.lowercase()
        return FORBIDDEN_SUBMIT_KEYWORDS.any { lower.contains(it) }
    }

    private fun isForbiddenSubmitNode(node: AccessibilityNodeInfo): Boolean {
        val t = (node.text?.toString() ?: "") + " " + (node.contentDescription?.toString() ?: "")
        return isForbiddenSubmitText(t)
    }

    private fun findNextPageButton(root: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (root == null) return null
        var found: AccessibilityNodeInfo? = null
        traverseTree(root) { node ->
            if (found != null) return@traverseTree
            val label = (node.text?.toString() ?: node.contentDescription?.toString() ?: "").lowercase()
            if ((label == "berikutnya" || label == "next" || label == "lanjut") && !isForbiddenSubmitText(label)) {
                found = node
            }
        }
        return found
    }

    private fun performSafeClick(node: AccessibilityNodeInfo) {
        if (isForbiddenSubmitNode(node)) return
        if (node.isClickable) {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        } else {
            var parent = node.parent
            while (parent != null) {
                if (parent.isClickable && !isForbiddenSubmitNode(parent)) {
                    parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                    break
                }
                parent = parent.parent
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        instance = null
    }
}
