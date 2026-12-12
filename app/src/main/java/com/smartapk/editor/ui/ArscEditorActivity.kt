package com.smartapk.editor.ui
import android.net.Uri; import android.os.Bundle; import android.view.View; import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts; import androidx.appcompat.app.AppCompatActivity; import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.databinding.ActivityListGenericBinding; import java.util.zip.ZipInputStream
class ArscEditorActivity : AppCompatActivity() {
    private lateinit var b: ActivityListGenericBinding
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            var bytes: ByteArray? = null
            contentResolver.openInputStream(uri)?.use { ZipInputStream(it).use { zis -> var e = zis.nextEntry; while (e != null) { if (e.name == "resources.arsc") { bytes = zis.readBytes(); break }; e = zis.nextEntry } } }
            if (bytes == null) Toast.makeText(this, "لم يتم العثور على resources.arsc", Toast.LENGTH_SHORT).show()
            else b.recyclerView.adapter = SimpleRowAdapter(Regex("[\\x20-\\x7E]{4,}").findAll(String(bytes!!, Charsets.ISO_8859_1)).take(200).map { RowItem(it.value, "ARSC") }.toList()) {}
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); b = ActivityListGenericBinding.inflate(layoutInflater); setContentView(b.root)
        b.tvTitle.text = "محرر أرسك"; b.btnAction.visibility = View.VISIBLE; b.btnAction.text = "فتح resources.arsc"; b.recyclerView.layoutManager = LinearLayoutManager(this)
        b.btnAction.setOnClickListener { pick.launch(arrayOf("*/*")) }
    }
}
