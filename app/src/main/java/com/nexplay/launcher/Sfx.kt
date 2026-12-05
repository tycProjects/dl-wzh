package com.nexplay.launcher

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin

/**
 * Sonidos de navegación ORIGINALES, sintetizados en código (sin archivos de audio de terceros).
 * Cada sonido es un barrido sinusoidal corto con envolvente de decaimiento.
 */
object Sfx {
    @Volatile var enabled = true
    private const val RATE = 22050
    private val cache = HashMap<String, ShortArray>()
    private var last = 0L

    private fun seg(f1: Double, f2: Double, ms: Int, vol: Double): ShortArray {
        val n = RATE * ms / 1000
        var phase = 0.0
        return ShortArray(n) { i ->
            val f = f1 + (f2 - f1) * i / n
            phase += 2 * PI * f / RATE
            val env = vol * exp(-4.0 * i / n) * min(1.0, i / (RATE * 0.003))
            (sin(phase) * env * Short.MAX_VALUE).toInt().toShort()
        }
    }

    private fun data(k: String) = cache.getOrPut(k) {
        when (k) {
            "move" -> seg(980.0, 760.0, 45, 0.22)
            "tab" -> seg(700.0, 920.0, 70, 0.25)
            "ok" -> seg(520.0, 560.0, 70, 0.28) + seg(780.0, 800.0, 110, 0.28)
            else -> seg(620.0, 380.0, 100, 0.25) // back
        }
    }

    private fun play(k: String) {
        if (!enabled) return
        val now = System.currentTimeMillis()
        if (now - last < 35) return
        last = now
        runCatching {
            val d = data(k)
            val t = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
                )
                .setAudioFormat(
                    AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()
                )
                .setBufferSizeInBytes(d.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC).build()
            t.write(d, 0, d.size)
            t.setNotificationMarkerPosition(d.size)
            t.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
                override fun onMarkerReached(a: AudioTrack?) { a?.release() }
                override fun onPeriodicNotification(a: AudioTrack?) {}
            })
            t.play()
        }
    }

    fun move() = play("move")
    fun tab() = play("tab")
    fun ok() = play("ok")
    fun back() = play("back")
}
