package com.hyouken.ai.overlay

import android.app.Notification
import android.app.PendingIntent
import android.content.Intent
import android.graphics.PixelFormat
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.hyouken.ai.MainActivity
import com.hyouken.ai.R
import com.hyouken.ai.data.Session
import com.hyouken.ai.ui.Composer
import com.hyouken.ai.ui.Greeting
import com.hyouken.ai.ui.HC
import com.hyouken.ai.ui.HyoukenLogo
import com.hyouken.ai.ui.HyoukenTheme
import com.hyouken.ai.ui.MessageList
import com.hyouken.ai.ui.Natural
import kotlin.math.abs

/**
 * Gelembung melayang memakai overlay standar Android (TYPE_APPLICATION_OVERLAY).
 * Percakapannya satu sesi dengan layar utama.
 */
class FloatingService : LifecycleService(), SavedStateRegistryOwner, ViewModelStoreOwner {

    companion object {
        var running by mutableStateOf(false)
        private const val PANEL_W = 320
        private const val PANEL_H = 460
    }

    private val ssc = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = ssc.savedStateRegistry
    override val viewModelStore = ViewModelStore()

    private lateinit var wm: WindowManager
    private lateinit var lp: WindowManager.LayoutParams
    private var view: ComposeView? = null
    private var expanded by mutableStateOf(false)

    private val collapsedFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
    private val expandedFlags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
        WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS

    override fun onCreate() {
        ssc.performAttach()
        ssc.performRestore(null)
        super.onCreate()
        startAsForeground()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            collapsedFlags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 24
            y = 320
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN
        }
        val cv = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingService)
            setViewTreeSavedStateRegistryOwner(this@FloatingService)
            setViewTreeViewModelStoreOwner(this@FloatingService)
            setContent {
                HyoukenTheme {
                    FloatingRoot(
                        expanded = expanded,
                        onToggle = { toggle() },
                        onDrag = { dx, dy -> drag(dx, dy) },
                        onClose = { stopSelf() },
                        onOpenApp = {
                            startActivity(Intent(this@FloatingService, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            toggle()
                        }
                    )
                }
            }
        }
        view = cv
        wm.addView(cv, lp)
        running = true
    }

    private fun startAsForeground() {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, "float")
            .setContentTitle("Hyouken AI aktif")
            .setContentText("Gelembung melayang berjalan")
            .setSmallIcon(R.drawable.ic_notif)
            .setContentIntent(open)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(1, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(1, n)
        }
    }

    private fun toggle() {
        expanded = !expanded
        lp.flags = if (expanded) expandedFlags else collapsedFlags
        if (expanded) {
            val dm = resources.displayMetrics
            lp.x = lp.x.coerceIn(0, maxOf(0, dm.widthPixels - (PANEL_W * dm.density).toInt()))
            lp.y = lp.y.coerceIn(0, maxOf(0, dm.heightPixels - (PANEL_H * dm.density).toInt() - 120))
        }
        view?.let { wm.updateViewLayout(it, lp) }
    }

    private fun drag(dx: Float, dy: Float) {
        lp.x += dx.toInt()
        lp.y += dy.toInt()
        view?.let { wm.updateViewLayout(it, lp) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onDestroy() {
        view?.let { runCatching { wm.removeView(it) } }
        view = null
        viewModelStore.clear()
        running = false
        super.onDestroy()
    }
}

/** Drag dengan koordinat layar (rawX/rawY) supaya jendela tidak bergetar saat ikut bergerak. */
@OptIn(ExperimentalComposeUiApi::class)
private fun Modifier.dragRaw(onDrag: (Float, Float) -> Unit, onTap: () -> Unit): Modifier = composed {
    var lx by remember { mutableFloatStateOf(0f) }
    var ly by remember { mutableFloatStateOf(0f) }
    var moved by remember { mutableStateOf(false) }
    pointerInteropFilter { ev ->
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> { lx = ev.rawX; ly = ev.rawY; moved = false; true }
            MotionEvent.ACTION_MOVE -> {
                val dx = ev.rawX - lx
                val dy = ev.rawY - ly
                if (moved || abs(dx) + abs(dy) > 6f) {
                    moved = true
                    onDrag(dx, dy)
                    lx = ev.rawX; ly = ev.rawY
                }
                true
            }
            MotionEvent.ACTION_UP -> { if (!moved) onTap(); true }
            else -> true
        }
    }
}

@Composable
private fun FloatingRoot(
    expanded: Boolean,
    onToggle: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onClose: () -> Unit,
    onOpenApp: () -> Unit,
) {
    AnimatedContent(
        targetState = expanded,
        transitionSpec = {
            (fadeIn(tween(220)) + scaleIn(tween(300, easing = Natural), initialScale = 0.85f)) togetherWith
                (fadeOut(tween(120)) + scaleOut(tween(160), targetScale = 0.85f))
        },
        label = "floating"
    ) { ex ->
        if (ex) Panel(onToggle, onDrag, onClose, onOpenApp) else Bubble(onToggle, onDrag)
    }
}

@Composable
private fun Bubble(onTap: () -> Unit, onDrag: (Float, Float) -> Unit) {
    val ring = rememberInfiniteTransition(label = "ring")
    val r by ring.animateFloat(1f, 1.5f, infiniteRepeatable(tween(1100), RepeatMode.Restart), label = "r")
    Box(Modifier.size(68.dp).dragRaw(onDrag, onTap), contentAlignment = Alignment.Center) {
        if (Session.busy) {
            Box(Modifier.size(56.dp).scale(r).alpha(2f - r * 1.3f).clip(CircleShape).background(HC.Accent))
        }
        Box(
            Modifier.size(56.dp).clip(CircleShape).background(HC.Ink).border(1.5.dp, HC.Accent, CircleShape),
            contentAlignment = Alignment.Center
        ) { HyoukenLogo(1f, Modifier.size(30.dp)) }
    }
}

@Composable
private fun Panel(onCollapse: () -> Unit, onDrag: (Float, Float) -> Unit, onClose: () -> Unit, onOpenApp: () -> Unit) {
    val shape = RoundedCornerShape(26.dp)
    Column(
        Modifier.size(320.dp, 460.dp).clip(shape).background(HC.Bg).border(1.dp, HC.Line, shape)
    ) {
        Row(
            Modifier.fillMaxWidth().dragRaw(onDrag, {}).padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HyoukenLogo(1f, Modifier.size(22.dp))
            Spacer(Modifier.width(8.dp))
            Text("Hyouken", color = HC.Text, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
            MiniBtn(Icons.Rounded.OpenInFull, onOpenApp)
            Spacer(Modifier.width(6.dp))
            MiniBtn(Icons.Rounded.Remove, onCollapse)
            Spacer(Modifier.width(6.dp))
            MiniBtn(Icons.Rounded.Close, onClose)
        }
        Box(Modifier.weight(1f)) {
            if (Session.messages.isEmpty()) Greeting(onPick = { Session.send(it) }, compact = true) else MessageList()
        }
        Composer()
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun MiniBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    // pointerInteropFilter dipakai agar tap tetap sampai ke tombol di dalam area header yang bisa di-drag
    Box(
        Modifier.size(30.dp).clip(CircleShape).background(HC.Surface2).pointerInteropFilter { ev ->
            if (ev.actionMasked == MotionEvent.ACTION_UP) onClick()
            true
        },
        contentAlignment = Alignment.Center
    ) { androidx.compose.material3.Icon(icon, null, tint = HC.Text, modifier = Modifier.size(16.dp)) }
}
