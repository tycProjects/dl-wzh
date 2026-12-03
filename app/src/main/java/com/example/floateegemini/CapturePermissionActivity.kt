package com.example.floateegemini

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class CapturePermissionActivity : AppCompatActivity() {

    private val captureLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            val pendingPrompt = intent.getStringExtra("PENDING_PROMPT") ?: ""
            val autoScan = intent.getBooleanExtra("AUTO_SCAN_AFTER", false)
            val cropMode = intent.getIntExtra("CROP_MODE", 0)

            val serviceIntent = Intent(this, FloatingService::class.java).apply {
                action = FloatingService.ACTION_START_PROJECTION
                putExtra("RESULT_CODE", result.resultCode)
                putExtra("DATA", result.data)
                putExtra("PENDING_PROMPT", pendingPrompt)
                putExtra("AUTO_SCAN_AFTER", autoScan)
                putExtra("CROP_MODE", cropMode)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent)
            } else {
                startService(serviceIntent)
            }
        } else {
            Toast.makeText(this, "Izin tangkap layar dibatalkan", Toast.LENGTH_SHORT).show()
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            captureLauncher.launch(manager.createScreenCaptureIntent())
        } catch (e: Exception) {
            Toast.makeText(this, "Gagal meminta izin layar: ${e.message}", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
