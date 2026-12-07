package com.example.screentranslator

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private data class Src(val label: String, val rec: String, val code: String)

    private val srcs = listOf(
        Src("ตรวจจับอัตโนมัติ (อักษรละติน: อังกฤษ สเปน ฝรั่งเศส เยอรมัน ฯลฯ)", "latin", ""),
        Src("English", "latin", "en"),
        Src("中文 (จีน)", "zh", "zh"),
        Src("日本語 (ญี่ปุ่น)", "ja", "ja"),
        Src("한국어 (เกาหลี)", "ko", "ko")
    )
    private val tgts = listOf(
        "ไทย" to "th", "English" to "en", "中文 (จีน)" to "zh", "日本語 (ญี่ปุ่น)" to "ja",
        "한국어 (เกาหลี)" to "ko", "Tiếng Việt" to "vi", "Bahasa Indonesia" to "id",
        "Bahasa Melayu" to "ms", "Español" to "es", "Français" to "fr", "Deutsch" to "de",
        "Italiano" to "it", "Português" to "pt", "Русский" to "ru", "हिन्दी" to "hi",
        "العربية" to "ar", "Türkçe" to "tr"
    )

    private lateinit var spSrc: Spinner
    private lateinit var spTgt: Spinner

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(40), dp(20), dp(24))
        }
        fun label(t: String) = TextView(this).apply { text = t; textSize = 14f; setPadding(0, dp(16), 0, dp(4)) }

        col.addView(TextView(this).apply { text = "ตัวแปลหน้าจอ"; textSize = 26f })
        col.addView(TextView(this).apply {
            text = "แปลข้อความบนหน้าจอแอปอื่นแบบอัตโนมัติ แล้วแสดงคำแปลทับตำแหน่งเดิม"
            textSize = 14f
        })

        col.addView(label("ภาษาต้นทาง"))
        spSrc = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, srcs.map { it.label })
        }
        col.addView(spSrc)

        col.addView(label("แปลเป็นภาษา"))
        spTgt = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, tgts.map { it.first })
        }
        col.addView(spTgt)

        col.addView(Button(this).apply {
            text = "เริ่มใช้งาน"
            setOnClickListener { start() }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(24) })

        col.addView(Button(this).apply {
            text = "หยุด"
            setOnClickListener { stopService(Intent(this@MainActivity, TranslateService::class.java)) }
        })

        col.addView(TextView(this).apply {
            textSize = 13f
            setPadding(0, dp(20), 0, 0)
            text = "วิธีใช้\n" +
                "1) กด \"เริ่มใช้งาน\" และอนุญาตการจับภาพหน้าจอ\n" +
                "2) เปิดแอปที่ต้องการแปล จะมีปุ่ม 🌐 ลอยอยู่ แตะเพื่อเริ่ม/หยุดแปล (ลากย้ายตำแหน่งได้)\n" +
                "3) หยุดทั้งหมดได้จากปุ่ม \"หยุด\" ในแอปนี้ หรือในแถบแจ้งเตือน\n\n" +
                "หมายเหตุ: ครั้งแรกที่ใช้แต่ละคู่ภาษาต้องต่ออินเทอร์เน็ตเพื่อโหลดโมเดลแปล หลังจากนั้นใช้ออฟไลน์ได้ " +
                "ภาษาไทยเป็นภาษาปลายทางได้ แต่ยังอ่านข้อความไทยบนจอ (OCR) ไม่ได้ ใช้แนวตั้งเป็นหลัก"
        })

        setContentView(ScrollView(this).apply { addView(col) })
    }

    private fun start() {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "กรุณาอนุญาต \"แสดงทับแอปอื่น\" แล้วกลับมากดเริ่มอีกครั้ง", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        val mpm = getSystemService(MediaProjectionManager::class.java)
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), 100)
    }

    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != 100) return
        if (resultCode != RESULT_OK || data == null) {
            Toast.makeText(this, "ไม่ได้รับอนุญาตให้จับภาพหน้าจอ", Toast.LENGTH_SHORT).show()
            return
        }
        val s = srcs[spSrc.selectedItemPosition]
        val t = tgts[spTgt.selectedItemPosition].second
        val i = Intent(this, TranslateService::class.java)
            .putExtra("code", resultCode)
            .putExtra("data", data)
            .putExtra("rec", s.rec)
            .putExtra("src", s.code)
            .putExtra("tgt", t)
        startForegroundService(i)
        Toast.makeText(this, "พร้อมแล้ว แตะปุ่ม 🌐 ที่ลอยอยู่เพื่อเริ่มแปล", Toast.LENGTH_LONG).show()
        moveTaskToBack(true)
    }
}
