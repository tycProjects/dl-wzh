package com.typhai.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var keyField: EditText
    private lateinit var modelField: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        fun label(t: String, size: Float = 14f, color: Int = 0xFFB7C8D4.toInt()) = TextView(this).apply {
            text = t; textSize = size; setTextColor(color); setPadding(0, dp(8), 0, dp(2))
        }
        fun field(hint: String, value: String, secret: Boolean) = EditText(this).apply {
            this.hint = hint; setText(value); setTextColor(Color.WHITE); setHintTextColor(0xFF7FA9A8.toInt())
            setBackgroundColor(0xFF14232D.toInt()); setPadding(dp(10), dp(10), dp(10), dp(10)); isSingleLine = true
            inputType = if (secret) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            else InputType.TYPE_CLASS_TEXT
        }
        fun button(t: String, a: () -> Unit) = Button(this).apply {
            text = t; isAllCaps = false; setTextColor(Color.WHITE); setBackgroundColor(0xFF126B70.toInt())
            setOnClickListener { a() }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(8) }
        }

        keyField = field("API-ключ Anthropic (sk-ant-…)", Prefs.apiKey(this), true)
        modelField = field("Модель", Prefs.model(this), false)
        status = label("", 15f, 0xFF48F0E8.toInt())

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(28), dp(18), dp(24))
            setBackgroundColor(0xFF080D14.toInt())
            addView(ImageView(this@MainActivity).apply { setImageResource(R.drawable.typh) },
                LinearLayout.LayoutParams(dp(96), dp(96)))
            addView(label("TYPH AI  ✦", 30f, 0xFF48F0E8.toInt()))
            addView(label("Пиксельный агент: видит экран, думает, нажимает, печатает и рисует."))
            addView(status)
            addView(label("1. Включи TYPH в «Специальных возможностях» (Установленные службы → TYPH AI)."))
            addView(button("Открыть спец. возможности") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) })
            addView(label("Если переключатель серый (Android 13+): настройки → Приложения → TYPH AI → ⋮ → «Разрешить ограниченные настройки»."))
            addView(label("2. Разреши микрофон (для голосовых команд)."))
            addView(button("Разрешить микрофон") {
                requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 7)
            })
            addView(label("3. Вставь API-ключ. Снимки экрана отправляются в Anthropic API только когда ты даёшь задание."))
            addView(keyField)
            addView(modelField)
            addView(button("Сохранить") {
                Prefs.save(this@MainActivity, keyField.text.toString(), modelField.text.toString())
                Toast.makeText(this@MainActivity, "Сохранено ✦", Toast.LENGTH_SHORT).show()
            })
            addView(label("Потом нажми на персонажа поверх экрана и напиши или скажи задание. Кнопка «⏹ Стоп» всегда останавливает агента."))
        }
        setContentView(ScrollView(this).apply { addView(root); setBackgroundColor(0xFF080D14.toInt()) })
    }

    override fun onResume() {
        super.onResume()
        val on = TyphService.instance != null
        val mic = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        status.text = (if (on) "● Служба включена" else "○ Служба выключена") +
            "   " + (if (mic) "● Микрофон ок" else "○ Нет микрофона")
    }
}
