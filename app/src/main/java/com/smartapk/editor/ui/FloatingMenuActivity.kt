package com.smartapk.editor.ui
import android.content.Intent; import android.net.Uri; import android.os.Bundle; import android.provider.Settings; import android.view.View; import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.databinding.ActivityListGenericBinding; import com.smartapk.editor.service.FloatingMenuService
class FloatingMenuActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); val b = ActivityListGenericBinding.inflate(layoutInflater); setContentView(b.root)
        b.tvTitle.text = "عرض القائمة المتحركة"; b.btnAction.visibility = View.VISIBLE; b.btnAction.text = "تشغيل القائمة العائمة"; b.tvOutput.visibility = View.VISIBLE
        b.btnAction.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            else { startService(Intent(this, FloatingMenuService::class.java)); b.tvOutput.text = "تم التشغيل ✓" }
        }
    }
}
