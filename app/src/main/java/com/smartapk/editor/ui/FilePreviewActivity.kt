package com.smartapk.editor.ui

import android.content.Intent
import android.os.Bundle
import android.webkit.WebSettings
import android.webkit.WebViewClient
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.smartapk.editor.databinding.ActivityFilePreviewBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

class FilePreviewActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFilePreviewBinding
    private var lastPickedExtension: String = ""

    private val pickFileLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val previewData = withContext(Dispatchers.IO) {
                val fileName = queryFileName(uri) ?: "preview_file"
                val ext = fileName.substringAfterLast('.', "").lowercase()
                lastPickedExtension = ext
                val temp = File(cacheDir, "preview_${System.currentTimeMillis()}.$ext")
                contentResolver.openInputStream(uri)?.use { inp -> temp.outputStream().use { inp.copyTo(it) } }
                buildPreviewHtml(temp, fileName, ext)
            }
            binding.tvPreviewMeta.text = "معاينة: ${previewData.first}"
            binding.webPreview.loadDataWithBaseURL("https://preview.local/", previewData.second, "text/html", "UTF-8", null)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFilePreviewBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.webPreview.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
        }
        binding.webPreview.webViewClient = WebViewClient()

        binding.btnPickAnyFile.attachBounceClick { pickFileLauncher.launch(arrayOf("*/*")) }

        binding.btnGoToConverter.attachBounceClick {
            val target = if (lastPickedExtension == "html" || lastPickedExtension == "htm") {
                HtmlToApkActivity::class.java
            } else {
                JsZipToApkActivity::class.java
            }
            startActivity(Intent(this, target))
        }
    }

    private fun queryFileName(uri: android.net.Uri): String? {
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) return c.getString(idx)
        }
        return uri.lastPathSegment
    }

    private fun escapeHtml(text: String): String {
        return text.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    private fun buildPreviewHtml(file: File, name: String, ext: String): Pair<String, String> {
        if (ext == "html" || ext == "htm") {
            return "$name (تطبيق ويب تفاعلي)" to file.readText(Charsets.UTF_8)
        }
        if (ext == "zip") {
            val filesInside = mutableListOf<String>()
            var indexHtml: String? = null
            ZipFile(file).use { zf ->
                val entries = zf.entries()
                while (entries.hasMoreElements()) {
                    val e = entries.nextElement()
                    if (!e.isDirectory) {
                        filesInside.add(e.name)
                        if (e.name.endsWith("index.html", ignoreCase = true) && indexHtml == null) {
                            indexHtml = zf.getInputStream(e).bufferedReader().readText()
                        }
                    }
                }
            }
            if (indexHtml != null) {
                return "$name (واجهة التطبيق الحية)" to indexHtml!!
            }
            val cardsHtml = filesInside.take(25).joinToString("") {
                "<div class='card'><div class='dot'></div><span>${escapeHtml(it)}</span></div>"
            }
            val page = "<!DOCTYPE html><html dir='rtl'><head><meta charset='utf-8'><style>" +
                "body{margin:0;background:#0F172A;color:#F8FAFC;font-family:sans-serif;}" +
                ".appbar{background:linear-gradient(135deg,#0284C7,#2563EB);padding:16px;font-weight:bold;font-size:17px;}" +
                ".wrap{padding:14px;} .card{background:#1E293B;padding:10px 12px;border-radius:12px;margin-bottom:8px;display:flex;align-items:center;gap:10px;}" +
                ".dot{width:10px;height:10px;border-radius:50%;background:#38BDF8;}" +
                "</style></head><body><div class='appbar'>محاكاة التطبيق: ${escapeHtml(name)}</div>" +
                "<div class='wrap'><p>تم رصد ${filesInside.size} عنصر جاهز للتحويل لتطبيق أندرويد:</p>$cardsHtml</div></body></html>"
            return "$name (معاينة تطبيق - ${filesInside.size} ملف)" to page
        }

        val codeText = runCatching { file.readText(Charsets.UTF_8).take(30000) }.getOrDefault("")
        val titles = Regex("[\"']([^\"']{3,45})[\"']").findAll(codeText).map { it.groupValues[1] }.distinct().take(6).toList()
        val funcs = Regex("(?:def|function|fun|void|public)\\s+([A-Za-z0-9_]+)").findAll(codeText).map { it.groupValues[1] }.distinct().take(6).toList()

        val uiButtons = (funcs + titles).distinct().take(8).ifEmpty { listOf("تشغيل الوحدة", "عرض البيانات", "حفظ الإعدادات") }
        val buttonsHtml = uiButtons.joinToString("") {
            "<button class='appbtn' onclick=\"alert('تفاعل تجريبي: ${escapeHtml(it)}')\">${escapeHtml(it)}</button>"
        }

        val page = "<!DOCTYPE html><html dir='rtl'><head><meta charset='utf-8'><style>" +
            "body{margin:0;background:#F1F5F9;color:#0F172A;font-family:sans-serif;}" +
            ".phonebar{background:#1D4ED8;color:#fff;padding:16px;font-size:17px;font-weight:bold;box-shadow:0 2px 6px rgba(0,0,0,.2);}" +
            ".section{padding:14px;} .appbtn{width:100%;padding:12px;margin-bottom:8px;border:none;border-radius:12px;background:#fff;color:#1E293B;font-size:14px;font-weight:bold;box-shadow:0 1px 4px rgba(0,0,0,.1);text-align:right;}" +
            ".toggle{background:#0F172A;color:#38BDF8;padding:10px;border-radius:10px;border:none;width:100%;margin-top:8px;}" +
            "pre{display:none;direction:ltr;text-align:left;background:#0F172A;color:#A7F3D0;padding:12px;border-radius:10px;overflow-x:auto;font-size:11px;}" +
            "</style></head><body>" +
            "<div class='phonebar'>معاينة واجهة التطبيق: ${escapeHtml(name)}</div>" +
            "<div class='section'>$buttonsHtml" +
            "<button class='toggle' onclick=\"var p=document.getElementById('src');p.style.display=p.style.display==='block'?'none':'block';\">عرض / إخفاء الكود المصدري</button>" +
            "<pre id='src'>${escapeHtml(codeText)}</pre></div></body></html>"
        return "$name (محاكاة شاشة التطبيق)" to page
    }
}
