package com.jm2k.ultimate.v21.elf

import android.net.Uri
import com.jm2k.ultimate.v21.model.*
import kotlinx.coroutines.ensureActive
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ElfMetadataParser(private val reader: ElfReader) {

    suspend fun parse(
        uri: Uri,
        fileName: String,
        fileSizeBytes: Long,
        fingerprint: String
    ): ElfAnalysisReport {
        val missingExplanations = mutableListOf<String>()

        if (fileSizeBytes < 52L) {
            return invalidReport(
                fileName, fileSizeBytes, fingerprint,
                "File is smaller than a valid ELF header (${fileSizeBytes} bytes)."
            )
        }

        val identBytes = reader.readSlice(uri, 0L, 16)
        if (identBytes.size < 16 ||
            identBytes[0] != 0x7F.toByte() ||
            identBytes[1] != 'E'.code.toByte() ||
            identBytes[2] != 'L'.code.toByte() ||
            identBytes[3] != 'F'.code.toByte()
        ) {
            return invalidReport(
                fileName, fileSizeBytes, fingerprint,
                "Missing ELF magic header (7F 45 4C 46). File is not a valid ELF binary."
            )
        }

        val eiClass = identBytes[4].toInt() and 0xFF
        val eiData = identBytes[5].toInt() and 0xFF

        val elfClass = when (eiClass) {
            1 -> ElfClass.ELF32
            2 -> ElfClass.ELF64
            else -> ElfClass.UNKNOWN
        }
        val endianness = when (eiData) {
            1 -> ElfEndianness.LITTLE_ENDIAN
            2 -> ElfEndianness.BIG_ENDIAN
            else -> ElfEndianness.UNKNOWN
        }

        if (elfClass == ElfClass.UNKNOWN || endianness == ElfEndianness.UNKNOWN) {
            return invalidReport(
                fileName, fileSizeBytes, fingerprint,
                "Unsupported ELF class ($eiClass) or endianness ($eiData)."
            )
        }

        val byteOrder = if (endianness == ElfEndianness.BIG_ENDIAN) ByteOrder.BIG_ENDIAN else ByteOrder.LITTLE_ENDIAN
        val headerSize = if (elfClass == ElfClass.ELF64) 64 else 52
        val hdrSlice = reader.readSlice(uri, 0L, headerSize)
        if (hdrSlice.size < headerSize) {
            return invalidReport(
                fileName, fileSizeBytes, fingerprint,
                "Truncated ELF header (${hdrSlice.size} of $headerSize bytes)."
            )
        }

        val buf = ByteBuffer.wrap(hdrSlice).order(byteOrder)
        val eMachine = ElfReader.u16(buf, 18)
        val arch = when (eMachine) {
            183 -> TargetArch.ARM64_V8A
            40 -> TargetArch.ARMEABI_V7A
            62 -> TargetArch.X86_64
            3 -> TargetArch.X86
            else -> TargetArch.UNKNOWN
        }

        val entryPoint: Long
        val phOff: Long
        val shOff: Long
        val phEntSize: Int
        val phNum: Int
        val shEntSize: Int
        val shNum: Int
        val shStrNdx: Int

        if (elfClass == ElfClass.ELF64) {
            entryPoint = ElfReader.u64(buf, 24)
            phOff = ElfReader.u64(buf, 32)
            shOff = ElfReader.u64(buf, 40)
            phEntSize = ElfReader.u16(buf, 54)
            phNum = ElfReader.u16(buf, 56)
            shEntSize = ElfReader.u16(buf, 58)
            shNum = ElfReader.u16(buf, 60)
            shStrNdx = ElfReader.u16(buf, 62)
        } else {
            entryPoint = ElfReader.u32(buf, 24)
            phOff = ElfReader.u32(buf, 28)
            shOff = ElfReader.u32(buf, 32)
            phEntSize = ElfReader.u16(buf, 42)
            phNum = ElfReader.u16(buf, 44)
            shEntSize = ElfReader.u16(buf, 46)
            shNum = ElfReader.u16(buf, 48)
            shStrNdx = ElfReader.u16(buf, 50)
        }

        val safePhNum = minOf(phNum, MAX_PROGRAM_HEADERS)
        val programHeaders = ArrayList<ProgramHeaderInfo>(safePhNum)
        val loadableSegments = ArrayList<ProgramHeaderInfo>()

        if (phOff > 0L && phEntSize > 0 && safePhNum > 0) {
            val phTableBytes = reader.readSlice(uri, phOff, safePhNum * phEntSize)
            val phBuf = ByteBuffer.wrap(phTableBytes).order(byteOrder)
            for (i in 0 until safePhNum) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val base = i * phEntSize
                if (base + phEntSize > phTableBytes.size) break

                val pType: Long
                val pFlags: Long
                val pOffset: Long
                val pVaddr: Long
                val pPaddr: Long
                val pFilesz: Long
                val pMemsz: Long
                val pAlign: Long

                if (elfClass == ElfClass.ELF64 && phEntSize >= 56) {
                    pType = ElfReader.u32(phBuf, base)
                    pFlags = ElfReader.u32(phBuf, base + 4)
                    pOffset = ElfReader.u64(phBuf, base + 8)
                    pVaddr = ElfReader.u64(phBuf, base + 16)
                    pPaddr = ElfReader.u64(phBuf, base + 24)
                    pFilesz = ElfReader.u64(phBuf, base + 32)
                    pMemsz = ElfReader.u64(phBuf, base + 40)
                    pAlign = ElfReader.u64(phBuf, base + 48)
                } else if (elfClass == ElfClass.ELF32 && phEntSize >= 32) {
                    pType = ElfReader.u32(phBuf, base)
                    pOffset = ElfReader.u32(phBuf, base + 4)
                    pVaddr = ElfReader.u32(phBuf, base + 8)
                    pPaddr = ElfReader.u32(phBuf, base + 12)
                    pFilesz = ElfReader.u32(phBuf, base + 16)
                    pMemsz = ElfReader.u32(phBuf, base + 20)
                    pFlags = ElfReader.u32(phBuf, base + 24)
                    pAlign = ElfReader.u32(phBuf, base + 28)
                } else {
                    break
                }

                val info = ProgramHeaderInfo(
                    index = i,
                    type = pType,
                    typeName = programTypeName(pType),
                    flags = pFlags,
                    offset = pOffset,
                    vaddr = pVaddr,
                    paddr = pPaddr,
                    filesz = pFilesz,
                    memsz = pMemsz,
                    align = pAlign
                )
                programHeaders.add(info)
                if (pType == 1L) {
                    loadableSegments.add(info)
                }
            }
        } else {
            missingExplanations.add("Program header table is absent or zero-length; segment layout cannot be inspected.")
        }

        val safeShNum = minOf(shNum, MAX_SECTION_HEADERS)
        val rawSections = ArrayList<SectionHeaderInfo>(safeShNum)
        val rawNameOffsets = ArrayList<Int>(safeShNum)
        if (shOff > 0L && shEntSize > 0 && safeShNum > 0 && shOff + (safeShNum.toLong() * shEntSize) <= fileSizeBytes) {
            val shTableBytes = reader.readSlice(uri, shOff, safeShNum * shEntSize)
            val shBuf = ByteBuffer.wrap(shTableBytes).order(byteOrder)
            for (i in 0 until safeShNum) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val base = i * shEntSize
                if (base + shEntSize > shTableBytes.size) break

                val shNameIdx = ElfReader.u32(shBuf, base).toInt()
                val shType = ElfReader.u32(shBuf, base + 4)
                val shFlags: Long
                val shAddr: Long
                val shOffset: Long
                val shSize: Long
                val shLink: Long
                val shInfo: Long
                val shAddrAlign: Long
                val shEntSizeVal: Long

                if (elfClass == ElfClass.ELF64 && shEntSize >= 64) {
                    shFlags = ElfReader.u64(shBuf, base + 8)
                    shAddr = ElfReader.u64(shBuf, base + 16)
                    shOffset = ElfReader.u64(shBuf, base + 24)
                    shSize = ElfReader.u64(shBuf, base + 32)
                    shLink = ElfReader.u32(shBuf, base + 40)
                    shInfo = ElfReader.u32(shBuf, base + 44)
                    shAddrAlign = ElfReader.u64(shBuf, base + 48)
                    shEntSizeVal = ElfReader.u64(shBuf, base + 56)
                } else if (elfClass == ElfClass.ELF32 && shEntSize >= 40) {
                    shFlags = ElfReader.u32(shBuf, base + 8)
                    shAddr = ElfReader.u32(shBuf, base + 12)
                    shOffset = ElfReader.u32(shBuf, base + 16)
                    shSize = ElfReader.u32(shBuf, base + 20)
                    shLink = ElfReader.u32(shBuf, base + 24)
                    shInfo = ElfReader.u32(shBuf, base + 28)
                    shAddrAlign = ElfReader.u32(shBuf, base + 32)
                    shEntSizeVal = ElfReader.u32(shBuf, base + 36)
                } else {
                    break
                }

                rawNameOffsets.add(shNameIdx)
                rawSections.add(
                    SectionHeaderInfo(
                        index = i,
                        name = "sec_$i",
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
            missingExplanations.add("Section headers are stripped or absent; static symbol/section names cannot be recovered from a section header table.")
        }

        val sectionHeaders = if (shStrNdx in rawSections.indices) {
            val strSec = rawSections[shStrNdx]
            if (strSec.size in 1L..(16L * 1024L * 1024L)) {
                val strBlob = reader.readSlice(uri, strSec.offset, strSec.size.toInt())
                rawSections.mapIndexed { idx, sec ->
                    val resolved = readNullTerminatedAscii(strBlob, rawNameOffsets.getOrElse(idx) { 0 })
                    sec.copy(name = resolved.ifEmpty { sec.name })
                }
            } else rawSections
        } else rawSections

        var gnuBuildId: String? = null
        val debugSections = mutableListOf<String>()
        var hasSymtab = false

        for (sec in sectionHeaders) {
            if (sec.name.startsWith(".debug") || sec.name == ".line" || sec.name == ".gdb_index") {
                debugSections.add(sec.name)
            }
            if (sec.type == 2L) hasSymtab = true
            if (sec.type == 7L && sec.size in 16L..4096L) {
                val noteBytes = reader.readSlice(uri, sec.offset, sec.size.toInt())
                gnuBuildId = parseGnuBuildId(noteBytes, byteOrder) ?: gnuBuildId
            }
        }

        if (gnuBuildId == null) {
            for (ph in programHeaders) {
                if (ph.type == 4L && ph.filesz in 16L..4096L) {
                    val noteBytes = reader.readSlice(uri, ph.offset, ph.filesz.toInt())
                    gnuBuildId = parseGnuBuildId(noteBytes, byteOrder)
                    if (gnuBuildId != null) break
                }
            }
        }

        val isStripped = !hasSymtab && debugSections.isEmpty()
        if (!hasSymtab) {
            missingExplanations.add("Static symbol table (.symtab) is absent; local function names and private symbols are stripped.")
        }
        if (debugSections.isEmpty()) {
            missingExplanations.add("DWARF/debug sections (.debug_*) are absent; line numbers, source files, and variable types are unavailable.")
        }

        val extractedStrings = reader.extractReadableStrings(uri, fileSizeBytes)

        return ElfAnalysisReport(
            fileFingerprint = fingerprint,
            fileName = fileName,
            fileSizeBytes = fileSizeBytes,
            isValidElf = true,
            elfClass = elfClass,
            endianness = endianness,
            architecture = arch,
            entryPoint = entryPoint,
            programHeaderOffset = phOff,
            sectionHeaderOffset = shOff,
            programHeaderCount = programHeaders.size,
            sectionHeaderCount = sectionHeaders.size,
            isStripped = isStripped,
            missingInfoExplanations = missingExplanations,
            gnuBuildId = gnuBuildId,
            debugInfoSummary = if (debugSections.isEmpty()) "None (Stripped / Release Build)" else "Present (${debugSections.joinToString()})",
            soname = null,
            neededLibraries = emptyList(),
            programHeaders = programHeaders,
            loadableSegments = loadableSegments,
            sectionHeaders = sectionHeaders,
            symbols = emptyList(),
            exportedSymbols = emptyList(),
            importedSymbols = emptyList(),
            extractedStrings = extractedStrings,
            analysisComplete = true,
            statusMessage = "ELF analysis completed (${elfClass.label}, ${arch.label})."
        )
    }

    private fun parseGnuBuildId(noteBytes: ByteArray, order: ByteOrder): String? {
        if (noteBytes.size < 16) return null
        val buf = ByteBuffer.wrap(noteBytes).order(order)
        var cursor = 0
        var guard = 0
        while (cursor + 12 <= noteBytes.size && guard < 128) {
            guard++
            val namesz = ElfReader.u32(buf, cursor).toInt()
            val descsz = ElfReader.u32(buf, cursor + 4).toInt()
            val noteType = ElfReader.u32(buf, cursor + 8)
            val dataStart = cursor + 12
            if (namesz < 0 || descsz < 0 || dataStart + namesz + descsz > noteBytes.size) break
            val nameBytes = noteBytes.copyOfRange(dataStart, dataStart + namesz)
            val nameStr = String(nameBytes, Charsets.US_ASCII).trimEnd(' ')
            val descStart = dataStart + align4(namesz)
            if (noteType == 3L && nameStr == "GNU" && descStart + descsz <= noteBytes.size) {
                return noteBytes.copyOfRange(descStart, descStart + descsz)
                    .joinToString("") { "%02x".format(it) }
            }
            cursor = descStart + align4(descsz)
        }
        return null
    }

    private fun align4(v: Int): Int = (v + 3) and -4

    private fun readNullTerminatedAscii(blob: ByteArray, offset: Int): String {
        if (offset < 0 || offset >= blob.size) return ""
        val sb = StringBuilder()
        var i = offset
        while (i < blob.size && sb.length < 128) {
            val b = blob[i].toInt() and 0xFF
            if (b == 0) break
            if (b in 32..126) sb.append(b.toChar())
            i++
        }
        return sb.toString()
    }

    private fun programTypeName(type: Long): String = when (type) {
        0L -> "PT_NULL"
        1L -> "PT_LOAD"
        2L -> "PT_DYNAMIC"
        3L -> "PT_INTERP"
        4L -> "PT_NOTE"
        6L -> "PT_PHDR"
        0x6474e550L -> "PT_GNU_EH_FRAME"
        0x6474e551L -> "PT_GNU_STACK"
        0x6474e552L -> "PT_GNU_RELRO"
        else -> "PT_0x${type.toString(16)}"
    }

    private fun invalidReport(
        fileName: String,
        fileSizeBytes: Long,
        fingerprint: String,
        reason: String
    ): ElfAnalysisReport = ElfAnalysisReport(
        fileFingerprint = fingerprint,
        fileName = fileName,
        fileSizeBytes = fileSizeBytes,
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
        missingInfoExplanations = listOf(reason),
        gnuBuildId = null,
        debugInfoSummary = "Unavailable",
        soname = null,
        neededLibraries = emptyList(),
        programHeaders = emptyList(),
        loadableSegments = emptyList(),
        sectionHeaders = emptyList(),
        symbols = emptyList(),
        exportedSymbols = emptyList(),
        importedSymbols = emptyList(),
        extractedStrings = emptySet(),
        analysisComplete = false,
        statusMessage = reason
    )

    companion object {
        const val MAX_PROGRAM_HEADERS = 256
        const val MAX_SECTION_HEADERS = 4096
    }
}
