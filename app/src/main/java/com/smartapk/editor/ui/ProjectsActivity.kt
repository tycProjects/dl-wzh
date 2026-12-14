package com.smartapk.editor.ui
import android.content.Intent; import android.os.Bundle; import android.view.View; import androidx.appcompat.app.AppCompatActivity; import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.databinding.ActivityListGenericBinding; import java.io.File
class ProjectsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); val b = ActivityListGenericBinding.inflate(layoutInflater); setContentView(b.root)
        b.tvTitle.text = "المشاريع"; b.recyclerView.layoutManager = LinearLayoutManager(this)
        val files = File(filesDir, "projects").apply { mkdirs() }.listFiles()?.filter { it.extension.equals("apk", true) } ?: emptyList()
        if (files.isEmpty()) { b.tvOutput.visibility = View.VISIBLE; b.tvOutput.text = "لا توجد مشاريع محفوظة." }
        else b.recyclerView.adapter = SimpleRowAdapter(files.map { RowItem(it.name, "${it.length() / 1024} KB", tag = it) }) { startActivity(Intent(this, ApkEditorActivity::class.java).putExtra("apk_path", (it.tag as File).absolutePath)) }
    }
}
