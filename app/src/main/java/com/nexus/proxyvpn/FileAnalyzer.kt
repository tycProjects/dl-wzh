package com.nexus.proxyvpn

import android.content.ContentResolver
import android.net.Uri
import android.provider.OpenableColumns
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.net.URI
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.Charset
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** All input is treated as inert bytes/text; no archive extraction or code loading. */
data class ProxyConfig(val host: String, val port: Int, val username: String? = null, val password: String? = null) {
    fun validate(): String? = when {
        host.isBlank() || host.length > 253 -> "Tên máy chủ không hợp lệ."
        host.any { it.isWhitespace() || it == '/' || it == '\\' || it == '\u0000' } -> "Tên máy chủ chứa ký tự không hợp lệ."
        port !in 1..65535 -> "Cổng SOCKS5 phải từ 1 đến 65535."
        (username == null) != (password == null) -> "SOCKS5 yêu cầu cả tên người dùng và mật khẩu, hoặc không dùng xác thực."
        username != null && (username.isEmpty() || password.isNullOrEmpty()) -> "Thông tin xác thực SOCKS5 không được để trống."
        username?.any { it.isISOControl() } == true || password?.any { it.isISOControl() } == true -> "Thông tin xác thực chứa ký tự điều khiển không hợp lệ."
        username != null && (username.toByteArray().size > 255 || password!!.toByteArray().size > 255) -> "Thông tin xác thực SOCKS5 vượt quá giới hạn giao thức."
        else -> null
    }
}

data class AnalysisResult(
    val fileName: String, val format: String, val sizeBytes: Long?, val kind: String,
    val details: List<String>, val function: String, val compatibility: String,
    val safety: String, val proxy: ProxyConfig? = null
) {
    val runnable: Boolean get() = proxy != null && proxy.validate() == null
    fun render(): String = buildString {
        appendLine("TÊN TỆP: $fileName"); appendLine("ĐỊNH DẠNG: $format")
        appendLine("KÍCH THƯỚC: ${sizeBytes?.let { formatSize(it) } ?: "khongro"}")
        appendLine("LOẠI NỘI DUNG: $kind")
        details.forEach { appendLine("• $it") }
        appendLine("CHỨC NĂNG: $function"); appendLine("TƯƠNG THÍCH: $compatibility")
        append("AN TOÀN: $safety")
    }
    companion object {
        fun formatSize(n: Long) = when { n < 1024L -> "$n B"; n < 1024L*1024L -> String.format(Locale.US,"%.1f KiB",n/1024.0); else -> String.format(Locale.US,"%.2f MiB",n/1048576.0) }
    }
}

object FileAnalyzer {
    private const val MAX_BYTES = 8 * 1024 * 1024
    private val proxyUriRegex = Regex("(?i)socks5h?://[^\\s\\u0000\\\"'<>]+")

    fun analyze(resolver: ContentResolver, uri: Uri): AnalysisResult {
        val name = resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) (c.getString(0) ?: "selected-file") to (if (c.isNull(1)) null else c.getLong(1)) else "selected-file" to null
        } ?: ("selected-file" to null)
        val ext = name.first.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val fmt = when (ext) { "dat" -> "DAT"; "obb" -> "OBB"; "crt" -> "CRT"; "mobileconfig" -> "MOBILECONFIG"; "dex" -> "DEX"; "so" -> "SO"; else -> "KHÔNG HỖ TRỢ" }
        if (fmt == "KHÔNG HỖ TRỢ") return result(name.first, fmt, name.second, "Tệp không nhận diện", "Nội dung không được mở.", "Chỉ phân tích các định dạng được liệt kê.")
        val bytes = resolver.openInputStream(uri)?.use { readLimited(it) } ?: throw IllegalArgumentException("Không mở được tệp đã chọn.")
        val size = name.second ?: bytes.size.toLong().takeIf { bytes.size < MAX_BYTES }
        val analyzed = when (fmt) {
            "DAT" -> analyzeDat(name.first, size, bytes)
            "OBB" -> analyzeObb(name.first, size, bytes)
            "CRT" -> analyzeCrt(name.first, size, bytes)
            "MOBILECONFIG" -> analyzeMobileConfig(name.first, size, bytes)
            "DEX" -> analyzeDex(name.first, size, bytes)
            "SO" -> analyzeElf(name.first, size, bytes)
            else -> result(name.first, fmt, size, "Tệp không nhận diện", "Không xử lý nội dung.", "Chỉ chọn các định dạng được liệt kê.")
        }
        return if (name.second != null && name.second > bytes.size.toLong())
            analyzed.copy(details = listOf("Đã giới hạn phân tích ở 8 MiB đầu; phần còn lại không được đọc.") + analyzed.details)
        else analyzed
    }

    private fun readLimited(input: InputStream): ByteArray {
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(8192); var total = 0
        while (total < MAX_BYTES) {
            val n = input.read(buf, 0, minOf(buf.size, MAX_BYTES-total))
            if (n < 0) break
            if (n == 0) { val one=input.read(); if(one<0) break; out.write(one); total++; continue }
            out.write(buf, 0, n); total += n
        }
        return out.toByteArray()
    }
    private fun text(b: ByteArray): String = b.toString(Charset.forName("UTF-8")).trimStart('\uFEFF', '\u0000')
    private fun extractProxy(s: String): ProxyConfig? {
        val token = proxyUriRegex.find(s)?.value?.trimEnd(',', ';', ')', ']') ?: return null
        return try {
            val u = URI(token); val host = u.host?.removePrefix("[")?.removeSuffix("]") ?: return null
            val auth = u.rawUserInfo?.split(":", limit=2)
            ProxyConfig(host, if (u.port == -1) 1080 else u.port, auth?.getOrNull(0)?.let(::decode), auth?.getOrNull(1)?.let(::decode))
        } catch (_: Exception) { null }
    }
    private fun decode(s: String) = java.net.URLDecoder.decode(s.replace("+", "%2B"), "UTF-8")
    private fun analyzeDat(n: String, z: Long, b: ByteArray): AnalysisResult {
        val p = extractProxy(text(b)); val magic = b.take(8).joinToString(" ") { "%02X".format(it) }.ifBlank { "rỗng" }
        return if (p != null) AnalysisResult(n,"DAT",z,"Văn bản chứa URI SOCKS5", listOf("Header/bytes đầu: $magic","Endpoint được đọc trực tiếp từ URI SOCKS5: ${p.host}:${p.port}"),"Cấu hình proxy SOCKS5 dạng URI.","Tương thích với tunnel SOCKS5; cần kiểm tra máy chủ và xác thực trước khi chạy.","Không thực thi dữ liệu. Tệp chỉ được đọc trong bộ nhớ.",p)
        else AnalysisResult(n,"DAT",z,"Dữ liệu nhị phân hoặc văn bản không nhận dạng", listOf("Bytes đầu: $magic"),"Không phát hiện URI socks5:// hoặc socks5h:// hợp lệ; không thể suy đoán chức năng.","Không tương thích: không tìm thấy cấu hình SOCKS5 được hỗ trợ.","Không thực thi dữ liệu.")
    }
    private fun analyzeObb(n: String,z:Long,b:ByteArray):AnalysisResult {
        val zip = b.size >= 4 && b[0] == 0x50.toByte() && b[1] == 0x4b.toByte()
        val details=mutableListOf(if(zip) "Nhận diện magic ZIP; metadata đọc từ central directory, không giải nén entry." else "Magic không phải ZIP phổ biến.")
        if(zip && b.size >= 22) try {
            val bb=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN)
            val lower=maxOf(0,b.size-65557); var eocd=-1
            for(i in b.size-22 downTo lower) if(bb.getInt(i)==0x06054b50) { eocd=i; break }
            if(eocd>=0) {
                val count=bb.getShort(eocd+10).toInt() and 0xffff
                val cdSize=bb.getInt(eocd+12).toLong() and 0xffffffffL
                val cdOffset=bb.getInt(eocd+16).toLong() and 0xffffffffL
                if(count==0xffff || cdSize==0xffffffffL || cdOffset==0xffffffffL) details += "ZIP64 metadata; chưa duyệt entries."
                else if(cdOffset+cdSize<=eocd.toLong() && cdOffset+cdSize<=b.size.toLong()) {
                    details += "Central directory: $count entry(ies), $cdSize bytes."
                    var pos=cdOffset.toInt(); val end=(cdOffset+cdSize).toInt(); var read=0
                    while(read<minOf(count,32) && pos+46<=end && bb.getInt(pos)==0x02014b50) {
                        val compressed=bb.getInt(pos+20).toLong() and 0xffffffffL
                        val expanded=bb.getInt(pos+24).toLong() and 0xffffffffL
                        val nameLen=bb.getShort(pos+28).toInt() and 0xffff
                        val extraLen=bb.getShort(pos+30).toInt() and 0xffff
                        val commentLen=bb.getShort(pos+32).toInt() and 0xffff
                        val next=pos+46+nameLen+extraLen+commentLen
                        if(next>end || nameLen>1024) break
                        val name=String(b,pos+46,nameLen,Charsets.UTF_8).replace(Regex("[\\u0000-\\u001F]"),"�")
                        details += "Entry: ${name.take(120)} ($compressed → $expanded bytes)"
                        pos=next; read++
                    }
                    if(count>32) details += "Chỉ hiện 32 tên entry đầu tiên."
                } else details += "Central directory nằm ngoài vùng đã đọc hoặc metadata không hợp lệ."
            } else details += "Không tìm thấy ZIP end-of-central-directory trong vùng đọc."
        } catch (_: Exception) { details += "Không thể đọc ZIP central directory; nội dung vẫn không được giải nén." }
        return AnalysisResult(n,"OBB",z,if(zip) "Tệp có magic ZIP/asset" else "Blob OBB/nhị phân",details,"OBB thường là dữ liệu mở rộng ứng dụng/game, không phải cấu hình VPN.","Không tương thích: không nạp cấu hình proxy từ OBB.","Không giải nén, không thực thi nội dung; parser chỉ đọc cấu trúc ZIP giới hạn 8 MiB.")
    }
    private fun analyzeCrt(n:String,z:Long,b:ByteArray):AnalysisResult = try {
        val cert = CertificateFactory.getInstance("X.509").generateCertificate(ByteArrayInputStream(b)) as X509Certificate
        val df=DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT)
        val now=Date(); val valid=try { cert.checkValidity(now); "đang trong hạn" } catch(e:Exception) { "không hợp lệ theo thời hạn: ${e.message}" }
        AnalysisResult(n,"CRT",z,"Chứng chỉ X.509",listOf("Subject: ${cert.subjectX500Principal.name}","Issuer: ${cert.issuerX500Principal.name}","Hiệu lực: ${df.format(cert.notBefore)} — ${df.format(cert.notAfter)} ($valid)","Serial: ${cert.serialNumber.toString(16)}","BasicConstraints CA: ${cert.basicConstraints >= 0}"),"Chứng chỉ X.509; không chứa endpoint proxy tự thân.","Không tương thích: tunnel được tích hợp chỉ hỗ trợ SOCKS5, không hỗ trợ TLS proxy/cài chứng chỉ.","Chứng chỉ chỉ được phân tích. Không cài vào Android và không thay đổi kho tin cậy.")
    } catch(e:Exception) { result(n,"CRT",z,"Không phải chứng chỉ X.509 đọc được","Không xác minh được cấu trúc chứng chỉ.","Không tương thích.") }
    private fun analyzeMobileConfig(n:String,z:Long,b:ByteArray):AnalysisResult {
        val s=text(b); val values=linkedMapOf<String,String>(); var payloads=0
        try {
            val parser=XmlPullParserFactory.newInstance().newPullParser(); parser.setFeature(XmlPullParser.FEATURE_PROCESS_DOCDECL,false); parser.setInput(java.io.StringReader(s)); var key:String?=null; var event=parser.eventType
            while(event!=XmlPullParser.END_DOCUMENT) {
                if(event==XmlPullParser.START_TAG && parser.name=="key") { key=parser.nextText() }
                else if(event==XmlPullParser.START_TAG && (parser.name=="string" || parser.name=="integer" || parser.name=="true" || parser.name=="false")) {
                    val v=if(parser.name=="true"||parser.name=="false") parser.name else parser.nextText()
                    if(key!=null) { if(key!!.equals("PayloadType",true)) payloads++; values[key!!]=v; key=null }
                }
                event=parser.next()
            }
        } catch (_: Exception) { }
        val uriConfig=extractProxy(s)
        val typ=(values["ProxyType"] ?: values["ProxyServerType"] ?: "").uppercase(Locale.ROOT)
        val host=values["SOCKSProxy"] ?: values["ProxyServer"] ?: values["ProxyHost"]
        val port=(values["SOCKSPort"] ?: values["ProxyPort"])?.toIntOrNull()
        val pairConfig=if(host!=null && port!=null && (typ.contains("SOCKS") || values.containsKey("SOCKSPort"))) ProxyConfig(host,port,values["ProxyUsername"],values["ProxyPassword"]) else null
        val p=uriConfig ?: pairConfig
        val detail=listOf("XML/plist: ${if(s.trimStart().startsWith("<?xml") || s.contains("<plist")) "docduocmotphancautruc XML" else "khongnhandien XML plist"}","PayloadType quan sát được: $payloads", "Các mục cấu hình được trích: ${(values.keys intersect setOf("PayloadType","ProxyType","ProxyServer","SOCKSProxy","ProxyPort","SOCKSPort","ProxyUsername")).joinToString().ifEmpty { "khongco" }}")
        return if(p!=null) AnalysisResult(n,"MOBILECONFIG",z,"Apple configuration profile XML",detail+"Endpoint SOCKS5: ${p.host}:${p.port}","Trích được endpoint SOCKS5 từ profile.","Tương thích khi cấu hình endpoint hợp lệ; các payload khác không được cài vào Android.","XML được parse an toàn theo hướng chỉ đọc; không cài profile và không áp dụng DNS/proxy hệ thống.",p)
        else AnalysisResult(n,"MOBILECONFIG",z,"Profile XML/plist hoặc định dạng không nhận dạng",detail,"Không tìm thấy endpoint SOCKS5 hợp lệ; các profile VPN/DNS/proxy khác không tự chuyển đổi được.","Không tương thích với tunnel SOCKS5 này.","Không cài profile, không thay đổi hệ thống; parser không xử lý binary plist.")
    }
    private fun analyzeDex(n:String,z:Long,b:ByteArray):AnalysisResult {
        if(b.size<0x70 || !b.copyOfRange(0,4).contentEquals(byteArrayOf(0x64,0x65,0x78,0x0a))) return result(n,"DEX",z,"Không nhận diện DEX","Header DEX thiếu hoặc sai.","Không tương thích.")
        val bb=ByteBuffer.wrap(b).order(ByteOrder.LITTLE_ENDIAN); val version=b.copyOfRange(4,7).toString(Charsets.US_ASCII); val fileSize=bb.getInt(32).toLong() and 0xffffffffL; val headerSize=bb.getInt(36).toLong() and 0xffffffffL; val endian=bb.getInt(40)
        return AnalysisResult(n,"DEX",z,"Dalvik Executable header",listOf("Version: $version","Kích thước khai báo: $fileSize bytes","Header size: $headerSize","Endian tag: 0x${endian.toUInt().toString(16)}","SHA-1/Adler checksum: ${if(fileSize<=z && headerSize==0x70L) "cotruong header" else "header/kichthuocbatthuonghoacbigioihan"}"),"Tệp mã DEX; header được đọc ở chế độ metadata.","Không tương thích: DEX không phải cấu hình proxy.","Không nạp, giải mã hay thực thi mã; chỉ đọc header.")
    }
    private fun analyzeElf(n:String,z:Long,b:ByteArray):AnalysisResult {
        if(b.size<20 || b[0]!=0x7f.toByte() || b[1]!='E'.code.toByte() || b[2]!='L'.code.toByte() || b[3]!='F'.code.toByte()) return result(n,"SO",z,"Không nhận diện ELF","ELF magic không hợp lệ.","Không tương thích.")
        val cls=b[4].toInt() and 255; val le=(b[5].toInt() and 255)==1; val bb=ByteBuffer.wrap(b).order(if(le) ByteOrder.LITTLE_ENDIAN else ByteOrder.BIG_ENDIAN); val machine=bb.getShort(18).toInt() and 0xffff
        val abi=when(machine){3->"x86";40->"ARM";62->"x86_64";183->"AArch64";243->"RISC-V";else->"EM_$machine"}
        val deps=Regex("lib[A-Za-z0-9_.+-]+\\.so").findAll(b.toString(Charsets.ISO_8859_1)).map{it.value}.distinct().take(32).toList()
        return AnalysisResult(n,"SO",z,"ELF shared object",listOf("Class: ${if(cls==2)"ELF64" else if(cls==1)"ELF32" else "unknown ($cls)"}","Endian: ${if(le)"little" else "big"}","Machine/ABI: $abi","Chuỗi tên thư viện có thể là dependency: ${deps.joinToString().ifEmpty { "khongtrichduoctuvungdoc" }}"),"Thư viện native ELF; đây không phải cấu hình proxy.","Không tương thích: không nạp thư viện SO tùy ý.","Không dlopen/execute. Metadata/strings được quét giới hạn trong bộ nhớ.")
    }
    private fun result(n:String,f:String,z:Long,k:String,fn:String,c:String)=AnalysisResult(n,f,z,k,emptyList(),fn,c,"Chỉ đọc, không thực thi.")
}
