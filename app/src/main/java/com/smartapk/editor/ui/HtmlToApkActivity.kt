package com.smartapk.editor.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.smartapk.editor.core.ApkProcessor
import com.smartapk.editor.core.ApkSignerHelper
import com.smartapk.editor.databinding.ActivityHtmlToApkBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class HtmlToApkActivity : AppCompatActivity() {

    private lateinit var binding: ActivityHtmlToApkBinding
    private var htmlBytes: ByteArray? = null
    private var baseApkFile: File? = null
    private var iconBitmap: Bitmap? = null
    private var builtApk: File? = null

    private val pickHtml = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            htmlBytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
            binding.tvHtmlStatus.text = "تم تحميل ملف HTML (${htmlBytes?.size ?: 0} بايت) ✓"
        }
    }

    private val pickBaseApk = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val f = File(cacheDir, "html_base_${System.currentTimeMillis()}.apk")
            contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            baseApkFile = f
            binding.tvHtmlStatus.text = "تم تحديد قالب APK الأساسي ✓"
        }
    }

    private val pickIcon = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            contentResolver.openInputStream(uri)?.use {
                iconBitmap = BitmapFactory.decodeStream(it)
                binding.ivHtmlIcon.setImageBitmap(iconBitmap)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityHtmlToApkBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnPickHtmlIcon.attachBounceClick { pickIcon.launch("image/*") }
        binding.btnPickHtml.attachBounceClick { pickHtml.launch(arrayOf("text/html", "*/*")) }
        binding.btnPickBaseApk.attachBounceClick { pickBaseApk.launch(arrayOf("application/vnd.android.package-archive", "*/*")) }

        binding.btnBuildHtmlApk.attachBounceClick {
            val html = htmlBytes ?: "<html><body><h1>Smart WebApp</h1></body></html>".toByteArray()
            val base = baseApkFile ?: File(applicationInfo.sourceDir)
            val appName = binding.etHtmlAppName.text.toString().trim()
            val pkgName = binding.etHtmlPkgName.text.toString().trim()
            val verName = binding.etHtmlVersionName.text.toString().trim()
            val colorHex = binding.etHtmlColor.text.toString().trim()
            val bottomNav = binding.cbBottomNav.isChecked

            lifecycleScope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val meta = ApkProcessor.inspectApk(this@HtmlToApkActivity, base)
                        val reps = mutableMapOf<String, String>()
                        if (appName.isNotEmpty() && appName != meta.appName) reps[meta.appName] = appName
                        if (pkgName.isNotEmpty() && pkgName != meta.packageName) reps[meta.packageName] = pkgName
                        if (verName.isNotEmpty() && verName != meta.versionName) reps[meta.versionName] = verName

                        val cfgJson = ('{"appColor":"' + colorHex + '","bottomNav":' + bottomNav + ',"developer":"أبي المقداد الخوخي"}').toByteArray()
                        val unsigned = File(cacheDir, "html_u_${System.currentTimeMillis()}.apk")
                        val outDir = File(filesDir, "projects").apply { mkdirs() }
                        val signed = File(outDir, "html_app_${System.currentTimeMillis()}.apk")

                        ApkProcessor.rebuildApk(base, unsigned, reps, iconBitmap, mapOf("assets/index.html" to html, "assets/html_app_config.json" to cfgJson))
                        ApkSignerHelper.signApkWithDebugKey(this@HtmlToApkActivity, unsigned, signed)
                        unsigned.delete()
                        signed
                    }
                }
                res.onSuccess { out ->
                    builtApk = out
                    binding.btnInstallHtmlApk.isEnabled = true
                    binding.tvHtmlStatus.text = "تم التحويل وتوقيع الحزمة APK بنجاح ✓:\n${out.absolutePath}"
                }.onFailure { err ->
                    binding.tvHtmlStatus.text = "خطأ: ${err.localizedMessage}"
                }
            }
        }

        binding.btnInstallHtmlApk.attachBounceClick {
            builtApk?.let { apk ->
                val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", apk)
                startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
    }
}
