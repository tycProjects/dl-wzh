package com.irham.gamepadmapper

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*

class MainActivity : Activity() {
    private val navy = Color.rgb(10, 20, 42)
    private val accent = Color.rgb(64, 156, 255)
    private lateinit var status: TextView
    private lateinit var packageInput: EditText
    private lateinit var keySpinner: Spinner
    private lateinit var actionSpinner: Spinner
    private lateinit var xInput: EditText
    private lateinit var yInput: EditText
    private lateinit var mappingList: LinearLayout
    private val keys = GamepadKeys.known.toMutableList()
    private var keyAdapter: ArrayAdapter<String>? = null
    private var captureNextKey = false
    private val actions = listOf(
        "TAP", "DOUBLE_TAP", "LONG_PRESS", "SWIPE_UP", "SWIPE_DOWN", "SWIPE_LEFT", "SWIPE_RIGHT",
        "SCROLL_UP", "SCROLL_DOWN", "BACK", "HOME", "RECENTS", "NOTIFICATIONS", "QUICK_SETTINGS",
        "POWER_MENU", "SCREENSHOT", "LOCK_SCREEN", "SPLIT_SCREEN", "VOLUME_UP", "VOLUME_DOWN", "VOLUME_MUTE",
        "MEDIA_PLAY_PAUSE", "MEDIA_NEXT", "MEDIA_PREVIOUS", "OPEN_SETTINGS", "OPEN_APP"
    )
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); buildUi() }
    private fun buildUi() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(22, 28, 22, 22); setBackgroundColor(navy) }
        val title = TextView(this).apply { text = "Gamepad Mapper"; textSize = 27f; setTextColor(Color.WHITE); setPadding(0, 0, 0, 8) }
        status = TextView(this).apply { text = "Status: menunggu gamepad"; setTextColor(Color.LTGRAY); textSize = 14f }
        root.addView(title); root.addView(status)
        root.addView(label("PROFIL APLIKASI (isi * untuk semua aplikasi)"))
        packageInput = EditText(this).apply { setText("*"); setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); setSingleLine(); setHint("nama.package.aplikasi") }
        root.addView(packageInput, match())
        root.addView(label("TOMBOL GAMEPAD"))
        keySpinner = Spinner(this); keyAdapter = adapter(keys.map { it.second }); keySpinner.adapter = keyAdapter; root.addView(keySpinner)
        root.addView(button("Deteksi otomatis: tekan tombol apa pun") {
            captureNextKey = true
            status.text = "Mode deteksi aktif - tekan tombol keyboard, volume, media, atau gamepad."
            Toast.makeText(this, "Tekan tombol fisik yang ingin dipetakan", Toast.LENGTH_LONG).show()
        })
        root.addView(label("AKSI"))
        actionSpinner = Spinner(this); actionSpinner.adapter = adapter(actions); root.addView(actionSpinner)
        root.addView(label("POSISI SENTUH (0.0 - 1.0, relatif ke layar)"))
        val coords = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        xInput = EditText(this).apply { setText("0.5"); hint = "X"; inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; setTextColor(Color.WHITE) }
        yInput = EditText(this).apply { setText("0.5"); hint = "Y"; inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL; setTextColor(Color.WHITE) }
        coords.addView(xInput, LinearLayout.LayoutParams(0, -2, 1f)); coords.addView(yInput, LinearLayout.LayoutParams(0, -2, 1f)); root.addView(coords)
        val add = button("+ Tambahkan Mapping") { addMapping() }; root.addView(add)
        val enable = button("Aktifkan Layanan Pemetaan") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }; root.addView(enable)
        val test = button("Tes / Deteksi Tombol") { status.text = "Tekan tombol gamepad saat layar ini aktif. Mapping tersimpan lokal." }; root.addView(test)
        val suggest = button("Saran Otomatis") { addSuggestedMappings() }; root.addView(suggest)
        val dash = button("Dashboard & Diagnostik") { showDashboard() }; root.addView(dash)
        root.addView(label("DAFTAR MAPPING"))
        val scroll = ScrollView(this); mappingList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }; scroll.addView(mappingList)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root); refreshMappings()
    }
    private fun label(s: String) = TextView(this).apply { text = s; setTextColor(accent); textSize = 12f; setPadding(0, 14, 0, 5) }
    private fun button(s: String, action: () -> Unit) = Button(this).apply { text = s; setTextColor(Color.WHITE); setBackgroundColor(Color.rgb(25, 54, 91)); setOnClickListener { action() } }
    private fun match() = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT)
    private fun adapter(items: List<String>) = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, items)
    private fun addMapping() {
        val pkg = packageInput.text.toString().trim().ifBlank { "*" }
        val selectedName = keySpinner.selectedItem.toString()
        val key = keys.first { it.second == selectedName }
        val all = MappingStore.all(this)
        val list = all[pkg] ?: mutableListOf()
        list.removeAll { it.keyCode == key.first }
        val px = xInput.text.toString().toFloatOrNull()?.coerceIn(0f, 1f) ?: .5f
        val py = yInput.text.toString().toFloatOrNull()?.coerceIn(0f, 1f) ?: .5f
        list.add(Mapping(key.first, key.second, actionSpinner.selectedItem.toString(), px, py))
        all[pkg] = list; MappingStore.save(this, all); refreshMappings()
        Toast.makeText(this, "Mapping ${key.second} disimpan untuk $pkg", Toast.LENGTH_SHORT).show()
    }
    private fun addSuggestedMappings() {
        val pkg = packageInput.text.toString().trim().ifBlank { "*" }
        val all = MappingStore.all(this)
        all[pkg] = mutableListOf(
            Mapping(KeyEvent.KEYCODE_BUTTON_A, "A", "TAP", .82f, .82f),
            Mapping(KeyEvent.KEYCODE_BUTTON_B, "B", "BACK"),
            Mapping(KeyEvent.KEYCODE_BUTTON_X, "X", "DOUBLE_TAP", .68f, .82f),
            Mapping(KeyEvent.KEYCODE_BUTTON_Y, "Y", "TAP", .90f, .68f),
            Mapping(KeyEvent.KEYCODE_BUTTON_L1, "L1", "SWIPE_LEFT", .5f, .5f),
            Mapping(KeyEvent.KEYCODE_BUTTON_R1, "R1", "SWIPE_RIGHT", .5f, .5f),
            Mapping(KeyEvent.KEYCODE_BUTTON_START, "START", "NOTIFICATIONS"),
            Mapping(KeyEvent.KEYCODE_BUTTON_SELECT, "SELECT", "RECENTS")
        )
        MappingStore.save(this, all); refreshMappings(); Toast.makeText(this, "Preset rekomendasi ditambahkan", Toast.LENGTH_SHORT).show()
    }
    private fun refreshMappings() {
        mappingList.removeAllViews()
        val all = MappingStore.all(this)
        if (all.isEmpty()) { mappingList.addView(label("Belum ada mapping. Tambahkan tombol di atas.")); return }
        all.forEach { (pkg, list) ->
            mappingList.addView(label("Profil: $pkg"))
            list.forEach { m ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
                val text = TextView(this).apply { this.text = "${m.keyName}  →  ${m.action}"; setTextColor(Color.WHITE); textSize = 14f }
                row.addView(text, LinearLayout.LayoutParams(0, -2, 1f))
                row.addView(Button(this).apply { text = "Hapus"; setOnClickListener { list.remove(m); all[pkg] = list; MappingStore.save(this@MainActivity, all); refreshMappings() } })
                mappingList.addView(row)
            }
        }
    }
    private fun showDashboard() {
        val count = MappingStore.all(this).values.sumOf { it.size }
        val devices = InputDevice.getDeviceIds().mapNotNull { InputDevice.getDevice(it) }.filter { device ->
            device.sources and (InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_JOYSTICK or InputDevice.SOURCE_KEYBOARD or InputDevice.SOURCE_DPAD) != 0
        }
        val msg = "Mapping tersimpan: $count\nPerangkat input terdeteksi: ${devices.size}\n" + devices.joinToString("\n") { "${it.name} (sources=${it.sources})" } + "\n\nLayanan aksesibilitas: periksa di Pengaturan Android.\nCatatan: Android dapat menahan tombol sistem tertentu seperti Power atau Home. Tombol volume juga tidak selalu diteruskan ke layanan."
        android.app.AlertDialog.Builder(this).setTitle("Dashboard & Diagnostik").setMessage(msg).setPositiveButton("OK", null).show()
    }
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val device = InputDevice.getDevice(event.deviceId)
            val keyLabel = GamepadKeys.name(event.keyCode)
            if (captureNextKey) {
                captureNextKey = false
                if (keys.none { it.first == event.keyCode }) keys.add(event.keyCode to keyLabel)
                keyAdapter?.clear()
                keyAdapter?.addAll(keys.map { it.second })
                keyAdapter?.notifyDataSetChanged()
                val index = keys.indexOfFirst { it.first == event.keyCode }
                if (index >= 0) keySpinner.setSelection(index)
                status.text = "Terdeteksi: $keyLabel | perangkat: ${device?.name ?: "tidak diketahui"} | kode: ${event.keyCode}"
                return true
            }
            status.text = "Input terdeteksi: $keyLabel | ${device?.name ?: "perangkat tidak diketahui"} | kode ${event.keyCode}"
        }
        return super.dispatchKeyEvent(event)
    }
    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.source and InputDevice.SOURCE_JOYSTICK == InputDevice.SOURCE_JOYSTICK) {
            val lx = event.getAxisValue(MotionEvent.AXIS_X); val ly = event.getAxisValue(MotionEvent.AXIS_Y)
            status.text = "Analog terdeteksi: X=${"%.2f".format(lx)} Y=${"%.2f".format(ly)} (saat aplikasi terbuka)"
            return true
        }
        return super.onGenericMotionEvent(event)
    }
}
