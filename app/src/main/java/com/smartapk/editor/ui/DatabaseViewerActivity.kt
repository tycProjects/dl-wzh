package com.smartapk.editor.ui
import android.database.sqlite.SQLiteDatabase; import android.net.Uri; import android.os.Bundle; import android.view.View
import androidx.activity.result.contract.ActivityResultContracts; import androidx.appcompat.app.AppCompatActivity; import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.databinding.ActivityListGenericBinding; import java.io.File
class DatabaseViewerActivity : AppCompatActivity() {
    private lateinit var b: ActivityListGenericBinding
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val f = File(cacheDir, "db_${System.currentTimeMillis()}.db"); contentResolver.openInputStream(uri)?.use { i -> f.outputStream().use { o -> i.copyTo(o) } }
            val tables = mutableListOf<RowItem>(); SQLiteDatabase.openDatabase(f.absolutePath, null, SQLiteDatabase.OPEN_READONLY).use { db -> db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c -> while (c.moveToNext()) tables.add(RowItem(c.getString(0), "SQLite Table")) } }
            b.recyclerView.adapter = SimpleRowAdapter(tables) {}
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); b = ActivityListGenericBinding.inflate(layoutInflater); setContentView(b.root)
        b.tvTitle.text = "قاعدة البيانات"; b.btnAction.visibility = View.VISIBLE; b.btnAction.text = "فتح ملف .db"; b.recyclerView.layoutManager = LinearLayoutManager(this)
        b.btnAction.setOnClickListener { pick.launch(arrayOf("*/*")) }
    }
}
