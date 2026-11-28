package com.minikraft.game

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.sin

/** Efek suara dibuat prosedural (tanpa file audio). */
class Sfx {
    companion object {
        const val STEP_SOFT = 0; const val STEP_HARD = 1; const val BREAK = 2; const val PLACE = 3; const val HURT = 4
        const val PICKUP = 5; const val SPLASH = 6; const val MOO = 7; const val GROAN = 8; const val HIT = 9
        private const val RATE = 22050
    }
    private val tr = arrayOfNulls<AudioTrack>(10)

    init {
        mk(STEP_SOFT, noise(0.08f, 0.15f, 0.35f)); mk(STEP_HARD, noise(0.06f, 0.45f, 0.45f))
        mk(BREAK, noise(0.18f, 0.35f, 0.7f)); mk(PLACE, noise(0.09f, 0.1f, 0.6f))
        mk(HURT, tone(220f, 90f, 0.25f, 0.6f, 0.3f)); mk(PICKUP, tone(600f, 1000f, 0.12f, 0.35f, 0f))
        mk(SPLASH, noise(0.25f, 0.3f, 0.5f)); mk(MOO, tone(130f, 90f, 0.7f, 0.5f, 0.1f))
        mk(GROAN, tone(90f, 55f, 0.8f, 0.5f, 0.25f)); mk(HIT, tone(160f, 60f, 0.12f, 0.6f, 0.5f))
    }

    private fun noise(dur: Float, lp: Float, vol: Float): ShortArray {
        val n = (RATE * dur).toInt(); val out = ShortArray(n); var prev = 0f
        for (i in 0 until n) {
            val w = Math.random().toFloat() * 2f - 1f
            prev += (w - prev) * lp
            val env = 1f - i / n.toFloat()
            out[i] = (prev * env * env * vol * 32767f * 2f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun tone(f0: Float, f1: Float, dur: Float, vol: Float, nm: Float): ShortArray {
        val n = (RATE * dur).toInt(); val out = ShortArray(n); var ph = 0f
        for (i in 0 until n) {
            val k = i / n.toFloat()
            ph += 2f * PIF * (f0 + (f1 - f0) * k) / RATE
            val s = sin(ph) * (1f - nm) + (Math.random().toFloat() * 2f - 1f) * nm
            out[i] = (s * (1f - k) * vol * 32767f).toInt().toShort()
        }
        return out
    }

    private fun mk(id: Int, data: ShortArray) {
        try {
            val t = AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
                .setAudioFormat(AudioFormat.Builder().setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(RATE).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                .setBufferSizeInBytes(data.size * 2).setTransferMode(AudioTrack.MODE_STATIC).build()
            t.write(data, 0, data.size)
            tr[id] = t
        } catch (_: Exception) {}
    }

    fun play(id: Int) {
        try { tr[id]?.let { it.stop(); it.reloadStaticData(); it.play() } } catch (_: Exception) {}
    }
}
