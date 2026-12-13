package com.smartapk.editor.ui

import android.net.Uri
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.core.ApkSignerHelper
import com.smartapk.editor.databinding.ActivitySignApkBinding
import java.io.File

class SignApkActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySignApkBinding

    private val pickApk = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) signSelected(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySignApkBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnPickApkToSign.setOnClickListener {
            pickApk.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
        }
    }

    private fun signSelected(uri: Uri) {
        val inFile = File(cacheDir, "tosign_${System.currentTimeMillis()}.apk")
        contentResolver.openInputStream(uri)?.use { i -> inFile.outputStream().use { o -> i.copyTo(o) } }
        val outDir = File(filesDir, "projects").apply { mkdirs() }
        val outFile = File(outDir, "signed_${System.currentTimeMillis()}.apk")

        val v1 = binding.rbV123.isChecked || binding.rbV1Only.isChecked
        val v2 = binding.rbV123.isChecked || binding.rbV23.isChecked
        val v3 = binding.rbV123.isChecked || binding.rbV23.isChecked
        val keyName = if (binding.rbKeyZiko.isChecked) "zikokey" else "smartkey"

        binding.tvSignResult.text = runCatching {
            ApkSignerHelper.signApkWithProfile(this, inFile, outFile, keyName, v1, v2, v3)
            "تم التوقيع بنجاح ✓\nالمفتاح: $keyName\nالمسار: ${outFile.absolutePath}"
        }.getOrElse { "فشل التوقيع: ${it.localizedMessage}" }
    }
}
