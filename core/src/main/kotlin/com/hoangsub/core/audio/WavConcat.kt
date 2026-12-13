package com.hoangsub.core.audio

/**
 * Đọc/ghép các tệp WAV PCM 16-bit. Dùng khi TTS phải chia văn bản dài
 * thành nhiều đoạn rồi ghép lại thành một tệp duy nhất.
 */
object WavConcat {

    data class Format(
        val sampleRate: Int,
        val channels: Int,
        val bitsPerSample: Int,
        val dataOffset: Int,
        val dataSize: Int,
    )

    fun parse(wav: ByteArray): Format? {
        if (wav.size < 44) return null
        if (readAscii(wav, 0, 4) != "RIFF" || readAscii(wav, 8, 4) != "WAVE") return null
        var offset = 12
        var sampleRate = 0
        var channels = 0
        var bits = 0
        var dataOffset = -1
        var dataSize = 0
        while (offset + 8 <= wav.size) {
            val id = readAscii(wav, offset, 4)
            val size = readIntLe(wav, offset + 4)
            val body = offset + 8
            if (size < 0 || body + size > wav.size) {
                if (id == "data") {
                    dataOffset = body
                    dataSize = wav.size - body
                }
                break
            }
            when (id) {
                "fmt " -> {
                    if (size >= 16) {
                        channels = readShortLe(wav, body + 2)
                        sampleRate = readIntLe(wav, body + 4)
                        bits = readShortLe(wav, body + 14)
                    }
                }
                "data" -> {
                    dataOffset = body
                    dataSize = size
                    break
                }
            }
            offset = body + size + (size and 1)
        }
        if (dataOffset < 0 || sampleRate <= 0 || channels <= 0) return null
        return Format(sampleRate, channels, bits, dataOffset, dataSize)
    }

    fun concat(parts: List<ByteArray>): ByteArray {
        require(parts.isNotEmpty()) { "Không có đoạn âm thanh để ghép." }
        val formats = parts.map { parse(it) ?: throw IllegalArgumentException("Tệp WAV không hợp lệ.") }
        val first = formats.first()
        require(first.bitsPerSample == 16) { "Chỉ ghép được WAV 16-bit." }
        formats.forEach {
            require(it.sampleRate == first.sampleRate && it.channels == first.channels) {
                "Các đoạn âm thanh có định dạng khác nhau, không ghép được."
            }
        }
        val totalData = formats.sumOf { it.dataSize }
        val out = java.io.ByteArrayOutputStream(44 + totalData)
        writeAscii(out, "RIFF")
        writeIntLe(out, 36 + totalData)
        writeAscii(out, "WAVE")
        writeAscii(out, "fmt ")
        writeIntLe(out, 16)
        writeShortLe(out, 1)
        writeShortLe(out, first.channels)
        writeIntLe(out, first.sampleRate)
        writeIntLe(out, first.sampleRate * first.channels * 2)
        writeShortLe(out, first.channels * 2)
        writeShortLe(out, 16)
        writeAscii(out, "data")
        writeIntLe(out, totalData)
        parts.forEachIndexed { index, bytes ->
            val format = formats[index]
            out.write(bytes, format.dataOffset, format.dataSize)
        }
        return out.toByteArray()
    }

    fun durationMs(wav: ByteArray): Long {
        val format = parse(wav) ?: return 0
        if (format.sampleRate <= 0 || format.channels <= 0) return 0
        val bytesPerSecond = format.sampleRate * format.channels * (format.bitsPerSample / 8)
        if (bytesPerSecond <= 0) return 0
        return format.dataSize.toLong() * 1000 / bytesPerSecond
    }

    private fun readAscii(bytes: ByteArray, offset: Int, length: Int): String =
        String(bytes, offset, length, Charsets.US_ASCII)

    private fun readIntLe(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    private fun readShortLe(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun writeAscii(out: java.io.ByteArrayOutputStream, value: String) =
        out.write(value.toByteArray(Charsets.US_ASCII))

    private fun writeIntLe(out: java.io.ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
        out.write((value shr 16) and 0xFF)
        out.write((value shr 24) and 0xFF)
    }

    private fun writeShortLe(out: java.io.ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }
}
