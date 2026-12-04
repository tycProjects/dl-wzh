package com.modwanz.wanzify.ui.common

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates a unique, mood-aware ambient background for every individual song.
 * Combines mood-classified gradients (Romantic, Sad, Energetic, Chill), deterministic per-song
 * orb coordinates, subtle floating particles, and smooth 550ms crossfade transitions.
 */
class DynamicLyricsBackgroundView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class SongMood { ROMANTIC, SAD, ENERGETIC, CHILL }

    data class SongVisualTheme(
        val mood: SongMood,
        val topColor: Int,
        val midColor: Int,
        val bottomColor: Int,
        val orb1Color: Int,
        val orb2Color: Int,
        val accentColor: Int,
        val speedFactor: Float,
        val seed: Int
    )

    private data class Particle(
        val xFrac: Float,
        val yFrac: Float,
        val radiusDp: Float,
        val speed: Float,
        val phase: Float,
        val alpha: Int
    )

    private var currentTheme: SongVisualTheme = generateTheme("default", "WANZIFY", "")
    private var previousTheme: SongVisualTheme? = null
    private var crossfadeFraction: Float = 1f
    private var phase: Float = 0f
    private var isPlaying: Boolean = true
    private var particles: List<Particle> = emptyList()

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private var phaseAnimator: ValueAnimator? = null
    private var fadeAnimator: ValueAnimator? = null

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        particles = buildParticles(currentTheme.seed)
    }

    fun applyTrack(trackId: String, title: String, artist: String): Int {
        val nextTheme = generateTheme(trackId, title, artist)
        if (nextTheme.seed == currentTheme.seed) return currentTheme.accentColor

        previousTheme = currentTheme
        currentTheme = nextTheme
        particles = buildParticles(nextTheme.seed)

        fadeAnimator?.cancel()
        crossfadeFraction = 0f
        fadeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 550L
            addUpdateListener {
                crossfadeFraction = it.animatedValue as Float
                invalidate()
            }
            start()
        }
        return currentTheme.accentColor
    }

    fun setPlaying(playing: Boolean) {
        isPlaying = playing
        if (playing) startAmbientLoop() else phaseAnimator?.pause()
    }

    private fun startAmbientLoop() {
        if (!isAttachedToWindow) return
        if (phaseAnimator == null) {
            phaseAnimator = ValueAnimator.ofFloat(0f, (2.0 * PI).toFloat()).apply {
                duration = 14000L
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    phase = it.animatedValue as Float
                    invalidate()
                }
                start()
            }
        } else if (phaseAnimator?.isPaused == true) {
            phaseAnimator?.resume()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (isPlaying) startAmbientLoop()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        phaseAnimator?.cancel()
        phaseAnimator = null
        fadeAnimator?.cancel()
        fadeAnimator = null
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val prev = previousTheme
        val topC = if (prev != null && crossfadeFraction < 1f) blendColor(prev.topColor, currentTheme.topColor, crossfadeFraction) else currentTheme.topColor
        val midC = if (prev != null && crossfadeFraction < 1f) blendColor(prev.midColor, currentTheme.midColor, crossfadeFraction) else currentTheme.midColor
        val botC = if (prev != null && crossfadeFraction < 1f) blendColor(prev.bottomColor, currentTheme.bottomColor, crossfadeFraction) else currentTheme.bottomColor
        val orb1C = if (prev != null && crossfadeFraction < 1f) blendColor(prev.orb1Color, currentTheme.orb1Color, crossfadeFraction) else currentTheme.orb1Color
        val orb2C = if (prev != null && crossfadeFraction < 1f) blendColor(prev.orb2Color, currentTheme.orb2Color, crossfadeFraction) else currentTheme.orb2Color

        bgPaint.shader = LinearGradient(0f, 0f, w * 0.3f, h, intArrayOf(topC, midC, botC), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        val speed = currentTheme.speedFactor
        val seedAngle = (abs(currentTheme.seed) % 360) * (PI / 180.0)
        val orb1X = w * (0.28f + 0.24f * cos(phase * speed + seedAngle).toFloat())
        val orb1Y = h * (0.26f + 0.18f * sin(phase * speed + seedAngle).toFloat())
        val orb1R = w * 0.72f
        orbPaint.shader = RadialGradient(orb1X, orb1Y, orb1R, orb1C, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(orb1X, orb1Y, orb1R, orbPaint)

        val orb2X = w * (0.72f + 0.22f * sin(phase * speed * 0.85f + seedAngle).toFloat())
        val orb2Y = h * (0.70f + 0.16f * cos(phase * speed * 0.85f + seedAngle).toFloat())
        val orb2R = w * 0.68f
        orbPaint.shader = RadialGradient(orb2X, orb2Y, orb2R, orb2C, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        canvas.drawCircle(orb2X, orb2Y, orb2R, orbPaint)

        val density = resources.displayMetrics.density
        particles.forEach { p ->
            val px = ((p.xFrac + 0.04f * sin(phase * p.speed + p.phase).toFloat()) * w)
            val py = ((p.yFrac - 0.05f * cos(phase * p.speed * 0.7f + p.phase).toFloat()) * h)
            particlePaint.color = Color.argb(p.alpha, 255, 255, 255)
            canvas.drawCircle(px, py, p.radiusDp * density, particlePaint)
        }
    }

    private fun buildParticles(seed: Int): List<Particle> {
        val rng = Random(seed)
        return List(16) {
            Particle(
                xFrac = rng.nextFloat(),
                yFrac = rng.nextFloat(),
                radiusDp = 1.4f + rng.nextFloat() * 2.4f,
                speed = 0.6f + rng.nextFloat() * 0.9f,
                phase = rng.nextFloat() * 6.28f,
                alpha = 20 + rng.nextInt(38)
            )
        }
    }

    private fun blendColor(from: Int, to: Int, ratio: Float): Int {
        val inv = 1f - ratio
        return Color.argb(
            (Color.alpha(from) * inv + Color.alpha(to) * ratio).toInt(),
            (Color.red(from) * inv + Color.red(to) * ratio).toInt(),
            (Color.green(from) * inv + Color.green(to) * ratio).toInt(),
            (Color.blue(from) * inv + Color.blue(to) * ratio).toInt()
        )
    }

    companion object {
        fun generateTheme(trackId: String, title: String, artist: String): SongVisualTheme {
            val combined = "$title $artist".lowercase()
            val seed = (trackId + "|" + title).hashCode()
            val hueJitter = ((abs(seed) % 28) - 14).toFloat()

            val mood = when {
                listOf("love", "heart", "kiss", "forever", "dandelion", "darling", "baby", "cinta", "sayang", "romantis", "kasih", "peluk").any { it in combined } -> SongMood.ROMANTIC
                listOf("sad", "cry", "tear", "broken", "alone", "wreck", "hurt", "goodbye", "rain", "luka", "sedih", "rindu", "pergi", "hilang").any { it in combined } -> SongMood.SAD
                listOf("dance", "party", "remix", "dj", "bass", "fire", "rock", "beat", "synthwave", "neon", "electric", "rizz", "fast", "club", "edm").any { it in combined } -> SongMood.ENERGETIC
                listOf("lofi", "lo-fi", "chill", "ambient", "focus", "acoustic", "jazz", "sleep", "santai", "senja", "kopi", "calm").any { it in combined } -> SongMood.CHILL
                else -> SongMood.values()[abs(seed) % SongMood.values().size]
            }

            return when (mood) {
                SongMood.ROMANTIC -> SongVisualTheme(
                    mood = mood,
                    topColor = hsvColor(332f + hueJitter, 0.55f, 0.22f),
                    midColor = hsvColor(295f + hueJitter, 0.52f, 0.16f),
                    bottomColor = hsvColor(255f + hueJitter, 0.50f, 0.11f),
                    orb1Color = hsvColorAlpha(340f + hueJitter, 0.72f, 0.75f, 115),
                    orb2Color = hsvColorAlpha(24f + hueJitter, 0.65f, 0.72f, 85),
                    accentColor = hsvColor(335f + hueJitter, 0.65f, 0.90f),
                    speedFactor = 0.85f,
                    seed = seed
                )
                SongMood.SAD -> SongVisualTheme(
                    mood = mood,
                    topColor = hsvColor(224f + hueJitter, 0.58f, 0.19f),
                    midColor = hsvColor(238f + hueJitter, 0.52f, 0.14f),
                    bottomColor = hsvColor(246f + hueJitter, 0.55f, 0.09f),
                    orb1Color = hsvColorAlpha(212f + hueJitter, 0.68f, 0.65f, 105),
                    orb2Color = hsvColorAlpha(252f + hueJitter, 0.58f, 0.55f, 95),
                    accentColor = hsvColor(210f + hueJitter, 0.60f, 0.85f),
                    speedFactor = 0.55f,
                    seed = seed
                )
                SongMood.ENERGETIC -> SongVisualTheme(
                    mood = mood,
                    topColor = hsvColor(272f + hueJitter, 0.68f, 0.25f),
                    midColor = hsvColor(250f + hueJitter, 0.62f, 0.17f),
                    bottomColor = hsvColor(225f + hueJitter, 0.65f, 0.11f),
                    orb1Color = hsvColorAlpha(288f + hueJitter, 0.82f, 0.85f, 130),
                    orb2Color = hsvColorAlpha(194f + hueJitter, 0.80f, 0.80f, 105),
                    accentColor = hsvColor(276f + hueJitter, 0.72f, 0.96f),
                    speedFactor = 1.45f,
                    seed = seed
                )
                SongMood.CHILL -> SongVisualTheme(
                    mood = mood,
                    topColor = hsvColor(192f + hueJitter, 0.55f, 0.20f),
                    midColor = hsvColor(222f + hueJitter, 0.52f, 0.14f),
                    bottomColor = hsvColor(248f + hueJitter, 0.52f, 0.10f),
                    orb1Color = hsvColorAlpha(176f + hueJitter, 0.65f, 0.68f, 105),
                    orb2Color = hsvColorAlpha(256f + hueJitter, 0.55f, 0.68f, 95),
                    accentColor = hsvColor(180f + hueJitter, 0.58f, 0.86f),
                    speedFactor = 0.70f,
                    seed = seed
                )
            }
        }

        private fun hsvColor(hue: Float, sat: Float, value: Float): Int {
            val h = ((hue % 360f) + 360f) % 360f
            return Color.HSVToColor(floatArrayOf(h, sat, value))
        }

        private fun hsvColorAlpha(hue: Float, sat: Float, value: Float, alpha: Int): Int {
            val h = ((hue % 360f) + 360f) % 360f
            return Color.HSVToColor(alpha, floatArrayOf(h, sat, value))
        }
    }
}
