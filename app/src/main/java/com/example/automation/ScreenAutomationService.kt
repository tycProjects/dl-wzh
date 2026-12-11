package com.example.automation

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.model.DetectedActionType
import com.example.model.NextButtonTarget
import com.example.model.ScreenTargetAction
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.hypot

private const val TAG = "ScreenAutomationService"
private const val MAX_NODES_IN_SUMMARY = 90

data class ActionOutcome(
    val success: Boolean,
    val methodUsed: String,
    val message: String
)

class ScreenAutomationService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnected.value = true
        Log.d(TAG, "ScreenAutomationService connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Window state & hierarchy are inspected on-demand during capture and automation.
    }

    override fun onInterrupt() {
        Log.w(TAG, "ScreenAutomationService interrupted")
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
        }
        _isConnected.value = false
        super.onDestroy()
    }

    fun getActivePackageName(): String? {
        val root = rootInActiveWindow ?: return null
        val pkg = root.packageName?.toString()
        return if (pkg == packageName) null else pkg
    }

    fun captureUiHierarchySummary(screenWidth: Int, screenHeight: Int): String? {
        val root = rootInActiveWindow ?: return null
        if (root.packageName?.toString() == packageName) return null
        if (screenWidth <= 0 || screenHeight <= 0) return null

        val lines = mutableListOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)

        while (queue.isNotEmpty() && lines.size < MAX_NODES_IN_SUMMARY) {
            val node = queue.removeFirst()
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }

            if (!node.isVisibleToUser || node.isPassword) continue

            val label = node.text?.toString()?.trim().orEmpty()
                .ifBlank { node.contentDescription?.toString()?.trim().orEmpty() }
            val interactive = node.isClickable || node.isEditable || node.isCheckable

            if (!interactive && label.isBlank()) continue

            val rect = Rect()
            node.getBoundsInScreen(rect)
            if (rect.width() <= 4 || rect.height() <= 4) continue

            val left = ((rect.left.toFloat() / screenWidth) * 1000f).toInt().coerceIn(0, 1000)
            val top = ((rect.top.toFloat() / screenHeight) * 1000f).toInt().coerceIn(0, 1000)
            val right = ((rect.right.toFloat() / screenWidth) * 1000f).toInt().coerceIn(0, 1000)
            val bottom = ((rect.bottom.toFloat() / screenHeight) * 1000f).toInt().coerceIn(0, 1000)
            val normX = ((rect.centerX().toFloat() / screenWidth) * 1000f).toInt().coerceIn(0, 1000)
            val normY = ((rect.centerY().toFloat() / screenHeight) * 1000f).toInt().coerceIn(0, 1000)
            val shortClass = node.className?.toString()?.substringAfterLast('.') ?: "View"
            val flags = buildList {
                if (node.isClickable) add("click")
                if (node.isEditable) add("edit")
                if (node.isCheckable) add("check")
            }.joinToString(",")

            val safeLabel = label.replace("\n", " ").take(48)
            lines.add("[$shortClass] \"$safeLabel\" center=($normX,$normY) box=[$left..$right,$top..$bottom] [$flags]")
        }

        return if (lines.isEmpty()) null else lines.joinToString("\n")
    }

    suspend fun performTargetAction(
        target: ScreenTargetAction,
        screenWidth: Int,
        screenHeight: Int
    ): ActionOutcome {
        val pixelX = (target.normalizedX / 1000f * screenWidth).coerceIn(1f, (screenWidth - 1).toFloat())
        val pixelY = (target.normalizedY / 1000f * screenHeight).coerceIn(1f, (screenHeight - 1).toFloat())

        return when (target.actionType) {
            DetectedActionType.TAP -> {
                val optionLetter = target.normalizedOptionLetter()
                if (optionLetter != null) {
                    tapMultipleChoiceOption(
                        optionLetter = optionLetter,
                        pixelX = pixelX,
                        pixelY = pixelY,
                        screenWidth = screenWidth,
                        screenHeight = screenHeight
                    )
                } else {
                    tapByNodeOrGesture(
                        targetLabel = target.targetLabel,
                        pixelX = pixelX,
                        pixelY = pixelY,
                        actionName = target.targetLabel.ifBlank { "opsi jawaban" }
                    )
                }
            }

            DetectedActionType.TYPE_TEXT -> {
                val textToType = target.textToType.ifBlank { target.targetLabel }
                if (textToType.isBlank()) {
                    return ActionOutcome(false, "none", "Teks jawaban untuk diketik kosong.")
                }
                typeTextByNodeOrPaste(
                    targetLabel = target.targetLabel,
                    textToType = textToType,
                    pixelX = pixelX,
                    pixelY = pixelY
                )
            }

            DetectedActionType.NONE -> {
                ActionOutcome(false, "none", "Tidak ada aksi yang perlu dijalankan.")
            }
        }
    }

    suspend fun performNextAction(
        nextTarget: NextButtonTarget,
        screenWidth: Int,
        screenHeight: Int
    ): ActionOutcome {
        if (!nextTarget.found || !nextTarget.hasValidCoordinates()) {
            return ActionOutcome(false, "none", "Tombol Lanjut tidak ditemukan di layar.")
        }
        val pixelX = (nextTarget.normalizedX / 1000f * screenWidth).coerceIn(1f, (screenWidth - 1).toFloat())
        val pixelY = (nextTarget.normalizedY / 1000f * screenHeight).coerceIn(1f, (screenHeight - 1).toFloat())

        return tapNextNavigationButton(
            targetLabel = nextTarget.targetLabel,
            pixelX = pixelX,
            pixelY = pixelY,
            screenWidth = screenWidth,
            screenHeight = screenHeight
        )
    }

    private suspend fun tapNextNavigationButton(
        targetLabel: String,
        pixelX: Float,
        pixelY: Float,
        screenWidth: Int,
        screenHeight: Int
    ): ActionOutcome {
        var targetX = pixelX
        var targetY = pixelY
        var fallbackButtonNode: AccessibilityNodeInfo? = null
        val displayLabel = targetLabel.ifBlank { "Tombol Lanjut" }

        val root = rootInActiveWindow
        if (root != null && root.packageName?.toString() != packageName) {
            val allNodes = collectAllNodes(root).filter { it.isVisibleToUser && !it.isPassword }
            val rect = Rect()
            val maxBtnWidth = (screenWidth * 0.48f).toInt()
            val maxBtnHeight = (screenHeight * 0.16f).toInt()

            // Prefer the smallest clickable node right at (pixelX, pixelY) so a symbol like ">"
            // never jumps across the screen to an unrelated browser toolbar arrow.
            val directHit = allNodes
                .filter { it.isClickable }
                .mapNotNull { node ->
                    node.getBoundsInScreen(rect)
                    if (rect.width() !in 12..maxBtnWidth || rect.height() !in 12..maxBtnHeight) {
                        return@mapNotNull null
                    }
                    if (!rect.contains(pixelX.toInt(), pixelY.toInt())) {
                        return@mapNotNull null
                    }
                    val area = rect.width().toLong() * rect.height().toLong()
                    Triple(node, Rect(rect), area)
                }
                .minByOrNull { it.third }

            if (directHit != null) {
                fallbackButtonNode = directHit.first
                targetX = directHit.second.centerX().toFloat().coerceIn(1f, (screenWidth - 1).toFloat())
                targetY = directHit.second.centerY().toFloat().coerceIn(1f, (screenHeight - 1).toFloat())
            } else {
                // Allow slight drift only within immediate neighborhood of the visual button
                val maxDx = screenWidth * 0.14f
                val maxDy = screenHeight * 0.08f
                val nearbyNode = allNodes
                    .filter { it.isClickable }
                    .mapNotNull { node ->
                        node.getBoundsInScreen(rect)
                        if (rect.width() !in 12..maxBtnWidth || rect.height() !in 12..maxBtnHeight) {
                            return@mapNotNull null
                        }
                        if (kotlin.math.abs(rect.centerX() - pixelX) > maxDx ||
                            kotlin.math.abs(rect.centerY() - pixelY) > maxDy
                        ) {
                            return@mapNotNull null
                        }
                        val dist = hypot((rect.centerX() - pixelX).toDouble(), (rect.centerY() - pixelY).toDouble())
                        Triple(node, Rect(rect), dist)
                    }
                    .minByOrNull { it.third }

                if (nearbyNode != null) {
                    fallbackButtonNode = nearbyNode.first
                    targetX = nearbyNode.second.centerX().toFloat().coerceIn(1f, (screenWidth - 1).toFloat())
                    targetY = nearbyNode.second.centerY().toFloat().coerceIn(1f, (screenHeight - 1).toFloat())
                }
            }
        }

        val gestureSuccess = dispatchTapGesture(targetX, targetY)
        if (gestureSuccess) {
            return ActionOutcome(
                success = true,
                methodUsed = "NextButtonGesture",
                message = "Menekan '$displayLabel' pada (${targetX.toInt()}, ${targetY.toInt()})"
            )
        }

        if (fallbackButtonNode != null && fallbackButtonNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return ActionOutcome(
                success = true,
                methodUsed = "NextButtonNode",
                message = "Menekan '$displayLabel' via AccessibilityNode"
            )
        }

        return ActionOutcome(
            success = false,
            methodUsed = "NextButtonGesture",
            message = "Gagal menekan tombol '$displayLabel' pada (${targetX.toInt()}, ${targetY.toInt()})."
        )
    }

    private suspend fun tapMultipleChoiceOption(
        optionLetter: String,
        pixelX: Float,
        pixelY: Float,
        screenWidth: Int,
        screenHeight: Int
    ): ActionOutcome {
        val root = rootInActiveWindow
        var targetX = pixelX
        var targetY = pixelY
        var fallbackCompactNode: AccessibilityNodeInfo? = null
        var resolutionNote = "koordinat tombol $optionLetter"

        if (root != null && root.packageName?.toString() != packageName) {
            val allNodes = collectAllNodes(root).filter { it.isVisibleToUser && !it.isPassword }
            val rect = Rect()

            // 1. Prioritize an exact compact A/B/C/D/E letter badge node (never the wide answer text node)
            val exactBadgeMatch = allNodes
                .mapNotNull { node ->
                    val text = node.text?.toString()
                    val desc = node.contentDescription?.toString()
                    if (!matchesExactOptionBadgeText(text, optionLetter) &&
                        !matchesExactOptionBadgeText(desc, optionLetter)
                    ) {
                        return@mapNotNull null
                    }
                    node.getBoundsInScreen(rect)
                    if (rect.width() <= 4 || rect.height() <= 4 || rect.width() > screenWidth * 0.38f) {
                        return@mapNotNull null
                    }
                    val dist = hypot((rect.centerX() - pixelX).toDouble(), (rect.centerY() - pixelY).toDouble())
                    Triple(node, Rect(rect), dist)
                }
                .minByOrNull { it.third }

            if (exactBadgeMatch != null) {
                val (badgeNode, badgeRect, _) = exactBadgeMatch
                targetX = badgeRect.centerX().toFloat().coerceIn(1f, (screenWidth - 1).toFloat())
                targetY = badgeRect.centerY().toFloat().coerceIn(1f, (screenHeight - 1).toFloat())
                fallbackCompactNode = findCompactClickableSelfOrParent(badgeNode, maxWidthPx = (screenWidth * 0.38f).toInt())
                resolutionNote = "tombol huruf $optionLetter"
            } else {
                // 2. Look for a compact checkable / RadioButton / CheckBox aligned at the same Y row near pixelX
                val maxVerticalDelta = screenHeight * 0.08f
                val radioMatch = allNodes
                    .filter { node ->
                        val cls = node.className?.toString().orEmpty()
                        node.isCheckable || cls.endsWith("RadioButton") || cls.endsWith("CheckBox")
                    }
                    .mapNotNull { node ->
                        node.getBoundsInScreen(rect)
                        if (rect.width() <= 4 || rect.height() <= 4 || rect.width() > screenWidth * 0.28f) {
                            return@mapNotNull null
                        }
                        if (kotlin.math.abs(rect.centerY() - pixelY) > maxVerticalDelta) {
                            return@mapNotNull null
                        }
                        val dist = hypot((rect.centerX() - pixelX).toDouble(), (rect.centerY() - pixelY).toDouble())
                        Triple(node, Rect(rect), dist)
                    }
                    .minByOrNull { it.third }

                if (radioMatch != null) {
                    val (radioNode, radioRect, _) = radioMatch
                    targetX = radioRect.centerX().toFloat().coerceIn(1f, (screenWidth - 1).toFloat())
                    targetY = radioRect.centerY().toFloat().coerceIn(1f, (screenHeight - 1).toFloat())
                    fallbackCompactNode = if (radioNode.isClickable) radioNode else null
                    resolutionNote = "radio opsi $optionLetter"
                } else {
                    // 3. If the screen exposes a combined wide row like "B. Jawaban...", keep the tap strictly
                    // on the left option-indicator badge zone (never the text center).
                    val combinedRow = allNodes
                        .mapNotNull { node ->
                            val text = node.text?.toString()
                            val desc = node.contentDescription?.toString()
                            if (!startsWithOptionPrefix(text, optionLetter) &&
                                !startsWithOptionPrefix(desc, optionLetter)
                            ) {
                                return@mapNotNull null
                            }
                            node.getBoundsInScreen(rect)
                            if (rect.width() <= 4 || rect.height() <= 4) return@mapNotNull null
                            val verticalDist = kotlin.math.abs(rect.centerY() - pixelY)
                            Triple(node, Rect(rect), verticalDist)
                        }
                        .minByOrNull { it.third }

                    if (combinedRow != null && combinedRow.third <= screenHeight * 0.12f) {
                        val rowRect = combinedRow.second
                        targetY = rowRect.centerY().toFloat().coerceIn(1f, (screenHeight - 1).toFloat())
                        // If AI's X drifted into the answer text body, snap back to the far-left A-E circle column
                        if (pixelX > rowRect.left + rowRect.width() * 0.16f || pixelX < rowRect.left) {
                            val indicatorOffset = (rowRect.height() * 0.42f)
                                .coerceIn(22f, minOf(rowRect.width() * 0.10f, 56f))
                            targetX = (rowRect.left + indicatorOffset).coerceIn(1f, (screenWidth - 1).toFloat())
                        }
                        resolutionNote = "indikator kiri pilihan $optionLetter"
                    }
                }
            }
        }

        // Dispatch a real touch gesture right at the A/B/C/D/E button pixel (works across Native, Compose, WebView, Flutter)
        val gestureSuccess = dispatchTapGesture(targetX, targetY)
        if (gestureSuccess) {
            return ActionOutcome(
                success = true,
                methodUsed = "OptionBadgeGesture",
                message = "Mengetuk $resolutionNote pada (${targetX.toInt()}, ${targetY.toInt()})"
            )
        }

        if (fallbackCompactNode != null && fallbackCompactNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return ActionOutcome(
                success = true,
                methodUsed = "OptionBadgeNode",
                message = "Memilih $resolutionNote via AccessibilityNode"
            )
        }

        return ActionOutcome(
            success = false,
            methodUsed = "OptionBadgeGesture",
            message = "Gagal mengetuk pilihan $optionLetter pada (${targetX.toInt()}, ${targetY.toInt()})."
        )
    }

    private suspend fun tapByNodeOrGesture(
        targetLabel: String,
        pixelX: Float,
        pixelY: Float,
        actionName: String
    ): ActionOutcome {
        val root = rootInActiveWindow
        if (root != null && root.packageName?.toString() != packageName) {
            val matchedNode = findBestClickableNode(root, targetLabel, pixelX, pixelY)
            if (matchedNode != null) {
                val clicked = matchedNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (clicked) {
                    return ActionOutcome(
                        success = true,
                        methodUsed = "AccessibilityNode",
                        message = "Mengetuk '$actionName' via AccessibilityNode"
                    )
                }
            }
        }

        // Fallback to visual screen coordinates via AccessibilityService.dispatchGesture
        val gestureSuccess = dispatchTapGesture(pixelX, pixelY)
        return if (gestureSuccess) {
            ActionOutcome(
                success = true,
                methodUsed = "VisualCoordinateGesture",
                message = "Mengetuk '$actionName' pada koordinat visual (${pixelX.toInt()}, ${pixelY.toInt()})"
            )
        } else {
            ActionOutcome(
                success = false,
                methodUsed = "VisualCoordinateGesture",
                message = "Gagal mengetuk '$actionName' di layar."
            )
        }
    }

    private suspend fun typeTextByNodeOrPaste(
        targetLabel: String,
        textToType: String,
        pixelX: Float,
        pixelY: Float
    ): ActionOutcome {
        val root = rootInActiveWindow
        if (root != null && root.packageName?.toString() != packageName) {
            val editableNode = findBestEditableNode(root, targetLabel, pixelX, pixelY)
            if (editableNode != null) {
                editableNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
                val args = Bundle().apply {
                    putCharSequence(
                        AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                        textToType
                    )
                }
                if (editableNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                    return ActionOutcome(
                        success = true,
                        methodUsed = "AccessibilitySetText",
                        message = "Mengisi jawaban '$textToType' via AccessibilityNode"
                    )
                }
            }
        }

        // Fallback: tap the visual input box, wait briefly for focus, then paste via clipboard
        val tapped = dispatchTapGesture(pixelX, pixelY)
        if (!tapped) {
            return ActionOutcome(
                success = false,
                methodUsed = "VisualTapAndPaste",
                message = "Gagal mengetuk kolom input jawaban."
            )
        }
        delay(220L)

        val focusedRoot = rootInActiveWindow
        val focusedInput = focusedRoot?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            ?: focusedRoot?.let { findBestEditableNode(it, targetLabel, pixelX, pixelY) }

        if (focusedInput != null) {
            val args = Bundle().apply {
                putCharSequence(
                    AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,
                    textToType
                )
            }
            if (focusedInput.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) {
                return ActionOutcome(
                    success = true,
                    methodUsed = "FocusSetText",
                    message = "Mengisi jawaban '$textToType'"
                )
            }
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("LayarAI Input", textToType))
            if (focusedInput.performAction(AccessibilityNodeInfo.ACTION_PASTE)) {
                return ActionOutcome(
                    success = true,
                    methodUsed = "ClipboardPaste",
                    message = "Menempelkan jawaban '$textToType'"
                )
            }
        }

        return ActionOutcome(
            success = false,
            methodUsed = "VisualTapAndPaste",
            message = "Kolom input tidak menerima pengisian teks otomatis."
        )
    }

    private fun findBestClickableNode(
        root: AccessibilityNodeInfo,
        targetLabel: String,
        pixelX: Float,
        pixelY: Float
    ): AccessibilityNodeInfo? {
        val candidates = collectAllNodes(root)
        val normalizedTarget = targetLabel.trim().lowercase()

        // 1. Exact or strong text/contentDescription match on a clickable node (or clickable parent)
        if (normalizedTarget.isNotEmpty()) {
            val textMatched = candidates
                .filter { !it.isPassword }
                .mapNotNull { node ->
                    val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
                    val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
                    val isMatch = text == normalizedTarget ||
                        desc == normalizedTarget ||
                        (normalizedTarget.length >= 2 && (text.contains(normalizedTarget) || desc.contains(normalizedTarget)))
                    if (!isMatch) return@mapNotNull null

                    val clickable = findClickableSelfOrParent(node) ?: return@mapNotNull null
                    val rect = Rect().also { clickable.getBoundsInScreen(it) }
                    val distance = hypot(
                        (rect.centerX() - pixelX).toDouble(),
                        (rect.centerY() - pixelY).toDouble()
                    )
                    clickable to distance
                }
                .minByOrNull { it.second }
                ?.first

            if (textMatched != null) return textMatched
        }

        // 2. Geometric bounds hit test preferring the smallest clickable node containing the coordinate
        val rect = Rect()
        return candidates
            .filter { it.isClickable && it.isVisibleToUser && !it.isPassword }
            .filter { node ->
                node.getBoundsInScreen(rect)
                rect.contains(pixelX.toInt(), pixelY.toInt())
            }
            .minByOrNull { node ->
                node.getBoundsInScreen(rect)
                rect.width().toLong() * rect.height().toLong()
            }
    }

    private fun findBestEditableNode(
        root: AccessibilityNodeInfo,
        targetLabel: String,
        pixelX: Float,
        pixelY: Float
    ): AccessibilityNodeInfo? {
        val editableNodes = collectAllNodes(root)
            .filter { it.isEditable && it.isVisibleToUser && !it.isPassword }

        if (editableNodes.isEmpty()) return null

        val rect = Rect()
        val containsPoint = editableNodes.firstOrNull { node ->
            node.getBoundsInScreen(rect)
            rect.contains(pixelX.toInt(), pixelY.toInt())
        }
        if (containsPoint != null) return containsPoint

        val normalizedTarget = targetLabel.trim().lowercase()
        if (normalizedTarget.isNotEmpty()) {
            val labelMatched = editableNodes.firstOrNull { node ->
                val hint = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    node.hintText?.toString()?.lowercase().orEmpty()
                } else {
                    ""
                }
                val text = node.text?.toString()?.lowercase().orEmpty()
                hint.contains(normalizedTarget) || text.contains(normalizedTarget)
            }
            if (labelMatched != null) return labelMatched
        }

        return editableNodes.minByOrNull { node ->
            node.getBoundsInScreen(rect)
            hypot((rect.centerX() - pixelX).toDouble(), (rect.centerY() - pixelY).toDouble())
        }
    }

    private fun findClickableSelfOrParent(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        while (current != null && depth < 5) {
            if (current.isClickable && current.isVisibleToUser) {
                return current
            }
            current = current.parent
            depth++
        }
        return null
    }

    private fun findCompactClickableSelfOrParent(
        node: AccessibilityNodeInfo,
        maxWidthPx: Int
    ): AccessibilityNodeInfo? {
        var current: AccessibilityNodeInfo? = node
        var depth = 0
        val rect = Rect()
        while (current != null && depth < 3) {
            if ((current.isClickable || current.isCheckable) && current.isVisibleToUser) {
                current.getBoundsInScreen(rect)
                if (rect.width() in 5..maxWidthPx) {
                    return current
                }
            }
            current = current.parent
            depth++
        }
        return null
    }

    private fun collectAllNodes(root: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
        val result = mutableListOf<AccessibilityNodeInfo>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty() && result.size < 250) {
            val current = queue.removeFirst()
            result.add(current)
            for (i in 0 until current.childCount) {
                current.getChild(i)?.let { queue.add(it) }
            }
        }
        return result
    }

    private suspend fun dispatchTapGesture(pixelX: Float, pixelY: Float): Boolean {
        val path = Path().apply { moveTo(pixelX, pixelY) }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 65L)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        val deferred = CompletableDeferred<Boolean>()
        val dispatched = dispatchGesture(
            gesture,
            object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    deferred.complete(true)
                }

                override fun onCancelled(gestureDescription: GestureDescription?) {
                    deferred.complete(false)
                }
            },
            null
        )

        if (!dispatched) return false
        return withTimeoutOrNull(1_500L) { deferred.await() } ?: false
    }

    companion object {
        @Volatile
        var instance: ScreenAutomationService? = null
            private set

        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        internal fun matchesExactOptionBadgeText(raw: String?, letter: String): Boolean {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isEmpty()) return false
            val upperLetter = letter.trim().uppercase()
            val regex = Regex(
                pattern = "^(?:pilihan|opsi|option)?\\s*[\\(\\[]?${Regex.escape(upperLetter)}[\\)\\].:\\s]*\$",
                option = RegexOption.IGNORE_CASE
            )
            return regex.matches(cleaned)
        }

        internal fun startsWithOptionPrefix(raw: String?, letter: String): Boolean {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isEmpty()) return false
            val upperLetter = letter.trim().uppercase()
            val regex = Regex(
                pattern = "^[\\(\\[]?${Regex.escape(upperLetter)}(?:[\\)\\].:]\\s*|\\s+).+",
                option = RegexOption.IGNORE_CASE
            )
            return regex.matches(cleaned)
        }
    }
}
