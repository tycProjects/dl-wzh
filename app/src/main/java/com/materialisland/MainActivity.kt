package com.materialisland
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.graphics.Color
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private val colors = linkedMapOf("Лавандовый" to 0xFFBEA0FF.toInt(),"Голубой" to 0xFFA0C8FF.toInt(),"Мятный" to 0xFF91DCBE.toInt(),"Розовый" to 0xFFFFAACD.toInt(),"Персиковый" to 0xFFFFBE96.toInt(),"Жёлтый" to 0xFFF5DC82.toInt())
    private val prefs by lazy { getSharedPreferences("island_settings", MODE_PRIVATE) }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bg=0xFFF6EFF9.toInt(); val ink=0xFF231F2B.toInt()
        window.statusBarColor=bg; window.navigationBarColor=bg
        window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        val page=LinearLayout(this).apply { orientation=1; setPadding(22,32,22,28); setBackgroundColor(bg) }
        page.addView(TextView(this).apply { text="Material Island"; textSize=30f; setTextColor(ink); typeface=android.graphics.Typeface.DEFAULT_BOLD })
        page.addView(TextView(this).apply { text="Dynamic Island в стиле Material You"; textSize=15f; setTextColor(0xFF645B6E.toInt()); setPadding(0,6,0,20) })
        val state=TextView(this).apply { text="Настрой остров и включи его"; textSize=15f; setTextColor(ink); setPadding(16,16,16,16); setBackgroundColor(Color.WHITE) }; page.addView(state)
        page.addView(TextView(this).apply { text="Акцентный цвет"; textSize=18f; setTextColor(ink); typeface=android.graphics.Typeface.DEFAULT_BOLD; setPadding(0,24,0,8) })
        colors.entries.chunked(3).forEach { group ->
            val row=LinearLayout(this).apply { orientation=0 }
            group.forEach { (name,color) ->
                val chip=TextView(this).apply { text="● $name"; textSize=12f; gravity=android.view.Gravity.CENTER; setTextColor(ink); setPadding(7,12,7,12); setBackgroundColor(if(prefs.getInt("accent",colors.values.first())==color) Color.WHITE else bg) }
                row.addView(chip,LinearLayout.LayoutParams(0,-2,1f))
                chip.setOnClickListener { prefs.edit().putInt("accent",color).apply(); if(Settings.canDrawOverlays(this)){stopService(Intent(this,IslandService::class.java));startService(Intent(this,IslandService::class.java))}; recreate() }
            }; page.addView(row)
        }
        fun btn(label:String, action:()->Unit) { val b=Button(this).apply{text=label;isAllCaps=false}; page.addView(b,LinearLayout.LayoutParams(-1,-2).apply{topMargin=8}); b.setOnClickListener{action()} }
        btn("Разрешить отображение поверх окон"){startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:$packageName")))}
        btn("Включить Material Island"){if(Settings.canDrawOverlays(this)){startService(Intent(this,IslandService::class.java));state.text="Остров включён"}else state.text="Сначала выдай разрешение"}
        btn("Музыкальный плеер с ползунком-змейкой"){if(Settings.canDrawOverlays(this))startService(Intent(this,IslandService::class.java).putExtra("mode","music"))else state.text="Сначала выдай разрешение"}
        btn("Показать таймер"){if(Settings.canDrawOverlays(this))startService(Intent(this,IslandService::class.java).putExtra("mode","timer"))else state.text="Сначала выдай разрешение"}
        btn("Разрешить доступ к уведомлениям"){startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))}
        btn("Выключить остров"){stopService(Intent(this,IslandService::class.java));state.text="Остров выключен"}
        page.addView(TextView(this).apply{text="Возможности: плавающий остров, музыкальная карточка, волнообразный прогресс, акцентные цвета, батарея и последнее уведомление. Музыка и таймер в этой сборке демонстрационные.";textSize=13f;setTextColor(0xFF645B6E.toInt());setPadding(2,22,2,0)})
        setContentView(ScrollView(this).apply{addView(page)})
    }
}