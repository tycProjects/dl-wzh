package com.smartapk.editor.ui
import android.app.usage.UsageStatsManager; import android.content.Context; import android.content.Intent; import android.os.Bundle; import android.provider.Settings; import android.view.View; import androidx.appcompat.app.AppCompatActivity
import com.smartapk.editor.databinding.ActivityListGenericBinding
class CurrentActivityToolActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); val b = ActivityListGenericBinding.inflate(layoutInflater); setContentView(b.root)
        b.tvTitle.text = "إظهار النشاط الحالي"; b.btnAction.visibility = View.VISIBLE; b.btnAction.text = "صلاحية Usage Access"; b.tvOutput.visibility = View.VISIBLE
        b.btnAction.setOnClickListener { startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
        val usm = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager; val now = System.currentTimeMillis()
        val recent = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, now - 60_000, now)?.maxByOrNull { it.lastTimeUsed }
        b.tvOutput.text = if (recent != null) "التطبيق النشط: ${recent.packageName}" else "يرجى تفعيل صلاحية Usage Access."
    }
}
