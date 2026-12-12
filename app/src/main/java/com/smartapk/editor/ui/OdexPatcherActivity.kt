package com.smartapk.editor.ui
import android.net.Uri; import android.os.Bundle; import android.view.View
import androidx.activity.result.contract.ActivityResultContracts; import androidx.appcompat.app.AppCompatActivity; import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.databinding.ActivityListGenericBinding; import java.util.zip.ZipInputStream
class OdexPatcherActivity : AppCompatActivity() {
    private lateinit var b: ActivityListGenericBinding
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val items = mutableListOf<RowItem>()
            contentResolver.openInputStream(uri)?.use { ZipInputStream(it).use { zis -> var e = zis.nextEntry; while (e != null) { if (e.name.endsWith(".dex") || e.name.endsWith(".odex") || e.name.endsWith(".vdex")) items.add(RowItem(e.name, "${e.size} bytes")); e = zis.nextEntry } } }
            b.recyclerView.adapter = SimpleRowAdapter(items) {}
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); b = ActivityListGenericBinding.inflate(layoutInflater); setContentView(b.root)
        b.tvTitle.text = "أوديكيس باتشر"; b.btnAction.visibility = View.VISIBLE; b.btnAction.text = "فحص ملفات DEX / ODEX"; b.recyclerView.layoutManager = LinearLayoutManager(this)
        b.btnAction.setOnClickListener { pick.launch(arrayOf("*/*")) }
    }
}
