package com.smartapk.editor.ui

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.databinding.ActivityListGenericBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class FullScreenInstalledAppsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityListGenericBinding
    private var allItems: List<RowItem> = emptyList()
    private lateinit var adapter: SimpleRowAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).hide(WindowInsetsCompat.Type.systemBars())

        binding = ActivityListGenericBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvTitle.text = "تطبيقات الهاتف المثبتة (ملء الشاشة)"
        binding.etSearch.visibility = View.VISIBLE
        binding.recyclerView.layoutManager = LinearLayoutManager(this)

        adapter = SimpleRowAdapter(emptyList()) { item ->
            val appInfo = item.tag as? ApplicationInfo ?: return@SimpleRowAdapter
            val src = File(appInfo.sourceDir)
            val dest = File(File(filesDir, "projects").apply { mkdirs() }, "${appInfo.packageName}.apk")
            src.copyTo(dest, overwrite = true)
            startActivity(Intent(this, ApkEditorActivity::class.java).putExtra("apk_path", dest.absolutePath))
        }
        binding.recyclerView.adapter = adapter

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val q = s?.toString()?.trim().orEmpty()
                adapter.update(if (q.isEmpty()) allItems else allItems.filter { it.title.contains(q, true) || it.subtitle.contains(q, true) })
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val pm = packageManager
                pm.getInstalledApplications(0)
                    .sortedBy { pm.getApplicationLabel(it).toString() }
                    .map { app ->
                        RowItem(
                            title = pm.getApplicationLabel(app).toString(),
                            subtitle = app.packageName,
                            icon = pm.getApplicationIcon(app),
                            tag = app
                        )
                    }
            }
            allItems = loaded
            binding.tvTitle.text = "تطبيقات الهاتف (${loaded.size})"
            adapter.update(loaded)
        }
    }
}
