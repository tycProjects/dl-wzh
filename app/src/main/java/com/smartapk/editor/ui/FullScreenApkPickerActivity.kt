package com.smartapk.editor.ui

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.databinding.ActivityListGenericBinding
import java.io.File

class FullScreenApkPickerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityListGenericBinding

    private val pickSaf = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val dest = File(File(filesDir, "projects").apply { mkdirs() }, "selected_${System.currentTimeMillis()}.apk")
            contentResolver.openInputStream(uri)?.use { i -> dest.outputStream().use { o -> i.copyTo(o) } }
            startActivity(Intent(this, ApkEditorActivity::class.java).putExtra("apk_path", dest.absolutePath))
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())

        binding = ActivityListGenericBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvTitle.text = "اختيار ملف APK (ملء الشاشة)"
        binding.btnAction.visibility = View.VISIBLE
        binding.btnAction.text = "تصفح ملفات الهاتف (SAF)"
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        binding.btnAction.attachBounceClick { pickSaf.launch(arrayOf("application/vnd.android.package-archive", "*/*")) }

        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val apks = downloads?.listFiles()?.filter { it.extension.equals("apk", true) } ?: emptyList()
        val rows = apks.map { RowItem(it.name, "${it.length() / 1024} KB", tag = it) }
        binding.recyclerView.adapter = SimpleRowAdapter(rows) { item ->
            val f = item.tag as File
            startActivity(Intent(this, ApkEditorActivity::class.java).putExtra("apk_path", f.absolutePath))
            finish()
        }
    }
}
