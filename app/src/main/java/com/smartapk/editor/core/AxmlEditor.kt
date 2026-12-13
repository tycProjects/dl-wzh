package com.smartapk.editor.core

import java.nio.ByteBuffer
import java.nio.ByteOrder

object AxmlEditor {
    fun patchStrings(axmlBytes: ByteArray, replacements: Map<String, String>): ByteArray {
        if (replacements.isEmpty() || axmlBytes.size < 8) return axmlBytes
        val buf = ByteBuffer.wrap(axmlBytes).order(ByteOrder.LITTLE_ENDIAN)
        if (buf.getInt(0) != 0x00080003) return axmlBytes
        val spOffset = 8
        if ((buf.getShort(spOffset).toInt() and 0xFFFF) != 0x0001) return axmlBytes

        val spChunkSize = buf.getInt(spOffset + 4)
        val stringCount = buf.getInt(spOffset + 8)
        val flags = buf.getInt(spOffset + 16)
        val stringsStart = buf.getInt(spOffset + 20)
        val stylesStart = buf.getInt(spOffset + 24)
        val isUtf8 = (flags and (1 shl 8)) != 0

        val offsetsTableStart = spOffset + 28
        val absStringsStart = spOffset + stringsStart
        val absStringsEnd = if (stylesStart > 0) spOffset + stylesStart else spOffset + spChunkSize

        val decodedStrings = MutableList(stringCount) { "" }
        for (i in 0 until stringCount) {
            val strRelOffset = buf.getInt(offsetsTableStart + i * 4)
            val pos = absStringsStart + strRelOffset
            decodedStrings[i] = if (isUtf8) readUtf8(axmlBytes, pos) else readUtf16(axmlBytes, pos)
        }

        var modified = false
        for (i in decodedStrings.indices) {
            val orig = decodedStrings[i]
            val rep = replacements[orig]
            if (rep != null && rep != orig) {
                decodedStrings[i] = rep
                modified = true
            }
        }
        if (!modified) return axmlBytes

        val newStringData = java.io.ByteArrayOutputStream()
        val newOffsets = IntArray(stringCount)
        for (i in 0 until stringCount) {
            newOffsets[i] = newStringData.size()
            if (isUtf8) writeUtf8(newStringData, decodedStrings[i]) else writeUtf16(newStringData, decodedStrings[i])
        }
        while (newStringData.size() % 4 != 0) newStringData.write(0)

        val oldStringDataSize = absStringsEnd - absStringsStart
        val newStringDataBytes = newStringData.toByteArray()
        val sizeDelta = newStringDataBytes.size - oldStringDataSize

        val out = java.io.ByteArrayOutputStream()
        out.write(axmlBytes, 0, offsetsTableStart)
        val offsetBuf = ByteBuffer.allocate(stringCount * 4).order(ByteOrder.LITTLE_ENDIAN)
        newOffsets.forEach { offsetBuf.putInt(it) }
        out.write(offsetBuf.array())
        val afterOffsets = offsetsTableStart + stringCount * 4
        if (absStringsStart > afterOffsets) out.write(axmlBytes, afterOffsets, absStringsStart - afterOffsets)
        out.write(newStringDataBytes)
        out.write(axmlBytes, absStringsEnd, axmlBytes.size - absStringsEnd)

        val result = out.toByteArray()
        val outBuf = ByteBuffer.wrap(result).order(ByteOrder.LITTLE_ENDIAN)
        outBuf.putInt(4, axmlBytes.size + sizeDelta)
        outBuf.putInt(spOffset + 4, spChunkSize + sizeDelta)
        if (stylesStart > 0) outBuf.putInt(spOffset + 24, stylesStart + sizeDelta)
        return result
    }

    private fun readUtf8(data: ByteArray, pos: Int): String {
        var p = pos
        p += if ((data[p].toInt() and 0x80) != 0) 2 else 1
        val byteLen: Int
        if ((data[p].toInt() and 0x80) != 0) {
            byteLen = ((data[p].toInt() and 0x7F) shl 8) or (data[p + 1].toInt() and 0xFF)
            p += 2
        } else {
            byteLen = data[p].toInt() and 0x7F
            p += 1
        }
        return String(data, p, byteLen.coerceAtMost(data.size - p), Charsets.UTF_8)
    }

    private fun writeUtf8(out: java.io.ByteArrayOutputStream, str: String) {
        val utf8 = str.toByteArray(Charsets.UTF_8)
        writeVarLen8(out, str.length)
        writeVarLen8(out, utf8.size)
        out.write(utf8)
        out.write(0)
    }

    private fun writeVarLen8(out: java.io.ByteArrayOutputStream, len: Int) {
        if (len > 0x7F) {
            out.write(((len shr 8) and 0x7F) or 0x80)
            out.write(len and 0xFF)
        } else out.write(len)
    }

    private fun readUtf16(data: ByteArray, pos: Int): String {
        var p = pos
        val low = (data[p].toInt() and 0xFF) or ((data[p + 1].toInt() and 0xFF) shl 8)
        val charLen: Int
        if ((low and 0x8000) != 0) {
            val high = (data[p + 2].toInt() and 0xFF) or ((data[p + 3].toInt() and 0xFF) shl 8)
            charLen = ((low and 0x7FFF) shl 16) or high
            p += 4
        } else {
            charLen = low
            p += 2
        }
        return String(data, p, (charLen * 2).coerceAtMost(data.size - p), Charsets.UTF_16LE)
    }

    private fun writeUtf16(out: java.io.ByteArrayOutputStream, str: String) {
        val len = str.length
        if (len > 0x7FFF) {
            val hi = ((len shr 16) and 0x7FFF) or 0x8000
            val lo = len and 0xFFFF
            out.write(hi and 0xFF); out.write((hi shr 8) and 0xFF)
            out.write(lo and 0xFF); out.write((lo shr 8) and 0xFF)
        } else {
            out.write(len and 0xFF); out.write((len shr 8) and 0xFF)
        }
        out.write(str.toByteArray(Charsets.UTF_16LE))
        out.write(0); out.write(0)
    }
}
