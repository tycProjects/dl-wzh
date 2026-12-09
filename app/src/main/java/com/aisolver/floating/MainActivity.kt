package com.aisolver.floating

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var tvChecklist: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = getSharedPreferences("ai_solver_prefs", Context.MODE_PRIVATE)
        val etApiKey = findViewById<EditText>(R.id.etMainApiKey)
        tvChecklist = findViewById(R.id.tvPermissionChecklist)

        val btnAppInfo = findViewById<View>(R.id.btnOpenAppInfo)
        val btnGrantOverlay = findViewById<View>(R.id.btnGrantOverlay)
        val btnAccessibility = findViewById<View>(R.id.btnEnableAccessibility)
        val btnLaunch = findViewById<View>(R.id.btnLaunchFloating)

        etApiKey.setText(prefs.getString("groq_api_key", ""))

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                ActivityCompat.requestPermissions(
                    this,
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    100
                )
            }
        }

        btnAppInfo.setOnClickListener {
            AlertDialog.Builder(this)
                .setTitle("Panduan Izin HP Samsung")
                .setMessage(
                    "Jika opsi Aksesibilitas berwarna abu-abu di Samsung:\n\n" +
                    "1. Tekan Buka Info Aplikasi.\n" +
                    "2. Ketuk ikon titik tiga di pojok kanan atas.\n" +
                    "3. Pilih Izinkan pengaturan terbatas lalu konfirmasi PIN/Sidik Jari.\n" +
                    "4. Kembali dan nyalakan Langkah 2 dan 3."
                )
                .setPositiveButton("Buka Info Aplikasi") { _, _ ->
                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:$packageName")
                    }
                    startActivity(intent)
                }
                .setNegativeButton("Tutup", null)
                .show()
        }

        btnGrantOverlay.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }

        btnAccessibility.setOnClickListener {
            Toast.makeText(
                this,
                "Pilih Aplikasi terinstal -> AI Solver -> Aktifkan",
                Toast.LENGTH_LONG
            ).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        btnLaunch.setOnClickListener {
            val apiKey = etApiKey.text.toString().trim()
            if (apiKey.isEmpty()) {
                Toast.makeText(this, "Masukkan Groq API Key terlebih dahulu", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            prefs.edit().putString("groq_api_key", apiKey).apply()

            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Aktifkan izin Muncul di Atas Aplikasi terlebih dahulu", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            val serviceIntent = Intent(this, FloatingOverlayService::class.java)
            ContextCompat.startForegroundService(this, serviceIntent)
            Toast.makeText(
                this,
                "Panel AI Solver aktif. Silakan pindah ke aplikasi soal.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onResume() {
        super.onResume()
        updatePermissionStatusUI()
    }

    private fun updatePermissionStatusUI() {
        val overlayOk = Settings.canDrawOverlays(this)
        val accessOk = isAccessibilityServiceEnabled()

        val overlayStatus = if (overlayOk) "AKTIF" else "BELUM AKTIF"
        val accessStatus = if (accessOk) "AKTIF" else "BELUM AKTIF"

        tvChecklist.text =
            "- Muncul di Atas Aplikasi: $overlayStatus\n" +
            "- Layanan Aksesibilitas: $accessStatus"
    }

    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedComponent = ComponentName(this, SolverAccessibilityService::class.java)
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false

        val splitter = TextUtils.SimpleStringSplitter(':')
        splitter.setString(enabledServices)
        while (splitter.hasNext()) {
            val componentNameString = splitter.next()
            val enabledComponent = ComponentName.unflattenFromString(componentNameString)
            if (enabledComponent != null && enabledComponent == expectedComponent) {
                return true
            }
        }
        return false
    }
}
