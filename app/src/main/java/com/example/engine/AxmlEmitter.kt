package com.example.engine

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Generates a valid Android Binary XML (AXML) AndroidManifest.xml and provides
 * lightweight inspection for existing binary manifests.
 */
object AxmlEmitter {

    private const val RES_XML_TYPE = 0x0003
    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val RES_XML_RESOURCE_MAP_TYPE = 0x0180
    private const val RES_XML_START_NAMESPACE_TYPE = 0x0100
    private const val RES_XML_END_NAMESPACE_TYPE = 0x0101
    private const val RES_XML_START_ELEMENT_TYPE = 0x0102
    private const val RES_XML_END_ELEMENT_TYPE = 0x0103

    private const val TYPE_REFERENCE = 0x01
    private const val TYPE_STRING = 0x03
    private const val TYPE_INT_DEC = 0x10
    private const val TYPE_INT_HEX = 0x11
    private const val TYPE_INT_BOOLEAN = 0x12

    private const val ANDROID_NS = "http://schemas.android.com/apk/res/android"
    private const val ANDROID_PREFIX = "android"

    data class ManifestSpec(
        val packageName: String,
        val appName: String,
        val versionCode: Int = 1,
        val versionName: String = "1.0.0",
        val minSdk: Int = 24,
        val targetSdk: Int = 35,
        val usesCleartextTraffic: Boolean = true,
        val darkTheme: Boolean = true,
        val iconResId: Int = 0x7f010000,
        val labelResId: Int = 0x7f020000
    )

    fun buildManifest(spec: ManifestSpec): ByteArray {
        // Attributes that carry android.R.attr.* IDs MUST be placed first in exact order with resourceMap
        val attrEntries = listOf(
            "theme" to 0x01010000,
            "label" to 0x01010001,
            "icon" to 0x01010002,
            "name" to 0x01010003,
            "exported" to 0x01010010,
            "configChanges" to 0x0101001f,
            "minSdkVersion" to 0x0101020c,
            "versionCode" to 0x0101021b,
            "versionName" to 0x0101021c,
            "targetSdkVersion" to 0x01010270,
            "allowBackup" to 0x01010280,
            "usesCleartextTraffic" to 0x010104ec
        )

        val stringList = mutableListOf<String>()
        val stringMap = LinkedHashMap<String, Int>()
        fun intern(s: String): Int = stringMap.getOrPut(s) {
            val idx = stringList.size
            stringList.add(s)
            idx
        }

        attrEntries.forEach { (name, _) -> intern(name) }
        val nsPrefixIdx = intern(ANDROID_PREFIX)
        val nsUriIdx = intern(ANDROID_NS)

        // Element & attribute strings
        val sManifest = intern("manifest")
        val sPackage = intern("package")
        val sPkgVal = intern(spec.packageName)
        val sVerNameVal = intern(spec.versionName)
        val sUsesSdk = intern("uses-sdk")
        val sUsesPerm = intern("uses-permission")
        val sInternetPerm = intern("android.permission.INTERNET")
        val sApp = intern("application")
        val sActivity = intern("activity")
        val sActivityName = intern(".MainActivity")
        val sIntentFilter = intern("intent-filter")
        val sAction = intern("action")
        val sMainAction = intern("android.intent.action.MAIN")
        val sCategory = intern("category")
        val sLauncherCat = intern("android.intent.category.LAUNCHER")

        val idxTheme = stringMap["theme"]!!
        val idxLabel = stringMap["label"]!!
        val idxIcon = stringMap["icon"]!!
        val idxName = stringMap["name"]!!
        val idxExported = stringMap["exported"]!!
        val idxConfigChanges = stringMap["configChanges"]!!
        val idxMinSdk = stringMap["minSdkVersion"]!!
        val idxVersionCode = stringMap["versionCode"]!!
        val idxVersionName = stringMap["versionName"]!!
        val idxTargetSdk = stringMap["targetSdkVersion"]!!
        val idxAllowBackup = stringMap["allowBackup"]!!
        val idxCleartext = stringMap["usesCleartextTraffic"]!!

        val chunks = ByteArrayOutputStream()
        chunks.write(buildStringPoolUtf16(stringList))
        chunks.write(buildResourceMap(attrEntries.map { it.second }))

        // Start Namespace
        chunks.write(buildNamespace(RES_XML_START_NAMESPACE_TYPE, 1, nsPrefixIdx, nsUriIdx))

        var line = 2
        // <manifest package="..." android:versionCode="..." android:versionName="...">
        chunks.write(
            buildStartElement(
                line = line++,
                nsIdx = -1,
                nameIdx = sManifest,
                attrs = listOf(
                    Attr(nsUriIdx, idxVersionCode, -1, TYPE_INT_DEC, spec.versionCode),
                    Attr(nsUriIdx, idxVersionName, sVerNameVal, TYPE_STRING, sVerNameVal),
                    Attr(-1, sPackage, sPkgVal, TYPE_STRING, sPkgVal)
                )
            )
        )

        // <uses-sdk android:minSdkVersion="24" android:targetSdkVersion="35" />
        chunks.write(
            buildStartElement(
                line = line++,
                nsIdx = -1,
                nameIdx = sUsesSdk,
                attrs = listOf(
                    Attr(nsUriIdx, idxMinSdk, -1, TYPE_INT_DEC, spec.minSdk),
                    Attr(nsUriIdx, idxTargetSdk, -1, TYPE_INT_DEC, spec.targetSdk)
                )
            )
        )
        chunks.write(buildEndElement(line++, -1, sUsesSdk))

        // <uses-permission android:name="android.permission.INTERNET" />
        chunks.write(
            buildStartElement(
                line = line++,
                nsIdx = -1,
                nameIdx = sUsesPerm,
                attrs = listOf(
                    Attr(nsUriIdx, idxName, sInternetPerm, TYPE_STRING, sInternetPerm)
                )
            )
        )
        chunks.write(buildEndElement(line++, -1, sUsesPerm))

        val themeId = if (spec.darkTheme) 0x01030129 else 0x0103012c
        // <application android:theme="..." android:label="@string/app_name" android:icon="@drawable/ic_app" android:allowBackup="true" android:usesCleartextTraffic="...">
        chunks.write(
            buildStartElement(
                line = line++,
                nsIdx = -1,
                nameIdx = sApp,
                attrs = listOf(
                    Attr(nsUriIdx, idxTheme, -1, TYPE_REFERENCE, themeId),
                    Attr(nsUriIdx, idxLabel, -1, TYPE_REFERENCE, spec.labelResId),
                    Attr(nsUriIdx, idxIcon, -1, TYPE_REFERENCE, spec.iconResId),
                    Attr(nsUriIdx, idxAllowBackup, -1, TYPE_INT_BOOLEAN, -1),
                    Attr(nsUriIdx, idxCleartext, -1, TYPE_INT_BOOLEAN, if (spec.usesCleartextTraffic) -1 else 0)
                )
            )
        )

        // <activity android:name=".MainActivity" android:exported="true" android:configChanges="0x0fb0">
        chunks.write(
            buildStartElement(
                line = line++,
                nsIdx = -1,
                nameIdx = sActivity,
                attrs = listOf(
                    Attr(nsUriIdx, idxName, sActivityName, TYPE_STRING, sActivityName),
                    Attr(nsUriIdx, idxExported, -1, TYPE_INT_BOOLEAN, -1),
                    Attr(nsUriIdx, idxConfigChanges, -1, TYPE_INT_HEX, 0x04A0)
                )
            )
        )

        // <intent-filter>
        chunks.write(buildStartElement(line++, -1, sIntentFilter, emptyList()))
        chunks.write(
            buildStartElement(
                line = line++,
                nsIdx = -1,
                nameIdx = sAction,
                attrs = listOf(Attr(nsUriIdx, idxName, sMainAction, TYPE_STRING, sMainAction))
            )
        )
        chunks.write(buildEndElement(line++, -1, sAction))
        chunks.write(
            buildStartElement(
                line = line++,
                nsIdx = -1,
                nameIdx = sCategory,
                attrs = listOf(Attr(nsUriIdx, idxName, sLauncherCat, TYPE_STRING, sLauncherCat))
            )
        )
        chunks.write(buildEndElement(line++, -1, sCategory))
        chunks.write(buildEndElement(line++, -1, sIntentFilter))

        chunks.write(buildEndElement(line++, -1, sActivity))
        chunks.write(buildEndElement(line++, -1, sApp))
        chunks.write(buildEndElement(line++, -1, sManifest))
        chunks.write(buildNamespace(RES_XML_END_NAMESPACE_TYPE, line, nsPrefixIdx, nsUriIdx))

        val body = chunks.toByteArray()
        val totalSize = 8 + body.size
        val header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
            .putShort(RES_XML_TYPE.toShort())
            .putShort(8)
            .putInt(totalSize)
            .array()
        return header + body
    }

    private data class Attr(
        val nsIdx: Int,
        val nameIdx: Int,
        val rawValueIdx: Int,
        val valueType: Int,
        val data: Int
    )

    fun buildStringPoolUtf16(strings: List<String>): ByteArray {
        val offsets = IntArray(strings.size)
        val strBuf = ByteArrayOutputStream()
        for ((i, s) in strings.withIndex()) {
            offsets[i] = strBuf.size()
            val len = s.length
            // Length prefix (UTF-16 char count; handles > 32767 too)
            if (len >= 0x8000) {
                val hi = ((len shr 16) and 0x7FFF) or 0x8000
                val lo = len and 0xFFFF
                strBuf.write(hi and 0xFF)
                strBuf.write((hi ushr 8) and 0xFF)
                strBuf.write(lo and 0xFF)
                strBuf.write((lo ushr 8) and 0xFF)
            } else {
                strBuf.write(len and 0xFF)
                strBuf.write((len ushr 8) and 0xFF)
            }
            for (ch in s) {
                val c = ch.code
                strBuf.write(c and 0xFF)
                strBuf.write((c ushr 8) and 0xFF)
            }
            // UTF-16 null terminator
            strBuf.write(0)
            strBuf.write(0)
        }
        while (strBuf.size() % 4 != 0) {
            strBuf.write(0)
        }

        val headerSize = 28
        val stringsStart = headerSize + strings.size * 4
        val chunkSize = stringsStart + strBuf.size()

        val bb = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(RES_STRING_POOL_TYPE.toShort())
        bb.putShort(headerSize.toShort())
        bb.putInt(chunkSize)
        bb.putInt(strings.size)
        bb.putInt(0) // styleCount
        bb.putInt(0) // flags = UTF-16
        bb.putInt(stringsStart)
        bb.putInt(0) // stylesStart
        for (off in offsets) bb.putInt(off)
        bb.put(strBuf.toByteArray())
        return bb.array()
    }

    private fun buildResourceMap(ids: List<Int>): ByteArray {
        val size = 8 + ids.size * 4
        val bb = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(RES_XML_RESOURCE_MAP_TYPE.toShort())
        bb.putShort(8)
        bb.putInt(size)
        for (id in ids) bb.putInt(id)
        return bb.array()
    }

    private fun buildNamespace(type: Int, line: Int, prefixIdx: Int, uriIdx: Int): ByteArray {
        val bb = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(type.toShort())
        bb.putShort(16)
        bb.putInt(24)
        bb.putInt(line)
        bb.putInt(-1) // comment
        bb.putInt(prefixIdx)
        bb.putInt(uriIdx)
        return bb.array()
    }

    private fun buildStartElement(line: Int, nsIdx: Int, nameIdx: Int, attrs: List<Attr>): ByteArray {
        val headerSize = 16
        val extSize = 20
        val attrSize = 20
        val chunkSize = headerSize + extSize + attrs.size * attrSize
        val bb = ByteBuffer.allocate(chunkSize).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(RES_XML_START_ELEMENT_TYPE.toShort())
        bb.putShort(headerSize.toShort())
        bb.putInt(chunkSize)
        bb.putInt(line)
        bb.putInt(-1) // comment
        bb.putInt(nsIdx)
        bb.putInt(nameIdx)
        bb.putShort(20) // attributeStart
        bb.putShort(20) // attributeSize
        bb.putShort(attrs.size.toShort())
        bb.putShort(0) // idIndex
        bb.putShort(0) // classIndex
        bb.putShort(0) // styleIndex
        for (a in attrs) {
            bb.putInt(a.nsIdx)
            bb.putInt(a.nameIdx)
            bb.putInt(a.rawValueIdx)
            bb.putShort(8) // Res_value size
            bb.put(0) // res0
            bb.put(a.valueType.toByte())
            bb.putInt(a.data)
        }
        return bb.array()
    }

    private fun buildEndElement(line: Int, nsIdx: Int, nameIdx: Int): ByteArray {
        val bb = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(RES_XML_END_ELEMENT_TYPE.toShort())
        bb.putShort(16)
        bb.putInt(24)
        bb.putInt(line)
        bb.putInt(-1) // comment
        bb.putInt(nsIdx)
        bb.putInt(nameIdx)
        return bb.array()
    }

    /**
     * Quick parser to extract readable strings from an existing binary AXML file
     * (used by ZIP Analyzer when inspecting raw unpacked APK bundles).
     */
    fun extractStringsFromBinaryXml(axmlBytes: ByteArray): List<String> {
        if (axmlBytes.size < 36) return emptyList()
        val bb = ByteBuffer.wrap(axmlBytes).order(ByteOrder.LITTLE_ENDIAN)
        val fileType = bb.getShort(0).toInt() and 0xFFFF
        if (fileType != RES_XML_TYPE) return emptyList()
        val poolType = bb.getShort(8).toInt() and 0xFFFF
        if (poolType != RES_STRING_POOL_TYPE) return emptyList()
        val stringCount = bb.getInt(16)
        val flags = bb.getInt(24)
        val stringsStart = 8 + bb.getInt(28)
        val isUtf8 = (flags and 0x100) != 0
        val result = ArrayList<String>(stringCount.coerceAtMost(256))
        for (i in 0 until stringCount.coerceAtMost(256)) {
            val offset = stringsStart + bb.getInt(36 + i * 4)
            if (offset < 0 || offset >= axmlBytes.size - 2) continue
            if (isUtf8) {
                var p = offset
                // skip utf16 len
                if ((axmlBytes[p++].toInt() and 0x80) != 0) p++
                // utf8 byte len
                var len = axmlBytes[p++].toInt() and 0x7F
                if ((axmlBytes[p - 1].toInt() and 0x80) != 0 && p < axmlBytes.size) {
                    len = (len shl 7) or (axmlBytes[p++].toInt() and 0x7F)
                }
                if (p + len <= axmlBytes.size) {
                    result.add(String(axmlBytes, p, len, Charsets.UTF_8))
                }
            } else {
                val charLen = bb.getShort(offset).toInt() and 0xFFFF
                val byteStart = offset + 2
                if (byteStart + charLen * 2 <= axmlBytes.size) {
                    result.add(String(axmlBytes, byteStart, charLen * 2, Charsets.UTF_16LE))
                }
            }
        }
        return result
    }
}
