package com.universal.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.universal.app.data.Nes
import com.universal.app.data.NesInputState
import kotlin.math.abs
import kotlin.math.hypot

/** Dimensions de base (en dp) des trois zones tactiles. */
object NesPadSize {
    const val DPAD = 156f
    const val ACTION_W = 176f
    const val ACTION_H = 120f
    const val MENU_W = 190f
    const val MENU_H = 44f
}

private fun sc(v: Float, s: Float): Dp = (v * s).dp

/**
 * Zone tactile multi-doigts : chaque doigt posé est évalué à chaque événement, ce qui permet
 * de faire glisser le pouce d'une direction à l'autre (diagonales) et d'appuyer A+B ensemble.
 * Les coordonnées passées à [hit] sont exprimées en dp de base (indépendantes de l'échelle).
 */
@Composable
private fun PadZone(
    width: Float,
    height: Float,
    scale: Float,
    haptic: Boolean,
    source: Int,
    hit: (Float, Float) -> Int,
    content: @Composable (Int) -> Unit,
) {
    var mask by remember { mutableIntStateOf(0) }
    val hitState by rememberUpdatedState(hit)
    val hapticOn by rememberUpdatedState(haptic)
    val feedback = LocalHapticFeedback.current

    DisposableEffect(source) { onDispose { NesInputState.setMask(source, 0) } }

    Box(
        Modifier
            .size(sc(width, scale), sc(height, scale))
            .pointerInput(source, scale) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        var m = 0
                        for (change in event.changes) {
                            if (change.pressed) {
                                val x = change.position.x / density / scale
                                val y = change.position.y / density / scale
                                m = m or hitState(x, y)
                            }
                            change.consume()
                        }
                        if (m != mask) {
                            if (hapticOn && (m and mask.inv()) != 0) {
                                feedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            mask = m
                            NesInputState.setMask(source, m)
                        }
                    }
                }
            },
    ) { content(mask) }
}

@Composable
private fun PadKey(
    modifier: Modifier,
    label: String,
    down: Boolean,
    shape: Shape,
    base: Color,
    pressed: Color,
    opacity: Float,
    fontSize: Float,
) {
    val alpha = if (down) (opacity + 0.2f).coerceAtMost(1f) else opacity
    Box(
        modifier
            .background((if (down) pressed else base).copy(alpha = alpha), shape)
            .border(1.dp, Color.White.copy(alpha = 0.14f * opacity), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Black, fontSize = fontSize.sp)
    }
}

private val padBase = Color(0xFF2B3750)
private val padPressed = Color(0xFF6C8AC8)
private val actionBase = Color(0xFFB83D4B)
private val actionPressed = Color(0xFFFF6B78)
private val menuBase = Color(0xFF3F4A60)
private val menuPressed = Color(0xFF7E8DAA)

@Composable
fun NesDPad(scale: Float, opacity: Float, haptic: Boolean) {
    val size = NesPadSize.DPAD
    val arm = size / 3f
    PadZone(
        width = size, height = size, scale = scale, haptic = haptic, source = NesInputState.SRC_DPAD,
        hit = { x, y ->
            val dx = x - size / 2f
            val dy = y - size / 2f
            val r = hypot(dx, dy)
            var m = 0
            if (r >= 10f) {
                val nx = dx / r
                val ny = dy / r
                if (nx > 0.38f) m = m or Nes.RIGHT
                if (nx < -0.38f) m = m or Nes.LEFT
                if (ny > 0.38f) m = m or Nes.DOWN
                if (ny < -0.38f) m = m or Nes.UP
            }
            m
        },
    ) { mask ->
        val shape = RoundedCornerShape(sc(12f, scale))
        Box(
            Modifier.offset(sc(arm, scale), sc(arm, scale)).size(sc(arm, scale))
                .background(padBase.copy(alpha = opacity), shape),
        )
        val keys = listOf(
            Triple("▲", Nes.UP, arm to 0f),
            Triple("▼", Nes.DOWN, arm to arm * 2),
            Triple("◀", Nes.LEFT, 0f to arm),
            Triple("▶", Nes.RIGHT, arm * 2 to arm),
        )
        keys.forEach { (label, bit, pos) ->
            PadKey(
                Modifier.offset(sc(pos.first, scale), sc(pos.second, scale)).size(sc(arm, scale)),
                label, (mask and bit) != 0, shape, padBase, padPressed, opacity, 20f * scale,
            )
        }
    }
}

@Composable
fun NesActionButtons(scale: Float, opacity: Float, haptic: Boolean) {
    val bx = 46f; val by = 74f
    val ax = 126f; val ay = 44f
    val r = 36f
    PadZone(
        width = NesPadSize.ACTION_W, height = NesPadSize.ACTION_H, scale = scale, haptic = haptic,
        source = NesInputState.SRC_ACTION,
        hit = { x, y ->
            var m = 0
            if (hypot(x - bx, y - by) <= r + 10f) m = m or Nes.B
            if (hypot(x - ax, y - ay) <= r + 10f) m = m or Nes.A
            m
        },
    ) { mask ->
        PadKey(
            Modifier.offset(sc(bx - r, scale), sc(by - r, scale)).size(sc(r * 2, scale)),
            "B", (mask and Nes.B) != 0, CircleShape, actionBase, actionPressed, opacity, 24f * scale,
        )
        PadKey(
            Modifier.offset(sc(ax - r, scale), sc(ay - r, scale)).size(sc(r * 2, scale)),
            "A", (mask and Nes.A) != 0, CircleShape, actionBase, actionPressed, opacity, 24f * scale,
        )
    }
}

@Composable
fun NesMenuButtons(scale: Float, opacity: Float, haptic: Boolean) {
    val sx = 47f; val tx = 143f; val cy = 22f
    PadZone(
        width = NesPadSize.MENU_W, height = NesPadSize.MENU_H, scale = scale, haptic = haptic,
        source = NesInputState.SRC_MENU,
        hit = { x, y ->
            var m = 0
            if (abs(x - sx) <= 46f && abs(y - cy) <= 24f) m = m or Nes.SELECT
            if (abs(x - tx) <= 46f && abs(y - cy) <= 24f) m = m or Nes.START
            m
        },
    ) { mask ->
        val shape = RoundedCornerShape(sc(16f, scale))
        PadKey(
            Modifier.offset(sc(sx - 40f, scale), sc(cy - 15f, scale)).size(sc(80f, scale), sc(30f, scale)),
            "SELECT", (mask and Nes.SELECT) != 0, shape, menuBase, menuPressed, opacity, 11f * scale,
        )
        PadKey(
            Modifier.offset(sc(tx - 40f, scale), sc(cy - 15f, scale)).size(sc(80f, scale), sc(30f, scale)),
            "START", (mask and Nes.START) != 0, shape, menuBase, menuPressed, opacity, 11f * scale,
        )
    }
}
