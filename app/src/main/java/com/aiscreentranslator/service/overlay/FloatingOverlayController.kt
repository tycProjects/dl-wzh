package com.aiscreentranslator.service.overlay

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.aiscreentranslator.domain.model.AppSettings
import com.aiscreentranslator.domain.model.CaptureMode
import com.aiscreentranslator.domain.model.LiveSubtitleItem
import com.aiscreentranslator.domain.model.TranslationError
import com.aiscreentranslator.domain.model.TranslationResult
import kotlin.math.abs

/**
 * Manages all native Android WindowManager overlays:
 * 1. Draggable Floating Action Button + Expandable Quick Toolbar (Instant / Area / Live / Clear Context / Stop)
 * 2. Area Selection Overlay (drag-to-crop)
 * 3. Instant Translation Result Floating Card (Original, Thai, Alternatives, Copy, Re-translate, Clear Context, Close)
 * 4. Continuous Live Subtitle Overlay (draggable, translucent, Pause/Resume, Clear Context, Stop)
 * 5. Protected Screen (FLAG_SECURE) Notice Banner
 */
class FloatingOverlayController(
    private val context: Context,
    private val callbacks: Callbacks
) {
    interface Callbacks {
        fun onInstantTranslateClicked()
        fun onAreaSelected(rect: Rect)
        fun onToggleLiveModeClicked()
        fun onToggleLivePauseClicked()
        fun onRetranslateClicked(originalText: String)
        fun onClearContextClicked()
        fun onStopServiceClicked()
    }

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val mainHandler = Handler(Looper.getMainLooper())
    private val density = context.resources.displayMetrics.density

    private var floatingRoot: View? = null
    private var floatingParams: WindowManager.LayoutParams? = null
    private var quickMenuContainer: LinearLayout? = null
    private var bubbleView: TextView? = null
    private var isMenuExpanded = false

    private var areaSelectionView: AreaSelectionOverlayView? = null
    private var resultCardView: View? = null
    private var liveOverlayView: View? = null
    private var liveOverlayParams: WindowManager.LayoutParams? = null
    private var liveContentContainer: LinearLayout? = null
    private var liveStatusBadge: TextView? = null
    private var livePauseButton: TextView? = null
    private var protectedBannerView: View? = null

    private var currentSettings: AppSettings = AppSettings()
    private var currentMode: CaptureMode = CaptureMode.INSTANT
    private var isBusyState: Boolean = false
    private var isLivePaused: Boolean = false

    fun updateSettings(settings: AppSettings) {
        currentSettings = settings
        mainHandler.post {
            applyFloatingBubbleAppearance()
            applyLiveOverlayOpacity()
        }
    }

    fun updateMode(mode: CaptureMode) {
        currentMode = mode
        mainHandler.post {
            updateBubbleVisualState()
            if (mode == CaptureMode.LIVE) {
                showLiveSubtitleOverlay()
            } else {
                hideLiveSubtitleOverlay()
            }
        }
    }

    fun setBusy(busy: Boolean) {
        isBusyState = busy
        mainHandler.post { updateBubbleVisualState() }
    }

    fun setLivePaused(paused: Boolean) {
        isLivePaused = paused
        mainHandler.post {
            livePauseButton?.text = if (paused) "▶ เล่นต่อ" else "⏸ พักชั่วคราว"
            liveStatusBadge?.text = if (paused) "LIVE • พักอยู่" else buildLiveStatusTitle()
        }
    }

    /**
     * Temporarily hides overlays during instant frame capture so the overlay itself is not read by OCR.
     */
    fun setOverlaysVisibleForCapture(visible: Boolean) {
        val visibility = if (visible) View.VISIBLE else View.INVISIBLE
        floatingRoot?.visibility = visibility
        resultCardView?.visibility = visibility
        liveOverlayView?.visibility = visibility
    }

    fun showFloatingButton() {
        mainHandler.post {
            if (floatingRoot != null) return@post

            val container = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val sizePx = dp(currentSettings.floatingButtonSizeDp)
            val bubble = TextView(context).apply {
                text = "AI"
                setTextColor(Color.WHITE)
                setTypeface(Typeface.DEFAULT_BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
                elevation = dp(8).toFloat()
            }
            bubbleView = bubble

            val quickMenu = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                visibility = View.GONE
                setPadding(dp(8), dp(6), dp(8), dp(6))
                background = createGlassBackground(cornerDp = 24, alpha = 235)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dp(8)
                }
            }

            quickMenu.addView(createMiniActionChip("แปลจอ", "#2F80FF") {
                collapseMenu()
                callbacks.onInstantTranslateClicked()
            })
            quickMenu.addView(createMiniActionChip("เลือกพื้นที่", "#0EA5E9") {
                collapseMenu()
                showAreaSelector()
            })
            quickMenu.addView(createMiniActionChip("Live", "#8B5CF6") {
                collapseMenu()
                callbacks.onToggleLiveModeClicked()
            })
            quickMenu.addView(createMiniActionChip("ล้างบริบท", "#334155") {
                collapseMenu()
                callbacks.onClearContextClicked()
            })
            quickMenu.addView(createMiniActionChip("หยุด", "#DC2626") {
                collapseMenu()
                callbacks.onStopServiceClicked()
            })

            quickMenuContainer = quickMenu
            container.addView(bubble)
            container.addView(quickMenu)

            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.START
                x = dp(16)
                y = dp(240)
            }

            attachDragAndClickBehavior(bubble, params)
            floatingRoot = container
            floatingParams = params
            applyFloatingBubbleAppearance()
            updateBubbleVisualState()

            runCatching { windowManager.addView(container, params) }
        }
    }

    fun showAreaSelector() {
        mainHandler.post {
            hideAreaSelector()
            val selector = AreaSelectionOverlayView(
                context = context,
                onAreaSelected = { rect ->
                    hideAreaSelector()
                    callbacks.onAreaSelected(rect)
                },
                onCancelled = {
                    hideAreaSelector()
                }
            )
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            )
            areaSelectionView = selector
            runCatching { windowManager.addView(selector, params) }
        }
    }

    fun hideAreaSelector() {
        mainHandler.post {
            areaSelectionView?.let { view ->
                runCatching { windowManager.removeView(view) }
            }
            areaSelectionView = null
        }
    }

    fun showTranslationResultCard(result: TranslationResult) {
        mainHandler.post {
            dismissResultCard()
            val card = buildResultCardView(result)
            val screenWidth = context.resources.displayMetrics.widthPixels
            val params = WindowManager.LayoutParams(
                (screenWidth * 0.92f).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }
            resultCardView = card
            runCatching { windowManager.addView(card, params) }
        }
    }

    fun showErrorCard(error: TranslationError) {
        mainHandler.post {
            dismissResultCard()
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(16), dp(18), dp(16))
                background = createGlassBackground(cornerDp = 22, strokeColorHex = "#EF4444", alpha = 245)
            }
            val title = TextView(context).apply {
                text = "แจ้งเตือนระบบแปลภาษา"
                setTextColor(Color.parseColor("#FCA5A5"))
                setTypeface(Typeface.DEFAULT_BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            }
            val message = TextView(context).apply {
                text = error.userMessage
                setTextColor(Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                setPadding(0, dp(8), 0, dp(12))
            }
            val closeBtn = createActionPill("ปิดหน้าต่าง", "#334155") { dismissResultCard() }

            container.addView(title)
            container.addView(message)
            container.addView(closeBtn)

            val screenWidth = context.resources.displayMetrics.widthPixels
            val params = WindowManager.LayoutParams(
                (screenWidth * 0.90f).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
            }
            resultCardView = container
            runCatching { windowManager.addView(container, params) }
        }
    }

    fun dismissResultCard() {
        mainHandler.post {
            resultCardView?.let { view ->
                runCatching { windowManager.removeView(view) }
            }
            resultCardView = null
        }
    }

    fun showLiveSubtitleOverlay() {
        mainHandler.post {
            if (liveOverlayView != null) return@post

            val root = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(10), dp(14), dp(12))
                background = createGlassBackground(cornerDp = 20, strokeColorHex = "#38BDF8", alpha = 225)
            }

            // Header bar (draggable)
            val header = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            val badge = TextView(context).apply {
                text = buildLiveStatusTitle()
                setTextColor(Color.parseColor("#38BDF8"))
                setTypeface(Typeface.DEFAULT_BOLD)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            liveStatusBadge = badge

            val pauseBtn = createMiniActionChip("⏸ พักชั่วคราว", "#1E293B") {
                callbacks.onToggleLivePauseClicked()
            }
            livePauseButton = pauseBtn

            val clearBtn = createMiniActionChip("ล้างบริบท", "#1E293B") {
                callbacks.onClearContextClicked()
            }

            val closeBtn = createMiniActionChip("✕", "#7F1D1D") {
                callbacks.onToggleLiveModeClicked()
            }

            header.addView(badge)
            header.addView(pauseBtn)
            header.addView(clearBtn)
            header.addView(closeBtn)

            val content = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(8), 0, 0)
            }
            val placeholder = TextView(context).apply {
                text = "กำลังรอตรวจจับข้อความบนหน้าจอ..."
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            }
            content.addView(placeholder)
            liveContentContainer = content

            root.addView(header)
            root.addView(content)

            val screenWidth = context.resources.displayMetrics.widthPixels
            val params = WindowManager.LayoutParams(
                (screenWidth * 0.94f).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                y = dp(72)
            }

            attachVerticalDrag(header, root, params)
            liveOverlayView = root
            liveOverlayParams = params
            applyLiveOverlayOpacity()

            runCatching { windowManager.addView(root, params) }
        }
    }

    fun updateLiveSubtitles(items: List<LiveSubtitleItem>, error: TranslationError?) {
        mainHandler.post {
            val container = liveContentContainer ?: return@post
            container.removeAllViews()
            liveStatusBadge?.text = if (isLivePaused) "LIVE • พักอยู่" else buildLiveStatusTitle()

            if (error != null) {
                val errView = TextView(context).apply {
                    text = "⚠ ${error.userMessage}"
                    setTextColor(Color.parseColor("#FCA5A5"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                    setPadding(0, 0, 0, dp(4))
                }
                container.addView(errView)
            }

            val recent = items.takeLast(3)
            if (recent.isEmpty()) {
                val waiting = TextView(context).apply {
                    text = "กำลังเฝ้าดูข้อความใหม่บนหน้าจอ (${currentSettings.performanceMode.thaiLabel})..."
                    setTextColor(Color.parseColor("#94A3B8"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                }
                container.addView(waiting)
                return@post
            }

            recent.forEachIndexed { idx, item ->
                if (currentSettings.showOriginalInOverlay) {
                    val orig = TextView(context).apply {
                        text = item.originalText
                        setTextColor(Color.parseColor("#94A3B8"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                    }
                    container.addView(orig)
                }
                val thai = TextView(context).apply {
                    val prefix = if (item.isLowConfidence) "⚠ " else ""
                    text = "$prefix${item.translatedText}"
                    setTextColor(if (idx == recent.lastIndex) Color.WHITE else Color.parseColor("#CBD5E1"))
                    setTypeface(if (idx == recent.lastIndex) Typeface.DEFAULT_BOLD else Typeface.DEFAULT)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, if (idx == recent.lastIndex) 15f else 13.5f)
                    setPadding(0, dp(2), 0, if (idx == recent.lastIndex) 0 else dp(6))
                }
                container.addView(thai)
            }
        }
    }

    fun hideLiveSubtitleOverlay() {
        mainHandler.post {
            liveOverlayView?.let { view ->
                runCatching { windowManager.removeView(view) }
            }
            liveOverlayView = null
            liveContentContainer = null
            liveStatusBadge = null
            livePauseButton = null
        }
    }

    fun showProtectedScreenNotice(show: Boolean) {
        mainHandler.post {
            if (!show) {
                protectedBannerView?.let { runCatching { windowManager.removeView(it) } }
                protectedBannerView = null
                return@post
            }
            if (protectedBannerView != null) return@post

            val banner = TextView(context).apply {
                text = "🔒 หน้าจอนี้ถูกป้องกันการจับภาพ (FLAG_SECURE) — ระบบจะไม่ข้ามการป้องกันของแอปต้นทาง"
                setTextColor(Color.parseColor("#FEF08A"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                background = createGlassBackground(cornerDp = 16, strokeColorHex = "#EAB308", alpha = 240)
            }
            val screenWidth = context.resources.displayMetrics.widthPixels
            val params = WindowManager.LayoutParams(
                (screenWidth * 0.92f).toInt(),
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                y = dp(48)
            }
            protectedBannerView = banner
            runCatching { windowManager.addView(banner, params) }
        }
    }

    fun removeAllOverlays() {
        mainHandler.post {
            hideAreaSelector()
            dismissResultCard()
            hideLiveSubtitleOverlay()
            showProtectedScreenNotice(false)
            floatingRoot?.let { view ->
                runCatching { windowManager.removeView(view) }
            }
            floatingRoot = null
            floatingParams = null
            quickMenuContainer = null
            bubbleView = null
        }
    }

    private fun buildResultCardView(result: TranslationResult): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = createGlassBackground(cornerDp = 24, strokeColorHex = "#2F80FF", alpha = 245)
        }

        // Top metadata row
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val langStyleBadge = TextView(context).apply {
            val demoTag = if (result.isDemoResult) " • DEMO" else ""
            text = "${result.detectedLanguage.thaiLabel} → ไทย • ${result.style.displayName}$demoTag"
            setTextColor(Color.parseColor("#60A5FA"))
            setTypeface(Typeface.DEFAULT_BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeX = createMiniActionChip("✕ ปิด", "#334155") { dismissResultCard() }
        header.addView(langStyleBadge)
        header.addView(closeX)
        root.addView(header)

        // Low-confidence / context notice
        result.confidenceWarning?.let { warning ->
            val warnView = TextView(context).apply {
                text = "⚠ $warning"
                setTextColor(Color.parseColor("#FDE047"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(0, dp(6), 0, 0)
            }
            root.addView(warnView)
        }

        // Scrollable text content
        val scroll = ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(10)
            }
        }
        val body = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

        if (currentSettings.showOriginalInOverlay) {
            val origLabel = TextView(context).apply {
                text = "ต้นฉบับ"
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            }
            val origText = TextView(context).apply {
                text = result.originalText
                setTextColor(Color.parseColor("#CBD5E1"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                setPadding(0, dp(2), 0, dp(10))
                setTextIsSelectable(true)
            }
            body.addView(origLabel)
            body.addView(origText)
        }

        val thaiLabel = TextView(context).apply {
            text = "คำแปลภาษาไทย"
            setTextColor(Color.parseColor("#38BDF8"))
            setTypeface(Typeface.DEFAULT_BOLD)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
        }
        val thaiText = TextView(context).apply {
            text = result.translatedText
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(0, dp(4), 0, dp(8))
            setTextIsSelectable(true)
        }
        body.addView(thaiLabel)
        body.addView(thaiText)

        result.toneNote?.let { note ->
            val noteView = TextView(context).apply {
                text = "💡 $note"
                setTextColor(Color.parseColor("#A5B4FC"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setPadding(0, 0, 0, dp(8))
            }
            body.addView(noteView)
        }

        // Expandable Alternative Translations section
        val altContainer = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = createGlassBackground(cornerDp = 14, strokeColorHex = "#334155", alpha = 210)
        }
        if (result.alternatives.isNotEmpty()) {
            result.alternatives.forEachIndexed { i, alt ->
                val altItem = TextView(context).apply {
                    text = "${i + 1}. $alt"
                    setTextColor(Color.parseColor("#E2E8F0"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    setPadding(0, dp(3), 0, dp(3))
                }
                altContainer.addView(altItem)
            }
        } else {
            val emptyAlt = TextView(context).apply {
                text = "ไม่มีคำแปลทางเลือกเพิ่มเติมสำหรับข้อความนี้"
                setTextColor(Color.parseColor("#94A3B8"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            }
            altContainer.addView(emptyAlt)
        }
        body.addView(altContainer)
        scroll.addView(body)

        // Cap scroll height so long game tooltips remain usable
        val maxBodyHeight = (context.resources.displayMetrics.heightPixels * 0.45f).toInt()
        val scrollWrapper = FrameLayout(context).apply {
            addView(scroll)
        }
        scroll.measure(
            View.MeasureSpec.makeMeasureSpec(context.resources.displayMetrics.widthPixels, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.UNSPECIFIED
        )
        if (scroll.measuredHeight > maxBodyHeight) {
            scroll.layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                maxBodyHeight
            )
        }
        root.addView(scrollWrapper)

        // Action row (Copy, Re-translate, Alternatives, Clear Context)
        val actionsScroll = HorizontalScrollView(context).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val actionsRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        actionsRow.addView(createActionPill("คัดลอก", "#2F80FF") {
            copyToClipboard(result.translatedText)
        })
        actionsRow.addView(createActionPill("แปลใหม่", "#0EA5E9") {
            dismissResultCard()
            callbacks.onRetranslateClicked(result.originalText)
        })
        actionsRow.addView(createActionPill("คำแปลทางเลือก (${result.alternatives.size})", "#6366F1") {
            altContainer.visibility = if (altContainer.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        })
        actionsRow.addView(createActionPill("ล้างบริบท", "#334155") {
            callbacks.onClearContextClicked()
            Toast.makeText(context, "ล้างบริบทบทสนทนาแล้ว", Toast.LENGTH_SHORT).show()
        })

        actionsScroll.addView(actionsRow)
        root.addView(actionsScroll)
        return root
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachDragAndClickBehavior(target: View, params: WindowManager.LayoutParams) {
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        target.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (abs(dx) > 10 || abs(dy) > 10) {
                        moved = true
                        params.x = initialX + dx
                        params.y = initialY + dy
                        floatingRoot?.let { runCatching { windowManager.updateViewLayout(it, params) } }
                    }
                    true
                }

                MotionEvent.ACTION_UP -> {
                    if (!moved) {
                        toggleMenu()
                    } else {
                        snapBubbleToEdge(params)
                    }
                    true
                }

                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachVerticalDrag(handle: View, overlayView: View, params: WindowManager.LayoutParams) {
        var initialY = 0
        var touchY = 0f
        handle.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (touchY - event.rawY).toInt()
                    params.y = (initialY + dy).coerceAtLeast(dp(16))
                    runCatching { windowManager.updateViewLayout(overlayView, params) }
                    true
                }
                else -> false
            }
        }
    }

    private fun snapBubbleToEdge(params: WindowManager.LayoutParams) {
        val screenWidth = context.resources.displayMetrics.widthPixels
        val targetX = if (params.x < screenWidth / 2) dp(12) else screenWidth - dp(currentSettings.floatingButtonSizeDp + 16)
        ValueAnimator.ofInt(params.x, targetX).apply {
            duration = 220L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                params.x = anim.animatedValue as Int
                floatingRoot?.let { runCatching { windowManager.updateViewLayout(it, params) } }
            }
            start()
        }
    }

    private fun toggleMenu() {
        isMenuExpanded = !isMenuExpanded
        quickMenuContainer?.visibility = if (isMenuExpanded) View.VISIBLE else View.GONE
    }

    private fun collapseMenu() {
        isMenuExpanded = false
        quickMenuContainer?.visibility = View.GONE
    }

    private fun applyFloatingBubbleAppearance() {
        val bubble = bubbleView ?: return
        val sizePx = dp(currentSettings.floatingButtonSizeDp)
        bubble.layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
        floatingRoot?.alpha = currentSettings.floatingButtonOpacity
        updateBubbleVisualState()
    }

    private fun applyLiveOverlayOpacity() {
        liveOverlayView?.alpha = currentSettings.liveOverlayOpacity
    }

    private fun updateBubbleVisualState() {
        val bubble = bubbleView ?: return
        val strokeColor = when {
            isBusyState -> "#38BDF8"
            currentMode == CaptureMode.LIVE -> "#A855F7"
            else -> "#2F80FF"
        }
        val bgColor = when {
            isBusyState -> "#1D4ED8"
            currentMode == CaptureMode.LIVE -> "#3B0764"
            else -> "#0F172A"
        }
        bubble.text = when {
            isBusyState -> "···"
            currentMode == CaptureMode.LIVE -> "LIVE"
            else -> "AI"
        }
        bubble.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(bgColor))
            setStroke(dp(2), Color.parseColor(strokeColor))
        }
    }

    private fun buildLiveStatusTitle(): String {
        val gameTag = if (currentSettings.gamingModeEnabled) " • GAMING" else ""
        return "● LIVE (${currentSettings.performanceMode.displayName})$gameTag"
    }

    private fun createMiniActionChip(label: String, colorHex: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor(colorHex))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(6)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun createActionPill(label: String, colorHex: String, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTypeface(Typeface.DEFAULT_BOLD)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor(colorHex))
            }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(8)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun createGlassBackground(
        cornerDp: Int,
        strokeColorHex: String = "#2F80FF",
        alpha: Int = 235
    ): GradientDrawable {
        return GradientDrawable().apply {
            cornerRadius = dp(cornerDp).toFloat()
            setColor(Color.argb(alpha, 11, 17, 32))
            setStroke(dp(1), Color.parseColor(strokeColorHex))
        }
    }

    private fun copyToClipboard(text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("Thai Translation", text))
        Toast.makeText(context, "คัดลอกคำแปลแล้ว", Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int = (value * density).toInt()
}
