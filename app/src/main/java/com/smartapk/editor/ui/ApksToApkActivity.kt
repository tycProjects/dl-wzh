package com.smartapk.editor.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import com.smartapk.editor.core.ApkSignerHelper
import com.smartapk.editor.core.BuildNotificationHelper
import com.smartapk.editor.databinding.ActivityApksToApkBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class ApksToApkActivity : AppCompatActivity() {

    private lateinit var binding: ActivityApksToApkBinding
    private var bundleUri: Uri? = null
    private var mergedSignedApk: File? = null

    private val pickBundle = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            bundleUri = uri
            binding.btnMergeAndSignApks.isEnabled = true
            binding.tvApksStatus.text = "تم اختيار الحزمة بنجاح ✓ اضغط تجميع وتوقيع."
        }
    }

    private val saveMerged = registerForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
        val f = mergedSignedApk
        if (uri != null && f != null) {
            contentResolver.openOutputStream(uri)?.use { o -> f.inputStream().use { it.copyTo(o) } }
            Toast.makeText(this, "تم حفظ ملف APK في الهاتف ✓", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityApksToApkBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnPickApksBundle.attachBounceClick { pickBundle.launch(arrayOf("*/*")) }
        binding.btnMergeAndSignApks.attachBounceClick { mergeAndSign() }
        binding.btnSaveMergedApk.attachBounceClick { mergedSignedApk?.let { saveMerged.launch(it.name) } }
        binding.btnInstallMergedApk.attachBounceClick {
            mergedSignedApk?.let { apk ->
                val u = FileProvider.getUriForFile(this, "${packageName}.fileprovider", apk)
                startActivity(Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(u, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
        }
    }

    private fun mergeAndSign() {
        val uri = bundleUri ?: return
        binding.btnMergeAndSignApks.isEnabled = false
        BuildNotificationHelper.showProgress(this, "تحويل APKS إلى APK", "جاري استخراج وتجميع الحزم...", 25)

        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    val tempDir = File(cacheDir, "apks_${System.currentTimeMillis()}").apply { mkdirs() }
                    val splitFiles = mutableListOf<File>()
                    contentResolver.openInputStream(uri)?.use { input ->
                        ZipInputStream(input).use { zis ->
                            var e = zis.nextEntry
                            while (e != null) {
                                if (!e.isDirectory && e.name.endsWith(".apk")) {
                                    val out = File(tempDir, File(e.name).name)
                                    out.outputStream().use { zis.copyTo(it) }
                                    splitFiles.add(out)
                                }
                                e = zis.nextEntry
                            }
                        }
                    }
                    if (splitFiles.isEmpty()) throw IllegalStateException("لم يتم العثور على ملفات APK داخل الحزمة")

                    val baseFirst = splitFiles.sortedByDescending { it.name.contains("base") }
                    val mergedUnsigned = File(cacheDir, "merged_u_${System.currentTimeMillis()}.apk")
                    val written = HashSet<String>()
                    ZipOutputStream(mergedUnsigned.outputStream()).use { zos ->
                        for (apk in baseFirst) {
                            ZipFile(apk).use { zf ->
                                val en = zf.entries()
                                while (en.hasMoreElements()) {
                                    val entry = en.nextElement()
                                    val name = entry.name
                                    if (name.startsWith("META-INF/") && (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA") || name == "META-INF/MANIFEST.MF")) continue
                                    if (!written.add(name)) continue
                                    val data = zf.getInputStream(entry).readBytes()
                                    val outEntry = ZipEntry(name)
                                    if (name == "resources.arsc" || name.endsWith(".so")) {
                                        outEntry.method = ZipEntry.STORED
                                        outEntry.size = data.size.toLong()
                                        outEntry.compressedSize = data.size.toLong()
                                        val crc = CRC32(); crc.update(data); outEntry.crc = crc.value
                                    } else {
                                        outEntry.method = ZipEntry.DEFLATED
                                    }
                                    zos.putNextEntry(outEntry); zos.write(data); zos.closeEntry()
                                }
                            }
                        }
                    }

                    BuildNotificationHelper.showProgress(this@ApksToApkActivity, "تحويل APKS إلى APK", "جاري توقيع APK...", 80)
                    val outDir = File(filesDir, "projects").apply { mkdirs() }
                    val finalSigned = File(outDir, "merged_${System.currentTimeMillis()}.apk")
                    ApkSignerHelper.signApkWithDebugKey(this@ApksToApkActivity, mergedUnsigned, finalSigned)
                    tempDir.deleteRecursively()
                    mergedUnsigned.delete()
                    finalSigned
                }
            }
            binding.btnMergeAndSignApks.isEnabled = true
            res.onSuccess { out ->
                mergedSignedApk = out
                binding.btnSaveMergedApk.isEnabled = true
                binding.btnInstallMergedApk.isEnabled = true
                binding.tvApksStatus.text = "تم فك التجميع وتوقيع ملف APK موحد بنجاح ✓:\n${out.absolutePath}"
                BuildNotificationHelper.showCompleted(this@ApksToApkActivity, "اكتمل تجميع APK ✓", "جاهز للتثبيت: ${out.name}", out)
            }.onFailure { err ->
                binding.tvApksStatus.text = "خطأ: ${err.localizedMessage}"
                BuildNotificationHelper.showCompleted(this@ApksToApkActivity, "فشل التجميع", err.localizedMessage ?: "خطأ")
            }
        }
    }
}
