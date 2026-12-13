package com.hoangsub.core.audio

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WavGainTest {

    private fun wav(samples: ShortArray): ByteArray {
        val dataSize = samples.size * 2
        val out = java.io.ByteArrayOutputStream()
        fun ascii(s: String) = out.write(s.toByteArray(Charsets.US_ASCII))
        fun int(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
            out.write((v shr 16) and 0xFF)
            out.write((v shr 24) and 0xFF)
        }
        fun short(v: Int) {
            out.write(v and 0xFF)
            out.write((v shr 8) and 0xFF)
        }
        ascii("RIFF"); int(36 + dataSize); ascii("WAVE")
        ascii("fmt "); int(16); short(1); short(1); int(22050); int(44100); short(2); short(16)
        ascii("data"); int(dataSize)
        samples.forEach { short(it.toInt()) }
        return out.toByteArray()
    }

    private fun samples(bytes: ByteArray): ShortArray {
        val dataStart = 44
        val result = ShortArray((bytes.size - dataStart) / 2)
        for (i in result.indices) {
            val lo = bytes[dataStart + i * 2].toInt() and 0xFF
            val hi = bytes[dataStart + i * 2 + 1].toInt()
            result[i] = (lo or (hi shl 8)).toShort()
        }
        return result
    }

    @Test
    fun `doubles samples and keeps header`() {
        val input = wav(shortArrayOf(100, -100, 10_000))
        val output = WavGain.applyGain(input, 2f)
        assertArrayEquals(input.copyOfRange(0, 44), output.copyOfRange(0, 44))
        assertArrayEquals(shortArrayOf(200, -200, 20_000), samples(output))
    }

    @Test
    fun `clamps overflow`() {
        val output = WavGain.applyGain(wav(shortArrayOf(30_000, -30_000)), 4f)
        assertArrayEquals(shortArrayOf(Short.MAX_VALUE, Short.MIN_VALUE), samples(output))
    }

    @Test
    fun `gain one returns copy`() {
        val input = wav(shortArrayOf(5))
        val output = WavGain.applyGain(input, 1f)
        assertArrayEquals(input, output)
        assertTrue(input !== output)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects non wav data`() {
        WavGain.applyGain(ByteArray(100), 2f)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rejects invalid gain`() {
        WavGain.applyGain(wav(shortArrayOf(1)), 0f)
    }

    @Test
    fun `rejects unsupported bits`() {
        val input = wav(shortArrayOf(1, 2, 3, 4)).copyOf()
        // Sửa bitsPerSample = 8 tại offset 34
        input[34] = 8
        input[35] = 0
        try {
            WavGain.applyGain(input, 2f)
            throw AssertionError("Phải báo lỗi với WAV 8-bit")
        } catch (expected: IllegalArgumentException) {
            assertEquals(true, expected.message!!.contains("16"))
        }
    }
}
