package com.example.floatingask

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.*
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("cfg", MODE_PRIVATE)
        val pad = (16 * resources.displayMetrics.density).toInt()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        val keyInput = EditText(this).apply {
            hint = "Anthropic API key (sk-ant-...)"
            setText(prefs.getString("key", ""))
            setSingleLine()
        }
        val btnPerm = Button(this).apply { text = "1. Izinkan tampil di atas aplikasi lain" }
        val btnStart = Button(this).apply { text = "2. Simpan key & mulai tombol mengambang" }
        val btnStop = Button(this).apply { text = "Hentikan" }

        root.addView(TextView(this).apply {
            text = "FloatingAsk\nTombol mengambang untuk bertanya lewat foto soal."
        }, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        listOf(keyInput, btnPerm, btnStart, btnStop).forEach {
            root.addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        }
        setContentView(root)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        btnPerm.setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            )
        }
        btnStart.setOnClickListener {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Berikan izin overlay dulu", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            val key = keyInput.text.toString().trim()
            if (key.isEmpty()) {
                Toast.makeText(this, "Isi API key dulu", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            prefs.edit().putString("key", key).apply()
            startForegroundService(Intent(this, OverlayService::class.java))
        }
        btnStop.setOnClickListener { stopService(Intent(this, OverlayService::class.java)) }
    }
}
