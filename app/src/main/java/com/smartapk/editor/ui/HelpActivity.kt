package com.smartapk.editor.ui
import android.os.Bundle; import android.view.View; import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.databinding.ActivityListGenericBinding
class HelpActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); val b = ActivityListGenericBinding.inflate(layoutInflater); setContentView(b.root)
        b.tvTitle.text = "يساعد / دليل الاستخدام"; b.tvOutput.visibility = View.VISIBLE
        b.tvOutput.text = "محرر APK الذكي v4.0\nجميع الحقوق محفوظة للمطور: أبي المقداد الخوخي.\nللمساعدة وحل الأخطاء استخدم قسم دردشة الذكاء الاصطناعي داخل التطبيق."
    }
}
