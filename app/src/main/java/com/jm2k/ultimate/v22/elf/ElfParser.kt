package com.jm2k.ultimate.v22.elf

import android.content.Context
import android.net.Uri
import com.jm2k.ultimate.v22.importer.ImportedFileInfo
import com.jm2k.ultimate.v22.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ElfParser(private val context: Context) {

    suspend fun readSlice(uri: Uri, offset: Long, length: Int): ByteArray = withContext(Dispatchers.IO) {
        if (offset < 0L || length <= 0) return@withContext ByteArray(0)
        val cap = minOf(length, 16 * 1024 * 1024)
        val out = ByteArray(cap)
        var copied = 0

        context.contentResolver.openInputStream(uri)?.use { raw ->
            BufferedInputStream(raw, 131072).use { stream ->
                var toSkip = offset
                val skipBuf = ByteArray(65536)
                while (toSkip > 0L) {
                    ensureActive()
                    val s = stream.skip(toSkip)
                    if (s > 0L) {
                        toSkip -= s
                    } else {
                        val r = stream.read(skipBuf, 0, minOf(toSkip, skipBuf.size.toLong()).toInt())
                        if (r <= 0) return@withContext ByteArray(0)
                        toSkip -= r.toLong()
                    }
                }
                while (copied < cap) {
                    ensureActive()
                    val r = stream.read(out, copied, cap - copied)
                    if (r <= 0) break
                    copied += r
                }
            }
        } ?: return@withContext ByteArray(0)

        if (copied == cap) out else out.copyOf(copied)
    }

    suspend fun streamStrings(
        uri: Uri,
        fileSizeBytes: Long,
        minLen: Int = 5,
        maxScanBytes: Long = 256L * 1024L * 1024L
    ): Set<String> = withContext(Dispatchers.IO) {
        val out = LinkedHashSet<String>(4096)
        val buf = ByteArray(131072)
        val sb = StringBuilder()
        var scanned = 0L

        context.contentResolver.openInputStream(uri)?.use { raw ->
            BufferedInputStream(raw, 131072).use { stream ->
                while (scanned < fileSizeBytes && scanned < maxScanBytes) {
                    ensureActive()
                    val step = minOf(buf.size.toLong(), maxScanBytes - scanned).toInt()
                    val r = stream.read(buf, 0, step)
                    if (r <= 0) break
                    scanned += r.toLong()
                    for (i in 0 until r) {
                        val b = buf[i].toInt() and 0xFF
                        if (b in 32..126) {
                            if (sb.length < 512) sb.append(b.toChar())
                        } else {
                            if (sb.length >= minLen) {
                                out.add(sb.toString())
                                if (out.size >= 50000) return@withContext out
                            }
                            sb.setLength(0)
                        }
                    }
                }
            }
        }
        if (sb.length >= minLen && out.size < 50000) out.add(sb.toString())
        out
    }

    suspend fun parseBaseElf(info: ImportedFileInfo): ElfLibraryReport {
        val unrecoverable = mutableListOf<String>()
        val uri = info.uri
        val size = info.sizeBytes

        if (size < 52L) {
            return invalidReport(info, "File is smaller than ELF header (${size} bytes).")
        }
        val ident = readSlice(uri, 0L, 16)
        if (ident.size < 16 ||
            ident[0] != 0x7F.toByte() ||
            ident[1] != 'E'.code.toByte() ||
            ident[2] != 'L'.code.toByte() ||
            ident[3] != 'F'.code.toByte()
        ) {
            return invalidReport(info, "Invalid ELF magic header; not an ELF binary.")
        }

        val elfClass = when (ident[4].toInt() and 0xFF) {
            1 -> ElfClass.ELF32
            2 -> ElfClass.ELF64
            else -> ElfClass.UNKNOWN
        }
        val endianness = when (ident[5].toInt() and 0xFF) {
            1 -> ElfEndianness.LITTLE_ENDIAN
            2 -> ElfEndianness.BIG_ENDIAN
            else -> ElfEndianness.UNKNOWN
        }
        if (elfClass == ElfClass.UNKNOWN || endianness == ElfEndianness.UNKNOWN) {
            return invalidReport(info, "Unsupported ELF class or endianness.")
        }

        val order = if (endianness == ElfEndianness.BIG_ENDIAN) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN
        val hdrLen = if (elfClass == ElfClass.ELF64) 64 else 52
        val hdrBytes = readSlice(uri, 0L, hdrLen)
        if (hdrBytes.size < hdrLen) {
            return invalidReport(info, "Truncated ELF header.")
        }

        val buf = ByteBuffer.wrap(hdrBytes).order(order)
        val arch = when (u16(buf, 18)) {
            183 -> TargetArch.ARM64_V8A
            40 -> TargetArch.ARMEABI_V7A
            62 -> TargetArch.X86_64
            3 -> TargetArch.X86
            else -> TargetArch.UNKNOWN
        }

        val entry: Long
        val phOff: Long
        val shOff: Long
        val phEntSz: Int
        val phNum: Int
        val shEntSz: Int
        val shNum: Int
        val shStrNdx: Int

        if (elfClass == ElfClass.ELF64) {
            entry = u64(buf, 24)
            phOff = u64(buf, 32)
            shOff = u64(buf, 40)
            phEntSz = u16(buf, 54)
            phNum = u16(buf, 56)
            shEntSz = u16(buf, 58)
            shNum = u16(buf, 60)
            shStrNdx = u16(buf, 62)
        } else {
            entry = u32(buf, 24)
            phOff = u32(buf, 28)
            shOff = u32(buf, 32)
            phEntSz = u16(buf, 42)
            phNum = u16(buf, 44)
            shEntSz = u16(buf, 46)
            shNum = u16(buf, 48)
            shStrNdx = u16(buf, 50)
        }

        val boundedPh = minOf(phNum, 256)
        val phList = ArrayList<ProgramHeaderInfo>(boundedPh)
        val loadable = ArrayList<ProgramHeaderInfo>()
        if (phOff > 0L && phEntSz > 0 && boundedPh > 0 && phOff + boundedPh.toLong() * phEntSz <= size) {
            val phRaw = readSlice(uri, phOff, boundedPh * phEntSz)
            val phBuf = ByteBuffer.wrap(phRaw).order(order)
            for (i in 0 until boundedPh) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val base = i * phEntSz
                if (base + phEntSz > phRaw.size) break
                val pType: Long
                val pFlags: Long
                val pOffset: Long
                val pVaddr: Long
                val pPaddr: Long
                val pFilesz: Long
                val pMemsz: Long
                val pAlign: Long
                if (elfClass == ElfClass.ELF64 && phEntSz >= 56) {
                    pType = u32(phBuf, base)
                    pFlags = u32(phBuf, base + 4)
                    pOffset = u64(phBuf, base + 8)
                    pVaddr = u64(phBuf, base + 16)
                    pPaddr = u64(phBuf, base + 24)
                    pFilesz = u64(phBuf, base + 32)
                    pMemsz = u64(phBuf, base + 40)
                    pAlign = u64(phBuf, base + 48)
                } else if (elfClass == ElfClass.ELF32 && phEntSz >= 32) {
                    pType = u32(phBuf, base)
                    pOffset = u32(phBuf, base + 4)
                    pVaddr = u32(phBuf, base + 8)
                    pPaddr = u32(phBuf, base + 12)
                    pFilesz = u32(phBuf, base + 16)
                    pMemsz = u32(phBuf, base + 20)
                    pFlags = u32(phBuf, base + 24)
                    pAlign = u32(phBuf, base + 28)
                } else break

                val item = ProgramHeaderInfo(
                    index = i,
                    type = pType,
                    typeName = phTypeName(pType),
                    flags = pFlags,
                    offset = pOffset,
                    vaddr = pVaddr,
                    paddr = pPaddr,
                    filesz = pFilesz,
                    memsz = pMemsz,
                    align = pAlign
                )
                phList.add(item)
                if (pType == 1L) loadable.add(item)
            }
        } else {
            unrecoverable.add("Program header table is missing or out-of-bounds; segment map unavailable.")
        }

        val boundedSh = minOf(shNum, 4096)
        val rawSh = ArrayList<SectionHeaderInfo>(boundedSh)
        val nameOffsets = ArrayList<Int>(boundedSh)
        if (shOff > 0L && shEntSz > 0 && boundedSh > 0 && shOff + boundedSh.toLong() * shEntSz <= size) {
            val shRaw = readSlice(uri, shOff, boundedSh * shEntSz)
            val shBuf = ByteBuffer.wrap(shRaw).order(order)
            for (i in 0 until boundedSh) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val base = i * shEntSz
                if (base + shEntSz > shRaw.size) break
                val nameIdx = u32(shBuf, base).toInt()
                val shType = u32(shBuf, base + 4)
                val shFlags: Long
                val shAddr: Long
                val shOffset: Long
                val shSize: Long
                val shLink: Long
                val shInfo: Long
                val shAddrAlign: Long
                val shEntSizeVal: Long
                if (elfClass == ElfClass.ELF64 && shEntSz >= 64) {
                    shFlags = u64(shBuf, base + 8)
                    shAddr = u64(shBuf, base + 16)
                    shOffset = u64(shBuf, base + 24)
                    shSize = u64(shBuf, base + 32)
                    shLink = u32(shBuf, base + 40)
                    shInfo = u32(shBuf, base + 44)
                    shAddrAlign = u64(shBuf, base + 48)
                    shEntSizeVal = u64(shBuf, base + 56)
                } else if (elfClass == ElfClass.ELF32 && shEntSz >= 40) {
                    shFlags = u32(shBuf, base + 8)
                    shAddr = u32(shBuf, base + 12)
                    shOffset = u32(shBuf, base + 16)
                    shSize = u32(shBuf, base + 20)
                    shLink = u32(shBuf, base + 24)
                    shInfo = u32(shBuf, base + 28)
                    shAddrAlign = u32(shBuf, base + 32)
                    shEntSizeVal = u32(shBuf, base + 36)
                } else break

                nameOffsets.add(nameIdx)
                rawSh.add(
                    SectionHeaderInfo(
                        index = i,
                        name = "section_$i",
                        type = shType,
                        flags = shFlags,
                        addr = shAddr,
                        offset = shOffset,
                        size = shSize,
                        link = shLink,
                        info = shInfo,
                        addralign = shAddrAlign,
                        entsize = shEntSizeVal
                    )
                )
            }
        } else {
            unrecoverable.add("Section headers are absent or stripped; section names and static symbol tables cannot be read from SHDRs.")
        }

        val sections = if (shStrNdx in rawSh.indices) {
            val strSec = rawSh[shStrNdx]
            if (strSec.size in 1L..(16L * 1024L * 1024L)) {
                val blob = readSlice(uri, strSec.offset, strSec.size.toInt())
                rawSh.mapIndexed { idx, s ->
                    val n = readAsciiZ(blob, nameOffsets.getOrElse(idx) { 0 })
                    s.copy(name = n.ifEmpty { s.name })
                }
            } else rawSh
        } else rawSh

        var buildId: String? = null
        val debugSecs = mutableListOf<String>()
        var hasSymtab = false
        for (s in sections) {
            if (s.name.startsWith(".debug") || s.name == ".line" || s.name == ".gdb_index") {
                debugSecs.add(s.name)
            }
            if (s.type == 2L) hasSymtab = true
            if (s.type == 7L && s.size in 16L..4096L) {
                buildId = extractBuildId(readSlice(uri, s.offset, s.size.toInt()), order) ?: buildId
            }
        }
        if (buildId == null) {
            for (ph in phList) {
                if (ph.type == 4L && ph.filesz in 16L..4096L) {
                    buildId = extractBuildId(readSlice(uri, ph.offset, ph.filesz.toInt()), order)
                    if (buildId != null) break
                }
            }
        }

        val isStripped = !hasSymtab && debugSecs.isEmpty()
        if (!hasSymtab) {
            unrecoverable.add("Stripped static symbols (.symtab absent); local function names are not present.")
        }
        if (debugSecs.isEmpty()) {
            unrecoverable.add("No DWARF debug info (.debug_*) found; source file/line metadata is unavailable.")
        }

        val strings = streamStrings(uri, size)

        return ElfLibraryReport(
            slot = info.slot,
            uriString = info.uri.toString(),
            fileName = info.displayName,
            fileSizeBytes = size,
            sha256Hex = info.sha256Hex,
            fingerprint = info.fingerprint,
            isValidElf = true,
            elfClass = elfClass,
            endianness = endianness,
            architecture = arch,
            entryPoint = entry,
            programHeaderOffset = phOff,
            sectionHeaderOffset = shOff,
            programHeaderCount = phList.size,
            sectionHeaderCount = sections.size,
            isStripped = isStripped,
            debugInfoSummary = if (debugSecs.isEmpty()) "None (Stripped)" else debugSecs.joinToString(", "),
            buildIdHex = buildId,
            soname = null,
            neededLibraries = emptyList(),
            programHeaders = phList,
            loadableSegments = loadable,
            sectionHeaders = sections,
            symbols = emptyList(),
            exportedFunctions = emptyList(),
            importedFunctions = emptyList(),
            relocations = emptyList(),
            stringTableEntries = strings,
            unrecoverableNotes = unrecoverable,
            statusSummary = "Valid ELF (${elfClass.label}, ${architecture.label})"
        )
    }

    private fun extractBuildId(note: ByteArray, order: ByteOrder): String? {
        if (note.size < 16) return null
        val buf = ByteBuffer.wrap(note).order(order)
        var pos = 0
        var guard = 0
        while (pos + 12 <= note.size && guard < 128) {
            guard++
            val namesz = u32(buf, pos).toInt()
            val descsz = u32(buf, pos + 4).toInt()
            val nType = u32(buf, pos + 8)
            val nameStart = pos + 12
            if (namesz < 0 || descsz < 0 || nameStart + namesz + descsz > note.size) break
            val name = String(note.copyOfRange(nameStart, nameStart + namesz), Charsets.US_ASCII).trimEnd('\u0000')
            val descStart = nameStart + ((namesz + 3) and -4)
            if (nType == 3L && name == "GNU" && descStart + descsz <= note.size) {
                return note.copyOfRange(descStart, descStart + descsz).joinToString("") { "%02x".format(it) }
            }
            pos = descStart + ((descsz + 3) and -4)
        }
        return null
    }

    private fun phTypeName(t: Long): String = when (t) {
        0L -> "PT_NULL"
        1L -> "PT_LOAD"
        2L -> "PT_DYNAMIC"
        3L -> "PT_INTERP"
        4L -> "PT_NOTE"
        6L -> "PT_PHDR"
        0x6474e550L -> "PT_GNU_EH_FRAME"
        0x6474e551L -> "PT_GNU_STACK"
        0x6474e552L -> "PT_GNU_RELRO"
        else -> "PT_0x${t.toString(16)}"
    }

    private fun invalidReport(info: ImportedFileInfo, reason: String): ElfLibraryReport =
        ElfLibraryReport(
            slot = info.slot,
            uriString = info.uri.toString(),
            fileName = info.displayName,
            fileSizeBytes = info.sizeBytes,
            sha256Hex = info.sha256Hex,
            fingerprint = info.fingerprint,
            isValidElf = false,
            elfClass = ElfClass.UNKNOWN,
            endianness = ElfEndianness.UNKNOWN,
            architecture = TargetArch.UNKNOWN,
            entryPoint = 0L,
            programHeaderOffset = 0L,
            sectionHeaderOffset = 0L,
            programHeaderCount = 0,
            sectionHeaderCount = 0,
            isStripped = true,
            debugInfoSummary = "Unavailable",
            buildIdHex = null,
            soname = null,
            neededLibraries = emptyList(),
            programHeaders = emptyList(),
            loadableSegments = emptyList(),
            sectionHeaders = emptyList(),
            symbols = emptyList(),
            exportedFunctions = emptyList(),
            importedFunctions = emptyList(),
            relocations = emptyList(),
            stringTableEntries = emptySet(),
            unrecoverableNotes = listOf(reason),
            statusSummary = reason
        )

    companion object {
        fun u16(b: ByteBuffer, off: Int): Int = b.getShort(off).toInt() and 0xFFFF
        fun u32(b: ByteBuffer, off: Int): Long = b.getInt(off).toLong() and 0xFFFFFFFFL
        fun u64(b: ByteBuffer, off: Int): Long = b.getLong(off)
        fun readAsciiZ(blob: ByteArray, off: Int): String {
            if (off < 0 || off >= blob.size) return ""
            val sb = StringBuilder()
            var i = off
            while (i < blob.size && sb.length < 256) {
                val c = blob[i].toInt() and 0xFF
                if (c == 0) break
                if (c in 32..126) sb.append(c.toChar())
                i++
            }
            return sb.toString()
        }
    }
}
