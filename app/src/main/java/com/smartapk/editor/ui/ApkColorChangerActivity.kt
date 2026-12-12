package com.smartapk.editor.ui

import android.content.Intent
import android.graphics.Color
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
import com.smartapk.editor.databinding.ActivityApkColorChangerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class ApkColorChangerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityApkColorChangerBinding
    private var sourceApk: File? = null
    private var coloredSignedApk: File? = null

    private val pickApk = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val f = File(cacheDir, "color_src_${System.currentTimeMillis()}.apk")
            contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            sourceApk = f
            binding.btnBuildColoredApk.isEnabled = true
            binding.tvColorApkStatus.text = "تم رفع التطبيق ✓ اختر الألوان ثم اضغط تطبيق."
        }
    }

    private val saveApk = registerForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
        val f = coloredSignedApk
        if (uri != null && f != null) {
            contentResolver.openOutputStream(uri)?.use { o -> f.inputStream().use { it.copyTo(o) } }
            Toast.makeText(this, "تم حفظ التطبيق الملون ✓", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityApkColorChangerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnPickApkForColor.attachBounceClick { pickApk.launch(arrayOf("application/vnd.android.package-archive", "*/*")) }

        binding.btnBuildColoredApk.attachBounceClick {
            val src = sourceApk ?: return@attachBounceClick
            val pHex = binding.etPrimaryColor.text.toString().trim()
            val aHex = binding.etAccentColor.text.toString().trim()
            val bHex = binding.etBgColor.text.toString().trim()
            if (runCatching { Color.parseColor(pHex); Color.parseColor(aHex); Color.parseColor(bHex) }.isFailure) {
                Toast.makeText(this, "تأكد من صحة أكواد الألوان HEX", Toast.LENGTH_SHORT).show()
                return@attachBounceClick
            }

            BuildNotificationHelper.showProgress(this, "تغيير ألوان التطبيق", "جاري التجميع والتوقيع...", 40)
            lifecycleScope.launch {
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        val cfg = ('{"primary":"' + pHex + '","accent":"' + aHex + '","background":"' + bHex + '","developer":"أبي المقداد الخوخي"}').toByteArray()
                        val unsigned = File(cacheDir, "color_u_${System.currentTimeMillis()}.apk")
                        val outDir = File(filesDir, "projects").apply { mkdirs() }
                        val signed = File(outDir, "colored_${System.currentTimeMillis()}.apk")
                        ApkProcessor.rebuildApk(src, unsigned, emptyMap(), null, mapOf("assets/theme_colors.json" to cfg))
                        ApkSignerHelper.signApkWithDebugKey(this@ApkColorChangerActivity, unsigned, signed)
                        unsigned.delete()
                        signed
                    }
                }
                res.onSuccess { out ->
                    coloredSignedApk = out
                    binding.btnSaveColoredApk.isEnabled = true
                    binding.btnInstallColoredApk.isEnabled = true
                    binding.tvColorApkStatus.text = "تم تغيير الألوان وتوقيع APK بنجاح ✓:\n${out.absolutePath}"
                    BuildNotificationHelper.showCompleted(this@ApkColorChangerActivity, "اكتمل تغيير الألوان ✓", "اضغط لتثبيت ${out.name}", out)
                }.onFailure { err ->
                    binding.tvColorApkStatus.text = "خطأ: ${err.localizedMessage}"
                }
            }
        }

        binding.btnSaveColoredApk.attachBounceClick { coloredSignedApk?.let { saveApk.launch(it.name) } }
        binding.btnInstallColoredApk.attachBounceClick {
            coloredSignedApk?.let { apk ->
                val u = FileProvider.getUriForFile(this, "${packageName}.fileprovider", apk)
                startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(u, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
    }
}
