package com.smartapk.editor.ui
import android.net.Uri; import android.os.Bundle; import android.view.View
import androidx.activity.result.contract.ActivityResultContracts; import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.databinding.ActivityListGenericBinding; import java.io.File; import java.util.zip.ZipInputStream
class ApkConverterActivity : AppCompatActivity() {
    private lateinit var b: ActivityListGenericBinding
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val outDir = File(filesDir, "projects").apply { mkdirs() }; var base: File? = null
            contentResolver.openInputStream(uri)?.use { ZipInputStream(it).use { zis -> var e = zis.nextEntry; while (e != null) { if (e.name.endsWith(".apk")) { val o = File(outDir, "converted_${File(e.name).name}"); o.outputStream().use { zis.copyTo(it) }; if (e.name.contains("base") || base == null) base = o }; e = zis.nextEntry } } }
            b.tvOutput.text = if (base != null) "تم التحويل ✓:\n${base!!.absolutePath}" else "لم يتم العثور على APK."
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); b = ActivityListGenericBinding.inflate(layoutInflater); setContentView(b.root)
        b.tvTitle.text = "محول APK"; b.btnAction.visibility = View.VISIBLE; b.btnAction.text = "تحويل APKS/XAPK إلى APK"; b.tvOutput.visibility = View.VISIBLE
        b.btnAction.setOnClickListener { pick.launch(arrayOf("*/*")) }
    }
}
