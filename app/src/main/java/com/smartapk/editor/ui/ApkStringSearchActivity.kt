package com.smartapk.editor.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.smartapk.editor.core.ApkProcessor
import com.smartapk.editor.core.ApkSignerHelper
import com.smartapk.editor.core.BuildNotificationHelper
import com.smartapk.editor.databinding.ActivityApkStringSearchBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipFile

class ApkStringSearchActivity : AppCompatActivity() {

    private lateinit var binding: ActivityApkStringSearchBinding
    private var selectedApk: File? = null

    private val pickApk = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        lifecycleScope.launch {
            val f = withContext(Dispatchers.IO) {
                val out = File(cacheDir, "search_src_${System.currentTimeMillis()}.apk")
                contentResolver.openInputStream(uri)?.use { i -> out.outputStream().use { o -> i.copyTo(o) } }
                out
            }
            selectedApk = f
            binding.tvSearchStatus.text = "تم اختيار: ${f.name}"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityApkStringSearchBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnPickApkForSearch.attachBounceClick {
            pickApk.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
        }

        binding.btnRunKeywordSearch.attachBounceClick {
            val apk = selectedApk
            val kw = binding.etSearchKeyword.text?.toString()?.trim().orEmpty()
            if (apk == null || kw.isEmpty()) {
                Toast.makeText(this, "اختر ملف APK وأدخل كلمة البحث", Toast.LENGTH_SHORT).show()
                return@attachBounceClick
            }
            lifecycleScope.launch {
                val report = withContext(Dispatchers.IO) {
                    val hits = mutableListOf<String>()
                    ZipFile(apk).use { zf ->
                        val en = zf.entries()
                        while (en.hasMoreElements()) {
                            val e = en.nextElement()
                            if (e.isDirectory || e.size > 4 * 1024 * 1024) continue
                            val ascii = zf.getInputStream(e).readBytes().map { b ->
                                val c = b.toInt() and 0xFF
                                if (c in 32..126) c.toChar() else '\n'
                            }.joinToString("")
                            ascii.lines().forEach { ln ->
                                if (ln.contains(kw, ignoreCase = true) && hits.size < 120) {
                                    hits.add("[${e.name}] ${ln.take(140)}")
                                }
                            }
                        }
                    }
                    if (hits.isEmpty()) "لم يتم العثور على \"$kw\"" else hits.joinToString("\n")
                }
                binding.etSearchResults.setText(report)
                binding.tvSearchStatus.text = "اكتمل الفحص ✓"
            }
        }

        binding.btnCopySearchResults.attachBounceClick {
            val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("APK Search", binding.etSearchResults.text.toString()))
            Toast.makeText(this, "تم نسخ النتائج ✓", Toast.LENGTH_SHORT).show()
        }

        binding.btnRebuildSearchedApk.attachBounceClick {
            val apk = selectedApk ?: return@attachBounceClick
            binding.pbSearchBuild.visibility = View.VISIBLE
            BuildNotificationHelper.showProgress(this, "تجميع APK", "جاري التجميع والتوقيع...", 25)
            lifecycleScope.launch {
                for (p in 10..80 step 10) {
                    binding.pbSearchBuild.progress = p
                    delay(1000)
                }
                val signed = withContext(Dispatchers.IO) {
                    val unsigned = File(cacheDir, "searched_unsigned_${System.currentTimeMillis()}.apk")
                    ApkProcessor.rebuildApk(apk, unsigned, emptyMap(), null, emptyMap())
                    val outDir = File(filesDir, "edited_apks").apply { mkdirs() }
                    val out = File(outDir, "searched_signed_${System.currentTimeMillis()}.apk")
                    ApkSignerHelper.signApkWithDebugKey(this@ApkStringSearchActivity, unsigned, out)
                    unsigned.delete()
                    out
                }
                binding.pbSearchBuild.progress = 100
                binding.tvSearchStatus.text = "تم التجميع والتوقيع: ${signed.name}"
                BuildNotificationHelper.showCompleted(this@ApkStringSearchActivity, "اكتمل التجميع ✓", signed.name, signed)
                val uri = FileProvider.getUriForFile(this@ApkStringSearchActivity, "${packageName}.fileprovider", signed)
                startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
    }
}
