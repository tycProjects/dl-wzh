package com.smartapk.editor.ui
import android.content.Intent; import android.graphics.Bitmap; import android.graphics.BitmapFactory; import android.net.Uri; import android.os.Bundle; import android.text.Editable; import android.text.TextWatcher; import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts; import androidx.appcompat.app.AppCompatActivity; import androidx.core.content.FileProvider; import androidx.lifecycle.lifecycleScope; import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.core.ApkMetadata; import com.smartapk.editor.core.ApkProcessor; import com.smartapk.editor.core.ApkSignerHelper; import com.smartapk.editor.core.BuildNotificationHelper; import com.smartapk.editor.databinding.ActivityApkEditorBinding
import kotlinx.coroutines.Dispatchers; import kotlinx.coroutines.launch; import kotlinx.coroutines.withContext; import java.io.File

class ApkEditorActivity : AppCompatActivity() {
    private lateinit var binding: ActivityApkEditorBinding; private lateinit var sourceApk: File; private var metadata: ApkMetadata? = null; private var newIconBitmap: Bitmap? = null; private var builtSignedApk: File? = null
    private var allFileRows: List<RowItem> = emptyList(); private lateinit var filesAdapter: SimpleRowAdapter
    private val pickIconLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri != null) contentResolver.openInputStream(uri)?.use { newIconBitmap = BitmapFactory.decodeStream(it); binding.ivAppIcon.setImageBitmap(newIconBitmap) }
    }
    private val saveApkLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri: Uri? ->
        val fileToSave = builtSignedApk ?: sourceApk
        if (uri != null) { contentResolver.openOutputStream(uri)?.use { out -> fileToSave.inputStream().use { it.copyTo(out) } }; Toast.makeText(this, "تم الحفظ في الهاتف ✓", Toast.LENGTH_LONG).show() }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); binding = ActivityApkEditorBinding.inflate(layoutInflater); setContentView(binding.root)
        val path = intent.getStringExtra("apk_path"); if (path.isNullOrEmpty()) { finish(); return }; sourceApk = File(path)
        binding.rvApkFiles.layoutManager = LinearLayoutManager(this); filesAdapter = SimpleRowAdapter(emptyList()) { Toast.makeText(this, it.title, Toast.LENGTH_SHORT).show() }; binding.rvApkFiles.adapter = filesAdapter
        binding.etFilterFiles.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { val q = s?.toString()?.trim().orEmpty(); filesAdapter.update(if (q.isEmpty()) allFileRows else allFileRows.filter { it.title.contains(q, true) }) }
            override fun afterTextChanged(s: Editable?) {}
        })
        loadApkInfo()
        binding.btnChangeIcon.attachBounceClick { pickIconLauncher.launch("image/*") }
        binding.btnSaveToPhone.attachBounceClick { saveApkLauncher.launch("edited_${sourceApk.nameWithoutExtension}.apk") }
        binding.btnBuildAndSign.attachBounceClick { buildAndSign() }
        binding.btnInstallApk.attachBounceClick { builtSignedApk?.let { apk -> val u = FileProvider.getUriForFile(this, "${packageName}.fileprovider", apk); startActivity(Intent(Intent.ACTION_VIEW).apply { setDataAndType(u, "application/vnd.android.package-archive"); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK) }) } }
    }
    private fun loadApkInfo() {
        lifecycleScope.launch {
            val info = withContext(Dispatchers.IO) { ApkProcessor.inspectApk(this@ApkEditorActivity, sourceApk) }; metadata = info
            binding.etAppName.setText(info.appName); binding.etPackageName.setText(info.packageName); binding.etVersionName.setText(info.versionName); binding.etVersionCode.setText(info.versionCode.toString())
            allFileRows = info.entries.map { RowItem(it.path, "${it.sizeBytes} bytes") }; filesAdapter.update(allFileRows); binding.tvHeader.text = "ملفات التطبيق (${info.entries.size} ملف)"
        }
    }
    private fun buildAndSign() {
        val meta = metadata ?: return; val reps = mutableMapOf<String, String>()
        val n = binding.etAppName.text.toString().trim(); val p = binding.etPackageName.text.toString().trim(); val v = binding.etVersionName.text.toString().trim()
        if (n.isNotEmpty() && n != meta.appName) reps[meta.appName] = n; if (p.isNotEmpty() && p != meta.packageName) reps[meta.packageName] = p; if (v.isNotEmpty() && v != meta.versionName) reps[meta.versionName] = v
        binding.btnBuildAndSign.isEnabled = false
        BuildNotificationHelper.showProgress(this, "جاري تعديل وتجميع APK", "تحديث الموارد...", 25)
        lifecycleScope.launch {
            val res = withContext(Dispatchers.IO) { runCatching {
                val outDir = File(filesDir, "projects").apply { mkdirs() }; val u = File(cacheDir, "u_${System.currentTimeMillis()}.apk"); val s = File(outDir, "edited_${sourceApk.nameWithoutExtension}.apk")
                ApkProcessor.rebuildApk(sourceApk, u, reps, newIconBitmap)
                BuildNotificationHelper.showProgress(this@ApkEditorActivity, "جاري تعديل وتجميع APK", "توقيع الحزمة...", 75)
                ApkSignerHelper.signApkWithDebugKey(this@ApkEditorActivity, u, s); u.delete(); s
            } }
            binding.btnBuildAndSign.isEnabled = true
            res.onSuccess {
                builtSignedApk = it; binding.btnInstallApk.isEnabled = true
                BuildNotificationHelper.showCompleted(this@ApkEditorActivity, "جاهز للتثبيت ✓", "اضغط لتثبيت ${it.name}", it)
                Toast.makeText(this@ApkEditorActivity, "تم التجميع والتوقيع بنجاح ✓", Toast.LENGTH_LONG).show()
            }.onFailure {
                BuildNotificationHelper.showCompleted(this@ApkEditorActivity, "فشل التجميع", it.localizedMessage ?: "خطأ")
                Toast.makeText(this@ApkEditorActivity, "خطأ: ${it.localizedMessage}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
