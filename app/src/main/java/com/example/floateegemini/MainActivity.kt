package com.example.floateegemini

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var projectionManager: MediaProjectionManager
    private lateinit var tvOverlayStatus: TextView
    private lateinit var tvBatteryStatus: TextView
    private var currentThemeIndex = 2

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        mintaIzinCaptureDanLuncurkan()
    }

    private val screenCaptureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val serviceIntent = Intent(this, FloatingService::class.java).apply {
                action = FloatingService.ACTION_START_PROJECTION
                putExtra("RESULT_CODE", result.resultCode)
                putExtra("DATA", result.data)
            }
            jalankanServiceAman(serviceIntent)
            moveTaskToBack(true)
        } else {
            Toast.makeText(
                this,
                "Bubble aktif! (Scan layar akan meminta izin saat tombol Scan ditekan)",
                Toast.LENGTH_SHORT
            ).show()
            moveTaskToBack(true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager

        val cloudView = findViewById<CloudSkyView>(R.id.mainCloudView)
        val btnGantiTemaAwan = findViewById<Button>(R.id.btnGantiTemaAwan)
        val btnLuncurkan = findViewById<Button>(R.id.btnLuncurkan)
        tvOverlayStatus = findViewById(R.id.tvOverlayStatus)
        tvBatteryStatus = findViewById(R.id.tvBatteryStatus)

        cloudView.skyTheme = 2
        val mainRootBg = findViewById<android.widget.FrameLayout>(R.id.mainRootBg)
        btnGantiTemaAwan.setOnClickListener {
            currentThemeIndex = (currentThemeIndex + 1) % 3
            cloudView.skyTheme = currentThemeIndex
            when (currentThemeIndex) {
                1 -> {
                    btnGantiTemaAwan.text = "Ganti Tema Tampilan: Senja"
                    mainRootBg.setBackgroundColor(android.graphics.Color.parseColor("#1E1B4B"))
                }
                2 -> {
                    btnGantiTemaAwan.text = "Ganti Tema Tampilan: Malam"
                    mainRootBg.setBackgroundResource(R.drawable.bg_pro_dark_sky)
                }
                else -> {
                    btnGantiTemaAwan.text = "Ganti Tema Tampilan: Cerah"
                    mainRootBg.setBackgroundResource(R.drawable.bg_sky_gradient)
                }
            }
        }

        btnLuncurkan.setOnClickListener {
            cekIzinDanLuncurkan()
        }
    }

    override fun onResume() {
        super.onResume()
        perbaruiStatusIzin()
    }

    private fun perbaruiStatusIzin() {
        val overlayOk = Settings.canDrawOverlays(this)
        tvOverlayStatus.text = if (overlayOk) {
            "Izin Mengambang: Aktif & Siap"
        } else {
            "Izin Mengambang: Belum Aktif (Ketuk Luncurkan)"
        }

        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        val batteryOk = pm.isIgnoringBatteryOptimizations(packageName)
        tvBatteryStatus.text = if (batteryOk) {
            "Anti-Force Close: Aktif & Stabil"
        } else {
            "Optimasi Baterai: Disarankan Tanpa Batasan"
        }
    }

    @SuppressLint("BatteryLife")
    private fun cekIzinDanLuncurkan() {
        if (!Settings.canDrawOverlays(this)) {
            try {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
                Toast.makeText(
                    this,
                    "Aktifkan 'Tampil di atas aplikasi lain' untuk Floatee AI, lalu tekan Luncurkan lagi",
                    Toast.LENGTH_LONG
                ).show()
            } catch (e: Exception) {
                Toast.makeText(this, "Buka Pengaturan -> Aplikasi -> Floatee AI -> Muncul di atas", Toast.LENGTH_LONG).show()
            }
            return
        }

        try {
            val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
            if (!pm.isIgnoringBatteryOptimizations(packageName)) {
                val batteryIntent = Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")
                )
                startActivity(batteryIntent)
            }
        } catch (_: Exception) {}

        val showBubbleIntent = Intent(this, FloatingService::class.java).apply {
            action = FloatingService.ACTION_SHOW_BUBBLE
        }
        jalankanServiceAman(showBubbleIntent)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            mintaIzinCaptureDanLuncurkan()
        }
    }

    private fun mintaIzinCaptureDanLuncurkan() {
        try {
            screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
        } catch (e: Exception) {
            Toast.makeText(this, "Floatee Bubble aktif!", Toast.LENGTH_SHORT).show()
            moveTaskToBack(true)
        }
    }

    private fun jalankanServiceAman(intent: Intent) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
        } catch (e: Exception) {
            try {
                startService(intent)
            } catch (ex: Exception) {
                Toast.makeText(this, "Gagal memulai overlay: ${ex.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}
