package com.example.engine

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Generates a valid Android resources.arsc binary resource table defining:
 * - 0x7f010000: drawable/ic_app -> "res/drawable/ic_app.png"
 * - 0x7f020000: string/app_name -> <appName>
 */
object ArscEmitter {

    private const val RES_TABLE_TYPE = 0x0002
    private const val RES_TABLE_PACKAGE_TYPE = 0x0200
    private const val RES_TABLE_TYPE_TYPE = 0x0201
    private const val RES_TABLE_TYPE_SPEC_TYPE = 0x0202

    fun buildResourcesArsc(packageName: String, appName: String): ByteArray {
        val iconPath = "res/drawable/ic_app.png"
        val globalPool = AxmlEmitter.buildStringPoolUtf16(listOf(iconPath, appName))
        val typePool = AxmlEmitter.buildStringPoolUtf16(listOf("drawable", "string"))
        val keyPool = AxmlEmitter.buildStringPoolUtf16(listOf("ic_app", "app_name"))

        // TypeSpec for drawable (id = 1, 1 entry)
        val drawableSpec = buildTypeSpec(typeId = 1, entryCount = 1)
        // Type for drawable (id = 1, keyIdx = 0 -> globalStringIdx = 0)
        val drawableType = buildTypeChunk(typeId = 1, keyIdx = 0, globalStringIdx = 0)

        // TypeSpec for string (id = 2, 1 entry)
        val stringSpec = buildTypeSpec(typeId = 2, entryCount = 1)
        // Type for string (id = 2, keyIdx = 1 -> globalStringIdx = 1)
        val stringType = buildTypeChunk(typeId = 2, keyIdx = 1, globalStringIdx = 1)

        val pkgHeaderSize = 288
        val typeStringsOffset = pkgHeaderSize
        val keyStringsOffset = typeStringsOffset + typePool.size

        val pkgBody = ByteArrayOutputStream().apply {
            write(typePool)
            write(keyPool)
            write(drawableSpec)
            write(drawableType)
            write(stringSpec)
            write(stringType)
        }.toByteArray()

        val pkgTotalSize = pkgHeaderSize + pkgBody.size
        val pkgHeader = ByteBuffer.allocate(pkgHeaderSize).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(RES_TABLE_PACKAGE_TYPE.toShort())
            putShort(pkgHeaderSize.toShort())
            putInt(pkgTotalSize)
            putInt(0x7F) // package id
            // 128 UTF-16LE chars (256 bytes) for package name
            val nameBytes = ByteArray(256)
            val truncated = packageName.take(127)
            for (i in truncated.indices) {
                val c = truncated[i].code
                nameBytes[i * 2] = (c and 0xFF).toByte()
                nameBytes[i * 2 + 1] = ((c ushr 8) and 0xFF).toByte()
            }
            put(nameBytes)
            putInt(typeStringsOffset)
            putInt(2) // lastPublicType
            putInt(keyStringsOffset)
            putInt(2) // lastPublicKey
            putInt(0) // typeIdOffset
        }.array()

        val tableHeaderSize = 12
        val totalTableSize = tableHeaderSize + globalPool.size + pkgTotalSize
        val tableHeader = ByteBuffer.allocate(tableHeaderSize).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(RES_TABLE_TYPE.toShort())
            putShort(tableHeaderSize.toShort())
            putInt(totalTableSize)
            putInt(1) // packageCount
        }.array()

        return tableHeader + globalPool + pkgHeader + pkgBody
    }

    private fun buildTypeSpec(typeId: Int, entryCount: Int): ByteArray {
        val headerSize = 16
        val size = headerSize + entryCount * 4
        return ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(RES_TABLE_TYPE_SPEC_TYPE.toShort())
            putShort(headerSize.toShort())
            putInt(size)
            put(typeId.toByte())
            put(0) // res0
            putShort(0) // res1
            putInt(entryCount)
            for (i in 0 until entryCount) putInt(0)
        }.array()
    }

    private fun buildTypeChunk(typeId: Int, keyIdx: Int, globalStringIdx: Int): ByteArray {
        // ResTable_type header (20 bytes) + ResTable_config (56 bytes minimum) = 76 bytes
        val configSize = 56
        val headerSize = 20 + configSize
        val entryCount = 1
        val entriesStart = headerSize + entryCount * 4
        val entryBytesSize = 16 // ResTable_entry (8) + Res_value (8)
        val totalSize = entriesStart + entryBytesSize

        return ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN).apply {
            putShort(RES_TABLE_TYPE_TYPE.toShort())
            putShort(headerSize.toShort())
            putInt(totalSize)
            put(typeId.toByte())
            put(0) // res0
            putShort(0) // res1
            putInt(entryCount)
            putInt(entriesStart)
            // ResTable_config (56 bytes): first uint32 is config.size = 56, rest zeros
            putInt(configSize)
            put(ByteArray(configSize - 4))
            // Entry offset 0
            putInt(0)
            // ResTable_entry
            putShort(8) // entry.size
            putShort(0) // entry.flags
            putInt(keyIdx) // key.index
            // Res_value
            putShort(8) // value.size
            put(0) // res0
            put(0x03.toByte()) // TYPE_STRING
            putInt(globalStringIdx)
        }.array()
    }
}
