package com.example.dynamicisland

import android.Manifest
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView

    private val notifPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { refresh() }

    private val mediaPermission =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { refresh() }

    // Akses file lewat Storage Access Framework (tidak butuh izin penyimpanan luas)
    private val pickFile =
        registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            uri ?: return@registerForActivityResult
            val name = queryName(uri)
            Toast.makeText(this, "File dipilih: $name", Toast.LENGTH_SHORT).show()
            if (IslandOverlayService.isRunning) {
                IslandOverlayService.push(this, "File dipilih", name)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = (20 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad * 2, pad, pad)
        }

        status = TextView(this).apply { textSize = 14f; setPadding(0, 0, 0, pad) }
        col.addView(TextView(this).apply {
            text = "Dynamic Island"
            textSize = 24f
            gravity = Gravity.START
            setPadding(0, 0, 0, pad)
        })
        col.addView(status)

        fun btn(label: String, onClick: () -> Unit) {
            col.addView(Button(this).apply {
                text = label
                setOnClickListener { onClick() }
            })
        }

        btn("1. Izinkan tampil di atas aplikasi lain") {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }
        btn("2. Izinkan notifikasi") {
            if (Build.VERSION.SDK_INT >= 33) {
                notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                Toast.makeText(this, "Tidak diperlukan di Android ini", Toast.LENGTH_SHORT).show()
            }
        }
        btn("3. Izinkan akses notifikasi (baca notifikasi app lain)") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        btn("4. Izinkan akses media/file") {
            val perms = if (Build.VERSION.SDK_INT >= 33) {
                arrayOf(
                    Manifest.permission.READ_MEDIA_IMAGES,
                    Manifest.permission.READ_MEDIA_VIDEO,
                    Manifest.permission.READ_MEDIA_AUDIO
                )
            } else {
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
            mediaPermission.launch(perms)
        }
        btn("Pilih file (tampil di island)") { pickFile.launch(arrayOf("*/*")) }
        btn("▶ Mulai Dynamic Island") {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Aktifkan izin overlay dulu (langkah 1)", Toast.LENGTH_LONG).show()
            } else {
                IslandOverlayService.start(this)
                IslandOverlayService.push(this, "Dynamic Island", "Siap menerima notifikasi")
                refresh()
            }
        }
        btn("■ Hentikan") {
            IslandOverlayService.stop(this)
            refresh()
        }
        btn("Tes notifikasi island") {
            if (IslandOverlayService.isRunning) {
                IslandOverlayService.push(this, "Halo!", "Ini contoh notifikasi di Dynamic Island.")
            } else {
                Toast.makeText(this, "Mulai island dulu", Toast.LENGTH_SHORT).show()
            }
        }

        setContentView(ScrollView(this).apply { addView(col) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val overlay = Settings.canDrawOverlays(this)
        val notif = if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
        val listener = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")
            ?.contains(ComponentName(this, IslandNotificationListener::class.java).flattenToString()) == true
        val media = if (Build.VERSION.SDK_INT >= 33) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_IMAGES) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }

        fun mark(b: Boolean) = if (b) "✅" else "❌"
        status.text = """
            ${mark(overlay)} Tampil di atas aplikasi lain
            ${mark(notif)} Izin notifikasi
            ${mark(listener)} Akses notifikasi (listener)
            ${mark(media)} Akses media/file
            ${mark(IslandOverlayService.isRunning)} Island berjalan
        """.trimIndent()
    }

    private fun queryName(uri: Uri): String =
        contentResolver.query(uri, null, null, null, null)?.use { c ->
            val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
        } ?: (uri.lastPathSegment ?: "file")
}
