package com.example.floatingcbt

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var etNotes: EditText
    private lateinit var etApiKey: EditText
    private lateinit var etSubject: EditText
    private lateinit var tvStatus: TextView

    private val prefs by lazy { getSharedPreferences("overlay_prefs", MODE_PRIVATE) }
    private val REQ_OVERLAY = 100
    private val REQ_CAPTURE = 101

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        etNotes = findViewById(R.id.etNotes)
        etApiKey = findViewById(R.id.etApiKey)
        etSubject = findViewById(R.id.etSubject)
        tvStatus = findViewById(R.id.tvStatus)

        etNotes.setText(prefs.getString("notes", ""))
        etApiKey.setText(prefs.getString("groq_api_key", ""))
        etSubject.setText(prefs.getString("subject_hint", ""))

        requestNotificationPermission()

        findViewById<Button>(R.id.btnSaveApi).setOnClickListener {
            prefs.edit()
                .putString("groq_api_key", etApiKey.text.toString().trim())
                .putString("subject_hint", etSubject.text.toString().trim())
                .apply()
            Toast.makeText(this, "Pengaturan disimpan", Toast.LENGTH_SHORT).show()
        }

        findViewById<Button>(R.id.btnPermission).setOnClickListener {
            startActivityForResult(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                ),
                REQ_OVERLAY
            )
        }

        findViewById<Button>(R.id.btnStart).setOnClickListener {
            prefs.edit()
                .putString("notes", etNotes.text.toString())
                .putString("groq_api_key", etApiKey.text.toString().trim())
                .putString("subject_hint", etSubject.text.toString().trim())
                .apply()

            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Izinkan overlay dulu", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val mgr = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            startActivityForResult(mgr.createScreenCaptureIntent(), REQ_CAPTURE)
        }

        findViewById<Button>(R.id.btnStop).setOnClickListener {
            stopService(Intent(this, OverlayService::class.java))
            Toast.makeText(this, "Overlay dihentikan", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_CAPTURE) {
            if (resultCode == Activity.RESULT_OK && data != null) {
                val intent = Intent(this, OverlayService::class.java).apply {
                    putExtra("capture_result_code", resultCode)
                    putExtra("capture_data", data)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
            } else {
                Toast.makeText(this, "Izin screenshot ditolak", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        tvStatus.text = if (Settings.canDrawOverlays(this)) {
            "Izin overlay: OK"
        } else {
            "Izin overlay: BELUM"
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            ActivityCompat.requestPermissions(
                this, arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10
            )
        }
    }
}
