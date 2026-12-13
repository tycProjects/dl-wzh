package com.smartapk.editor.ui
import android.net.Uri; import android.os.Bundle; import android.view.View; import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts; import androidx.appcompat.app.AppCompatActivity; import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.databinding.ActivityListGenericBinding; import java.io.File; import java.util.zip.ZipInputStream
class SplitExtractorActivity : AppCompatActivity() {
    private lateinit var b: ActivityListGenericBinding
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val outDir = File(filesDir, "extracted_${System.currentTimeMillis()}").apply { mkdirs() }; val list = mutableListOf<RowItem>()
            contentResolver.openInputStream(uri)?.use { ZipInputStream(it).use { zis -> var e = zis.nextEntry; while (e != null) { if (!e.isDirectory) { val f = File(outDir, File(e.name).name); f.outputStream().use { zis.copyTo(it) }; list.add(RowItem(f.name, "${f.length() / 1024} KB")) }; e = zis.nextEntry } } }
            b.recyclerView.adapter = SimpleRowAdapter(list) {}; Toast.makeText(this, "تم استخراج ${list.size} ملفاً", Toast.LENGTH_SHORT).show()
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); b = ActivityListGenericBinding.inflate(layoutInflater); setContentView(b.root)
        b.tvTitle.text = "Split Extractor"; b.btnAction.visibility = View.VISIBLE; b.btnAction.text = "اختر APKS / XAPK"; b.recyclerView.layoutManager = LinearLayoutManager(this)
        b.btnAction.setOnClickListener { pick.launch(arrayOf("*/*")) }
    }
}
