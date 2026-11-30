package com.example.media

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

@OptIn(UnstableApi::class)
class VolumeAudioProcessor(
    private val volume: Float,
    private val fadeInMs: Long = 0L,
    private val fadeOutMs: Long = 0L,
    private val totalDurationMs: Long = 0L
) : BaseAudioProcessor() {

    private var processedFrames: Long = 0L

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT &&
            inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT
        ) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun onFlush(streamMetadata: androidx.media3.common.audio.AudioProcessor.StreamMetadata) {
        processedFrames = 0L
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outBuffer = replaceOutputBuffer(remaining).apply {
            order(inputBuffer.order())
        }
        val baseGain = volume.coerceIn(0f, 2f)
        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)

        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> {
                var sampleIndex = 0
                while (inputBuffer.remaining() >= 2) {
                    val frameIndex = processedFrames + (sampleIndex / channels)
                    val timeMs = (frameIndex * 1000L) / sampleRate
                    val gain = baseGain * envelopeGain(timeMs)
                    val sample = inputBuffer.short
                    val scaled = (sample * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                    outBuffer.putShort(scaled)
                    sampleIndex++
                }
                processedFrames += sampleIndex / channels
            }
            C.ENCODING_PCM_FLOAT -> {
                var sampleIndex = 0
                while (inputBuffer.remaining() >= 4) {
                    val frameIndex = processedFrames + (sampleIndex / channels)
                    val timeMs = (frameIndex * 1000L) / sampleRate
                    val gain = baseGain * envelopeGain(timeMs)
                    val sample = inputBuffer.float
                    val scaled = (sample * gain).coerceIn(-1f, 1f)
                    outBuffer.putFloat(scaled)
                    sampleIndex++
                }
                processedFrames += sampleIndex / channels
            }
            else -> {
                outBuffer.put(inputBuffer)
            }
        }
        outBuffer.flip()
    }

    private fun envelopeGain(timeMs: Long): Float {
        var factor = 1f
        if (fadeInMs > 0L && timeMs < fadeInMs) {
            factor = minOf(factor, (timeMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f))
        }
        if (fadeOutMs > 0L && totalDurationMs > fadeOutMs) {
            val remaining = totalDurationMs - timeMs
            if (remaining < fadeOutMs) {
                factor = minOf(factor, (remaining.toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f))
            }
        }
        return factor
    }
}
