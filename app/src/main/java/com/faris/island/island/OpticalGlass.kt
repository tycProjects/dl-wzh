package com.faris.island.island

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
    tilt: () -> OpticalTilt = { OpticalTilt.Zero },
): Modifier = composed {
    val lens = remember {
        if (Build.VERSION.SDK_INT >= 33) try { OpticalLensShader() } catch (_: Throwable) { null }
        else null
    }
    val alpha = bodyAlpha.coerceIn(0f, 1f)
    drawWithCache {
        val geometry = OpticalGeometry(size.width, size.height, 1.dp.toPx())
        val outline = shape.createOutline(size, layoutDirection, this)
        val path = when (outline) {
            is Outline.Generic -> outline.path
            is Outline.Rounded -> Path().apply { addRoundRect(outline.roundRect) }
            is Outline.Rectangle -> Path().apply { addRect(outline.rect) }
        }
        if (Build.VERSION.SDK_INT >= 33 && lens != null && outline is Outline.Rounded) {
            lens.configure(size, outline, body, alpha, geometry.lensWidth, geometry.lip)
            return@drawWithCache onDrawWithContent {
                if (geometry.valid) {
                    val direction = tilt()
                    geometry.update(direction.x, direction.y)
                    clipPath(path) {
                        if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
                            lens.update(geometry)
                            drawRect(lens)
                        } else {
                            drawStaticRim(outline, body, alpha, geometry)
                        }
                    }
                }
                drawContent()
            }
        }
        onDrawWithContent {
            if (geometry.valid) {
                clipPath(path) { drawStaticRim(outline, body, alpha, geometry) }
            }
            drawContent()
        }
    }
}

/** Jalur tanpa shader: kabut, veil ringan, dan rim dengan gradasi tetap. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStaticRim(
    outline: Outline,
    body: Color,
    alpha: Float,
    geometry: OpticalGeometry,
) {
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
        end = Offset(size.width, size.height),
    )
    drawRect(body.copy(alpha = alpha))
    drawRect(veil)
    drawOutline(outline, rim, style = Stroke(width = geometry.innerRim))
    drawOutline(outline, rim, alpha = 0.9f, style = Stroke(width = geometry.lip))
}

/** Dibuat satu kali per kartu; hanya uniform yang diperbarui setiap frame. */
@RequiresApi(33)
private class OpticalLensShader : ShaderBrush() {
    private val lens = RuntimeShader(SOURCE)
    override fun createShader(size: Size): Shader = lens

    fun configure(size: Size, outline: Outline.Rounded, body: Color, alpha: Float, bevel: Float, edge: Float) {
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
            uniform float3 lightVector;
            half4 main(float2 xy) {
                float2 p = xy - bounds * 0.5;
                float radius = p.x < 0.0 ? (p.y < 0.0 ? corners.x : corners.w)
                                         : (p.y < 0.0 ? corners.y : corners.z);
                float2 q = abs(p) - bounds * 0.5 + radius;
                float2 corner = max(q, 0.0);
                float cornerLength = length(corner);
                float dist = cornerLength + min(max(q.x, q.y), 0.0) - radius;
                float2 edgeNormal = cornerLength > 0.001 ? corner / cornerLength
                    : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
                edgeNormal *= float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
                float wall = 1.0 - smoothstep(0.0, bevel, max(-dist, 0.0));
                float lipMask = 1.0 - smoothstep(0.0, edgeWidth, max(-dist, 0.0));
                float slope = wall * 0.97;
                float3 normal = float3(edgeNormal * slope, sqrt(max(1.0 - slope * slope, 0.0)));
                float3 light = lightVector;
                float facing = max(dot(normal, light), 0.0);
                float grazing = 1.0 - normal.z;
                float fresnel = 0.025 + 0.975 * grazing * grazing * grazing;
                float3 bentLight = refract(-light, normal, 0.68493);
                float focus = max(dot(edgeNormal, -light.xy), 0.0);
                float inner = smoothstep(0.08, 0.38, wall) * (1.0 - smoothstep(0.55, 0.96, wall));
                float caustic = inner * focus * focus * (0.3 + 0.7 * abs(bentLight.z));
                float specular = facing * facing;
                specular *= specular * specular;
                float reflection = clamp(fresnel * (0.20 + specular * 0.60)
                    + wall * specular * 0.36 + caustic * 0.34
                    + lipMask * (0.22 + specular * 0.45), 0.0, 0.86);
                float dispersion = wall * (1.0 - wall) * 0.12;
                float3 shine = mix(float3(1.0, 0.98, 0.95), float3(0.72, 0.86, 1.0), focus);
                shine += float3(dispersion, 0.0, -dispersion) * edgeNormal.x;
                float shadow = inner * (1.0 - focus) * 0.045;
                float alpha = tint.a + (1.0 - tint.a) * reflection;
                float3 rgb = tint.rgb * tint.a * (1.0 - reflection) * (1.0 - shadow)
                    + clamp(shine, 0.0, 1.0) * reflection;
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
    DisposableEffect(enabled) {
        if (!enabled) {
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
