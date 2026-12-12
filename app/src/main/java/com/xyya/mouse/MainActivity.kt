package com.xyya.mouse

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface

class MainActivity : Activity() {
    private val bg = Color.rgb(9, 11, 15)
    private val panel = Color.rgb(23, 27, 34)
    private val muted = Color.rgb(157, 169, 183)
    private val accent = Color.rgb(158, 178, 199)
    private lateinit var root: LinearLayout
    private lateinit var store: ProfileStore
    private var profiles = mutableListOf<MappingProfile>()
    private var activePage = "Home"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = ProfileStore(this)
        profiles = store.load()
        if (profiles.isEmpty()) {
            profiles.add(MappingProfile(System.currentTimeMillis(), "Default profile"))
            store.save(profiles)
        }
        showHome()
    }

    private fun shell(title: String): LinearLayout {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 18, 20, 16)
            setBackgroundColor(bg)
        }
        val header = TextView(this).apply {
            text = "XYYA  /  MOUSE"
            textSize = 12f
            letterSpacing = .16f
            setTextColor(accent)
            setTypeface(null, Typeface.BOLD)
        }
        root.addView(header)
        val heading = TextView(this).apply {
            text = title
            textSize = 27f
            setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 20, 0, 16)
        }
        root.addView(heading)
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 0)
        }
        listOf("Home", "Mapping", "Devices", "Settings").forEach { page ->
            val b = Button(this).apply {
                text = page
                textSize = 10f
                setTextColor(if (page == activePage) Color.WHITE else muted)
                setBackgroundColor(bg)
                setOnClickListener { when(page) {
                    "Home" -> showHome()
                    "Mapping" -> showMapping()
                    "Devices" -> showDevices()
                    else -> showSettings()
                }}
            }
            nav.addView(b, LinearLayout.LayoutParams(0, 52, 1f))
        }
        root.addView(nav)
        setContentView(root)
        root.tag = content
        return content
    }

    private fun addText(parent: LinearLayout, text: String, size: Float = 14f, color: Int = Color.WHITE) {
        parent.addView(TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            setPadding(0, 7, 0, 7)
        })
    }

    private fun card(parent: LinearLayout, title: String, description: String, action: (() -> Unit)? = null) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 13, 16, 13)
            setBackgroundColor(panel)
        }
        addText(box, title, 16f, Color.WHITE)
        addText(box, description, 12f, muted)
        if (action != null) {
            val b = Button(this).apply {
                text = "Open"
                setOnClickListener { action() }
            }
            box.addView(b)
        }
        val lp = LinearLayout.LayoutParams(-1, -2)
        lp.bottomMargin = 12
        parent.addView(box, lp)
    }

    private fun button(parent: LinearLayout, label: String, action: () -> Unit) {
        parent.addView(Button(this).apply { text = label; setOnClickListener { action() } })
    }

    private fun showHome() {
        activePage = "Home"
        val c = shell("Gaming control center")
        addText(c, "PRECISION INPUT  •  PROFILE MANAGEMENT", 11f, muted)
        card(c, "Mapping profiles", "${profiles.size} saved profile(s)") { showMapping() }
        card(c, "Connected devices", "${InputDeviceScanner.scan().size} input device(s) detected") { showDevices() }
        card(c, "Activation center", "Check Android overlay permission and setup guidance") { showSettings() }
        card(c, "Engine status", "UI and profile storage ready. Native touch-injection engine is not included yet.")
    }

    private fun showMapping() {
        activePage = "Mapping"
        val c = shell("Mapping studio")
        addText(c, "Create and organize game-specific layouts.", 13f, muted)
        profiles.forEachIndexed { index, profile ->
            card(c, profile.name, if (profile.bindings.isEmpty()) "No bindings configured" else "${profile.bindings.size} binding(s)") {
                editProfile(index)
            }
        }
        button(c, "＋  Create profile") {
            val input = EditText(this).apply { hint = "Profile name" }
            AlertDialog.Builder(this).setTitle("New profile").setView(input)
                .setPositiveButton("Create") { _, _ ->
                    val name = input.text.toString().trim()
                    if (name.isNotEmpty()) {
                        profiles.add(MappingProfile(System.currentTimeMillis(), name))
                        store.save(profiles); showMapping()
                    }
                }.setNegativeButton("Cancel", null).show()
        }
    }

    private fun editProfile(index: Int) {
        val p = profiles[index]
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 8, 24, 0) }
        val name = EditText(this).apply { setText(p.name); hint = "Profile name" }
        val key = EditText(this).apply { hint = "Input (e.g. W)" }
        val action = EditText(this).apply { hint = "Action label (e.g. Move forward)" }
        layout.addView(name); layout.addView(key); layout.addView(action)
        AlertDialog.Builder(this).setTitle("Edit mapping profile").setView(layout)
            .setPositiveButton("Save") { _, _ ->
                val bindings = p.bindings.toMutableMap()
                if (key.text.isNotBlank() && action.text.isNotBlank())
                    bindings[key.text.toString().trim()] = action.text.toString().trim()
                profiles[index] = p.copy(name = name.text.toString().ifBlank { p.name }, bindings = bindings)
                store.save(profiles); showMapping()
            }.setNeutralButton("Delete") { _, _ ->
                profiles.removeAt(index); store.save(profiles); showMapping()
            }.setNegativeButton("Cancel", null).show()
    }

    private fun showDevices() {
        activePage = "Devices"
        val c = shell("Device manager")
        val devices = InputDeviceScanner.scan()
        addText(c, "Android input devices visible to this app: ${devices.size}", 13f, muted)
        button(c, "Refresh devices") { showDevices() }
        if (devices.isEmpty()) addText(c, "No external input device detected. Connect a mouse or keyboard and refresh.", 13f, muted)
        devices.forEach {
            card(c, it.name, "ID ${it.id}  •  Sources: 0x${it.sources.toString(16)}")
        }
    }

    private fun showSettings() {
        activePage = "Settings"
        val c = shell("Settings & activation")
        card(c, "Overlay permission", "Required only for future floating controls.")
        button(c, "Open overlay permission settings") {
            if (android.os.Build.VERSION.SDK_INT >= 23) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")))
            }
        }
        card(c, "ADB / Shizuku", "Activation guide will be added with the native input engine. No elevated access is requested by this starter build.")
        card(c, "About XYYA MOUSE", "Version 1.0.0  •  Android 10+  •  Local profile storage")
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && activePage == "Mapping") {
            Toast.makeText(this, "Key detected: ${KeyEvent.keyCodeToString(event.keyCode)}", Toast.LENGTH_SHORT).show()
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        // Device discovery is implemented; pointer-to-touch translation is intentionally not faked here.
        return super.dispatchGenericMotionEvent(event)
    }
}
