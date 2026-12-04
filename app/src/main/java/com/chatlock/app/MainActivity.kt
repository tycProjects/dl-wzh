package com.chatlock.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.chatlock.app.UiKit.dp

class MainActivity : AppCompatActivity() {

    private lateinit var status: android.widget.TextView
    private lateinit var list: LinearLayout
    private lateinit var dbg: android.widget.TextView
    private lateinit var number: android.widget.EditText

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        val pad = dp(this, 16)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(pad, pad * 2, pad, pad)
        }
        root.addView(UiKit.text(this, "Chat Lock", 30f, UiKit.GREEN, true))
        root.addView(UiKit.text(this, "Lock Any WhatsApp Chat", 14f))
        status = UiKit.text(this, "", 14f).apply { setPadding(0, pad, 0, pad / 2) }
        root.addView(status)

        root.addView(UiKit.button(this, "1. Accessibility Service ON karein", false).apply {
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        }, lp())
        root.addView(UiKit.button(this, "2. Display over other apps allow karein", false).apply {
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")))
            }
        }, lp())

        val pw = UiKit.input(this, "Apna password (min 4 characters)").apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        root.addView(UiKit.text(this, "3. Password set karein", 16f, Color_W, true).apply { setPadding(0, pad, 0, 8) })
        root.addView(pw, lp())
        root.addView(UiKit.button(this, "Save Password").apply {
            setOnClickListener {
                if (pw.text.length < 4) toast("Kam az kam 4 characters")
                else { Store.setPassword(this@MainActivity, pw.text.toString()); pw.setText(""); toast("Password save ho gaya"); refresh() }
            }
        }, lp())

        root.addView(UiKit.text(this, "Enter Phone Number / Contact Name", 16f, Color_W, true).apply { setPadding(0, pad, 0, 8) })
        root.addView(UiKit.text(this, "Agar contact aap ke phone mein save hai to WhatsApp mein jo naam dikhta hai wohi likhein, warna number.", 12f, 0xFF9CC5A8.toInt()))
        number = UiKit.input(this, "e.g. +92 300 1234567 ya Ali")
        root.addView(number, lp())
        root.addView(UiKit.button(this, "Lock Chat  »").apply {
            setOnClickListener {
                val v = number.text.toString().trim()
                if (v.isEmpty()) return@setOnClickListener
                if (!Store.hasPassword(this@MainActivity)) { toast("Pehle password set karein"); return@setOnClickListener }
                Store.addChat(this@MainActivity, v); number.setText(""); refresh()
            }
        }, lp())

        root.addView(UiKit.text(this, "Locked Chats", 20f, UiKit.GREEN, true).apply { setPadding(0, pad, 0, 8) })
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)

        root.addView(UiKit.text(this, "Debug: service ne WhatsApp ke upar ye text dekha", 12f, 0xFF9CC5A8.toInt()).apply { setPadding(0, pad, 0, 4) })
        dbg = UiKit.text(this, "", 12f, 0xFFFFB74D.toInt())
        root.addView(dbg)

        setContentView(ScrollView(this).apply { setBackgroundColor(UiKit.BG); addView(root) })
    }

    private val Color_W = android.graphics.Color.WHITE

    private fun lp() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(this@MainActivity, 8) }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    override fun onResume() { super.onResume(); refresh() }

    private fun serviceOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: ""
        return s.contains("$packageName/")
    }

    private fun refresh() {
        val ok = serviceOn() && Settings.canDrawOverlays(this) && Store.hasPassword(this)
        status.text = if (ok) "✅ Protection Active & Secure"
        else "⚠️ Setup adhoora hai (service: ${if (serviceOn()) "ON" else "OFF"}, overlay: ${if (Settings.canDrawOverlays(this)) "OK" else "NO"}, password: ${if (Store.hasPassword(this)) "OK" else "NO"})"
        status.setTextColor(if (ok) UiKit.GREEN else 0xFFFFB74D.toInt())

        dbg.text = Store.getDebug(this).ifEmpty { "(abhi kuch nahi dekha: WhatsApp kholein)" }
        list.removeAllViews()
        val chats = Store.chats(this)
        if (chats.isEmpty()) list.addView(UiKit.text(this, "Abhi koi chat lock nahi.", 14f, 0xFF9CC5A8.toInt()))
        chats.forEach { c ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                background = UiKit.bg(this@MainActivity, UiKit.CARD, 0xFF1B5E3A.toInt())
                setPadding(dp(this@MainActivity, 14), dp(this@MainActivity, 10), dp(this@MainActivity, 8), dp(this@MainActivity, 10))
            }
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(UiKit.text(this, c, 16f, android.graphics.Color.WHITE, true))
            col.addView(UiKit.text(this, "🔒 Chat Locked", 13f, UiKit.GREEN))
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(UiKit.text(this, "🗑", 22f).apply {
                setPadding(dp(this@MainActivity, 14), 0, dp(this@MainActivity, 14), 0)
                setOnClickListener { Store.removeChat(this@MainActivity, c); refresh() }
            })
            list.addView(row, lp())
        }
    }
}
