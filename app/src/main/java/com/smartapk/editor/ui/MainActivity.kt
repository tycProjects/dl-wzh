package com.smartapk.editor.ui

import android.Manifest
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.PopupMenu
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.view.GravityCompat
import androidx.lifecycle.lifecycleScope
import com.smartapk.editor.databinding.ActivityMainBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 202)
        }

        setupTopBar()
        setupDrawer()
        setupButtons()
        showLaunchCreditsIfEnabled()
        loadDevAvatar()
    }

    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("smart_apk_prefs", MODE_PRIVATE)
        binding.snowfallView.visibility = if (prefs.getBoolean("snowfall_enabled", false)) View.VISIBLE else View.GONE
        val customColor = prefs.getString("app_accent_color", null)
        if (!customColor.isNullOrEmpty()) {
            runCatching {
                val c = Color.parseColor(customColor)
                binding.fabDeveloper.setBackgroundColor(c)
                binding.tvAppTitle.setTextColor(c)
            }
        }
    }

    private fun showLaunchCreditsIfEnabled() {
        val prefs = getSharedPreferences("smart_apk_prefs", MODE_PRIVATE)
        binding.tvLaunchCredits.text = prefs.getString("credits_text", "جميع الحقوق محفوظة للمطور: أبي المقداد الخوخي")
        binding.tvLaunchCredits.alpha = (prefs.getInt("credits_alpha", 75) / 100f).coerceIn(0.2f, 1.0f)
        binding.tvLaunchCredits.visibility = View.VISIBLE
        val mins = prefs.getInt("credits_minutes", 1).coerceAtLeast(1)
        Handler(Looper.getMainLooper()).postDelayed({ binding.tvLaunchCredits.visibility = View.GONE }, mins * 60_000L)
    }

    private fun loadDevAvatar() {
        lifecycleScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching { URL("https://i.ibb.co/q3z26DWm/image.png").openStream().use { BitmapFactory.decodeStream(it) } }.getOrNull()
            }
            if (bmp != null) binding.ivDrawerDev.setImageBitmap(bmp)
        }
    }

    private fun setupTopBar() {
        binding.btnOpenDrawer.attachBounceClick { binding.drawerLayout.openDrawer(GravityCompat.START) }
        binding.btnThemeToggle.attachBounceClick {
            val prefs = getSharedPreferences("smart_apk_prefs", MODE_PRIVATE)
            val isDark = !prefs.getBoolean("dark_mode", false)
            prefs.edit().putBoolean("dark_mode", isDark).apply()
            AppCompatDelegate.setDefaultNightMode(if (isDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO)
        }
        binding.btnMoreMenu.attachBounceClick {
            val popup = PopupMenu(this, binding.btnMoreMenu)
            popup.menu.add("دردشة الذكاء الاصطناعي").setOnMenuItemClickListener { startActivity(Intent(this, AiChatActivity::class.java)); true }
            popup.menu.add("قسم المطور").setOnMenuItemClickListener { startActivity(Intent(this, DeveloperSectionActivity::class.java)); true }
            popup.menu.add("الإعدادات").setOnMenuItemClickListener { startActivity(Intent(this, SettingsActivity::class.java)); true }
            popup.menu.add("خروج").setOnMenuItemClickListener { finishAffinity(); true }
            popup.show()
        }
    }

    private fun setupDrawer() {
        binding.btnDrawerWa.attachBounceClick { openUrl("https://wa.me/967771620853") }
        binding.btnDrawerWaChannel.attachBounceClick { openUrl("https://whatsapp.com/channel/0029VbDPwPz3GJP3uEUAOf17") }
        binding.btnDrawerTg1.attachBounceClick { openUrl("https://t.me/W_78_22") }
        binding.btnDrawerTg2.attachBounceClick { openUrl("https://t.me/W_78_23") }
        binding.btnDrawerTg3.attachBounceClick { openUrl("https://t.me/ZCQ2_g") }
        binding.btnDrawerTg4.attachBounceClick { openUrl("https://t.me/ABO_SB") }
        binding.btnDrawerFullPage.attachBounceClick { binding.drawerLayout.closeDrawer(GravityCompat.START); startActivity(Intent(this, DeveloperSectionActivity::class.java)) }
        binding.fabDeveloper.attachBounceClick { startActivity(Intent(this, DeveloperSectionActivity::class.java)) }
    }

    private fun openUrl(url: String) = startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))

    private fun setupButtons() {
        binding.btnSelectApkFile.attachBounceClick { startActivity(Intent(this, FullScreenApkPickerActivity::class.java)) }
        binding.btnSelectApkApp.attachBounceClick { startActivity(Intent(this, FullScreenInstalledAppsActivity::class.java)) }
        binding.btnProjects.attachBounceClick { startActivity(Intent(this, ProjectsActivity::class.java)) }
        binding.btnEditedApps.attachBounceClick { startActivity(Intent(this, EditedAppsActivity::class.java)) }
        binding.btnSplitExtractor.attachBounceClick { startActivity(Intent(this, SplitExtractorActivity::class.java)) }
        binding.btnApkConverter.attachBounceClick { startActivity(Intent(this, ApkConverterActivity::class.java)) }
        binding.btnApkStringSearch.attachBounceClick { startActivity(Intent(this, ApkStringSearchActivity::class.java)) }
        binding.btnApkInspector.attachBounceClick { startActivity(Intent(this, ApkInspectorActivity::class.java)) }
        binding.btnFilePreview.attachBounceClick { startActivity(Intent(this, FilePreviewActivity::class.java)) }
        binding.btnApksToApk.attachBounceClick { startActivity(Intent(this, ApksToApkActivity::class.java)) }
        binding.btnApkColorChanger.attachBounceClick { startActivity(Intent(this, ApkColorChangerActivity::class.java)) }
        binding.btnHtmlToApk.attachBounceClick { startActivity(Intent(this, HtmlToApkActivity::class.java)) }
        binding.btnJsZipToApk.attachBounceClick { startActivity(Intent(this, JsZipToApkActivity::class.java)) }
        binding.btnSignApk.attachBounceClick { startActivity(Intent(this, SignApkActivity::class.java)) }
        binding.btnVerifySignature.attachBounceClick { startActivity(Intent(this, VerifySignatureActivity::class.java)) }
        binding.btnOdexPatcher.attachBounceClick { startActivity(Intent(this, OdexPatcherActivity::class.java)) }
        binding.btnArscEditor.attachBounceClick { startActivity(Intent(this, ArscEditorActivity::class.java)) }
        binding.btnColorConverter.attachBounceClick { startActivity(Intent(this, ColorConverterActivity::class.java)) }
        binding.btnTextConverter.attachBounceClick { startActivity(Intent(this, TextConverterActivity::class.java)) }
        binding.btnShowCurrentActivity.attachBounceClick { startActivity(Intent(this, CurrentActivityToolActivity::class.java)) }
        binding.btnFloatingMenu.attachBounceClick { startActivity(Intent(this, FloatingMenuActivity::class.java)) }
        binding.btnDatabase.attachBounceClick { startActivity(Intent(this, DatabaseViewerActivity::class.java)) }
        binding.btnGetSignature.attachBounceClick { startActivity(Intent(this, GetSignatureActivity::class.java)) }
        binding.btnDialogBuilder.attachBounceClick { startActivity(Intent(this, DialogBuilderActivity::class.java)) }
        binding.btnEncryptionTool.attachBounceClick { startActivity(Intent(this, EncryptionToolActivity::class.java)) }
        binding.btnCreditsInjector.attachBounceClick { startActivity(Intent(this, CreditsOverlayActivity::class.java)) }
        binding.btnTelegramBot.attachBounceClick { startActivity(Intent(this, TelegramBotActivity::class.java)) }
        binding.btnStoragePermissions.attachBounceClick { startActivity(Intent(this, StoragePermissionsActivity::class.java)) }
        binding.btnAiChat.attachBounceClick { startActivity(Intent(this, AiChatActivity::class.java)) }
        binding.btnDeveloperSection.attachBounceClick { startActivity(Intent(this, DeveloperSectionActivity::class.java)) }
        binding.btnSettings.attachBounceClick { startActivity(Intent(this, SettingsActivity::class.java)) }
        binding.btnHelp.attachBounceClick { startActivity(Intent(this, HelpActivity::class.java)) }
        binding.btnExit.attachBounceClick { finishAffinity() }
    }
}
