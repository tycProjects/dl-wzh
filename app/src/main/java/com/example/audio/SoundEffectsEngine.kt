package com.example.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.example.model.SoundEffectPack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

object SoundEffectsEngine {

    enum class SoundAction {
        TOGGLE_ON,
        TOGGLE_OFF,
        SWITCH_NEXT
    }

    private const val SAMPLE_RATE = 44100
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun play(pack: SoundEffectPack, action: SoundAction, volume: Float = 0.85f) {
        if (pack == SoundEffectPack.SILENT || volume <= 0.01f) return
        val clampedVol = volume.coerceIn(0f, 1f)
        scope.launch {
            runCatching {
                val samples = synthesize(pack, action, clampedVol)
                playPcm(samples)
            }
        }
    }

    private fun synthesize(
        pack: SoundEffectPack,
        action: SoundAction,
        volume: Float
    ): ShortArray {
        return when (pack) {
            SoundEffectPack.CYBER_DING -> when (action) {
                SoundAction.TOGGLE_ON -> generateBellDing(freq1 = 1318.5, freq2 = 1760.0, durationMs = 260, volume = volume)
                SoundAction.TOGGLE_OFF -> generateBellDing(freq1 = 987.7, freq2 = 659.2, durationMs = 220, volume = volume)
                SoundAction.SWITCH_NEXT -> generateBellDing(freq1 = 1567.98, freq2 = 2093.0, durationMs = 190, volume = volume)
            }

            SoundEffectPack.TACTICAL_LOCK -> when (action) {
                SoundAction.TOGGLE_ON -> generateDualTone(f1 = 1100.0, f2 = 1650.0, segMs = 55, gapMs = 30, volume = volume)
                SoundAction.TOGGLE_OFF -> generateDualTone(f1 = 1100.0, f2 = 720.0, segMs = 55, gapMs = 30, volume = volume)
                SoundAction.SWITCH_NEXT -> generateDualTone(f1 = 1400.0, f2 = 1850.0, segMs = 42, gapMs = 22, volume = volume)
            }

            SoundEffectPack.LASER_PULSE -> when (action) {
                SoundAction.TOGGLE_ON -> generateSweep(startFreq = 420.0, endFreq = 1900.0, durationMs = 180, volume = volume)
                SoundAction.TOGGLE_OFF -> generateSweep(startFreq = 1600.0, endFreq = 340.0, durationMs = 180, volume = volume)
                SoundAction.SWITCH_NEXT -> generateSweep(startFreq = 900.0, endFreq = 2200.0, durationMs = 130, volume = volume)
            }

            SoundEffectPack.MECH_CLICK -> when (action) {
                SoundAction.TOGGLE_ON -> generateMechClick(baseFreq = 2400.0, pitchTail = 950.0, volume = volume)
                SoundAction.TOGGLE_OFF -> generateMechClick(baseFreq = 1700.0, pitchTail = 520.0, volume = volume)
                SoundAction.SWITCH_NEXT -> generateMechClick(baseFreq = 2800.0, pitchTail = 1200.0, volume = volume)
            }

            SoundEffectPack.ARCADE_CHIME -> when (action) {
                SoundAction.TOGGLE_ON -> generateArpeggio(doubleArrayOf(523.25, 659.25, 1046.5), noteMs = 55, volume = volume)
                SoundAction.TOGGLE_OFF -> generateArpeggio(doubleArrayOf(880.0, 587.33, 392.0), noteMs = 55, volume = volume)
                SoundAction.SWITCH_NEXT -> generateArpeggio(doubleArrayOf(783.99, 1174.66), noteMs = 50, volume = volume)
            }

            SoundEffectPack.SILENT -> ShortArray(0)
        }
    }

    private fun generateBellDing(
        freq1: Double,
        freq2: Double,
        durationMs: Int,
        volume: Float
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        val split = (count * 0.28).toInt()
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val attack = (i / (SAMPLE_RATE * 0.004)).coerceAtMost(1.0)
            val env1 = exp(-14.0 * t)
            val s1 = sin(2.0 * PI * freq1 * t) * 0.7 + sin(2.0 * PI * freq1 * 2.0 * t) * 0.25
            val s2 = if (i >= split) {
                val t2 = (i - split).toDouble() / SAMPLE_RATE
                val env2 = exp(-12.0 * t2)
                (sin(2.0 * PI * freq2 * t2) * 0.75 + sin(2.0 * PI * freq2 * 2.0 * t2) * 0.2) * env2
            } else 0.0
            val mixed = (s1 * env1 * 0.65 + s2 * 0.75) * attack * volume
            out[i] = (mixed.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun generateDualTone(
        f1: Double,
        f2: Double,
        segMs: Int,
        gapMs: Int,
        volume: Float
    ): ShortArray {
        val seg = (SAMPLE_RATE * segMs) / 1000
        val gap = (SAMPLE_RATE * gapMs) / 1000
        val total = seg * 2 + gap
        val out = ShortArray(total)
        for (i in 0 until total) {
            val sample = when {
                i < seg -> {
                    val t = i.toDouble() / SAMPLE_RATE
                    val env = envelope(i, seg)
                    (sin(2.0 * PI * f1 * t) * 0.8 + sin(2.0 * PI * f1 * 1.5 * t) * 0.2) * env
                }
                i >= seg + gap -> {
                    val idx = i - seg - gap
                    val t = idx.toDouble() / SAMPLE_RATE
                    val env = envelope(idx, seg)
                    (sin(2.0 * PI * f2 * t) * 0.8 + sin(2.0 * PI * f2 * 1.5 * t) * 0.2) * env
                }
                else -> 0.0
            }
            out[i] = ((sample * volume).coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun generateSweep(
        startFreq: Double,
        endFreq: Double,
        durationMs: Int,
        volume: Float
    ): ShortArray {
        val count = (SAMPLE_RATE * durationMs) / 1000
        val out = ShortArray(count)
        var phase = 0.0
        for (i in 0 until count) {
            val p = i.toDouble() / count
            val freq = startFreq * (endFreq / startFreq).pow(p)
            phase += 2.0 * PI * freq / SAMPLE_RATE
            val env = envelope(i, count)
            val s = (sin(phase) * 0.75 + sin(phase * 2.0) * 0.2) * env * volume
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun generateMechClick(
        baseFreq: Double,
        pitchTail: Double,
        volume: Float
    ): ShortArray {
        val count = (SAMPLE_RATE * 90) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE
            val snap = sin(2.0 * PI * baseFreq * t) * exp(-95.0 * t)
            val body = sin(2.0 * PI * pitchTail * t) * exp(-48.0 * t)
            val s = (snap * 0.7 + body * 0.5) * volume
            out[i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
        }
        return out
    }

    private fun generateArpeggio(
        freqs: DoubleArray,
        noteMs: Int,
        volume: Float
    ): ShortArray {
        val noteLen = (SAMPLE_RATE * noteMs) / 1000
        val out = ShortArray(noteLen * freqs.size)
        for (n in freqs.indices) {
            val f = freqs[n]
            for (i in 0 until noteLen) {
                val t = i.toDouble() / SAMPLE_RATE
                val env = envelope(i, noteLen)
                // Soft square-like harmonic blend
                val s = (sin(2.0 * PI * f * t) * 0.7 + sin(2.0 * PI * f * 3.0 * t) * 0.22) * env * volume * 0.8
                out[n * noteLen + i] = (s.coerceIn(-1.0, 1.0) * Short.MAX_VALUE).toInt().toShort()
            }
        }
        return out
    }

    private fun envelope(index: Int, total: Int): Double {
        val attack = (total * 0.08).coerceAtLeast(1.0)
        val release = (total * 0.35).coerceAtLeast(1.0)
        return when {
            index < attack -> index / attack
            index > total - release -> ((total - index) / release).coerceAtLeast(0.0)
            else -> 1.0
        }
    }

    private fun playPcm(samples: ShortArray) {
        if (samples.isEmpty()) return
        val byteBufferSize = samples.size * 2
        val minBuf = AudioTrack.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setTransferMode(AudioTrack.MODE_STATIC)
            .setBufferSizeInBytes(maxOf(byteBufferSize, minBuf))
            .build()

        track.write(samples, 0, samples.size)
        track.play()
        val durationMs = (samples.size * 1000L) / SAMPLE_RATE + 120L
        Thread.sleep(durationMs)
        runCatching {
            track.stop()
            track.release()
        }
    }
}
