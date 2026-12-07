package com.cxmt.manager

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Decodificador de XML binário do Android (AndroidManifest.xml, layouts compilados). */
object Axml {

    fun isAxml(f: File): Boolean {
        if (!f.isFile || f.length() < 8 || !f.name.endsWith(".xml", true)) return false
        return try {
            f.inputStream().use {
                val b = ByteArray(4)
                it.read(b) == 4 && b[0].toInt() == 3 && b[1].toInt() == 0 && b[2].toInt() == 8 && b[3].toInt() == 0
            }
        } catch (e: Exception) {
            false
        }
    }

    fun decode(f: File): String = decode(f.readBytes())

    fun decode(data: ByteArray): String {
        val b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        if ((b.getShort(0).toInt() and 0xFFFF) != 3) throw IllegalArgumentException("Não é um XML binário")
        var pos = b.getShort(2).toInt() and 0xFFFF
        var strings: List<String> = emptyList()
        val sb = StringBuilder("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n")
        var depth = 0
        val nsMap = HashMap<Int, String>()
        val pendingNs = ArrayList<Pair<String, String>>()

        while (pos + 8 <= data.size) {
            val type = b.getShort(pos).toInt() and 0xFFFF
            val size = b.getInt(pos + 4)
            if (size <= 0) break
            when (type) {
                0x0001 -> strings = readPool(b, pos)
                0x0100 -> {
                    val prefix = str(strings, b.getInt(pos + 16))
                    val uriIdx = b.getInt(pos + 20)
                    nsMap[uriIdx] = prefix
                    pendingNs.add(prefix to str(strings, uriIdx))
                }
                0x0102 -> {
                    val name = b.getInt(pos + 20)
                    val attrStart = b.getShort(pos + 24).toInt() and 0xFFFF
                    val attrSize = b.getShort(pos + 26).toInt() and 0xFFFF
                    val count = b.getShort(pos + 28).toInt() and 0xFFFF
                    indent(sb, depth)
                    sb.append('<').append(str(strings, name))
                    for ((p, u) in pendingNs) sb.append(" xmlns:").append(p).append("=\"").append(u).append('"')
                    pendingNs.clear()
                    val base = pos + 16 + attrStart
                    for (i in 0 until count) {
                        val a = base + i * attrSize
                        val ans = b.getInt(a)
                        val an = b.getInt(a + 4)
                        val raw = b.getInt(a + 8)
                        val dtype = b.get(a + 15).toInt() and 0xFF
                        val dat = b.getInt(a + 16)
                        sb.append(' ')
                        if (ans >= 0) nsMap[ans]?.let { sb.append(it).append(':') }
                        sb.append(str(strings, an)).append("=\"")
                            .append(esc(value(strings, raw, dtype, dat))).append('"')
                    }
                    sb.append(">\n")
                    depth++
                }
                0x0103 -> {
                    if (depth > 0) depth--
                    indent(sb, depth)
                    sb.append("</").append(str(strings, b.getInt(pos + 20))).append(">\n")
                }
                0x0104 -> {
                    val t = str(strings, b.getInt(pos + 16))
                    if (t.isNotBlank()) {
                        indent(sb, depth)
                        sb.append(esc(t)).append('\n')
                    }
                }
            }
            pos += size
        }
        return sb.toString()
    }

    private fun indent(sb: StringBuilder, d: Int) {
        repeat(d) { sb.append("    ") }
    }

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun str(s: List<String>, i: Int) = if (i in s.indices) s[i] else ""

    private fun value(s: List<String>, raw: Int, t: Int, d: Int): String = when {
        t == 0x03 -> str(s, if (raw >= 0) raw else d)
        t == 0x12 -> if (d != 0) "true" else "false"
        t == 0x10 -> d.toString()
        t == 0x11 -> "0x" + Integer.toHexString(d)
        t == 0x01 -> "@0x" + Integer.toHexString(d)
        t == 0x02 -> "?0x" + Integer.toHexString(d)
        t == 0x04 -> java.lang.Float.intBitsToFloat(d).toString()
        t in 0x1c..0x1f -> "#" + Integer.toHexString(d)
        raw >= 0 -> str(s, raw)
        else -> "0x" + Integer.toHexString(d)
    }

    private fun readPool(b: ByteBuffer, pos: Int): List<String> {
        val hsize = b.getShort(pos + 2).toInt() and 0xFFFF
        val count = b.getInt(pos + 8)
        val flags = b.getInt(pos + 16)
        val strStart = b.getInt(pos + 20)
        val utf8 = (flags and 0x100) != 0
        val res = ArrayList<String>(count)
        for (i in 0 until count) {
            val off = pos + strStart + b.getInt(pos + hsize + i * 4)
            res.add(if (utf8) readUtf8(b, off) else readUtf16(b, off))
        }
        return res
    }

    private fun readUtf16(b: ByteBuffer, off: Int): String {
        var o = off
        var len = b.getShort(o).toInt() and 0xFFFF
        o += 2
        if ((len and 0x8000) != 0) {
            len = ((len and 0x7FFF) shl 16) or (b.getShort(o).toInt() and 0xFFFF)
            o += 2
        }
        val sb = StringBuilder(len)
        for (i in 0 until len) sb.append((b.getShort(o + i * 2).toInt() and 0xFFFF).toChar())
        return sb.toString()
    }

    private fun readUtf8(b: ByteBuffer, off: Int): String {
        var o = off
        val l = b.get(o).toInt() and 0xFF
        o++
        if ((l and 0x80) != 0) o++
        var bl = b.get(o).toInt() and 0xFF
        o++
        if ((bl and 0x80) != 0) {
            bl = ((bl and 0x7F) shl 8) or (b.get(o).toInt() and 0xFF)
            o++
        }
        val bytes = ByteArray(bl)
        for (i in 0 until bl) bytes[i] = b.get(o + i)
        return String(bytes, Charsets.UTF_8)
    }
}
