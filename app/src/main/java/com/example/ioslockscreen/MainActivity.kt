package com.example.ioslockscreen

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("lock", MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(26, 34, 26, 28)
            setBackgroundColor(0xFF101522.toInt())
        }
        fun heading(s: String, size: Float = 18f) = TextView(this).apply {
            text = s; textSize = size; setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 10, 0, 10)
        }
        fun action(label: String, block: () -> Unit) {
            root.addView(Button(this).apply { text = label; setOnClickListener { block() } })
        }

        root.addView(heading("iOS Lock Screen 3.0", 27f))
        root.addView(heading("Galaxy A56 5G • One UI • Android 17", 14f))
        root.addView(heading("Разрешения", 19f))
        action("Разрешить отображение поверх приложений") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        action("Разрешить доступ к уведомлениям") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        if (Build.VERSION.SDK_INT >= 33) action("Разрешить уведомления приложения") {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 10)
        }
        root.addView(heading("Внешний вид", 19f))
        action("Выбрать обои") {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
            }
            startActivityForResult(pick, 21)
        }
        action("Стиль часов: светлый / синий") {
            val next = if (prefs.getString("clockColor", "white") == "white") "blue" else "white"
            prefs.edit().putString("clockColor", next).apply()
            Toast.makeText(this, "Стиль часов изменён", Toast.LENGTH_SHORT).show()
        }
        action("Включить жест сверху слева") {
            if (!Settings.canDrawOverlays(this)) {
                Toast.makeText(this, "Сначала разреши отображение поверх приложений", Toast.LENGTH_LONG).show()
            } else {
                try {
                    if (Build.VERSION.SDK_INT >= 26) startForegroundService(Intent(this, EdgeGestureService::class.java))
                    else startService(Intent(this, EdgeGestureService::class.java))
                    Toast.makeText(this, "Жест включён", Toast.LENGTH_SHORT).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "Не удалось запустить службу: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
        action("Выключить жест") { stopService(Intent(this, EdgeGestureService::class.java)) }
        action("Предпросмотр экрана iOS") { startActivity(Intent(this, LockScreenActivity::class.java)) }
        root.addView(heading(
            "Экран открывается поверх обычных приложений. Это не замена системному Keyguard Samsung. " +
            "Root/KernelSU не используется для изменения SystemUI. Уведомления читаются только после выдачи доступа.",
            13f
        ))
        setContentView(ScrollView(this).apply { addView(root) })
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 21 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                prefs.edit().putString("wallpaper", uri.toString()).apply()
                Toast.makeText(this, "Обои сохранены", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                Toast.makeText(this, "Не удалось сохранить доступ к изображению", Toast.LENGTH_LONG).show()
            }
        }
    }
}
