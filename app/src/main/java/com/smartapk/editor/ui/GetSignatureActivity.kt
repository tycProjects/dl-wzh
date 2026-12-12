package com.smartapk.editor.ui
import android.content.pm.PackageManager; import android.os.Build; import android.os.Bundle; import android.view.View
import androidx.appcompat.app.AppCompatActivity; import androidx.recyclerview.widget.LinearLayoutManager
import com.smartapk.editor.core.ApkSignerHelper; import com.smartapk.editor.databinding.ActivityListGenericBinding
class GetSignatureActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); val b = ActivityListGenericBinding.inflate(layoutInflater); setContentView(b.root)
        b.tvTitle.text = "احصل على التوقيع"; b.tvOutput.visibility = View.VISIBLE; b.recyclerView.layoutManager = LinearLayoutManager(this)
        val pm = packageManager; val rows = pm.getInstalledApplications(0).take(60).map { RowItem(pm.getApplicationLabel(it).toString(), it.packageName, pm.getApplicationIcon(it), it.packageName) }
        b.recyclerView.adapter = SimpleRowAdapter(rows) { item ->
            val pkg = item.tag as String
            b.tvOutput.text = runCatching {
                val sigs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pm.getPackageInfo(pkg, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo?.apkContentsSigners else @Suppress("DEPRECATION") pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures
                val bytes = sigs?.firstOrNull()?.toByteArray() ?: return@runCatching "لا يوجد توقيع"
                "الحزمة: $pkg\nSHA-256: ${ApkSignerHelper.fingerprint(bytes, "SHA-256")}"
            }.getOrElse { "تعذر القراءة" }
        }
    }
}
