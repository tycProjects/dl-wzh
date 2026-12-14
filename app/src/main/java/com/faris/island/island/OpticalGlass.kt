package com.faris.island.island

import androidx.compose.runtime.collectAsState

import android.content.Context
import android.graphics.RuntimeShader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.WindowManager
import kotlin.math.abs
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.faris.island.core.OpticalGeometry
import com.faris.island.core.OpticalTilt
import com.faris.island.core.OpticalTiltFilter
import com.faris.island.core.opticalTiltFromGravity

/**
 * Kaca optik untuk kartu musik: tepi melengkung dengan refraksi, pantulan Fresnel, dan
 * caustic. Tidak membaca pixel aplikasi lain; semuanya dihitung dari bentuk permukaan.
 *
 * Pada API 33+ memakai AGSL [RuntimeShader]. API 26–32 dan perangkat yang menolak shader
 * memakai jalur Canvas yang lebih ringan dengan rim statis.
 *
 * [body] dan [bodyAlpha] mengatur kabut. Pantulan tidak bergantung pada alpha ini,
 * sehingga kaca tetap terbaca meski kabutnya tipis.
 */
fun Modifier.opticalGlass(
    shape: Shape,
    body: Color,
    bodyAlpha: Float,
    /** Kedalaman tepi 0..1: seberapa kuat tepi terlihat tebal, gelap di sisi bayangan, dan berkilau di sudut. */
    depth: Float = 0.6f,
    tilt: () -> OpticalTilt = { OpticalTilt.Zero },
): Modifier = composed {
    val lens = remember {
        if (Build.VERSION.SDK_INT >= 33) try { OpticalLensShader() } catch (_: Throwable) { null }
        else null
    }
    val alpha = bodyAlpha.coerceIn(0f, 1f)
    drawWithCache {
        val geometry = OpticalGeometry(size.width, size.height, 1.dp.toPx(), depth.coerceIn(0f, 1f))
        val rimPaint = StaticRimPaint(size.width, size.height, depth.coerceIn(0f, 1f), geometry)
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = when (outline) {
            is Outline.Generic -> outline.path
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        }
        if (Build.VERSION.SDK_INT >= 33 && lens != null && outline is Outline.Rounded) {
            lens.configure(size, outline, body, alpha, geometry.lensWidth, geometry.lip, depth.coerceIn(0f, 1f))
            var lastTiltX = Float.NaN
            var lastTiltY = Float.NaN
            return@drawWithCache onDrawWithContent {
                if (geometry.valid) {
                    val direction = tilt()
                    // Hitung ulang cahaya dan kirim uniform hanya saat kemiringan benar-benar berubah.
                    if (direction.x != lastTiltX || direction.y != lastTiltY) {
                        geometry.update(direction.x, direction.y)
                        lastTiltX = direction.x
                        lastTiltY = direction.y
                        lens?.update(geometry)
                    }
                    clipPath(path) {
                        if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                            drawRect(lens!!)
                        } else {
                            drawStaticRim(outline, body, alpha, rimPaint)
                        }
                    }
                }
                drawContent()
            }
        }
        onDrawWithContent {
            if (geometry.valid) {
                clipPath(path) { drawStaticRim(outline, body, alpha, rimPaint) }
            }
            drawContent()
        }
    }
}

/**
 * Brush dan stroke untuk jalur tanpa shader. Dibuat sekali di [drawWithCache] per ukuran dan kedalaman,
 * sehingga setiap frame hanya memanggil drawOutline/drawRect dengan objek yang sudah ada.
 */
private class StaticRimPaint(width: Float, height: Float, depth: Float, geometry: OpticalGeometry) {
    val veil = Brush.verticalGradient(
        0f to Color.White.copy(alpha = 0.06f),
        0.45f to Color.Transparent,
        1f to Color.Black.copy(alpha = 0.10f),
    )
    val rim = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = 0.70f),
            Color.White.copy(alpha = 0.14f),
            Color.White.copy(alpha = 0.04f),
            Color.White.copy(alpha = 0.34f),
        ),
        start = Offset.Zero,
        end = Offset(width, height),
    )
    // Sisi yang membelakangi cahaya sedikit lebih gelap.
    val farEdge = Brush.linearGradient(
        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f * depth)),
        start = Offset(width * 0.45f, height * 0.45f),
        end = Offset(width, height),
    )
    // Empat lapis bayangan ke dalam, mengikuti kontur: sisi dan sudut gelap di tepi lalu memudar.
    val bevelColors = Array(4) { i -> Color.Black.copy(alpha = 0.075f * depth * (1f - ((i + 1) / 4f) * 0.6f)) }
    val bevelStrokes = Array(4) { i -> Stroke(width = geometry.lensWidth * 2f * ((i + 1) / 4f)) }
    val softStroke = Stroke(width = geometry.softRim * (0.6f + depth))
    val innerStroke = Stroke(width = geometry.innerRim)
    val lipStroke = Stroke(width = geometry.lip)
}

/** Jalur tanpa shader: kabut, veil, dan bayangan bertingkat ke dalam di semua sisi serta sudut. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStaticRim(
    outline: Outline,
    body: Color,
    alpha: Float,
    paint: StaticRimPaint,
) {
    drawRect(body.copy(alpha = alpha))
    drawRect(paint.veil)
    for (i in 0 until 4) drawOutline(outline, paint.bevelColors[i], style = paint.bevelStrokes[i])
    drawOutline(outline, paint.farEdge, style = paint.softStroke)
    drawOutline(outline, paint.rim, style = paint.innerStroke)
    drawOutline(outline, paint.rim, alpha = 0.9f, style = paint.lipStroke)
}

/** Dibuat satu kali per kartu; hanya uniform yang diperbarui setiap frame. */
@RequiresApi(33)
private class OpticalLensShader : ShaderBrush() {
    private val lens = RuntimeShader(SOURCE)
    override fun createShader(size: Size): Shader = lens

    fun configure(size: Size, outline: Outline.Rounded, body: Color, alpha: Float, bevel: Float, edge: Float, depth: Float) {
        val r = outline.roundRect
        lens.setFloatUniform("bounds", size.width, size.height)
        lens.setFloatUniform(
            "corners",
            r.topLeftCornerRadius.x, r.topRightCornerRadius.x,
            r.bottomRightCornerRadius.x, r.bottomLeftCornerRadius.x,
        )
        lens.setFloatUniform("tint", body.red, body.green, body.blue, alpha)
        lens.setFloatUniform("bevel", bevel)
        lens.setFloatUniform("edgeWidth", edge)
        lens.setFloatUniform("depth", depth)
    }

    fun update(geometry: OpticalGeometry) {
        // Normalisasi sekali per draw, bukan per piksel. 0.7619393 = 1/sqrt(1+0.85²).
        val len = kotlin.math.sqrt(geometry.lightDx * geometry.lightDx + geometry.lightDy * geometry.lightDy)
            .coerceAtLeast(1e-4f)
        val scale = 0.7619393f / len
        lens.setFloatUniform("lightVector", -geometry.lightDx * scale, -geometry.lightDy * scale, 0.64764845f)
    }

    private companion object {
        const val SOURCE = """
            uniform float2 bounds;
            uniform float4 corners;
            uniform float4 tint;
            uniform float bevel;
            uniform float edgeWidth;
            uniform float depth;
            uniform float3 lightVector;
            half4 main(float2 xy) {
                float2 p = xy - bounds * 0.5;
                float radius = p.x < 0.0 ? (p.y < 0.0 ? corners.x : corners.w)
                                         : (p.y < 0.0 ? corners.y : corners.z);
                float2 q = abs(p) - bounds * 0.5 + radius;
                float2 cornerVec = max(q, 0.0);
                float cornerLength = length(cornerVec);
                float dist = cornerLength + min(max(q.x, q.y), 0.0) - radius;
                float2 edgeNormal = cornerLength > 0.001 ? cornerVec / cornerLength
                    : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
                edgeNormal *= float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
                float inside = max(-dist, 0.0);
                float wall = 1.0 - smoothstep(0.0, bevel, inside);
                float lipMask = 1.0 - smoothstep(0.0, edgeWidth, inside);
                float slope = wall * 0.97;
                float3 normal = float3(edgeNormal * slope, sqrt(max(1.0 - slope * slope, 0.0)));
                float3 light = lightVector;
                float facing = max(dot(normal, light), 0.0);
                float grazing = 1.0 - normal.z;
                float fresnel = 0.025 + 0.975 * grazing * grazing * grazing;
                float lit = max(dot(edgeNormal, -light.xy), 0.0);
                float shadowSide = max(dot(edgeNormal, light.xy), 0.0);
                float spec = facing * facing;
                spec *= spec * spec;
                float lipK = 0.9 + 1.1 * depth;
                float rimLight = lipMask * (0.4 + 0.6 * lit) * lipK;
                float cornerGlint = abs(edgeNormal.x * edgeNormal.y) * lipMask * (0.2 + 0.8 * lit) * 0.9;
                float innerLine = 1.0 - smoothstep(0.0, bevel * 0.22, abs(inside - bevel * 0.35));
                float reflection = clamp(fresnel * 0.22 + wall * spec * 0.5 + rimLight * 0.8
                    + cornerGlint * 0.6 + innerLine * lit * 0.385, 0.0, 0.92);
                float ao = 1.0 - smoothstep(0.0, bevel * 2.0, inside);
                float occlusion = ao * ao * 0.55 * depth;
                float farShade = wall * shadowSide * 1.8 * depth;
                float body = tint.a;
                float alpha = clamp(body + (1.0 - body) * reflection + farShade * 0.5 + occlusion * 0.5, 0.0, 1.0);
                float shade = clamp(1.0 - farShade * 0.55 - occlusion * 0.6, 0.0, 1.0);
                float3 shine = mix(float3(1.0, 0.98, 0.95), float3(0.80, 0.90, 1.0), lit);
                float3 rgb = tint.rgb * body * shade * (1.0 - reflection) + shine * reflection;
                return half4(rgb, alpha);
            }
        """
    }
}

/**
 * Sensor gravitasi untuk kemiringan kaca. Hanya aktif saat [enabled]; sensor dilepas
 * begitu kartu tertutup atau opsi dimatikan.
 */
@Composable
fun rememberOpticalTilt(enabled: Boolean): State<OpticalTilt> {
    val context = LocalContext.current
    val state = remember { mutableStateOf(OpticalTilt.Zero) }
    val renderActive = com.faris.island.core.ScreenState.renderActive.collectAsState().value
    DisposableEffect(enabled, renderActive) {
        if (!enabled || !renderActive) {
            state.value = OpticalTilt.Zero
            return@DisposableEffect onDispose { }
        }
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val filter = OpticalTiltFilter()
        val rotation = displayRotation(context)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val target = opticalTiltFromGravity(event.values[0], event.values[1], rotation)
                val next = filter.update(target, event.timestamp)
                val current = state.value
                // Skip sub-pixel changes: each write invalidates the card's draw pass.
                if (abs(next.x - current.x) > 0.002f || abs(next.y - current.y) > 0.002f) state.value = next
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (manager != null && sensor != null) {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        }
        onDispose {
            manager?.unregisterListener(listener)
            filter.reset()
            state.value = OpticalTilt.Zero
        }
    }
    return state
}

@Suppress("DEPRECATION")
private fun displayRotation(context: Context): Int =
    context.getSystemService(WindowManager::class.java)?.defaultDisplay?.rotation ?: 0
