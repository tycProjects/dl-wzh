package com.smartapk.editor.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.smartapk.editor.core.ApkProcessor
import com.smartapk.editor.core.ApkSignerHelper
import com.smartapk.editor.core.BuildNotificationHelper
import com.smartapk.editor.databinding.ActivityApkInspectorBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder
import java.util.zip.ZipFile

class ApkInspectorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityApkInspectorBinding
    private var selectedApkFile: File? = null
    private var unpackedDir: File? = null
    private var finalSignedApk: File? = null

    private val pickApkLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val copied = withContext(Dispatchers.IO) {
                val out = File(cacheDir, "inspect_${System.currentTimeMillis()}.apk")
                contentResolver.openInputStream(uri)?.use { inp -> out.outputStream().use { inp.copyTo(it) } }
                out
            }
            selectedApkFile = copied
            binding.tvPickedApkInfo.text = "الملف المختار: ${copied.name} (${copied.length() / 1024} KB)"
        }
    }

    private val saveTreeLauncher = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { treeUri ->
        val src = finalSignedApk ?: return@registerForActivityResult
        if (treeUri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val saved = withContext(Dispatchers.IO) {
                val docId = android.provider.DocumentsContract.getTreeDocumentId(treeUri)
                val dirUri = android.provider.DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val outUri = android.provider.DocumentsContract.createDocument(
                    contentResolver, dirUri, "application/vnd.android.package-archive", src.name
                ) ?: return@withContext false
                contentResolver.openOutputStream(outUri)?.use { out -> src.inputStream().use { it.copyTo(out) } }
                true
            }
            Toast.makeText(
                this@ApkInspectorActivity,
                if (saved) "تم حفظ التطبيق في المجلد بنجاح ✓" else "تعذر الحفظ في المجلد",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityApkInspectorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnPickApkToInspect.attachBounceClick {
            pickApkLauncher.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*"))
        }

        binding.btnUnpackAndScan.attachBounceClick { unpackAndInspect() }
        binding.btnRebuildAndSignApk.attachBounceClick { rebuildAndSign() }
        binding.btnSaveInspectedApk.attachBounceClick { saveTreeLauncher.launch(null) }
        binding.btnInstallInspectedApk.attachBounceClick { finalSignedApk?.let { installApk(it) } }
    }

    private fun unpackAndInspect() {
        val apk = selectedApkFile
        if (apk == null || !apk.exists()) {
            Toast.makeText(this, "اختر ملف APK أولاً", Toast.LENGTH_SHORT).show()
            return
        }
        binding.tvInspectorStatus.text = "جاري فك الحزمة واستخراج الملفات والروابط..."
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val outDir = File(filesDir, "unpacked_apks/apk_${System.currentTimeMillis()}").apply { mkdirs() }
                    val fileNames = mutableListOf<String>()
                    val foundUrls = linkedSetOf<String>()
                    val decodedItems = linkedSetOf<String>()
                    val urlRegex = Regex("https?://[A-Za-z0-9._~:/?#\\[\\]@!\$&'()*+,;=%-]+")
                    val b64Regex = Regex("[A-Za-z0-9+/]{16,}={0,2}")
                    val hexRegex = Regex("\\b(?:[0-9a-fA-F]{2}){8,}\\b")

                    ZipFile(apk).use { zf ->
                        val entries = zf.entries()
                        while (entries.hasMoreElements()) {
                            val entry = entries.nextElement()
                            if (entry.isDirectory) continue
                            val safeName = entry.name.replace("..", "_")
                            fileNames.add(safeName)
                            val dest = File(outDir, safeName)
                            dest.parentFile?.mkdirs()
                            zf.getInputStream(entry).use { inp -> dest.outputStream().use { inp.copyTo(it) } }

                            val isTextLike = safeName.endsWith(".xml") || safeName.endsWith(".json") ||
                                safeName.endsWith(".txt") || safeName.endsWith(".html") ||
                                safeName.endsWith(".js") || safeName.endsWith(".properties") ||
                                safeName.endsWith(".dex")

                            if (isTextLike && dest.length() < 4 * 1024 * 1024) {
                                val raw = dest.readBytes()
                                val ascii = raw.map { b ->
                                    val c = b.toInt() and 0xFF
                                    if (c in 32..126) c.toChar() else ' '
                                }.joinToString("")

                                urlRegex.findAll(ascii).take(60).forEach { m ->
                                    val u = m.value
                                    foundUrls.add(u)
                                    if (u.contains("%")) {
                                        runCatching {
                                            val dec = URLDecoder.decode(u, "UTF-8")
                                            if (dec != u) decodedItems.add("URL: $dec")
                                        }
                                    }
                                }

                                b64Regex.findAll(ascii).take(40).forEach { m ->
                                    runCatching {
                                        val bytes = Base64.decode(m.value, Base64.DEFAULT)
                                        val str = String(bytes, Charsets.UTF_8)
                                        if (str.length >= 6 && str.all { it.code in 32..126 || it == '\n' }) {
                                            decodedItems.add("Base64 (${safeName.substringAfterLast('/')}): $str")
                                        }
                                    }
                                }

                                hexRegex.findAll(ascii).take(25).forEach { m ->
                                    runCatching {
                                        val hex = m.value
                                        val bytes = ByteArray(hex.length / 2) { idx ->
                                            hex.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
                                        }
                                        val str = String(bytes, Charsets.UTF_8)
                                        if (str.length >= 6 && str.all { it.code in 32..126 }) {
                                            decodedItems.add("Hex (${safeName.substringAfterLast('/')}): $str")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    unpackedDir = outDir
                    val dexCount = fileNames.count { it.endsWith(".dex") }
                    val sb = StringBuilder()
                    sb.append("=== ملخص الحزمة ===\n")
                    sb.append("إجمالي الملفات: ${fileNames.size} | ملفات DEX: $dexCount\n\n")
                    sb.append("=== الروابط المستخرجة (${foundUrls.size}) ===\n")
                    if (foundUrls.isEmpty()) sb.append("لا توجد روابط نصية ظاهرة\n") else foundUrls.forEach { sb.append("- $it\n") }
                    sb.append("\n=== الترميزات القياسية المفكوكة (Base64 / URL / Hex) ===\n")
                    if (decodedItems.isEmpty()) sb.append("لا توجد نصوص مرمزة بترميز قياسي\n") else decodedItems.forEach { sb.append("- $it\n") }
                    sb.append("\n=== عينة من ملفات التطبيق ===\n")
                    fileNames.take(120).forEach { sb.append("• $it\n") }
                    Triple(fileNames.size, foundUrls.size, sb.toString())
                }
            }

            result.onSuccess { (filesCount, urlsCount, report) ->
                binding.tvInspectorStats.text = "تم الفك بنجاح: $filesCount ملف | $urlsCount رابط"
                binding.etInspectorReport.setText(report)
                binding.tvInspectorStatus.text = "تم استخراج الملفات في: ${unpackedDir?.name}"
            }.onFailure { err ->
                binding.tvInspectorStatus.text = "فشل الفك: ${err.localizedMessage}"
            }
        }
    }

    private fun rebuildAndSign() {
        val dir = unpackedDir
        if (dir == null || !dir.exists()) {
            Toast.makeText(this, "قم بفك ملف APK أولاً", Toast.LENGTH_SHORT).show()
            return
        }
        BuildNotificationHelper.showProgress(this, "تجميع APK", "جاري تجميع ومحاذاة الملفات...", 35)
        binding.tvInspectorStatus.text = "جاري إعادة التجميع والتوقيع..."
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val unsigned = File(cacheDir, "rebuilt_unsigned_${System.currentTimeMillis()}.apk")
                    ApkProcessor.rebuildApkFromDir(dir, unsigned)

                    BuildNotificationHelper.showProgress(this@ApkInspectorActivity, "توقيع APK", "جاري توقيع التطبيق...", 80)
                    val outDir = File(filesDir, "edited_apks").apply { mkdirs() }
                    val signed = File(outDir, "unpacked_rebuilt_${System.currentTimeMillis()}.apk")
                    ApkSignerHelper.signApkWithDebugKey(this@ApkInspectorActivity, unsigned, signed)
                    signed
                }
            }
            res.onSuccess { out ->
                finalSignedApk = out
                binding.btnSaveInspectedApk.isEnabled = true
                binding.btnInstallInspectedApk.isEnabled = true
                binding.tvInspectorStatus.text = "تم التجميع والتوقيع بنجاح: ${out.name}"
                BuildNotificationHelper.showCompleted(this@ApkInspectorActivity, "اكتمل تجميع APK ✓", "جاهز للتثبيت: ${out.name}", out)
            }.onFailure { err ->
                binding.tvInspectorStatus.text = "خطأ أثناء التجميع: ${err.localizedMessage}"
                BuildNotificationHelper.showCompleted(this@ApkInspectorActivity, "فشل التجميع", err.localizedMessage ?: "خطأ")
            }
        }
    }

    private fun installApk(apkFile: File) {
        val uri: Uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        startActivity(intent)
    }
}
