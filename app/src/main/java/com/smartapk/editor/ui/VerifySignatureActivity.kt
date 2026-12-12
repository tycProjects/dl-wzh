package com.smartapk.editor.ui
import android.net.Uri; import android.os.Bundle; import android.view.View
import androidx.activity.result.contract.ActivityResultContracts; import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.core.ApkSignerHelper; import com.smartapk.editor.databinding.ActivityListGenericBinding; import java.io.File
class VerifySignatureActivity : AppCompatActivity() {
    private lateinit var b: ActivityListGenericBinding
    private val pick = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) { val t = File(cacheDir, "v_${System.currentTimeMillis()}.apk"); contentResolver.openInputStream(uri)?.use { i -> t.outputStream().use { o -> i.copyTo(o) } }; b.tvOutput.text = runCatching { ApkSignerHelper.verifyApk(t) }.getOrElse { "خطأ: ${it.localizedMessage}" } }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); b = ActivityListGenericBinding.inflate(layoutInflater); setContentView(b.root)
        b.tvTitle.text = "Verify Signature"; b.btnAction.visibility = View.VISIBLE; b.btnAction.text = "اختر APK للتحقق"; b.tvOutput.visibility = View.VISIBLE
        b.btnAction.setOnClickListener { pick.launch(arrayOf("application/vnd.android.package-archive", "*/*")) }
    }
}
