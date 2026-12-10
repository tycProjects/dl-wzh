package com.jm2k.ultimate.v21.analysis

import android.net.Uri
import com.jm2k.ultimate.v21.elf.ElfReader
import com.jm2k.ultimate.v21.model.ElfAnalysisReport
import com.jm2k.ultimate.v21.model.ElfClass
import com.jm2k.ultimate.v21.model.ElfSymbolEntry
import kotlinx.coroutines.ensureActive
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SymbolAndDependencyAnalyzer(private val reader: ElfReader) {

    suspend fun enrichWithDynamicAndSymbols(uri: Uri, report: ElfAnalysisReport): ElfAnalysisReport {
        if (!report.isValidElf) return report

        val order = if (report.endianness.name.contains("BIG")) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN
        val is64 = report.elfClass == ElfClass.ELF64

        val dynSegment = report.programHeaders.firstOrNull { it.type == 2L }
        val dynSection = report.sectionHeaders.firstOrNull { it.name == ".dynamic" || it.type == 6L }
        val dynOffset = dynSegment?.offset ?: dynSection?.offset ?: 0L
        val dynSize = dynSegment?.filesz ?: dynSection?.size ?: 0L

        val dynstrSection = report.sectionHeaders.firstOrNull { it.name == ".dynstr" }
        val strtabSection = report.sectionHeaders.firstOrNull { it.name == ".strtab" }

        val needed = LinkedHashSet<String>()
        var soname: String? = null
        var dynStrAddr = 0L

        val dynEntries = ArrayList<Pair<Long, Long>>()
        if (dynOffset > 0L && dynSize > 0L) {
            val entryWidth = if (is64) 16 else 8
            val maxEntries = minOf((dynSize / entryWidth).toInt(), 4096)
            val rawDyn = reader.readSlice(uri, dynOffset, maxEntries * entryWidth)
            val buf = ByteBuffer.wrap(rawDyn).order(order)
            for (i in 0 until maxEntries) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val base = i * entryWidth
                if (base + entryWidth > rawDyn.size) break
                val tag = if (is64) buf.getLong(base) else (buf.getInt(base).toLong() and 0xFFFFFFFFL)
                val valOrPtr = if (is64) buf.getLong(base + 8) else (buf.getInt(base + 4).toLong() and 0xFFFFFFFFL)
                dynEntries.add(Pair(tag, valOrPtr))
                if (tag == 5L) {
                    dynStrAddr = valOrPtr
                }
                if (tag == 0L) break
            }
        }

        val dynStrBlob: ByteArray = when {
            dynstrSection != null && dynstrSection.size in 1L..(16L * 1024L * 1024L) ->
                reader.readSlice(uri, dynstrSection.offset, dynstrSection.size.toInt())
            dynStrAddr > 0L -> {
                val seg = report.loadableSegments.firstOrNull {
                    dynStrAddr >= it.vaddr && dynStrAddr < it.vaddr + it.filesz
                }
                if (seg != null) {
                    val off = seg.offset + (dynStrAddr - seg.vaddr)
                    val len = minOf((seg.vaddr + seg.filesz - dynStrAddr).toInt(), 4 * 1024 * 1024)
                    reader.readSlice(uri, off, len)
                } else ByteArray(0)
            }
            else -> ByteArray(0)
        }

        for ((tag, v) in dynEntries) {
            if (tag == 1L) {
                val libName = readCString(dynStrBlob, v.toInt())
                if (libName.isNotEmpty()) needed.add(libName)
            } else if (tag == 14L) {
                val name = readCString(dynStrBlob, v.toInt())
                if (name.isNotEmpty()) soname = name
            }
        }

        val allSymbols = ArrayList<ElfSymbolEntry>()

        report.sectionHeaders.firstOrNull { it.type == 11L }?.let { dynsymSec ->
            val symBlob = reader.readSlice(uri, dynsymSec.offset, minOf(dynsymSec.size, 8L * 1024L * 1024L).toInt())
            val strBlob = if (dynsymSec.link.toInt() in report.sectionHeaders.indices) {
                val ls = report.sectionHeaders[dynsymSec.link.toInt()]
                reader.readSlice(uri, ls.offset, minOf(ls.size, 8L * 1024L * 1024L).toInt())
            } else dynStrBlob
            allSymbols.addAll(parseSymbolTable(symBlob, strBlob, is64, order, ".dynsym"))
        }

        report.sectionHeaders.firstOrNull { it.type == 2L }?.let { symtabSec ->
            val symBlob = reader.readSlice(uri, symtabSec.offset, minOf(symtabSec.size, 16L * 1024L * 1024L).toInt())
            val strBlob = if (symtabSec.link.toInt() in report.sectionHeaders.indices) {
                val ls = report.sectionHeaders[symtabSec.link.toInt()]
                reader.readSlice(uri, ls.offset, minOf(ls.size, 16L * 1024L * 1024L).toInt())
            } else if (strtabSection != null && strtabSection.size in 1L..(16L * 1024L * 1024L)) {
                reader.readSlice(uri, strtabSection.offset, strtabSection.size.toInt())
            } else ByteArray(0)
            allSymbols.addAll(parseSymbolTable(symBlob, strBlob, is64, order, ".symtab"))
        }

        val exported = allSymbols.filter { it.isExported }
        val imported = allSymbols.filter { it.isImported }

        return report.copy(
            soname = soname ?: report.soname,
            neededLibraries = needed.toList(),
            symbols = allSymbols.take(25000),
            exportedSymbols = exported.take(10000),
            importedSymbols = imported.take(10000)
        )
    }

    private fun parseSymbolTable(
        symBlob: ByteArray,
        strBlob: ByteArray,
        is64: Boolean,
        order: ByteOrder,
        tableSource: String
    ): List<ElfSymbolEntry> {
        val entSize = if (is64) 24 else 16
        val count = minOf(symBlob.size / entSize, MAX_SYMBOLS)
        val out = ArrayList<ElfSymbolEntry>(count)
        val buf = ByteBuffer.wrap(symBlob).order(order)

        for (i in 0 until count) {
            val base = i * entSize
            val nameIdx: Long
            val value: Long
            val size: Long
            val info: Int
            val shndx: Int

            if (is64) {
                nameIdx = ElfReader.u32(buf, base)
                info = buf.get(base + 4).toInt() and 0xFF
                shndx = ElfReader.u16(buf, base + 6)
                value = buf.getLong(base + 8)
                size = buf.getLong(base + 16)
            } else {
                nameIdx = ElfReader.u32(buf, base)
                value = ElfReader.u32(buf, base + 4)
                size = ElfReader.u32(buf, base + 8)
                info = buf.get(base + 12).toInt() and 0xFF
                shndx = ElfReader.u16(buf, base + 14)
            }

            val bind = (info ushr 4) and 0x0F
            val type = info and 0x0F
            val name = readCString(strBlob, nameIdx.toInt())
            if (name.isEmpty()) continue

            val isImported = shndx == 0
            val isExported = !isImported && (bind == 1 || bind == 2)
            out.add(
                ElfSymbolEntry(
                    name = name,
                    value = value,
                    size = size,
                    bind = bind,
                    type = type,
                    sectionIndex = shndx,
                    isExported = isExported,
                    isImported = isImported,
                    tableSource = tableSource
                )
            )
        }
        return out
    }

    private fun readCString(blob: ByteArray, offset: Int): String {
        if (offset < 0 || offset >= blob.size) return ""
        val sb = StringBuilder()
        var i = offset
        while (i < blob.size && sb.length < 256) {
            val b = blob[i].toInt() and 0xFF
            if (b == 0) break
            if (b in 32..126) sb.append(b.toChar())
            i++
        }
        return sb.toString()
    }

    companion object {
        const val MAX_SYMBOLS = 30000
    }
}
