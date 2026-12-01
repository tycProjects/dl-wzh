package com.example.ptero

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Typeface
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.*
import org.json.JSONObject
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private val prefs by lazy { getSharedPreferences("ptero", MODE_PRIVATE) }
    private lateinit var root: LinearLayout

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scroll = ScrollView(this)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(32), dp(16), dp(16))
        }
        scroll.addView(root)
        setContentView(scroll)

        if (prefs.getString("url", null) != null && prefs.getString("key", null) != null) showServers()
        else showLogin()
    }

    private fun title(text: String) = TextView(this).apply {
        this.text = text
        textSize = 22f
        setTypeface(null, Typeface.BOLD)
        setPadding(0, 0, 0, dp(16))
    }

    private fun showLogin() {
        root.removeAllViews()
        root.addView(title("Ptero Remote"))
        val url = EditText(this).apply {
            hint = "URL panel (https://panel.domain.com)"
            inputType = InputType.TYPE_TEXT_VARIATION_URI
            setText(prefs.getString("url", ""))
        }
        val key = EditText(this).apply {
            hint = "Client API Key (ptlc_...)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val btn = Button(this).apply { text = "Masuk" }
        val info = TextView(this).apply {
            text = "API key dibuat di panel: Account → API Credentials."
            setPadding(0, dp(12), 0, 0)
        }
        btn.setOnClickListener {
            val u = url.text.toString().trim()
            val k = key.text.toString().trim()
            if (u.isEmpty() || k.isEmpty()) {
                toast("Isi URL dan API key"); return@setOnClickListener
            }
            btn.isEnabled = false
            thread {
                try {
                    Api.request(u, k, "/api/client")
                    prefs.edit().putString("url", u).putString("key", k).apply()
                    runOnUiThread { showServers() }
                } catch (e: Exception) {
                    runOnUiThread { btn.isEnabled = true; toast(e.message ?: "Gagal") }
                }
            }
        }
        root.addView(url); root.addView(key); root.addView(btn); root.addView(info)
    }

    private fun showServers() {
        root.removeAllViews()
        root.addView(title("Server Saya"))
        val bar = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val refresh = Button(this).apply { text = "Refresh" }
        val logout = Button(this).apply { text = "Keluar" }
        val panel = Button(this).apply { text = "Panel Penuh" }
        panel.setOnClickListener {
            startActivity(android.content.Intent(this, WebActivity::class.java)
                .putExtra("url", prefs.getString("url", "")))
        }
        refresh.setOnClickListener { showServers() }
        logout.setOnClickListener {
            prefs.edit().clear().apply(); showLogin()
        }
        bar.addView(refresh); bar.addView(panel); bar.addView(logout)
        root.addView(bar)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(list)

        val url = prefs.getString("url", "")!!
        val key = prefs.getString("key", "")!!
        thread {
            try {
                val data = JSONObject(Api.request(url, key, "/api/client")).getJSONArray("data")
                for (i in 0 until data.length()) {
                    val a = data.getJSONObject(i).getJSONObject("attributes")
                    val id = a.getString("identifier")
                    val name = a.getString("name")
                    runOnUiThread { addServerCard(list, url, key, id, name) }
                }
            } catch (e: Exception) {
                runOnUiThread { toast(e.message ?: "Gagal memuat server") }
            }
        }
    }

    private fun addServerCard(list: LinearLayout, url: String, key: String, id: String, name: String) {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(0xFFEEEEEE.toInt())
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
        }
        val nameTv = TextView(this).apply { text = name; textSize = 18f; setTypeface(null, Typeface.BOLD) }
        val status = TextView(this).apply { text = "Status: memuat..." }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }

        fun loadStatus() = thread {
            val s = try {
                JSONObject(Api.request(url, key, "/api/client/servers/$id/resources"))
                    .getJSONObject("attributes").getString("current_state")
            } catch (e: Exception) { "tidak diketahui" }
            runOnUiThread { status.text = "Status: $s" }
        }

        fun power(signal: String, label: String) = Button(this).apply {
            text = label
            textSize = 11f
            setOnClickListener {
                val go = {
                    thread {
                        try {
                            Api.request(url, key, "/api/client/servers/$id/power", "POST", "{\"signal\":\"$signal\"}")
                            runOnUiThread { toast("$label terkirim") }
                            Thread.sleep(2500)
                            loadStatus()
                        } catch (e: Exception) {
                            runOnUiThread { toast(e.message ?: "Gagal") }
                        }
                    }; Unit
                }
                if (signal == "kill") {
                    AlertDialog.Builder(this@MainActivity)
                        .setMessage("Paksa matikan $name?")
                        .setPositiveButton("Ya") { _, _ -> go() }
                        .setNegativeButton("Batal", null).show()
                } else go()
            }
        }

        listOf("start" to "Start", "stop" to "Stop", "restart" to "Restart", "kill" to "Kill").forEach { (s, l) ->
            row.addView(power(s, l), LinearLayout.LayoutParams(0, -2, 1f))
        }
        card.addView(nameTv); card.addView(status); card.addView(row)
        list.addView(card)
        loadStatus()
    }

    private fun toast(m: String) = Toast.makeText(this, m, Toast.LENGTH_LONG).show()
}
