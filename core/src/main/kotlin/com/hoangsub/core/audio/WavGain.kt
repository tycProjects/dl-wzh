package com.hoangsub.core.audio

import kotlin.math.roundToInt

/**
 * Tăng/giảm âm lượng file WAV PCM 16-bit do Android TTS tạo ra.
 * Chỉ sửa phần samples, giữ nguyên header và các chunk khác.
 */
object WavGain {

    fun applyGain(wav: ByteArray, gain: Float): ByteArray {
        require(gain.isFinite() && gain > 0f) { "Hệ số âm lượng không hợp lệ." }
        require(wav.size >= 44) { "Tệp WAV quá nhỏ." }
        require(readAscii(wav, 0, 4) == "RIFF" && readAscii(wav, 8, 4) == "WAVE") {
            "Không phải tệp WAV hợp lệ."
        }

        var offset = 12
        var audioFormat = -1
        var channels = 0
        var bitsPerSample = 0
        var dataStart = -1
        var dataSize = 0

        while (offset + 8 <= wav.size) {
            val id = readAscii(wav, offset, 4)
            val size = readIntLe(wav, offset + 4)
            val body = offset + 8
            if (size < 0 || body + size > wav.size) break
            when (id) {
                "fmt " -> {
                    if (size >= 16) {
                        audioFormat = readShortLe(wav, body)
                        channels = readShortLe(wav, body + 2)
                        bitsPerSample = readShortLe(wav, body + 14)
                    }
                }
                "data" -> {
                    dataStart = body
                    dataSize = size
                }
            }
            offset = body + size + (size and 1)
            if (dataStart >= 0 && audioFormat >= 0) break
        }

        require(audioFormat == 1) { "Chỉ hỗ trợ WAV PCM không nén." }
        require(channels > 0) { "Số kênh WAV không hợp lệ." }
        require(bitsPerSample == 16) { "Chỉ hỗ trợ WAV 16-bit." }
        require(dataStart >= 0 && dataSize > 0) { "Không tìm thấy dữ liệu WAV." }
        if (gain == 1f) return wav.copyOf()

        val output = wav.copyOf()
        val end = (dataStart + dataSize).coerceAtMost(output.size)
        var index = dataStart
        while (index + 1 < end) {
            val sample = readShortLe(output, index)
            val scaled = (sample * gain).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            output[index] = (scaled and 0xFF).toByte()
            output[index + 1] = ((scaled shr 8) and 0xFF).toByte()
            index += 2
        }
        return output
    }

    private fun readAscii(bytes: ByteArray, offset: Int, length: Int): String =
        String(bytes, offset, length, Charsets.US_ASCII)

    private fun readIntLe(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    private fun readShortLe(bytes: ByteArray, offset: Int): Int =
        ((bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8))
            .toShort()
            .toInt()
}
