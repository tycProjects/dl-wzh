package com.faris.island.island

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Cahaya lokal di bawah jari. Posisi disimpan ternormalisasi (0..1) terhadap kartu.
 * Saat ditekan, nilainya 1; setelah dilepas, meredup perlahan selama [FADE_MS].
 */
class TouchLight internal constructor(internal val scope: CoroutineScope) {
    var pressed by mutableStateOf(false)
    var position by mutableStateOf(Offset(0.5f, 0.5f))
    internal val fade = Animatable(0f)
}

private const val FADE_MS = 900

/** Dibuat sekali per kartu. Mati saat [enabled] false atau perangkat low-end. */
@Composable
fun rememberTouchLight(enabled: Boolean): TouchLight? {
    val scope = rememberCoroutineScope()
    val active = enabled && !com.faris.island.core.DeviceProfile.lowEndRender
    return remember(active) { if (active) TouchLight(scope) else null }
}

/** Cahaya sentuh di bawah konten, plus pengamat sentuhan. Tanpa [light] modifier tidak berubah. */
fun Modifier.touchLightLayers(light: TouchLight?, color: Color): Modifier =
    if (light == null) this
    else this.touchLightHighlight(light, color).trackTouchLight(light)

/**
 * Mengamati sentuhan di fase Initial, jadi berjalan sebelum tombol dan seek bar.
 * Tidak memanggil consume(), sehingga semua kontrol tetap menerima ketukan.
 */
fun Modifier.trackTouchLight(light: TouchLight): Modifier = pointerInput(light) {
    awaitPointerEventScope {
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val finger = event.changes.firstOrNull { it.pressed }
                if (finger != null) {
                    val p = Offset(
                        (finger.position.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                        (finger.position.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                    )
                    // Only a real move invalidates the draw pass; the same point is ignored.
                    if (p != light.position) light.position = p
                    if (!light.pressed) {
                        light.pressed = true
                        com.faris.island.util.IslandDiagnostics.recordLazy("TOUCH_LIGHT") { "down x=${p.x} y=${p.y}" }
                        light.scope.launch { light.fade.animateTo(1f, islandTween(120)) }
                    }
                } else if (light.pressed) {
                    light.pressed = false
                    light.scope.launch { light.fade.animateTo(0f, islandTween(FADE_MS, easing = FastOutSlowInEasing)) }
                }
            }
        } finally {
            if (light.pressed) {
                light.pressed = false
                light.scope.launch { light.fade.animateTo(0f, islandTween(FADE_MS, easing = FastOutSlowInEasing)) }
            }
        }
    }
}

/** Menggambar glow radial di titik sentuh. Dipasang di atas kaca dan di bawah konten. */
fun Modifier.touchLightHighlight(light: TouchLight, color: Color): Modifier = drawWithCache {
    val radius = maxOf(1f, size.width * 0.56f, size.height * 0.76f)
    // Warna accent dicampur ke putih agar tetap terlihat di atas kartu gelap, berapa pun warna albumnya.
    val core = lerp(color, Color.White, 0.45f)
    val brush = Brush.radialGradient(
        0f to core.copy(alpha = 0.85f),
        0.42f to color.copy(alpha = 0.55f),
        1f to color.copy(alpha = 0f),
        center = Offset.Zero,
        radius = radius,
    )
    onDrawBehind {
        val strength = light.fade.value
        if (strength > 0.001f) {
            translate(size.width * light.position.x, size.height * light.position.y) {
                drawCircle(brush, radius = radius, center = Offset.Zero, alpha = strength)
            }
        }
    }
}
