package com.example.engine

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.zip.Adler32

/**
 * Pure-Kotlin DEX 035 emitter that generates a valid, ART-verified `classes.dex`
 * containing a lightweight `MainActivity` extending `android.app.Activity` with an
 * embedded `android.webkit.WebView`, custom WebSettings, WebViewClient, and back navigation.
 */
object DexEmitter {

    data class WebViewDexConfig(
        val packageName: String,
        val targetUrl: String,
        val javaScriptEnabled: Boolean = true,
        val domStorageEnabled: Boolean = true,
        val zoomEnabled: Boolean = true,
        val allowFileAccess: Boolean = true
    )

    private data class ProtoKey(val ret: String, val params: List<String>)
    private data class FieldKey(val cls: String, val name: String, val type: String)
    private data class MethodKey(val cls: String, val name: String, val proto: ProtoKey)

    fun buildClassesDex(config: WebViewDexConfig): ByteArray {
        val mainClassDesc = "L${config.packageName.replace('.', '/')}/MainActivity;"

        val strActivity = "Landroid/app/Activity;"
        val strContext = "Landroid/content/Context;"
        val strBundle = "Landroid/os/Bundle;"
        val strView = "Landroid/view/View;"
        val strWebSettings = "Landroid/webkit/WebSettings;"
        val strWebView = "Landroid/webkit/WebView;"
        val strWebViewClient = "Landroid/webkit/WebViewClient;"
        val strString = "Ljava/lang/String;"
        val strVoid = "V"
        val strBool = "Z"

        // 1. Collect all protos first so their shorty strings are guaranteed to be in string_ids
        val protoV = ProtoKey(strVoid, emptyList())
        val protoZ = ProtoKey(strBool, emptyList())
        val protoVBundle = ProtoKey(strVoid, listOf(strBundle))
        val protoVContext = ProtoKey(strVoid, listOf(strContext))
        val protoVView = ProtoKey(strVoid, listOf(strView))
        val protoVWebViewClient = ProtoKey(strVoid, listOf(strWebViewClient))
        val protoVString = ProtoKey(strVoid, listOf(strString))
        val protoVZ = ProtoKey(strVoid, listOf(strBool))
        val protoWebSettings = ProtoKey(strWebSettings, emptyList())

        fun shorty(p: ProtoKey): String = buildString {
            append(if (p.ret.startsWith("L")) "L" else p.ret)
            for (param in p.params) {
                append(if (param.startsWith("L")) "L" else param)
            }
        }

        val allProtosList = listOf(
            protoV, protoZ, protoVBundle, protoVContext, protoVView,
            protoVWebViewClient, protoVString, protoVZ, protoWebSettings
        ).distinct()

        // 2. Collect all strings
        val rawStrings = linkedSetOf(
            mainClassDesc,
            strActivity,
            strContext,
            strBundle,
            strView,
            strWebSettings,
            strWebView,
            strWebViewClient,
            strString,
            strVoid,
            strBool,
            "<init>",
            "canGoBack",
            "getSettings",
            "goBack",
            "loadUrl",
            "onBackPressed",
            "onCreate",
            "setAllowFileAccess",
            "setBuiltInZoomControls",
            "setContentView",
            "setDisplayZoomControls",
            "setDomStorageEnabled",
            "setJavaScriptEnabled",
            "setWebViewClient",
            "webView",
            "MainActivity.java",
            config.targetUrl
        ).apply {
            allProtosList.forEach { add(shorty(it)) }
        }

        // Sort strings strictly by unsigned UTF-8/MUTF-8 code unit order (unsigned bytes)
        val strings = rawStrings.sortedWith { a, b ->
            compareUnsignedMutf8(a, b)
        }
        val stringIdx = strings.withIndex().associate { it.value to it.index }

        // 3. Collect and sort type_ids by descriptor string index
        val typeDescs = listOf(
            mainClassDesc,
            strActivity,
            strContext,
            strBundle,
            strView,
            strWebSettings,
            strWebView,
            strWebViewClient,
            strString,
            strVoid,
            strBool
        ).distinct().sortedBy { stringIdx[it]!! }
        val typeIdx = typeDescs.withIndex().associate { it.value to it.index }

        // 4. Sort proto_ids
        val protos = allProtosList.sortedWith(Comparator { a, b ->
            val r = typeIdx[a.ret]!!.compareTo(typeIdx[b.ret]!!)
            if (r != 0) return@Comparator r
            val minLen = minOf(a.params.size, b.params.size)
            for (i in 0 until minLen) {
                val cmp = typeIdx[a.params[i]]!!.compareTo(typeIdx[b.params[i]]!!)
                if (cmp != 0) return@Comparator cmp
            }
            a.params.size.compareTo(b.params.size)
        })
        val protoIdx = protos.withIndex().associate { it.value to it.index }

        // 4. Fields
        val fieldWebView = FieldKey(mainClassDesc, "webView", strWebView)
        val fields = listOf(fieldWebView)
        val fieldIdx = fields.withIndex().associate { it.value to it.index }

        // 5. Methods
        val mMainInit = MethodKey(mainClassDesc, "<init>", protoV)
        val mMainOnBack = MethodKey(mainClassDesc, "onBackPressed", protoV)
        val mMainOnCreate = MethodKey(mainClassDesc, "onCreate", protoVBundle)
        val mActInit = MethodKey(strActivity, "<init>", protoV)
        val mActOnBack = MethodKey(strActivity, "onBackPressed", protoV)
        val mActOnCreate = MethodKey(strActivity, "onCreate", protoVBundle)
        val mActSetContentView = MethodKey(strActivity, "setContentView", protoVView)
        val mWebViewInit = MethodKey(strWebView, "<init>", protoVContext)
        val mWebViewCanGoBack = MethodKey(strWebView, "canGoBack", protoZ)
        val mWebViewGetSettings = MethodKey(strWebView, "getSettings", protoWebSettings)
        val mWebViewGoBack = MethodKey(strWebView, "goBack", protoV)
        val mWebViewLoadUrl = MethodKey(strWebView, "loadUrl", protoVString)
        val mWebViewSetClient = MethodKey(strWebView, "setWebViewClient", protoVWebViewClient)
        val mWebSettingsAllowFile = MethodKey(strWebSettings, "setAllowFileAccess", protoVZ)
        val mWebSettingsBuiltInZoom = MethodKey(strWebSettings, "setBuiltInZoomControls", protoVZ)
        val mWebSettingsDisplayZoom = MethodKey(strWebSettings, "setDisplayZoomControls", protoVZ)
        val mWebSettingsDom = MethodKey(strWebSettings, "setDomStorageEnabled", protoVZ)
        val mWebSettingsJs = MethodKey(strWebSettings, "setJavaScriptEnabled", protoVZ)
        val mWebViewClientInit = MethodKey(strWebViewClient, "<init>", protoV)

        val methods = listOf(
            mMainInit, mMainOnBack, mMainOnCreate,
            mActInit, mActOnBack, mActOnCreate, mActSetContentView,
            mWebViewInit, mWebViewCanGoBack, mWebViewGetSettings,
            mWebViewGoBack, mWebViewLoadUrl, mWebViewSetClient,
            mWebSettingsAllowFile, mWebSettingsBuiltInZoom,
            mWebSettingsDisplayZoom, mWebSettingsDom, mWebSettingsJs,
            mWebViewClientInit
        ).sortedWith(Comparator { a, b ->
            val c = typeIdx[a.cls]!!.compareTo(typeIdx[b.cls]!!)
            if (c != 0) return@Comparator c
            val n = stringIdx[a.name]!!.compareTo(stringIdx[b.name]!!)
            if (n != 0) return@Comparator n
            protoIdx[a.proto]!!.compareTo(protoIdx[b.proto]!!)
        })
        val methodIdx = methods.withIndex().associate { it.value to it.index }

        // 6. Build bytecode instructions for the 3 methods of MainActivity
        // <init>: registers=1, ins=1, outs=1 (p0 = v0)
        val initCode = shortArrayOf(
            0x1070, methodIdx[mActInit]!!.toShort(), 0x0000, // invoke-direct {v0}, Activity.<init>()
            0x000e // return-void
        )

        // onBackPressed: registers=2, ins=1, outs=1 (p0 = v1)
        // [0..1] iget-object v0, v1, webView
        // [2..3] if-eqz v0, +10 (to offset 12: super.onBackPressed)
        // [4..6] invoke-virtual {v0}, WebView.canGoBack()Z
        // [7]    move-result v0
        // [8..9] if-eqz v0, +4 (to offset 12: super.onBackPressed)
        // [10..11] iget-object v0, v1, webView
        // [12..14] invoke-virtual {v0}, WebView.goBack()V
        // [15]   return-void
        // [16..18] invoke-super {v1}, Activity.onBackPressed()V
        // [19]   return-void
        // Branch check:
        // At index 2: target is index 16 -> offset = 16 - 2 = 14
        // At index 8: target is index 16 -> offset = 16 - 8 = 8
        val onBackCode = shortArrayOf(
            0x1054, fieldIdx[fieldWebView]!!.toShort(), // 0: iget-object v0, v1, webView
            0x0038, 14,                                  // 2: if-eqz v0, +14 -> 16
            0x106e, methodIdx[mWebViewCanGoBack]!!.toShort(), 0x0000, // 4: invoke-virtual {v0}, canGoBack
            0x000a,                                      // 7: move-result v0
            0x0038, 8,                                   // 8: if-eqz v0, +8 -> 16
            0x1054, fieldIdx[fieldWebView]!!.toShort(), // 10: iget-object v0, v1, webView
            0x106e, methodIdx[mWebViewGoBack]!!.toShort(), 0x0000, // 12: invoke-virtual {v0}, goBack
            0x000e,                                      // 15: return-void
            0x106f, methodIdx[mActOnBack]!!.toShort(), 0x0001, // 16: invoke-super {v1}, Activity.onBackPressed
            0x000e                                       // 19: return-void
        )

        // onCreate(Bundle): registers=5, ins=2, outs=2 (p0=v3, p1=v4)
        val jsConst: Short = if (config.javaScriptEnabled) 0x1212 else 0x0212
        val domConst: Short = if (config.domStorageEnabled) 0x1212 else 0x0212
        val zoomConst: Short = if (config.zoomEnabled) 0x1212 else 0x0212
        val fileConst: Short = if (config.allowFileAccess) 0x1212 else 0x0212

        val onCreateCode = shortArrayOf(
            0x206f, methodIdx[mActOnCreate]!!.toShort(), 0x0043, // invoke-super {v3, v4}, Activity.onCreate(Bundle)
            0x0022, typeIdx[strWebView]!!.toShort(),              // new-instance v0, WebView
            0x2070, methodIdx[mWebViewInit]!!.toShort(), 0x0030, // invoke-direct {v0, v3}, WebView.<init>(Context)
            0x305b, fieldIdx[fieldWebView]!!.toShort(),           // iput-object v0, v3, webView
            0x106e, methodIdx[mWebViewGetSettings]!!.toShort(), 0x0000, // invoke-virtual {v0}, getSettings()
            0x010c,                                               // move-result-object v1
            jsConst,                                              // const/4 v2, 0/1
            0x206e, methodIdx[mWebSettingsJs]!!.toShort(), 0x0021, // invoke-virtual {v1, v2}, setJavaScriptEnabled
            domConst,                                             // const/4 v2, 0/1
            0x206e, methodIdx[mWebSettingsDom]!!.toShort(), 0x0021, // invoke-virtual {v1, v2}, setDomStorageEnabled
            zoomConst,                                            // const/4 v2, 0/1
            0x206e, methodIdx[mWebSettingsBuiltInZoom]!!.toShort(), 0x0021, // setBuiltInZoomControls
            0x0212,                                               // const/4 v2, 0
            0x206e, methodIdx[mWebSettingsDisplayZoom]!!.toShort(), 0x0021, // setDisplayZoomControls(false)
            fileConst,                                            // const/4 v2, 0/1
            0x206e, methodIdx[mWebSettingsAllowFile]!!.toShort(), 0x0021, // setAllowFileAccess
            0x0122, typeIdx[strWebViewClient]!!.toShort(),        // new-instance v1, WebViewClient
            0x1070, methodIdx[mWebViewClientInit]!!.toShort(), 0x0001, // invoke-direct {v1}, WebViewClient.<init>()
            0x206e, methodIdx[mWebViewSetClient]!!.toShort(), 0x0010, // invoke-virtual {v0, v1}, setWebViewClient
            0x206e, methodIdx[mActSetContentView]!!.toShort(), 0x0003, // invoke-virtual {v3, v0}, setContentView(View)
            0x011a, stringIdx[config.targetUrl]!!.toShort(),      // const-string v1, <targetUrl>
            0x206e, methodIdx[mWebViewLoadUrl]!!.toShort(), 0x0010, // invoke-virtual {v0, v1}, loadUrl(String)
            0x000e                                                // return-void
        )

        // 7. Compute section layout
        val headerSize = 0x70
        val stringIdsOff = headerSize
        val typeIdsOff = stringIdsOff + strings.size * 4
        val protoIdsOff = typeIdsOff + typeDescs.size * 12 / 3 // 4 bytes each
        val fieldIdsOff = protoIdsOff + protos.size * 12
        val methodIdsOff = fieldIdsOff + fields.size * 8
        val classDefsOff = methodIdsOff + methods.size * 8
        val dataOff = classDefsOff + 1 * 32

        val dataStream = ByteArrayOutputStream()
        fun dataPos(): Int = dataOff + dataStream.size()
        fun alignData4() {
            while (dataPos() % 4 != 0) dataStream.write(0)
        }

        // Write type_list items for protos with parameters
        val protoParamOffsets = HashMap<ProtoKey, Int>()
        for (p in protos) {
            if (p.params.isNotEmpty()) {
                alignData4()
                protoParamOffsets[p] = dataPos()
                val bb = ByteBuffer.allocate(4 + p.params.size * 2).order(ByteOrder.LITTLE_ENDIAN)
                bb.putInt(p.params.size)
                for (param in p.params) bb.putShort(typeIdx[param]!!.toShort())
                dataStream.write(bb.array())
            }
        }
        val typeListCount = protoParamOffsets.size
        val typeListStartOff = protoParamOffsets.values.minOrNull() ?: 0

        // Write code_items (4-byte aligned)
        alignData4()
        val codeStartOff = dataPos()
        val initCodeOff = writeCodeItem(dataStream, dataOff, regs = 1, ins = 1, outs = 1, insns = initCode)
        alignData4()
        val onBackCodeOff = writeCodeItem(dataStream, dataOff, regs = 2, ins = 1, outs = 1, insns = onBackCode)
        alignData4()
        val onCreateCodeOff = writeCodeItem(dataStream, dataOff, regs = 5, ins = 2, outs = 2, insns = onCreateCode)

        // Write string_data_items
        val stringDataStartOff = dataPos()
        val stringDataOffsets = IntArray(strings.size)
        for ((i, s) in strings.withIndex()) {
            stringDataOffsets[i] = dataPos()
            val mutf8 = encodeMutf8(s)
            writeUleb128(dataStream, s.length)
            dataStream.write(mutf8)
            dataStream.write(0) // null terminator
        }

        // Write class_data_item
        val classDataOff = dataPos()
        writeUleb128(dataStream, 0) // static_fields_size
        writeUleb128(dataStream, 1) // instance_fields_size
        writeUleb128(dataStream, 1) // direct_methods_size (<init>)
        writeUleb128(dataStream, 2) // virtual_methods_size (onBackPressed, onCreate)

        // instance field: webView (ACC_PRIVATE = 0x0002)
        writeUleb128(dataStream, fieldIdx[fieldWebView]!!)
        writeUleb128(dataStream, 0x0002)

        // direct method: <init> (ACC_PUBLIC | ACC_CONSTRUCTOR = 0x10001)
        writeUleb128(dataStream, methodIdx[mMainInit]!!)
        writeUleb128(dataStream, 0x10001)
        writeUleb128(dataStream, initCodeOff)

        // virtual methods sorted by method_idx ascending
        val idxOnBack = methodIdx[mMainOnBack]!!
        val idxOnCreate = methodIdx[mMainOnCreate]!!
        check(idxOnBack < idxOnCreate) { "Expected onBackPressed index < onCreate index" }

        writeUleb128(dataStream, idxOnBack)
        writeUleb128(dataStream, 0x0001) // ACC_PUBLIC
        writeUleb128(dataStream, onBackCodeOff)

        writeUleb128(dataStream, idxOnCreate - idxOnBack)
        writeUleb128(dataStream, 0x0004) // ACC_PROTECTED
        writeUleb128(dataStream, onCreateCodeOff)

        // Write map_list (4-byte aligned)
        alignData4()
        val mapOff = dataPos()
        val mapEntries = mutableListOf(
            Triple(0x0000, 1, 0), // TYPE_HEADER_ITEM
            Triple(0x0001, strings.size, stringIdsOff), // TYPE_STRING_ID_ITEM
            Triple(0x0002, typeDescs.size, typeIdsOff), // TYPE_TYPE_ID_ITEM
            Triple(0x0003, protos.size, protoIdsOff), // TYPE_PROTO_ID_ITEM
            Triple(0x0004, fields.size, fieldIdsOff), // TYPE_FIELD_ID_ITEM
            Triple(0x0005, methods.size, methodIdsOff), // TYPE_METHOD_ID_ITEM
            Triple(0x0006, 1, classDefsOff) // TYPE_CLASS_DEF_ITEM
        )
        if (typeListCount > 0) {
            mapEntries.add(Triple(0x1001, typeListCount, typeListStartOff)) // TYPE_TYPE_LIST
        }
        mapEntries.add(Triple(0x2001, 3, codeStartOff)) // TYPE_CODE_ITEM
        mapEntries.add(Triple(0x2002, strings.size, stringDataStartOff)) // TYPE_STRING_DATA_ITEM
        mapEntries.add(Triple(0x2000, 1, classDataOff)) // TYPE_CLASS_DATA_ITEM
        mapEntries.add(Triple(0x1000, 1, mapOff)) // TYPE_MAP_LIST

        val mapBb = ByteBuffer.allocate(4 + mapEntries.size * 12).order(ByteOrder.LITTLE_ENDIAN)
        mapBb.putInt(mapEntries.size)
        for ((type, count, off) in mapEntries) {
            mapBb.putShort(type.toShort())
            mapBb.putShort(0)
            mapBb.putInt(count)
            mapBb.putInt(off)
        }
        dataStream.write(mapBb.array())

        val dataBytes = dataStream.toByteArray()
        val totalFileSize = dataOff + dataBytes.size

        // Assemble full DEX buffer
        val out = ByteBuffer.allocate(totalFileSize).order(ByteOrder.LITTLE_ENDIAN)
        // Header (112 bytes)
        out.put(byteArrayOf('d'.code.toByte(), 'e'.code.toByte(), 'x'.code.toByte(), '\n'.code.toByte(), '0'.code.toByte(), '3'.code.toByte(), '5'.code.toByte(), 0))
        out.putInt(0) // checksum placeholder
        out.put(ByteArray(20)) // sha1 placeholder
        out.putInt(totalFileSize)
        out.putInt(headerSize)
        out.putInt(0x12345678) // endian_tag
        out.putInt(0) // link_size
        out.putInt(0) // link_off
        out.putInt(mapOff)
        out.putInt(strings.size)
        out.putInt(stringIdsOff)
        out.putInt(typeDescs.size)
        out.putInt(typeIdsOff)
        out.putInt(protos.size)
        out.putInt(protoIdsOff)
        out.putInt(fields.size)
        out.putInt(fieldIdsOff)
        out.putInt(methods.size)
        out.putInt(methodIdsOff)
        out.putInt(1) // class_defs_size
        out.putInt(classDefsOff)
        out.putInt(dataBytes.size)
        out.putInt(dataOff)

        // string_ids
        for (off in stringDataOffsets) out.putInt(off)
        // type_ids
        for (t in typeDescs) out.putInt(stringIdx[t]!!)
        // proto_ids
        for (p in protos) {
            out.putInt(stringIdx[shorty(p)]!!)
            out.putInt(typeIdx[p.ret]!!)
            out.putInt(protoParamOffsets[p] ?: 0)
        }
        // field_ids
        for (f in fields) {
            out.putShort(typeIdx[f.cls]!!.toShort())
            out.putShort(typeIdx[f.type]!!.toShort())
            out.putInt(stringIdx[f.name]!!)
        }
        // method_ids
        for (m in methods) {
            out.putShort(typeIdx[m.cls]!!.toShort())
            out.putShort(protoIdx[m.proto]!!.toShort())
            out.putInt(stringIdx[m.name]!!)
        }
        // class_def_item (32 bytes)
        out.putInt(typeIdx[mainClassDesc]!!) // class_idx
        out.putInt(0x0001) // ACC_PUBLIC
        out.putInt(typeIdx[strActivity]!!) // superclass_idx
        out.putInt(0) // interfaces_off
        out.putInt(stringIdx["MainActivity.java"]!!) // source_file_idx
        out.putInt(0) // annotations_off
        out.putInt(classDataOff) // class_data_off
        out.putInt(0) // static_values_off

        // data section
        out.put(dataBytes)

        val bytes = out.array()
        // Compute SHA-1 signature over [32 .. totalFileSize)
        val sha1 = MessageDigest.getInstance("SHA-1").apply {
            update(bytes, 32, totalFileSize - 32)
        }.digest()
        System.arraycopy(sha1, 0, bytes, 12, 20)

        // Compute Adler-32 checksum over [12 .. totalFileSize)
        val adler = Adler32().apply {
            update(bytes, 12, totalFileSize - 12)
        }.value.toInt()
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).putInt(8, adler)

        return bytes
    }

    private fun writeCodeItem(
        out: ByteArrayOutputStream,
        dataOff: Int,
        regs: Int,
        ins: Int,
        outs: Int,
        insns: ShortArray
    ): Int {
        val offset = dataOff + out.size()
        val bb = ByteBuffer.allocate(16 + insns.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        bb.putShort(regs.toShort())
        bb.putShort(ins.toShort())
        bb.putShort(outs.toShort())
        bb.putShort(0) // tries_size
        bb.putInt(0) // debug_info_off
        bb.putInt(insns.size)
        for (u in insns) bb.putShort(u)
        out.write(bb.array())
        return offset
    }

    private fun writeUleb128(out: ByteArrayOutputStream, value: Int) {
        var v = value
        while (true) {
            val b = v and 0x7F
            v = v ushr 7
            if (v == 0) {
                out.write(b)
                break
            } else {
                out.write(b or 0x80)
            }
        }
    }

    private fun encodeMutf8(s: String): ByteArray {
        val out = ByteArrayOutputStream(s.length)
        for (ch in s) {
            val c = ch.code
            if (c != 0 && c <= 0x7F) {
                out.write(c)
            } else if (c <= 0x7FF) {
                out.write(0xC0 or (0x1F and (c shr 6)))
                out.write(0x80 or (0x3F and c))
            } else {
                out.write(0xE0 or (0x0F and (c shr 12)))
                out.write(0x80 or (0x3F and (c shr 6)))
                out.write(0x80 or (0x3F and c))
            }
        }
        return out.toByteArray()
    }

    private fun compareUnsignedMutf8(a: String, b: String): Int {
        val ba = encodeMutf8(a)
        val bb = encodeMutf8(b)
        val min = minOf(ba.size, bb.size)
        for (i in 0 until min) {
            val ua = ba[i].toInt() and 0xFF
            val ub = bb[i].toInt() and 0xFF
            if (ua != ub) return ua - ub
        }
        return ba.size - bb.size
    }
}
