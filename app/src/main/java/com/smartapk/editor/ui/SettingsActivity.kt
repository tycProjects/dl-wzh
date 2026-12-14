package com.smartapk.editor.ui
import android.graphics.Color; import android.os.Bundle; import android.widget.Toast; import androidx.appcompat.app.AppCompatActivity; import androidx.appcompat.app.AppCompatDelegate; import androidx.core.os.LocaleListCompat
import com.smartapk.editor.databinding.ActivitySettingsBinding
class SettingsActivity : AppCompatActivity() {
    private lateinit var binding: ActivitySettingsBinding
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState); binding = ActivitySettingsBinding.inflate(layoutInflater); setContentView(binding.root)
        val prefs = getSharedPreferences("smart_apk_prefs", MODE_PRIVATE)
        binding.btnToggleTheme.setOnClickListener { val d = !prefs.getBoolean("dark_mode", false); prefs.edit().putBoolean("dark_mode", d).apply(); AppCompatDelegate.setDefaultNightMode(if (d) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO) }
        binding.btnLangAr.setOnClickListener { prefs.edit().putString("app_lang", "ar").apply(); AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ar")) }
        binding.btnLangEn.setOnClickListener { prefs.edit().putString("app_lang", "en").apply(); AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en")) }
        binding.btnToggleSnow.setOnClickListener { val n = !prefs.getBoolean("snowfall_enabled", false); prefs.edit().putBoolean("snowfall_enabled", n).apply(); Toast.makeText(this, if (n) "تم تفعيل الثلج ❄" else "تم الإيقاف", Toast.LENGTH_SHORT).show() }
        binding.btnApplyAppColor.setOnClickListener { val h = binding.etAppColorHex.text.toString().trim(); runCatching { Color.parseColor(h); prefs.edit().putString("app_accent_color", h).apply(); Toast.makeText(this, "تم التطبيق ✓", Toast.LENGTH_SHORT).show() }.onFailure { Toast.makeText(this, "كود غير صالح", Toast.LENGTH_SHORT).show() } }
    }
}
