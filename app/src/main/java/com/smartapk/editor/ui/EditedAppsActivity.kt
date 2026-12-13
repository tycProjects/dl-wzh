package com.smartapk.editor.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.databinding.ActivityListGenericBinding
import java.io.File

class EditedAppsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityListGenericBinding
    private var fileToExport: File? = null

    private val exportLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")
    ) { uri: Uri? ->
        val src = fileToExport
        if (uri != null && src != null) {
            contentResolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out) } }
            Toast.makeText(this, "تم حفظ التطبيق في الهاتف ✓", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListGenericBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.tvTitle.text = "التطبيقات المحررة المحفوظة"
        binding.recyclerView.layoutManager = LinearLayoutManager(this)
        loadList()
    }

    private fun loadApkIconAndLabel(apkFile: File): Pair<String, Drawable?> {
        return runCatching {
            val pm = packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, 0)
            }
            info?.applicationInfo?.apply {
                sourceDir = apkFile.absolutePath
                publicSourceDir = apkFile.absolutePath
            }
            val label = info?.applicationInfo?.loadLabel(pm)?.toString() ?: apkFile.name
            val icon = info?.applicationInfo?.loadIcon(pm)
            Pair(label, icon)
        }.getOrDefault(Pair(apkFile.name, null))
    }

    private fun loadList() {
        val dirs = listOf(File(filesDir, "projects"), File(filesDir, "edited_apks"))
        val files = dirs.flatMap { d ->
            d.apply { mkdirs() }.listFiles()?.filter { it.extension.equals("apk", true) } ?: emptyList()
        }.sortedByDescending { it.lastModified() }

        if (files.isEmpty()) {
            binding.tvOutput.visibility = View.VISIBLE
            binding.tvOutput.text = "لا توجد تطبيقات محررة محفوظة بعد."
            return
        }
        val rows = files.map { file ->
            val (label, icon) = loadApkIconAndLabel(file)
            RowItem(label, "${file.name} • ${file.length() / 1024} KB", icon, file)
        }
        binding.recyclerView.adapter = SimpleRowAdapter(rows) { item ->
            val file = item.tag as File
            AlertDialog.Builder(this)
                .setTitle(item.title)
                .setItems(arrayOf("تثبيت التطبيق", "حفظ في مجلد بالهاتف", "فتح في المحرر", "حذف")) { _, idx ->
                    when (idx) {
                        0 -> {
                            val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
                            startActivity(Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "application/vnd.android.package-archive")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                            })
                        }
                        1 -> { fileToExport = file; exportLauncher.launch(file.name) }
                        2 -> startActivity(Intent(this, ApkEditorActivity::class.java).putExtra("apk_path", file.absolutePath))
                        3 -> { file.delete(); loadList() }
                    }
                }
                .show()
        }
    }
}
