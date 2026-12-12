package com.smartapk.editor.ui
import android.content.Intent; import android.content.pm.ApplicationInfo; import android.net.Uri; import android.os.Bundle; import android.text.Editable; import android.text.TextWatcher; import android.view.View; import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts; import androidx.appcompat.app.AlertDialog; import androidx.appcompat.app.AppCompatActivity; import androidx.lifecycle.lifecycleScope; import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.databinding.ActivityListGenericBinding; import kotlinx.coroutines.Dispatchers; import kotlinx.coroutines.launch; import kotlinx.coroutines.withContext; import java.io.File

class InstalledAppsActivity : AppCompatActivity() {
    private lateinit var binding: ActivityListGenericBinding; private var allItems: List<RowItem> = emptyList(); private lateinit var adapter: SimpleRowAdapter; private var pendingExportSource: File? = null
    private val saveAppLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri: Uri? ->
        val src = pendingExportSource; if (uri != null && src != null) { contentResolver.openOutputStream(uri)?.use { out -> src.inputStream().use { it.copyTo(out) } }; Toast.makeText(this, "تم الحفظ ✓", Toast.LENGTH_LONG).show() }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); binding = ActivityListGenericBinding.inflate(layoutInflater); setContentView(binding.root)
        binding.tvTitle.text = "تطبيقات الهاتف المثبتة"; binding.etSearch.visibility = View.VISIBLE; binding.recyclerView.layoutManager = LinearLayoutManager(this)
        adapter = SimpleRowAdapter(emptyList()) { item ->
            val appInfo = item.tag as? ApplicationInfo ?: return@SimpleRowAdapter; val src = File(appInfo.sourceDir)
            AlertDialog.Builder(this).setTitle(item.title).setItems(arrayOf("تحرير التطبيق", "حفظ APK في الهاتف")) { _, w ->
                if (w == 0) { val dest = File(File(filesDir, "projects").apply { mkdirs() }, "${appInfo.packageName}.apk"); src.copyTo(dest, overwrite = true); startActivity(Intent(this, ApkEditorActivity::class.java).putExtra("apk_path", dest.absolutePath)) }
                else { pendingExportSource = src; saveAppLauncher.launch("${appInfo.packageName}.apk") }
            }.show()
        }
        binding.recyclerView.adapter = adapter
        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { val q = s?.toString()?.trim().orEmpty(); adapter.update(if (q.isEmpty()) allItems else allItems.filter { it.title.contains(q, true) || it.subtitle.contains(q, true) }) }
            override fun afterTextChanged(s: Editable?) {}
        })
        lifecycleScope.launch {
            val loaded = withContext(Dispatchers.IO) { val pm = packageManager; pm.getInstalledApplications(0).sortedBy { pm.getApplicationLabel(it).toString() }.map { RowItem(pm.getApplicationLabel(it).toString(), it.packageName, pm.getApplicationIcon(it), it) } }
            allItems = loaded; binding.tvTitle.text = "تطبيقات الهاتف (${loaded.size})"; adapter.update(loaded)
        }
    }
}
