package com.example.media

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.example.model.AudioTrackItem
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

/**
 * Mixes multiple active audio tracks (e.g., background music + voiceover) into a single
 * 44.1kHz stereo PCM WAV file so CompositionPlayer strictly receives only ONE audio sequence
 * (avoiding Media3 CompositionPlayer multi-audio-sequence crash).
 */
object AudioMixerHelper {

    private const val TARGET_SAMPLE_RATE = 44100
    private const val TARGET_CHANNELS = 2

    fun mixTracksToWav(
        context: Context,
        tracks: List<AudioTrackItem>,
        totalDurationMs: Long
    ): File? {
        if (tracks.isEmpty() || totalDurationMs <= 0L) return null
        val targetDurationMs = totalDurationMs.coerceIn(500L, 180_000L)
        val totalFrames = ((targetDurationMs * TARGET_SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
        val mixBuffer = IntArray(totalFrames * TARGET_CHANNELS)

        var mixedAny = false
        for (track in tracks) {
            val decoded = decodeTrackToStereoPcm(track, targetDurationMs) ?: continue
            val len = min(mixBuffer.size, decoded.size)
            for (i in 0 until len) {
                mixBuffer[i] += decoded[i].toInt()
            }
            mixedAny = true
        }
        if (!mixedAny) return null

        val cacheDir = File(context.cacheDir, "mixed_audio").apply { mkdirs() }
        cacheDir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 300_000L }?.forEach { it.delete() }
        val wavFile = File(cacheDir, "mix_${System.currentTimeMillis()}.wav")

        val pcmByteSize = mixBuffer.size * 2
        val byteBuf = ByteBuffer.allocate(44 + pcmByteSize).order(ByteOrder.LITTLE_ENDIAN)
        // Standard 44-byte RIFF/WAVE PCM header
        byteBuf.put("RIFF".toByteArray(Charsets.US_ASCII))
        byteBuf.putInt(36 + pcmByteSize)
        byteBuf.put("WAVE".toByteArray(Charsets.US_ASCII))
        byteBuf.put("fmt ".toByteArray(Charsets.US_ASCII))
        byteBuf.putInt(16)
        byteBuf.putShort(1) // PCM
        byteBuf.putShort(TARGET_CHANNELS.toShort())
        byteBuf.putInt(TARGET_SAMPLE_RATE)
        byteBuf.putInt(TARGET_SAMPLE_RATE * TARGET_CHANNELS * 2)
        byteBuf.putShort((TARGET_CHANNELS * 2).toShort())
        byteBuf.putShort(16)
        byteBuf.put("data".toByteArray(Charsets.US_ASCII))
        byteBuf.putInt(pcmByteSize)

        for (sample in mixBuffer) {
            val clamped = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            byteBuf.putShort(clamped)
        }

        return try {
            FileOutputStream(wavFile).use { it.write(byteBuf.array()) }
            wavFile
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeTrackToStereoPcm(
        track: AudioTrackItem,
        targetDurationMs: Long
    ): ShortArray? {
        val file = File(track.filePath)
        if (!file.exists()) return null

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(file.absolutePath)
            var audioIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioIdx = i
                    format = f
                    break
                }
            }
            if (audioIdx < 0 || format == null) return null
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            extractor.selectTrack(audioIdx)
            if (track.trimStartMs > 0L) {
                extractor.seekTo(track.trimStartMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            var srcRate = if (format.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else TARGET_SAMPLE_RATE
            var srcChannels = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1
            var pcmEncoding = if (format.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                format.getInteger(MediaFormat.KEY_PCM_ENCODING)
            } else AudioFormat.ENCODING_PCM_16BIT

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val info = MediaCodec.BufferInfo()
            val decodedSegment = ArrayList<Short>(44100 * 4)
            var inputDone = false
            var outputDone = false
            val trimStartUs = track.trimStartMs * 1000L
            val trimEndUs = track.trimEndMs * 1000L
            val maxSourceFrames = ((track.effectiveDurationMs * TARGET_SAMPLE_RATE) / 1000L).toInt()

            while (!outputDone && decodedSegment.size < maxSourceFrames * TARGET_CHANNELS) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(5000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)
                        if (buf == null) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val size = extractor.readSampleData(buf, 0)
                            val pts = extractor.sampleTime
                            if (size < 0 || pts > trimEndUs) {
                                codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIdx, 0, size, pts, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(info, 5000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0 && info.presentationTimeUs >= trimStartUs - 20_000L) {
                        val dup = outBuf.duplicate().order(ByteOrder.LITTLE_ENDIAN)
                        dup.position(info.offset)
                        dup.limit(info.offset + info.size)
                        appendResampledStereo(
                            buffer = dup,
                            srcRate = srcRate,
                            srcChannels = srcChannels,
                            pcmEncoding = pcmEncoding,
                            dest = decodedSegment
                        )
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val outFmt = codec.outputFormat
                    if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                        srcRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                    }
                    if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                        srcChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    }
                    if (outFmt.containsKey(MediaFormat.KEY_PCM_ENCODING)) {
                        pcmEncoding = outFmt.getInteger(MediaFormat.KEY_PCM_ENCODING)
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    break
                }
            }

            if (decodedSegment.isEmpty()) return null

            val totalFrames = ((targetDurationMs * TARGET_SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
            val result = ShortArray(totalFrames * TARGET_CHANNELS)
            val segLen = decodedSegment.size
            val limit = if (track.loopToFill) result.size else min(result.size, segLen)
            val gainBase = track.volume.coerceIn(0f, 1.5f)

            for (i in 0 until limit) {
                val frameIdx = i / TARGET_CHANNELS
                val timeMs = (frameIdx * 1000L) / TARGET_SAMPLE_RATE
                var env = 1f
                if (track.fadeInMs > 0L && timeMs < track.fadeInMs) {
                    env = min(env, timeMs.toFloat() / track.fadeInMs.toFloat())
                }
                if (track.fadeOutMs > 0L && targetDurationMs > track.fadeOutMs) {
                    val rem = targetDurationMs - timeMs
                    if (rem < track.fadeOutMs) {
                        env = min(env, (rem.toFloat() / track.fadeOutMs.toFloat()).coerceAtLeast(0f))
                    }
                }
                val s = decodedSegment[i % segLen] * gainBase * env
                result[i] = s.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            result
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun appendResampledStereo(
        buffer: ByteBuffer,
        srcRate: Int,
        srcChannels: Int,
        pcmEncoding: Int,
        dest: ArrayList<Short>
    ) {
        val ch = srcChannels.coerceIn(1, 2)
        val rawFrames = ArrayList<Pair<Short, Short>>()
        when (pcmEncoding) {
            AudioFormat.ENCODING_PCM_FLOAT -> {
                while (buffer.remaining() >= 4 * ch) {
                    val l = (buffer.float.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                    val r = if (ch == 2) (buffer.float.coerceIn(-1f, 1f) * 32767f).toInt().toShort() else l
                    rawFrames.add(l to r)
                }
            }
            else -> {
                while (buffer.remaining() >= 2 * ch) {
                    val l = buffer.short
                    val r = if (ch == 2) buffer.short else l
                    rawFrames.add(l to r)
                }
            }
        }
        if (rawFrames.isEmpty()) return
        if (srcRate == TARGET_SAMPLE_RATE) {
            for ((l, r) in rawFrames) {
                dest.add(l)
                dest.add(r)
            }
        } else {
            val outCount = ((rawFrames.size.toLong() * TARGET_SAMPLE_RATE) / srcRate.coerceAtLeast(8000)).toInt().coerceAtLeast(1)
            for (i in 0 until outCount) {
                val srcIdx = ((i.toLong() * rawFrames.size) / outCount).toInt().coerceIn(0, rawFrames.lastIndex)
                val (l, r) = rawFrames[srcIdx]
                dest.add(l)
                dest.add(r)
            }
        }
    }
}
