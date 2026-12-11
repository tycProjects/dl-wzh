package com.liquidglass.controlcenter.services

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.liquidglass.controlcenter.data.PrefsManager
import com.liquidglass.controlcenter.data.ShadeStyle
import com.liquidglass.controlcenter.system.SystemController
import com.liquidglass.controlcenter.ui.overlay.ControlCenterSheet
import com.liquidglass.controlcenter.ui.overlay.NotificationCenterSheet
import com.liquidglass.controlcenter.ui.theme.LiquidGlassTheme

enum class OverlayMode {
    CONTROL_CENTER,
    NOTIFICATIONS
}

object OverlayWindowController {
    private var rootContainer: FrameLayout? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var systemController: SystemController? = null
    private var windowManager: WindowManager? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var currentMode by mutableStateOf(OverlayMode.CONTROL_CENTER)

    val isShowing: Boolean
        get() = rootContainer != null

    fun show(
        context: Context,
        mode: OverlayMode,
        useAccessibilityOverlay: Boolean = ControlCenterAccessibilityService.isRunning
    ) {
        currentMode = mode
        if (rootContainer != null) {
            systemController?.refresh()
            return
        }

        PrefsManager.init(context)
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val sysCtrl = SystemController(context)
        systemController = sysCtrl

        val owner = OverlayLifecycleOwner()
        owner.performRestore(null)
        owner.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        owner.handleLifecycleEvent(Lifecycle.Event.ON_START)
        owner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        lifecycleOwner = owner

        val windowType = if (useAccessibilityOverlay && ControlCenterAccessibilityService.isRunning) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }

        val blurRadius = PrefsManager.settings.value.blurRadius
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                WindowManager.LayoutParams.FLAG_BLUR_BEHIND,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            dimAmount = 0.25f
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                blurBehindRadius = blurRadius
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        layoutParams = params

        val container = object : FrameLayout(context) {
            override fun dispatchKeyEvent(event: KeyEvent): Boolean {
                if (event.keyCode == KeyEvent.KEYCODE_BACK && event.action == KeyEvent.ACTION_UP) {
                    dismiss()
                    return true
                }
                return super.dispatchKeyEvent(event)
            }
        }
        container.setViewTreeLifecycleOwner(owner)
        container.setViewTreeViewModelStoreOwner(owner)
        container.setViewTreeSavedStateRegistryOwner(owner)

        val composeView = ComposeView(context).apply {
            setContent {
                val settings by PrefsManager.settings.collectAsState()
                val sysState by sysCtrl.state.collectAsState()
                val notifications by GlassNotificationListener.notifications.collectAsState()
                val mediaInfo by GlassNotificationListener.mediaInfo.collectAsState()

                LaunchedEffect(settings.blurRadius, settings.shadeStyle) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val lp = layoutParams ?: return@LaunchedEffect
                        val targetBlur = if (settings.shadeStyle == ShadeStyle.MATERIAL_3_EXPRESSIVE) {
                            24
                        } else {
                            settings.blurRadius
                        }
                        // Use reflection to access blurBehindRadius field
                        val currentBlur = try {
                            lp.javaClass.getField("blurBehindRadius").getInt(lp)
                        } catch (_: Exception) {
                            -1
                        }
                        if (currentBlur != targetBlur) {
                            try {
                                lp.javaClass.getField("blurBehindRadius").setInt(lp, targetBlur)
                            } catch (_: Exception) {
                            }
                            try {
                                windowManager?.updateViewLayout(container, lp)
                            } catch (_: Exception) {
                            }
                        }
                    }
                }

                val scrimColor = if (settings.shadeStyle == ShadeStyle.MATERIAL_3_EXPRESSIVE) {
                    Color(0xFF0C101A).copy(alpha = 0.86f)
                } else {
                    Color.Black.copy(alpha = 0.16f)
                }

                LiquidGlassTheme {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(scrimColor)
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { dismiss() })
                            }
                    ) {
                        AnimatedContent(
                            targetState = currentMode,
                            transitionSpec = {
                                (fadeIn() + slideInVertically { -it / 6 })
                                    .togetherWith(fadeOut() + slideOutVertically { -it / 6 })
                            },
                            label = "overlay_mode_transition"
                        ) { targetMode ->
                            when (targetMode) {
                                OverlayMode.CONTROL_CENTER -> ControlCenterSheet(
                                    state = sysState,
                                    mediaInfo = mediaInfo,
                                    settings = settings,
                                    controller = sysCtrl,
                                    onSwitchToNotifications = {
                                        currentMode = OverlayMode.NOTIFICATIONS
                                    },
                                    onDismiss = { dismiss() }
                                )

                                OverlayMode.NOTIFICATIONS -> NotificationCenterSheet(
                                    notifications = notifications,
                                    settings = settings,
                                    onSwitchToControlCenter = {
                                        currentMode = OverlayMode.CONTROL_CENTER
                                    },
                                    onDismiss = { dismiss() }
                                )
                            }
                        }
                    }
                }
            }
        }

        container.addView(composeView)
        rootContainer = container
        try {
            wm.addView(container, params)
        } catch (_: Exception) {
            rootContainer = null
            layoutParams = null
            owner.destroy()
            lifecycleOwner = null
            sysCtrl.release()
            systemController = null
        }
    }

    fun dismiss() {
        val container = rootContainer ?: return
        try {
            windowManager?.removeViewImmediate(container)
        } catch (_: Exception) {
        }
        rootContainer = null
        layoutParams = null
        lifecycleOwner?.destroy()
        lifecycleOwner = null
        systemController?.release()
        systemController = null
    }
}
