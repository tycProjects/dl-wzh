package com.smartapk.editor.ui

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.core.ApkProcessor
import com.smartapk.editor.core.ApkSignerHelper
import com.smartapk.editor.databinding.ActivityCreditsOverlayBinding
import java.io.File

class CreditsOverlayActivity : AppCompatActivity() {

    private lateinit var binding: ActivityCreditsOverlayBinding
    private var pendingSignedCreditsApk: File? = null

    private val pickApkToInject = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val src = File(cacheDir, "credits_src_${System.currentTimeMillis()}.apk")
            contentResolver.openInputStream(uri)?.use { i -> src.outputStream().use { o -> i.copyTo(o) } }
            val unsigned = File(cacheDir, "credits_unsigned_${System.currentTimeMillis()}.apk")
            val outDir = File(filesDir, "projects").apply { mkdirs() }
            val signed = File(outDir, "credits_apk_${System.currentTimeMillis()}.apk")

            val json = '{"developer":"أبي المقداد الخوخي","co_dev":"زيكو الأسطورة","text":"' + binding.etCreditsText.text + '"}'
            ApkProcessor.rebuildApk(src, unsigned, emptyMap(), null, mapOf("assets/developer_credits.json" to json.toByteArray()))
            ApkSignerHelper.signApkWithDebugKey(this, unsigned, signed)
            unsigned.delete()
            pendingSignedCreditsApk = signed
            saveToPhoneLauncher.launch(signed.name)
        }
    }

    private val saveToPhoneLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri: Uri? ->
        val f = pendingSignedCreditsApk
        if (uri != null && f != null) {
            contentResolver.openOutputStream(uri)?.use { out -> f.inputStream().use { it.copyTo(out) } }
            Toast.makeText(this, "تم حقن حقوق المطور وحفظ التطبيق في الهاتف ✓", Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityCreditsOverlayBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val prefs = getSharedPreferences("smart_apk_prefs", MODE_PRIVATE)
        binding.etCreditsText.setText(prefs.getString("credits_text", "حقوق المطور: أبي المقداد الخوخي | زيكو الأسطورة"))
        binding.sbCreditsAlpha.progress = prefs.getInt("credits_alpha", 75)
        binding.etCreditsMinutes.setText(prefs.getInt("credits_minutes", 1).toString())

        binding.btnSaveCredits.setOnClickListener {
            prefs.edit()
                .putString("credits_text", binding.etCreditsText.text.toString())
                .putInt("credits_alpha", binding.sbCreditsAlpha.progress)
                .putInt("credits_minutes", binding.etCreditsMinutes.text.toString().toIntOrNull() ?: 1)
                .apply()
            Toast.makeText(this, "تم حفظ إعدادات الحقوق ✓", Toast.LENGTH_SHORT).show()
        }

        binding.btnInjectIntoApk.setOnClickListener {
            pickApkToInject.launch(arrayOf("application/vnd.android.package-archive", "*/*"))
        }
    }
}
