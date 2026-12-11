package com.jm2k.ultimate.v22.analysis

import android.net.Uri
import com.jm2k.ultimate.v22.elf.ElfParser
import com.jm2k.ultimate.v22.model.*
import kotlinx.coroutines.ensureActive
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SymbolAndDependencyAnalyzer(private val parser: ElfParser) {

    suspend fun analyzeSymbolsDependenciesAndRelocations(report: ElfLibraryReport): ElfLibraryReport {
        if (!report.isValidElf) return report
        val uri = Uri.parse(report.uriString)
        val order = if (report.endianness == ElfEndianness.BIG_ENDIAN) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN
        val is64 = report.elfClass == ElfClass.ELF64

        val dynPh = report.programHeaders.firstOrNull { it.type == 2L }
        val dynSh = report.sectionHeaders.firstOrNull { it.name == ".dynamic" || it.type == 6L }
        val dynOff = dynPh?.offset ?: dynSh?.offset ?: 0L
        val dynSz = dynPh?.filesz ?: dynSh?.size ?: 0L

        val dynstrSh = report.sectionHeaders.firstOrNull { it.name == ".dynstr" }
        val strtabSh = report.sectionHeaders.firstOrNull { it.name == ".strtab" }

        val needed = LinkedHashSet<String>()
        var soname: String? = null
        var dynStrVaddr = 0L

        val entries = ArrayList<Pair<Long, Long>>()
        if (dynOff > 0L && dynSz > 0L) {
            val width = if (is64) 16 else 8
            val count = minOf((dynSz / width).toInt(), 4096)
            val raw = parser.readSlice(uri, dynOff, count * width)
            val buf = ByteBuffer.wrap(raw).order(order)
            for (i in 0 until count) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val base = i * width
                if (base + width > raw.size) break
                val tag = if (is64) buf.getLong(base) else ElfParser.u32(buf, base)
                val valPtr = if (is64) buf.getLong(base + 8) else ElfParser.u32(buf, base + 4)
                entries.add(Pair(tag, valPtr))
                if (tag == 5L) dynStrVaddr = valPtr
                if (tag == 0L) break
            }
        }

        val dynStrBlob = when {
            dynstrSh != null && dynstrSh.size in 1L..(16L * 1024L * 1024L) ->
                parser.readSlice(uri, dynstrSh.offset, dynstrSh.size.toInt())
            dynStrVaddr > 0L -> {
                val seg = report.loadableSegments.firstOrNull { dynStrVaddr >= it.vaddr && dynStrVaddr < it.vaddr + it.filesz }
                if (seg != null) {
                    val off = seg.offset + (dynStrVaddr - seg.vaddr)
                    val len = minOf((seg.vaddr + seg.filesz - dynStrVaddr).toInt(), 4 * 1024 * 1024)
                    parser.readSlice(uri, off, len)
                } else ByteArray(0)
            }
            else -> ByteArray(0)
        }

        for ((tag, v) in entries) {
            if (tag == 1L) {
                val lib = ElfParser.readAsciiZ(dynStrBlob, v.toInt())
                if (lib.isNotEmpty()) needed.add(lib)
            } else if (tag == 14L) {
                val sn = ElfParser.readAsciiZ(dynStrBlob, v.toInt())
                if (sn.isNotEmpty()) soname = sn
            }
        }

        val symbols = ArrayList<ElfSymbolInfo>()
        report.sectionHeaders.firstOrNull { it.type == 11L }?.let { dynsym ->
            val symBlob = parser.readSlice(uri, dynsym.offset, minOf(dynsym.size, 8L * 1024L * 1024L).toInt())
            val strBlob = if (dynsym.link.toInt() in report.sectionHeaders.indices) {
                val ls = report.sectionHeaders[dynsym.link.toInt()]
                parser.readSlice(uri, ls.offset, minOf(ls.size, 8L * 1024L * 1024L).toInt())
            } else dynStrBlob
            symbols.addAll(parseSyms(symBlob, strBlob, is64, order, ".dynsym"))
        }

        report.sectionHeaders.firstOrNull { it.type == 2L }?.let { symtab ->
            val symBlob = parser.readSlice(uri, symtab.offset, minOf(symtab.size, 16L * 1024L * 1024L).toInt())
            val strBlob = if (symtab.link.toInt() in report.sectionHeaders.indices) {
                val ls = report.sectionHeaders[symtab.link.toInt()]
                parser.readSlice(uri, ls.offset, minOf(ls.size, 16L * 1024L * 1024L).toInt())
            } else if (strtabSh != null && strtabSh.size in 1L..(16L * 1024L * 1024L)) {
                parser.readSlice(uri, strtabSh.offset, strtabSh.size.toInt())
            } else ByteArray(0)
            symbols.addAll(parseSyms(symBlob, strBlob, is64, order, ".symtab"))
        }

        val relocations = ArrayList<RelocationInfo>()
        for (sec in report.sectionHeaders) {
            kotlinx.coroutines.currentCoroutineContext().ensureActive()
            if (sec.type == 4L || sec.type == 9L) { // SHT_RELA (4) or SHT_REL (9)
                val isRela = sec.type == 4L
                val entSz = if (is64) (if (isRela) 24 else 16) else (if (isRela) 12 else 8)
                val count = minOf((sec.size / entSz).toInt(), 8192)
                val relBlob = parser.readSlice(uri, sec.offset, count * entSz)
                val rBuf = ByteBuffer.wrap(relBlob).order(order)
                for (i in 0 until count) {
                    val b = i * entSz
                    if (b + entSz > relBlob.size) break
                    val rOff = if (is64) rBuf.getLong(b) else ElfParser.u32(rBuf, b)
                    val rInfo = if (is64) rBuf.getLong(b + 8) else ElfParser.u32(rBuf, b + 4)
                    val rType = if (is64) (rInfo and 0xFFFFFFFFL) else (rInfo and 0xFFL)
                    val rSym = if (is64) ((rInfo ushr 32) and 0xFFFFFFFFL) else ((rInfo ushr 8) and 0xFFFFFFL)
                    val addend = if (isRela) {
                        if (is64) rBuf.getLong(b + 16) else (rBuf.getInt(b + 8).toLong())
                    } else null
                    relocations.add(
                        RelocationInfo(
                            offset = rOff,
                            info = rInfo,
                            type = rType,
                            symIndex = rSym,
                            addend = addend,
                            sourceSection = sec.name
                        )
                    )
                }
            }
        }

        val exported = symbols.filter { it.isExported && it.type == 2 } // STT_FUNC
        val imported = symbols.filter { it.isImported }

        return report.copy(
            soname = soname,
            neededLibraries = needed.toList(),
            symbols = symbols.take(25000),
            exportedFunctions = exported.take(10000),
            importedFunctions = imported.take(10000),
            relocations = relocations.take(10000)
        )
    }

    private fun parseSyms(
        symBlob: ByteArray,
        strBlob: ByteArray,
        is64: Boolean,
        order: ByteOrder,
        table: String
    ): List<ElfSymbolInfo> {
        val entSz = if (is64) 24 else 16
        val count = minOf(symBlob.size / entSz, 25000)
        val out = ArrayList<ElfSymbolInfo>(count)
        val buf = ByteBuffer.wrap(symBlob).order(order)
        for (i in 0 until count) {
            val b = i * entSz
            val nameIdx: Long
            val value: Long
            val size: Long
            val info: Int
            val shndx: Int
            if (is64) {
                nameIdx = ElfParser.u32(buf, b)
                info = buf.get(b + 4).toInt() and 0xFF
                shndx = ElfParser.u16(buf, b + 6)
                value = buf.getLong(b + 8)
                size = buf.getLong(b + 16)
            } else {
                nameIdx = ElfParser.u32(buf, b)
                value = ElfParser.u32(buf, b + 4)
                size = ElfParser.u32(buf, b + 8)
                info = buf.get(b + 12).toInt() and 0xFF
                shndx = ElfParser.u16(buf, b + 14)
            }
            val name = ElfParser.readAsciiZ(strBlob, nameIdx.toInt())
            if (name.isEmpty()) continue
            val bind = (info ushr 4) and 0x0F
            val type = info and 0x0F
            val isImported = shndx == 0
            val isExported = !isImported && (bind == 1 || bind == 2)
            out.add(
                ElfSymbolInfo(
                    name = name,
                    value = value,
                    size = size,
                    bind = bind,
                    type = type,
                    sectionIndex = shndx,
                    isExported = isExported,
                    isImported = isImported,
                    table = table
                )
            )
        }
        return out
    }
}
