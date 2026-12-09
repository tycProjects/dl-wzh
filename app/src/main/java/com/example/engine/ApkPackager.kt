package com.example.engine

import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.DigestOutputStream
import java.security.MessageDigest
import java.security.Signature
import java.util.UUID
import java.util.zip.CRC32
import java.util.zip.Deflater
import java.util.zip.DeflaterOutputStream

/**
 * Packages APK entries with 4-byte alignment for STORED files (required for resources.arsc on Android 11+),
 * computes JAR v1 (META-INF/MANIFEST.MF, CERT.SF, CERT.RSA), and appends an APK Signature Scheme v2 block.
 *
 * Uses disk-backed streaming I/O so large 50 MB - 200 MB+ payloads never exhaust JVM heap memory.
 */
object ApkPackager {

    data class ZipEntryInput(
        val name: String,
        val data: ByteArray,
        val stored: Boolean = false
    )

    sealed interface ZipEntrySource {
        val name: String
        val stored: Boolean

        data class Bytes(
            override val name: String,
            val data: ByteArray,
            override val stored: Boolean = false
        ) : ZipEntrySource

        data class FileEntry(
            override val name: String,
            val file: File,
            override val stored: Boolean = false
        ) : ZipEntrySource
    }

    data class BuildResult(
        val outputFile: File,
        val sizeBytes: Long,
        val sha256Hex: String,
        val entryCount: Int
    )

    private const val APK_SIG_BLOCK_MAGIC = "APK Sig Block 42"
    private const val APK_SIG_SCHEME_V2_BLOCK_ID = 0x7109871a
    private const val SIG_ALG_RSA_PKCS1_SHA256 = 0x0103
    private const val CHUNK_SIZE = 1048576 // 1 MB
    private const val STREAM_BUF_SIZE = 65536 // 64 KB

    /**
     * Backwards-compatible wrapper for in-memory entries. Delegates to streaming implementation.
     */
    fun packageAndSignApk(
        entries: List<ZipEntryInput>,
        identity: Asn1Der.SigningIdentity,
        outputFile: File,
        onLog: (String) -> Unit = {}
    ): BuildResult {
        val sources = entries.map { ZipEntrySource.Bytes(it.name, it.data, it.stored) }
        return packageAndSignApkStreaming(sources, identity, outputFile, workDir = null, onLog = onLog)
    }

    /**
     * Backwards-compatible wrapper for plain ZIP packaging. Delegates to streaming implementation.
     */
    fun packagePlainZip(
        entries: List<ZipEntryInput>,
        outputFile: File
    ): BuildResult {
        val sources = entries.map { ZipEntrySource.Bytes(it.name, it.data, it.stored) }
        return packagePlainZipStreaming(sources, outputFile, workDir = null)
    }

    /**
     * Builds and signs a complete APK file using disk-backed streaming I/O (safe for 50MB/200MB+ APKs).
     */
    fun packageAndSignApkStreaming(
        sources: List<ZipEntrySource>,
        identity: Asn1Der.SigningIdentity,
        outputFile: File,
        workDir: File? = null,
        onLog: (String) -> Unit = {}
    ): BuildResult {
        outputFile.parentFile?.mkdirs()

        val payloadSources = sources.filterNot {
            it.name.startsWith("META-INF/", ignoreCase = true)
        }

        onLog("Menyusun MANIFEST.MF & CERT.SF (${payloadSources.size} entri)...")
        val manifestMf = buildManifestMfStreaming(payloadSources)
        val certSf = buildCertSf(manifestMf)
        val certRsa = Asn1Der.createPkcs7Signature(certSf, identity)

        val allSources = payloadSources + listOf(
            ZipEntrySource.Bytes("META-INF/MANIFEST.MF", manifestMf, stored = false),
            ZipEntrySource.Bytes("META-INF/CERT.SF", certSf, stored = false),
            ZipEntrySource.Bytes("META-INF/CERT.RSA", certRsa, stored = false)
        )

        val scratchParent = (workDir ?: outputFile.parentFile ?: File(System.getProperty("java.io.tmpdir") ?: "/tmp"))
            .apply { mkdirs() }
        val scratchDir = File(scratchParent, "pkg_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }

        val rawEntriesFile = File(scratchDir, "entries.bin")
        val cdFile = File(scratchDir, "cd.bin")
        val deflateScratch = File(scratchDir, "deflate.tmp")

        try {
            onLog("Mengemas ZIP 4-byte aligned via streaming disk (${allSources.size} entri)...")
            val (entriesSize, cdSize) = writeAlignedZipSectionsToDisk(
                sources = allSources,
                entriesFile = rawEntriesFile,
                cdFile = cdFile,
                deflateScratch = deflateScratch
            )

            val cdOffsetLong = entriesSize
            val cdSizeInt = cdSize.toInt()
            val cdOffsetInt = cdOffsetLong.toInt()
            val eocdBase = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(0x06054b50)
                putShort(0)
                putShort(0)
                putShort((allSources.size and 0xFFFF).toShort())
                putShort((allSources.size and 0xFFFF).toShort())
                putInt(cdSizeInt)
                putInt(cdOffsetInt)
                putShort(0)
            }.array()

            onLog("Menambahkan APK Signature Scheme v2 (RSA-2048 SHA-256)...")
            val contentDigest = computeApkV2DigestStreaming(rawEntriesFile, cdFile, eocdBase)
            val sigBlock = buildApkSigBlockV2(contentDigest, identity)

            val updatedEocd = eocdBase.copyOf()
            val newCdOffset = (cdOffsetLong + sigBlock.size.toLong()).toInt()
            ByteBuffer.wrap(updatedEocd).order(ByteOrder.LITTLE_ENDIAN).putInt(16, newCdOffset)

            val md = MessageDigest.getInstance("SHA-256")
            DigestOutputStream(BufferedOutputStream(FileOutputStream(outputFile), STREAM_BUF_SIZE), md).use { out ->
                copyFileToStream(rawEntriesFile, out)
                out.write(sigBlock)
                copyFileToStream(cdFile, out)
                out.write(updatedEocd)
                out.flush()
            }

            val fileHash = md.digest().joinToString("") { "%02x".format(it) }
            val finalSize = outputFile.length()
            onLog("APK selesai ditandatangani ($finalSize byte). SHA-256: ${fileHash.take(23)}...")

            return BuildResult(
                outputFile = outputFile,
                sizeBytes = finalSize,
                sha256Hex = fileHash,
                entryCount = allSources.size
            )
        } finally {
            scratchDir.deleteRecursively()
        }
    }

    /**
     * Packages arbitrary files into a standard ZIP archive using streaming disk I/O.
     */
    fun packagePlainZipStreaming(
        sources: List<ZipEntrySource>,
        outputFile: File,
        workDir: File? = null
    ): BuildResult {
        outputFile.parentFile?.mkdirs()
        val scratchParent = (workDir ?: outputFile.parentFile ?: File(System.getProperty("java.io.tmpdir") ?: "/tmp"))
            .apply { mkdirs() }
        val scratchDir = File(scratchParent, "zip_${UUID.randomUUID().toString().take(8)}").apply { mkdirs() }

        val rawEntriesFile = File(scratchDir, "entries.bin")
        val cdFile = File(scratchDir, "cd.bin")
        val deflateScratch = File(scratchDir, "deflate.tmp")

        try {
            val (entriesSize, cdSize) = writeAlignedZipSectionsToDisk(
                sources = sources,
                entriesFile = rawEntriesFile,
                cdFile = cdFile,
                deflateScratch = deflateScratch
            )
            val eocd = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(0x06054b50)
                putShort(0)
                putShort(0)
                putShort((sources.size and 0xFFFF).toShort())
                putShort((sources.size and 0xFFFF).toShort())
                putInt(cdSize.toInt())
                putInt(entriesSize.toInt())
                putShort(0)
            }.array()

            val md = MessageDigest.getInstance("SHA-256")
            DigestOutputStream(BufferedOutputStream(FileOutputStream(outputFile), STREAM_BUF_SIZE), md).use { out ->
                copyFileToStream(rawEntriesFile, out)
                copyFileToStream(cdFile, out)
                out.write(eocd)
                out.flush()
            }

            val fileHash = md.digest().joinToString("") { "%02x".format(it) }
            return BuildResult(
                outputFile = outputFile,
                sizeBytes = outputFile.length(),
                sha256Hex = fileHash,
                entryCount = sources.size
            )
        } finally {
            scratchDir.deleteRecursively()
        }
    }

    private fun buildManifestMfStreaming(sources: List<ZipEntrySource>): ByteArray {
        val sb = StringBuilder()
        sb.append("Manifest-Version: 1.0\r\n")
        sb.append("Created-By: ForgeAPK Studio\r\n\r\n")
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(STREAM_BUF_SIZE)

        for (src in sources) {
            md.reset()
            when (src) {
                is ZipEntrySource.Bytes -> md.update(src.data)
                is ZipEntrySource.FileEntry -> {
                    FileInputStream(src.file).use { fis ->
                        while (true) {
                            val r = fis.read(buf)
                            if (r <= 0) break
                            md.update(buf, 0, r)
                        }
                    }
                }
            }
            val digestB64 = base64Encode(md.digest())
            appendAttribute72(sb, "Name: ${src.name}")
            appendAttribute72(sb, "SHA-256-Digest: $digestB64")
            sb.append("\r\n")
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun buildCertSf(manifestMfBytes: ByteArray): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        val manifestDigestB64 = base64Encode(md.digest(manifestMfBytes))
        val sb = StringBuilder()
        sb.append("Signature-Version: 1.0\r\n")
        sb.append("Created-By: ForgeAPK Studio\r\n")
        appendAttribute72(sb, "SHA-256-Digest-Manifest: $manifestDigestB64")
        sb.append("X-Android-APK-Signed: 2\r\n\r\n")

        val manifestText = String(manifestMfBytes, Charsets.UTF_8)
        val sections = manifestText.split("\r\n\r\n")
        for (i in 1 until sections.size) {
            val sec = sections[i]
            if (sec.isBlank()) continue
            val sectionBytes = (sec + "\r\n\r\n").toByteArray(Charsets.UTF_8)
            val secDigestB64 = base64Encode(md.digest(sectionBytes))
            val firstLine = sec.substringBefore("\r\n")
            if (firstLine.startsWith("Name: ")) {
                val unfoldedName = sec.substringBefore("\r\nSHA-256-Digest:").replace("\r\n ", "")
                appendAttribute72(sb, unfoldedName)
                appendAttribute72(sb, "SHA-256-Digest: $secDigestB64")
                sb.append("\r\n")
            }
        }
        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun base64Encode(data: ByteArray): String {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val sb = StringBuilder(((data.size + 2) / 3) * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i++].toInt() and 0xFF
            val hasB1 = i < data.size
            val b1 = if (hasB1) data[i++].toInt() and 0xFF else 0
            val hasB2 = i < data.size
            val b2 = if (hasB2) data[i++].toInt() and 0xFF else 0

            sb.append(alphabet[b0 ushr 2])
            sb.append(alphabet[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            sb.append(if (hasB1) alphabet[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            sb.append(if (hasB2) alphabet[b2 and 0x3F] else '=')
        }
        return sb.toString()
    }

    private fun appendAttribute72(sb: StringBuilder, line: String) {
        val bytes = line.toByteArray(Charsets.UTF_8)
        if (bytes.size <= 70) {
            sb.append(line).append("\r\n")
            return
        }
        var idx = 0
        var first = true
        while (idx < line.length) {
            val maxChars = if (first) 68 else 67
            val end = minOf(idx + maxChars, line.length)
            if (!first) sb.append(" ")
            sb.append(line.substring(idx, end)).append("\r\n")
            idx = end
            first = false
        }
    }

    private fun writeAlignedZipSectionsToDisk(
        sources: List<ZipEntrySource>,
        entriesFile: File,
        cdFile: File,
        deflateScratch: File
    ): Pair<Long, Long> {
        val crc = CRC32()
        val buf = ByteArray(STREAM_BUF_SIZE)
        var entriesOffset = 0L
        var cdSize = 0L

        BufferedOutputStream(FileOutputStream(entriesFile), STREAM_BUF_SIZE).use { entriesOut ->
            BufferedOutputStream(FileOutputStream(cdFile), STREAM_BUF_SIZE).use { cdOut ->
                for (src in sources) {
                    val nameBytes = src.name.toByteArray(Charsets.UTF_8)
                    crc.reset()

                    var method = 0
                    var uncompressedSizeLong = 0L
                    var compressedSizeLong = 0L
                    var inMemoryCompressed: ByteArray? = null
                    var useDeflateScratch = false

                    when (src) {
                        is ZipEntrySource.Bytes -> {
                            crc.update(src.data)
                            uncompressedSizeLong = src.data.size.toLong()
                            if (src.stored) {
                                method = 0
                                inMemoryCompressed = src.data
                                compressedSizeLong = src.data.size.toLong()
                            } else {
                                val deflated = rawDeflate(src.data)
                                if (deflated.size < src.data.size) {
                                    method = 8
                                    inMemoryCompressed = deflated
                                    compressedSizeLong = deflated.size.toLong()
                                } else {
                                    method = 0
                                    inMemoryCompressed = src.data
                                    compressedSizeLong = src.data.size.toLong()
                                }
                            }
                        }

                        is ZipEntrySource.FileEntry -> {
                            uncompressedSizeLong = src.file.length()
                            if (src.stored) {
                                FileInputStream(src.file).use { fis ->
                                    while (true) {
                                        val r = fis.read(buf)
                                        if (r <= 0) break
                                        crc.update(buf, 0, r)
                                    }
                                }
                                method = 0
                                compressedSizeLong = uncompressedSizeLong
                            } else {
                                val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
                                try {
                                    DeflaterOutputStream(
                                        BufferedOutputStream(FileOutputStream(deflateScratch), STREAM_BUF_SIZE),
                                        deflater,
                                        STREAM_BUF_SIZE
                                    ).use { dos ->
                                        FileInputStream(src.file).use { fis ->
                                            while (true) {
                                                val r = fis.read(buf)
                                                if (r <= 0) break
                                                crc.update(buf, 0, r)
                                                dos.write(buf, 0, r)
                                            }
                                        }
                                        dos.finish()
                                    }
                                } finally {
                                    deflater.end()
                                }
                                val deflatedLen = deflateScratch.length()
                                if (deflatedLen < uncompressedSizeLong) {
                                    method = 8
                                    compressedSizeLong = deflatedLen
                                    useDeflateScratch = true
                                } else {
                                    method = 0
                                    compressedSizeLong = uncompressedSizeLong
                                    useDeflateScratch = false
                                }
                            }
                        }
                    }

                    val crcVal = crc.value.toInt()
                    val compressedSizeInt = compressedSizeLong.toInt()
                    val uncompressedSizeInt = uncompressedSizeLong.toInt()
                    val localHeaderOffset = entriesOffset

                    val alignment = if (src.stored) {
                        if (src.name.endsWith(".so")) 4096L else 4L
                    } else 1L

                    val baseDataStart = localHeaderOffset + 30L + nameBytes.size.toLong()
                    val padLen = if (alignment > 1L) {
                        val rem = (baseDataStart % alignment)
                        if (rem == 0L) 0 else (alignment - rem).toInt()
                    } else 0
                    val extra = if (padLen > 0) ByteArray(padLen) else ByteArray(0)

                    val lfh = ByteBuffer.allocate(30).order(ByteOrder.LITTLE_ENDIAN).apply {
                        putInt(0x04034b50)
                        putShort(20)
                        putShort(0x0800.toShort())
                        putShort(method.toShort())
                        putShort(0)
                        putShort(0x5421.toShort())
                        putInt(crcVal)
                        putInt(compressedSizeInt)
                        putInt(uncompressedSizeInt)
                        putShort(nameBytes.size.toShort())
                        putShort(extra.size.toShort())
                    }.array()

                    entriesOut.write(lfh)
                    entriesOut.write(nameBytes)
                    if (extra.isNotEmpty()) entriesOut.write(extra)

                    when {
                        inMemoryCompressed != null -> entriesOut.write(inMemoryCompressed)
                        useDeflateScratch -> copyFileToStream(deflateScratch, entriesOut, buf)
                        src is ZipEntrySource.FileEntry -> copyFileToStream(src.file, entriesOut, buf)
                    }

                    entriesOffset += 30L + nameBytes.size.toLong() + extra.size.toLong() + compressedSizeLong

                    val cdfh = ByteBuffer.allocate(46).order(ByteOrder.LITTLE_ENDIAN).apply {
                        putInt(0x02014b50)
                        putShort(20)
                        putShort(20)
                        putShort(0x0800.toShort())
                        putShort(method.toShort())
                        putShort(0)
                        putShort(0x5421.toShort())
                        putInt(crcVal)
                        putInt(compressedSizeInt)
                        putInt(uncompressedSizeInt)
                        putShort(nameBytes.size.toShort())
                        putShort(0)
                        putShort(0)
                        putShort(0)
                        putShort(0)
                        putInt(0)
                        putInt(localHeaderOffset.toInt())
                    }.array()

                    cdOut.write(cdfh)
                    cdOut.write(nameBytes)
                    cdSize += 46L + nameBytes.size.toLong()
                }
                cdOut.flush()
            }
            entriesOut.flush()
        }
        return entriesOffset to cdSize
    }

    private fun copyFileToStream(
        file: File,
        out: java.io.OutputStream,
        buf: ByteArray = ByteArray(STREAM_BUF_SIZE)
    ) {
        FileInputStream(file).use { fis ->
            while (true) {
                val r = fis.read(buf)
                if (r <= 0) break
                out.write(buf, 0, r)
            }
        }
    }

    private fun rawDeflate(data: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        deflater.setInput(data)
        deflater.finish()
        val out = ByteArrayOutputStream(data.size)
        val buf = ByteArray(8192)
        while (!deflater.finished()) {
            val count = deflater.deflate(buf)
            out.write(buf, 0, count)
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun buildApkSigBlockV2(
        contentDigest: ByteArray,
        identity: Asn1Der.SigningIdentity
    ): ByteArray {
        val certEncoded = identity.certificate.encoded
        val publicKeyEncoded = identity.certificate.publicKey.encoded

        val digestEntry = lenPrefixed(
            ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(SIG_ALG_RSA_PKCS1_SHA256).array() +
                lenPrefixed(contentDigest)
        )
        val digests = lenPrefixed(digestEntry)
        val certs = lenPrefixed(lenPrefixed(certEncoded))
        val additionalAttrs = ByteArray(4)

        val signedDataBody = digests + certs + additionalAttrs
        val signatureBytes = Signature.getInstance("SHA256withRSA").apply {
            initSign(identity.privateKey)
            update(signedDataBody)
        }.sign()

        val sigEntry = lenPrefixed(
            ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(SIG_ALG_RSA_PKCS1_SHA256).array() +
                lenPrefixed(signatureBytes)
        )
        val signatures = lenPrefixed(sigEntry)
        val signerBody = lenPrefixed(signedDataBody) + signatures + lenPrefixed(publicKeyEncoded)
        val signers = lenPrefixed(lenPrefixed(signerBody))

        val pairLen = 4L + signers.size
        val pairBytes = ByteBuffer.allocate(8 + 4 + signers.size).order(ByteOrder.LITTLE_ENDIAN).apply {
            putLong(pairLen)
            putInt(APK_SIG_SCHEME_V2_BLOCK_ID)
            put(signers)
        }.array()

        val sizeOfBlock = pairBytes.size.toLong() + 8L + 16L
        return ByteBuffer.allocate(8 + sizeOfBlock.toInt()).order(ByteOrder.LITTLE_ENDIAN).apply {
            putLong(sizeOfBlock)
            put(pairBytes)
            putLong(sizeOfBlock)
            put(APK_SIG_BLOCK_MAGIC.toByteArray(Charsets.US_ASCII))
        }.array()
    }

    private fun computeApkV2DigestStreaming(
        entriesFile: File,
        cdFile: File,
        eocdBytes: ByteArray
    ): ByteArray {
        val chunkDigests = mutableListOf<ByteArray>()
        val md = MessageDigest.getInstance("SHA-256")
        val lenBuf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
        val chunkBuf = ByteArray(CHUNK_SIZE)

        fun digestFileChunks(file: File) {
            FileInputStream(file).use { fis ->
                while (true) {
                    var filled = 0
                    while (filled < CHUNK_SIZE) {
                        val r = fis.read(chunkBuf, filled, CHUNK_SIZE - filled)
                        if (r <= 0) break
                        filled += r
                    }
                    if (filled <= 0) break
                    md.reset()
                    md.update(0xA5.toByte())
                    lenBuf.clear()
                    lenBuf.putInt(filled)
                    md.update(lenBuf.array())
                    md.update(chunkBuf, 0, filled)
                    chunkDigests.add(md.digest())
                    if (filled < CHUNK_SIZE) break
                }
            }
        }

        digestFileChunks(entriesFile)
        digestFileChunks(cdFile)

        var offset = 0
        while (offset < eocdBytes.size) {
            val len = minOf(CHUNK_SIZE, eocdBytes.size - offset)
            md.reset()
            md.update(0xA5.toByte())
            lenBuf.clear()
            lenBuf.putInt(len)
            md.update(lenBuf.array())
            md.update(eocdBytes, offset, len)
            chunkDigests.add(md.digest())
            offset += len
        }

        md.reset()
        md.update(0x5A.toByte())
        lenBuf.clear()
        lenBuf.putInt(chunkDigests.size)
        md.update(lenBuf.array())
        for (d in chunkDigests) md.update(d)
        return md.digest()
    }

    private fun lenPrefixed(bytes: ByteArray): ByteArray {
        return ByteBuffer.allocate(4 + bytes.size).order(ByteOrder.LITTLE_ENDIAN)
            .putInt(bytes.size)
            .put(bytes)
            .array()
    }
}
