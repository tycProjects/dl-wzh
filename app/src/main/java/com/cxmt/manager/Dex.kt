package com.cxmt.manager

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteOrder
import java.nio.channels.FileChannel

class DexInfo(val version: String, val strings: Int, val methods: Int, val fields: Int, val classes: List<String>)

/** Leitor simples de arquivos DEX: lista as classes, sem decompilar. */
object Dex {
    fun read(f: File): DexInfo {
        RandomAccessFile(f, "r").use { raf ->
            val b = raf.channel.map(FileChannel.MapMode.READ_ONLY, 0, raf.length()).order(ByteOrder.LITTLE_ENDIAN)
            if (b.get(0).toInt() != 'd'.code || b.get(1).toInt() != 'e'.code || b.get(2).toInt() != 'x'.code) {
                throw IllegalArgumentException("Arquivo DEX inválido")
            }
            val version = String(byteArrayOf(b.get(4), b.get(5), b.get(6)))
            val strCount = b.getInt(0x38)
            val strOff = b.getInt(0x3C)
            val typeOff = b.getInt(0x44)
            val fieldCount = b.getInt(0x50)
            val methodCount = b.getInt(0x58)
            val classCount = b.getInt(0x60)
            val classOff = b.getInt(0x64)

            fun readString(idx: Int): String {
                var o = b.getInt(strOff + idx * 4)
                // uleb128 com o tamanho (ignorado)
                while ((b.get(o).toInt() and 0x80) != 0) o++
                o++
                val bytes = java.io.ByteArrayOutputStream()
                while (true) {
                    val c = b.get(o++)
                    if (c.toInt() == 0) break
                    bytes.write(c.toInt())
                }
                return String(bytes.toByteArray(), Charsets.UTF_8)
            }

            val classes = ArrayList<String>(classCount)
            for (i in 0 until classCount) {
                val typeIdx = b.getInt(classOff + i * 32)
                val descIdx = b.getInt(typeOff + typeIdx * 4)
                val d = readString(descIdx)
                classes.add(d.removePrefix("L").removeSuffix(";").replace('/', '.'))
            }
            classes.sort()
            return DexInfo(version, strCount, methodCount, fieldCount, classes)
        }
    }
}
