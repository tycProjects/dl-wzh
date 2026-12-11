package com.jm2k.ultimate.v22.comparison

import android.net.Uri
import com.jm2k.ultimate.v22.elf.ElfParser
import com.jm2k.ultimate.v22.model.*
import kotlinx.coroutines.ensureActive
import kotlin.math.min

class ThreeLibraryComparator(private val parser: ElfParser) {

    suspend fun compare(
        original: ElfLibraryReport?,
        modded: ElfLibraryReport?,
        target: ElfLibraryReport?
    ): ThreeLibraryComparisonResult {
        val metaDiffs = mutableListOf<String>()
        val structDiffs = mutableListOf<String>()
        val sectionDiffs = mutableListOf<String>()
        val symDiffs = mutableListOf<String>()
        val depDiffs = mutableListOf<String>()
        val conflicts = mutableListOf<LibraryConflict>()

        val present = listOfNotNull(original, modded, target)
        if (present.size < 2) {
            return ThreeLibraryComparisonResult(
                metadataDifferences = listOf("Import at least two libraries (ORIGINAL, MODDED, TARGET) to compare."),
                structuralDifferences = emptyList(),
                changedSections = emptyList(),
                symbolDifferences = emptyList(),
                dependencyDifferences = emptyList(),
                conflicts = emptyList(),
                overallCompatibilityNote = "Awaiting library imports."
            )
        }

        // Metadata & size comparison (explicitly not treating equal file size as compatibility)
        present.forEach { r ->
            metaDiffs.add(
                "${r.slot.label} (${r.fileName}): ${r.fileSizeBytes} bytes, ${r.elfClass.label}, ${r.architecture.label}, SONAME=${r.soname ?: "none"}, BuildID=${r.buildIdHex ?: "none"}"
            )
        }
        if (original != null && modded != null && original.fileSizeBytes == modded.fileSizeBytes && original.sha256Hex != modded.sha256Hex) {
            metaDiffs.add("Note: ORIGINAL and MODDED have identical byte size (${original.fileSizeBytes}) but different SHA-256 hashes; equal file size does not guarantee compatibility.")
        }
        if (original != null && target != null && original.fileSizeBytes == target.fileSizeBytes && original.sha256Hex != target.sha256Hex) {
            metaDiffs.add("Note: ORIGINAL and TARGET have identical byte size (${original.fileSizeBytes}) but different SHA-256 hashes; equal file size does not guarantee compatibility.")
        }

        // ELF class & architecture checks
        val distinctClasses = present.filter { it.isValidElf }.map { it.elfClass }.toSet()
        val distinctArchs = present.filter { it.isValidElf }.map { it.architecture }.toSet()
        if (distinctClasses.size > 1) {
            structDiffs.add("ELF class mismatch across imported libraries: ${distinctClasses.joinToString { it.label }}")
        }
        if (distinctArchs.size > 1) {
            structDiffs.add("Architecture mismatch across imported libraries: ${distinctArchs.joinToString { it.label }}")
        }
        present.zipWithNext().forEach { (a, b) ->
            if (a.entryPoint != b.entryPoint) {
                structDiffs.add("Entry point differs between ${a.slot.label} (0x${a.entryPoint.toString(16)}) and ${b.slot.label} (0x${b.entryPoint.toString(16)}).")
            }
            if (a.programHeaderCount != b.programHeaderCount || a.sectionHeaderCount != b.sectionHeaderCount) {
                structDiffs.add("Header counts differ between ${a.slot.label} (${a.programHeaderCount} PHDR / ${a.sectionHeaderCount} SHDR) and ${b.slot.label} (${b.programHeaderCount} PHDR / ${b.sectionHeaderCount} SHDR).")
            }
        }

        // Section differences
        val secMaps = present.associate { r -> r.slot to r.sectionHeaders.associateBy { it.name } }
        val allSecNames = secMaps.values.flatMap { it.keys }.distinct()
        for (name in allSecNames) {
            val sizes = present.mapNotNull { r -> secMaps[r.slot]?.get(name)?.let { "${r.slot.name}:${it.size}B" } }
            if (sizes.map { it.substringAfter(":") }.toSet().size > 1 || sizes.size < present.size) {
                sectionDiffs.add("Section '$name' differs -> ${sizes.joinToString(", ")}")
            }
        }

        // Symbol differences
        val symSets = present.associate { r -> r.slot to r.symbols.map { it.name }.toSet() }
        if (original != null && modded != null) {
            val oSet = symSets[LibSlot.ORIGINAL].orEmpty()
            val mSet = symSets[LibSlot.MODDED].orEmpty()
            val added = (mSet - oSet).take(15)
            val removed = (oSet - mSet).take(15)
            if (added.isNotEmpty()) symDiffs.add("MODDED vs ORIGINAL added symbols (${added.size} shown): ${added.joinToString(", ")}")
            if (removed.isNotEmpty()) symDiffs.add("MODDED vs ORIGINAL removed symbols (${removed.size} shown): ${removed.joinToString(", ")}")
        }
        if (original != null && target != null) {
            val oSet = symSets[LibSlot.ORIGINAL].orEmpty()
            val tSet = symSets[LibSlot.TARGET].orEmpty()
            val added = (tSet - oSet).take(15)
            val removed = (oSet - tSet).take(15)
            if (added.isNotEmpty()) symDiffs.add("TARGET vs ORIGINAL added symbols (${added.size} shown): ${added.joinToString(", ")}")
            if (removed.isNotEmpty()) symDiffs.add("TARGET vs ORIGINAL removed symbols (${removed.size} shown): ${removed.joinToString(", ")}")
        }

        // Dependency differences
        present.zipWithNext().forEach { (a, b) ->
            val aDeps = a.neededLibraries.toSet()
            val bDeps = b.neededLibraries.toSet()
            if (aDeps != bDeps) {
                depDiffs.add("${a.slot.label} deps [${aDeps.joinToString()}] vs ${b.slot.label} deps [${bDeps.joinToString()}]")
            }
        }

        // Bounded byte-level conflict scan across sampled overlapping window (up to 4 MB)
        val scanLimit = minOf(
            4L * 1024L * 1024L,
            present.minOf { it.fileSizeBytes }
        ).toInt()

        if (scanLimit > 0) {
            val oSlice = original?.let { parser.readSlice(Uri.parse(it.uriString), 0L, scanLimit) } ?: ByteArray(0)
            val mSlice = modded?.let { parser.readSlice(Uri.parse(it.uriString), 0L, scanLimit) } ?: ByteArray(0)
            val tSlice = target?.let { parser.readSlice(Uri.parse(it.uriString), 0L, scanLimit) } ?: ByteArray(0)

            val maxLen = maxOf(oSlice.size, mSlice.size, tSlice.size)
            var i = 0
            while (i < maxLen && conflicts.size < 200) {
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                val oByte = if (i < oSlice.size) oSlice[i] else null
                val mByte = if (i < mSlice.size) mSlice[i] else null
                val tByte = if (i < tSlice.size) tSlice[i] else null

                val nonNull = listOfNotNull(oByte, mByte, tByte)
                if (nonNull.toSet().size > 1) {
                    val mode = when {
                        oByte != null && mByte != null && oByte != mByte && (tByte == null || oByte == tByte) ->
                            PairComparisonMode.ORIG_VS_MODDED
                        oByte != null && tByte != null && oByte != tByte && (mByte == null || oByte == mByte) ->
                            PairComparisonMode.ORIG_VS_TARGET
                        else ->
                            PairComparisonMode.MODDED_VS_TARGET
                    }

                    val secName = findSectionAtOffset(present.first(), i.toLong())
                    val symName = findSymbolNearOffset(present.first(), i.toLong())
                    val warn = if (distinctArchs.size > 1 || distinctClasses.size > 1) {
                        "High risk: libraries have differing architecture or ELF class."
                    } else {
                        "Byte difference detected; verify instruction/data alignment before assuming compatibility."
                    }

                    conflicts.add(
                        LibraryConflict(
                            id = "CONF_${conflicts.size + 1}",
                            pairMode = mode,
                            fileOffsetHex = "0x${i.toString(16).uppercase().padStart(8, '0')}",
                            originalValueHex = oByte?.let { "0x%02X".format(it) } ?: "N/A",
                            moddedValueHex = mByte?.let { "0x%02X".format(it) } ?: "N/A",
                            targetValueHex = tByte?.let { "0x%02X".format(it) } ?: "N/A",
                            affectedSection = secName,
                            relatedSymbol = symName,
                            compatibilityWarning = warn,
                            explanation = "Values differ at offset 0x${i.toString(16).uppercase()} across compared libraries."
                        )
                    )
                }
                i++
            }
        }

        val compatNote = when {
            distinctArchs.size > 1 || distinctClasses.size > 1 ->
                "Incompatible architecture or ELF class detected across libraries. Do not merge or interchange directly."
            conflicts.isEmpty() ->
                "No byte conflicts found in scanned range; check full metadata and dependencies before use."
            else ->
                "Detected ${conflicts.size} conflict(s) (bounded scan). Neither MODDED nor TARGET is automatically declared winner."
        }

        return ThreeLibraryComparisonResult(
            metadataDifferences = metaDiffs,
            structuralDifferences = structDiffs,
            changedSections = sectionDiffs,
            symbolDifferences = symDiffs,
            dependencyDifferences = depDiffs,
            conflicts = conflicts,
            overallCompatibilityNote = compatNote
        )
    }

    private fun findSectionAtOffset(report: ElfLibraryReport, off: Long): String {
        val hit = report.sectionHeaders.firstOrNull { s ->
            s.size > 0L && off >= s.offset && off < s.offset + s.size
        }
        return hit?.name ?: "Unmapped / Stripped Section"
    }

    private fun findSymbolNearOffset(report: ElfLibraryReport, off: Long): String {
        val hit = report.symbols.firstOrNull { sym ->
            sym.value > 0L && off >= sym.value && off < sym.value + maxOf(sym.size, 4L)
        }
        return hit?.name ?: "None / Stripped"
    }
}
