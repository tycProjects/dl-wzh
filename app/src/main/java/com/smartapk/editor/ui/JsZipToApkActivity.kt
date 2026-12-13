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
import com.smartapk.editor.core.BuildNotificationHelper
import com.smartapk.editor.databinding.ActivityJsZipToApkBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.ZipInputStream

class JsZipToApkActivity : AppCompatActivity() {

    private lateinit var binding: ActivityJsZipToApkBinding
    private val extractedAssets = mutableMapOf<String, ByteArray>()
    private var iconBitmap: Bitmap? = null
    private var builtApk: File? = null

    private val pickZip = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            extractedAssets.clear()
            contentResolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null) {
                        if (!entry.isDirectory) {
                            extractedAssets["assets/web/${entry.name}"] = zis.readBytes()
                        }
                        entry = zis.nextEntry
                    }
                }
            }
            binding.tvJsStatus.text = "تم فك ضغط ${extractedAssets.size} ملفاً من الأرشيف ✓"
        }
    }

    private val pickIcon = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            contentResolver.openInputStream(uri)?.use {
                iconBitmap = BitmapFactory.decodeStream(it)
                binding.ivJsIcon.setImageBitmap(iconBitmap)
            }
        }
    }

    private val saveApk = registerForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
        val f = builtApk
        if (uri != null && f != null) {
            contentResolver.openOutputStream(uri)?.use { o -> f.inputStream().use { it.copyTo(o) } }
            Toast.makeText(this, "تم حفظ التطبيق ✓", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityJsZipToApkBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnPickJsIcon.attachBounceClick { pickIcon.launch("image/*") }
        binding.btnPickJsZip.attachBounceClick { pickZip.launch(arrayOf("application/zip", "*/*")) }

        binding.btnBuildJsApk.attachBounceClick {
            val base = File(applicationInfo.sourceDir)
            val appName = binding.etJsAppName.text.toString().trim()
            val pkgName = binding.etJsPkgName.text.toString().trim()
            val verName = binding.etJsVersion.text.toString().trim()
            val colorHex = binding.etJsColor.text.toString().trim()

            BuildNotificationHelper.showProgress(this, "تحويل JS/Java إلى APK", "جاري التجميع...", 30)

            lifecycleScope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val meta = ApkProcessor.inspectApk(this@JsZipToApkActivity, base)
                        val reps = mutableMapOf<String, String>()
                        if (appName.isNotEmpty() && appName != meta.appName) reps[meta.appName] = appName
                        if (pkgName.isNotEmpty() && pkgName != meta.packageName) reps[meta.packageName] = pkgName
                        if (verName.isNotEmpty() && verName != meta.versionName) reps[meta.versionName] = verName

                        val cfg = ('{"appColor":"' + colorHex + '","developer":"أبي المقداد الخوخي"}').toByteArray()
                        val assetsMap = extractedAssets.toMutableMap()
                        assetsMap["assets/js_app_config.json"] = cfg

                        val unsigned = File(cacheDir, "js_u_${System.currentTimeMillis()}.apk")
                        val outDir = File(filesDir, "projects").apply { mkdirs() }
                        val signed = File(outDir, "js_app_${System.currentTimeMillis()}.apk")

                        BuildNotificationHelper.showProgress(this@JsZipToApkActivity, "تحويل JS/Java إلى APK", "جاري التوقيع...", 75)
                        ApkProcessor.rebuildApk(base, unsigned, reps, iconBitmap, assetsMap)
                        ApkSignerHelper.signApkWithDebugKey(this@JsZipToApkActivity, unsigned, signed)
                        unsigned.delete()
                        signed
                    }
                }
                res.onSuccess { out ->
                    builtApk = out
                    binding.btnSaveJsApk.isEnabled = true
                    binding.btnInstallJsApk.isEnabled = true
                    binding.tvJsStatus.text = "تم التحويل والتوقيع بنجاح ✓:\n${out.absolutePath}"
                    BuildNotificationHelper.showCompleted(this@JsZipToApkActivity, "اكتمل التحويل ✓", "اضغط لتثبيت ${out.name}", out)
                }.onFailure { err ->
                    binding.tvJsStatus.text = "خطأ: ${err.localizedMessage}"
                    BuildNotificationHelper.showCompleted(this@JsZipToApkActivity, "فشل التحويل", err.localizedMessage ?: "خطأ")
                }
            }
        }

        binding.btnSaveJsApk.attachBounceClick { builtApk?.let { saveApk.launch(it.name) } }
        binding.btnInstallJsApk.attachBounceClick {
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
