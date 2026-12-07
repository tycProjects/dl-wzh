package com.example.engine

import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.security.Signature
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Packages APK entries with 4-byte alignment for STORED files (required for resources.arsc on Android 11+),
 * computes JAR v1 (META-INF/MANIFEST.MF, CERT.SF, CERT.RSA), and appends an APK Signature Scheme v2 block.
 */
object ApkPackager {

    data class ZipEntryInput(
        val name: String,
        val data: ByteArray,
        val stored: Boolean = false
    )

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

    /**
     * Builds and signs a complete APK file from the provided entries using JAR v1 + APK Signature Scheme v2.
     */
    fun packageAndSignApk(
        entries: List<ZipEntryInput>,
        identity: Asn1Der.SigningIdentity,
        outputFile: File,
        onLog: (String) -> Unit = {}
    ): BuildResult {
        outputFile.parentFile?.mkdirs()

        // Strip any existing META-INF signature files if repackaging a raw APK bundle
        val payloadEntries = entries.filterNot {
            it.name.startsWith("META-INF/", ignoreCase = true)
        }

        onLog("Menyusun MANIFEST.MF & CERT.SF (${payloadEntries.size} entri)...")
        val manifestMf = buildManifestMf(payloadEntries)
        val certSf = buildCertSf(manifestMf)
        val certRsa = Asn1Der.createPkcs7Signature(certSf, identity)

        val allEntries = payloadEntries + listOf(
            ZipEntryInput("META-INF/MANIFEST.MF", manifestMf, stored = false),
            ZipEntryInput("META-INF/CERT.SF", certSf, stored = false),
            ZipEntryInput("META-INF/CERT.RSA", certRsa, stored = false)
        )

        onLog("Menulis ZIP 4-byte aligned (resources.arsc STORED)...")
        val rawZip = writeAlignedZip(allEntries)

        onLog("Menambahkan APK Signature Scheme v2 (RSA-2048 SHA-256)...")
        val signedApk = applyApkSignatureV2(rawZip, identity)

        outputFile.writeBytes(signedApk)
        val fileHash = Asn1Der.sha256Hex(signedApk)
        onLog("APK selesai ditandatangani (${signedApk.size} byte). SHA-256: ${fileHash.take(23)}...")

        return BuildResult(
            outputFile = outputFile,
            sizeBytes = signedApk.size.toLong(),
            sha256Hex = fileHash,
            entryCount = allEntries.size
        )
    }

    /**
     * Packages arbitrary files into a clean standard ZIP archive (for Web-to-ZIP / Gradle ZIP).
     */
    fun packagePlainZip(
        entries: List<ZipEntryInput>,
        outputFile: File
    ): BuildResult {
        outputFile.parentFile?.mkdirs()
        val zipBytes = writeAlignedZip(entries)
        outputFile.writeBytes(zipBytes)
        return BuildResult(
            outputFile = outputFile,
            sizeBytes = zipBytes.size.toLong(),
            sha256Hex = Asn1Der.sha256Hex(zipBytes),
            entryCount = entries.size
        )
    }

    private fun buildManifestMf(entries: List<ZipEntryInput>): ByteArray {
        val sb = StringBuilder()
        sb.append("Manifest-Version: 1.0\r\n")
        sb.append("Created-By: ForgeAPK Studio\r\n\r\n")
        val md = MessageDigest.getInstance("SHA-256")
        for (e in entries) {
            val digestB64 = base64Encode(md.digest(e.data))
            appendAttribute72(sb, "Name: ${e.name}")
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

        // Parse sections of MANIFEST.MF separated by \r\n\r\n (skip main section)
        val manifestText = String(manifestMfBytes, Charsets.UTF_8)
        val sections = manifestText.split("\r\n\r\n")
        for (i in 1 until sections.size) {
            val sec = sections[i]
            if (sec.isBlank()) continue
            val sectionBytes = (sec + "\r\n\r\n").toByteArray(Charsets.UTF_8)
            val secDigestB64 = base64Encode(md.digest(sectionBytes))
            val firstLine = sec.substringBefore("\r\n")
            if (firstLine.startsWith("Name: ")) {
                // Unfold any wrapped name lines if present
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

    private data class ZipParts(
        val entriesBytes: ByteArray,
        val centralDirBytes: ByteArray,
        val eocdBytes: ByteArray,
        val cdOffset: Int
    )

    private fun writeAlignedZip(entries: List<ZipEntryInput>): ByteArray {
        val parts = buildZipParts(entries)
        return parts.entriesBytes + parts.centralDirBytes + parts.eocdBytes
    }

    private fun buildZipParts(entries: List<ZipEntryInput>): ZipParts {
        val entriesOut = ByteArrayOutputStream()
        val cdOut = ByteArrayOutputStream()
        val crc = CRC32()

        for (entry in entries) {
            val nameBytes = entry.name.toByteArray(Charsets.UTF_8)
            crc.reset()
            crc.update(entry.data)
            val crcVal = crc.value.toInt()
            val uncompressedSize = entry.data.size

            val compressedData: ByteArray
            val method: Int
            if (entry.stored) {
                method = 0 // STORED
                compressedData = entry.data
            } else {
                val deflated = rawDeflate(entry.data)
                if (deflated.size < entry.data.size) {
                    method = 8 // DEFLATED
                    compressedData = deflated
                } else {
                    method = 0
                    compressedData = entry.data
                }
            }

            val localHeaderOffset = entriesOut.size()
            val alignment = if (entry.stored) {
                if (entry.name.endsWith(".so")) 4096 else 4
            } else 1

            val baseDataStart = localHeaderOffset + 30 + nameBytes.size
            val padLen = if (alignment > 1) {
                val rem = baseDataStart % alignment
                if (rem == 0) 0 else alignment - rem
            } else 0
            val extra = if (padLen > 0) ByteArray(padLen) else ByteArray(0)

            // Local File Header (30 bytes + name + extra)
            val lfh = ByteBuffer.allocate(30).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(0x04034b50)
                putShort(20) // version needed
                putShort(0x0800.toShort()) // UTF-8 flag
                putShort(method.toShort())
                putShort(0) // mod time
                putShort(0x5421.toShort()) // fixed mod date (deterministic)
                putInt(crcVal)
                putInt(compressedData.size)
                putInt(uncompressedSize)
                putShort(nameBytes.size.toShort())
                putShort(extra.size.toShort())
            }.array()

            entriesOut.write(lfh)
            entriesOut.write(nameBytes)
            entriesOut.write(extra)
            entriesOut.write(compressedData)

            // Central Directory File Header (46 bytes + name)
            val cdfh = ByteBuffer.allocate(46).order(ByteOrder.LITTLE_ENDIAN).apply {
                putInt(0x02014b50)
                putShort(20) // version made by
                putShort(20) // version needed
                putShort(0x0800.toShort()) // UTF-8 flag
                putShort(method.toShort())
                putShort(0)
                putShort(0x5421.toShort())
                putInt(crcVal)
                putInt(compressedData.size)
                putInt(uncompressedSize)
                putShort(nameBytes.size.toShort())
                putShort(0) // extra len
                putShort(0) // comment len
                putShort(0) // disk number
                putShort(0) // internal attrs
                putInt(0) // external attrs
                putInt(localHeaderOffset)
            }.array()
            cdOut.write(cdfh)
            cdOut.write(nameBytes)
        }

        val entriesBytes = entriesOut.toByteArray()
        val cdBytes = cdOut.toByteArray()
        val cdOffset = entriesBytes.size

        val eocd = ByteBuffer.allocate(22).order(ByteOrder.LITTLE_ENDIAN).apply {
            putInt(0x06054b50)
            putShort(0)
            putShort(0)
            putShort(entries.size.toShort())
            putShort(entries.size.toShort())
            putInt(cdBytes.size)
            putInt(cdOffset)
            putShort(0)
        }.array()

        return ZipParts(entriesBytes, cdBytes, eocd, cdOffset)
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

    /**
     * Inserts an APK Signature Scheme v2 block immediately before the Central Directory
     * and updates the EoCD Central Directory offset.
     */
    private fun applyApkSignatureV2(rawZip: ByteArray, identity: Asn1Der.SigningIdentity): ByteArray {
        val eocdOffset = findEocdOffset(rawZip)
        val eocdBb = ByteBuffer.wrap(rawZip).order(ByteOrder.LITTLE_ENDIAN)
        val cdSize = eocdBb.getInt(eocdOffset + 12)
        val cdOffset = eocdBb.getInt(eocdOffset + 16)

        val section1 = rawZip.copyOfRange(0, cdOffset)
        val section2 = rawZip.copyOfRange(cdOffset, cdOffset + cdSize)
        val section3 = rawZip.copyOfRange(eocdOffset, rawZip.size)

        val contentDigest = computeApkV2Digest(section1, section2, section3)

        val certEncoded = identity.certificate.encoded
        val publicKeyEncoded = identity.certificate.publicKey.encoded

        // signed_data body
        val digestEntry = lenPrefixed(
            ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(SIG_ALG_RSA_PKCS1_SHA256).array() +
                lenPrefixed(contentDigest)
        )
        val digests = lenPrefixed(digestEntry)
        val certs = lenPrefixed(lenPrefixed(certEncoded))
        val additionalAttrs = ByteArray(4) // uint32(0)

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

        // ID-value pair: uint64(4 + signers.size) + uint32(id) + signers
        val pairLen = 4L + signers.size
        val pairBytes = ByteBuffer.allocate(8 + 4 + signers.size).order(ByteOrder.LITTLE_ENDIAN).apply {
            putLong(pairLen)
            putInt(APK_SIG_SCHEME_V2_BLOCK_ID)
            put(signers)
        }.array()

        // APK Signing Block must be aligned so total size is a multiple of 4096 (optional, pad if needed)
        // Standard format: uint64(size_of_block) + pairs + uint64(size_of_block) + magic(16)
        val sizeOfBlock = pairBytes.size.toLong() + 8L + 16L
        val sigBlock = ByteBuffer.allocate(8 + sizeOfBlock.toInt()).order(ByteOrder.LITTLE_ENDIAN).apply {
            putLong(sizeOfBlock)
            put(pairBytes)
            putLong(sizeOfBlock)
            put(APK_SIG_BLOCK_MAGIC.toByteArray(Charsets.US_ASCII))
        }.array()

        // Update EoCD cdOffset
        val updatedEocd = section3.copyOf()
        val newCdOffset = cdOffset + sigBlock.size
        ByteBuffer.wrap(updatedEocd).order(ByteOrder.LITTLE_ENDIAN).putInt(16, newCdOffset)

        return section1 + sigBlock + section2 + updatedEocd
    }

    private fun computeApkV2Digest(vararg sections: ByteArray): ByteArray {
        val chunkDigests = mutableListOf<ByteArray>()
        val md = MessageDigest.getInstance("SHA-256")
        val lenBuf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)

        for (sec in sections) {
            var offset = 0
            while (offset < sec.size) {
                val len = minOf(CHUNK_SIZE, sec.size - offset)
                md.reset()
                md.update(0xA5.toByte())
                lenBuf.clear()
                lenBuf.putInt(len)
                md.update(lenBuf.array())
                md.update(sec, offset, len)
                chunkDigests.add(md.digest())
                offset += len
            }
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

    private fun findEocdOffset(zip: ByteArray): Int {
        val minOffset = maxOf(0, zip.size - 65557)
        for (i in zip.size - 22 downTo minOffset) {
            if (zip[i] == 0x50.toByte() &&
                zip[i + 1] == 0x4B.toByte() &&
                zip[i + 2] == 0x05.toByte() &&
                zip[i + 3] == 0x06.toByte()
            ) {
                return i
            }
        }
        throw IllegalArgumentException("EoCD ZIP tidak ditemukan")
    }
}
