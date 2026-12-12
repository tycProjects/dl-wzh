package com.irham.gamepadmapper

import android.app.Activity
import android.app.AlertDialog
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

class MainActivity : Activity() {
    private val backgroundColor = Color.rgb(8, 14, 28)
    private val surfaceColor = Color.rgb(17, 27, 47)
    private val elevatedColor = Color.rgb(25, 39, 64)
    private val accentColor = Color.rgb(91, 174, 255)
    private val primaryText = Color.rgb(241, 246, 255)
    private val secondaryText = Color.rgb(167, 181, 204)
    private val borderColor = Color.rgb(48, 66, 96)

    private lateinit var status: TextView
    private lateinit var packageInput: EditText
    private lateinit var keySpinner: Spinner
    private lateinit var actionSpinner: Spinner
    private lateinit var xInput: EditText
    private lateinit var yInput: EditText
    private lateinit var x2Input: EditText
    private lateinit var y2Input: EditText
    private lateinit var durationInput: EditText
    private lateinit var mappingList: LinearLayout

    private val keys = GamepadKeys.known.toMutableList()
    private var keyAdapter: ArrayAdapter<String>? = null
    private var captureNextKey = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = backgroundColor
        window.navigationBarColor = backgroundColor
        buildUi()
    }

    private fun buildUi() {
        val page = ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setBackgroundColor(backgroundColor)
            val side = dp(18)
            val top = dp(16)
            val bottom = dp(18)
            setPadding(side, top, side, bottom)
            setOnApplyWindowInsetsListener { view, insets ->
                view.setPadding(
                    side,
                    top + insets.systemWindowInsetTop,
                    side,
                    bottom + insets.systemWindowInsetBottom
                )
                insets
            }
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 0, 0, dp(8))
        }
        page.addView(content, ViewGroup.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT))

        val title = TextView(this).apply {
            text = "CodeMapper"
            textSize = 30f
            setTextColor(primaryText)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        content.addView(title)

        val subtitle = TextView(this).apply {
            text = "Atur fungsi tombol fisik untuk mengontrol aksi di Android."
            textSize = 13f
            setTextColor(secondaryText)
            setPadding(0, dp(4), 0, dp(14))
        }
        content.addView(subtitle)

        val statusCard = card()
        statusCard.addView(sectionTitle("STATUS PERANGKAT"))
        status = TextView(this).apply {
            text = "Menunggu input. Sambungkan gamepad atau keyboard, lalu mulai deteksi."
            textSize = 13f
            setTextColor(secondaryText)
            setLineSpacing(dp(3).toFloat(), 1f)
        }
        statusCard.addView(status)
        content.addView(statusCard, cardParams())

        val editorCard = card()
        editorCard.addView(sectionTitle("PROFIL DAN PEMETAAN"))
        editorCard.addView(helpText("Gunakan * untuk profil global atau isi package aplikasi, misalnya com.nama.game."))
        packageInput = editText("*", "Package aplikasi atau *", InputType.TYPE_CLASS_TEXT)
        editorCard.addView(field("TARGET APLIKASI", packageInput))

        editorCard.addView(field("TOMBOL PEMICU", makeKeySpinner()))
        editorCard.addView(
            actionButton("Deteksi tombol otomatis", "Pindai tombol fisik yang didukung Android") {
                captureNextKey = true
                status.text = "Mode deteksi aktif. Tekan satu tombol fisik: gamepad, keyboard, tombol media, atau volume bila diteruskan Android."
                Toast.makeText(this, "Tekan tombol yang ingin dipetakan", Toast.LENGTH_SHORT).show()
            }
        )

        editorCard.addView(field("AKSI YANG DIJALANKAN", makeActionSpinner()))
        editorCard.addView(sectionTitle("KOORDINAT SENTUH"))
        editorCard.addView(helpText("Nilai 0.0–1.0 dihitung relatif terhadap ukuran layar. Untuk swipe, isi titik awal dan akhir. Kosongkan titik akhir untuk arah otomatis."))

        val startRow = horizontalRow()
        xInput = editText("0.5", "X awal", decimalInputType())
        yInput = editText("0.5", "Y awal", decimalInputType())
        startRow.addView(field("X MULAI", xInput), weightedParams())
        startRow.addView(field("Y MULAI", yInput), weightedParams())
        editorCard.addView(startRow)

        val endRow = horizontalRow()
        x2Input = editText("", "Kosong = otomatis", decimalInputType())
        y2Input = editText("", "Kosong = otomatis", decimalInputType())
        endRow.addView(field("X AKHIR", x2Input), weightedParams())
        endRow.addView(field("Y AKHIR", y2Input), weightedParams())
        editorCard.addView(endRow)

        durationInput = editText("180", "Durasi (ms)", InputType.TYPE_CLASS_NUMBER)
        editorCard.addView(field("DURASI GESTUR (40–2500 ms)", durationInput))

        editorCard.addView(
            actionButton("+  Simpan mapping", "Simpan atau perbarui fungsi tombol yang dipilih") {
                addMapping()
            }
        )
        content.addView(editorCard, cardParams())

        val toolsCard = card()
        toolsCard.addView(sectionTitle("ALAT DAN DIAGNOSTIK"))
        toolsCard.addView(actionButton("Aktifkan layanan pemetaan", "Buka pengaturan Aksesibilitas Android") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        })
        toolsCard.addView(actionButton("Tes / deteksi input", "Lihat tombol dan sumbu analog saat aplikasi terbuka") {
            status.text = "Tes input aktif. Tekan tombol atau gerakkan analog saat CodeMapper berada di depan."
        })
        toolsCard.addView(actionButton("Tambahkan saran mapping", "Menambahkan preset tanpa menimpa mapping yang sudah ada") {
            addSuggestedMappings()
        })
        toolsCard.addView(actionButton("Dashboard diagnostik", "Ringkasan mapping, perangkat, dan status layanan") {
            showDashboard()
        })
        content.addView(toolsCard, cardParams())

        val listCard = card()
        listCard.addView(sectionTitle("MAPPING TERSIMPAN"))
        mappingList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        listCard.addView(mappingList)
        content.addView(listCard, cardParams())

        setContentView(page)
        page.requestApplyInsets()
        refreshMappings()
    }

    private fun makeKeySpinner(): Spinner {
        keySpinner = Spinner(this)
        keyAdapter = makeAdapter(keys.map { it.second })
        keySpinner.adapter = keyAdapter
        keySpinner.contentDescription = "Pilih tombol pemicu"
        return keySpinner
    }

    private fun makeActionSpinner(): Spinner {
        actionSpinner = Spinner(this)
        actionSpinner.adapter = makeAdapter(MappingActions.all)
        actionSpinner.contentDescription = "Pilih aksi mapping"
        return actionSpinner
    }

    private fun makeAdapter(items: List<String>): ArrayAdapter<String> =
        ArrayAdapter(this, android.R.layout.simple_spinner_item, items).also {
            it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }

    private fun addMapping() {
        val packageName = packageInput.text.toString().trim().ifBlank { "*" }
        val keyIndex = keySpinner.selectedItemPosition
        val action = actionSpinner.selectedItem?.toString()?.uppercase(Locale.ROOT)
        if (keyIndex !in keys.indices || action == null || !MappingActions.isSupported(action)) {
            Toast.makeText(this, "Pilih tombol dan aksi yang valid", Toast.LENGTH_SHORT).show()
            return
        }

        val x = readUnitValue(xInput, "X mulai") ?: return
        val y = readUnitValue(yInput, "Y mulai") ?: return
        val x2 = readUnitValue(x2Input, "X akhir", x) ?: return
        val y2 = readUnitValue(y2Input, "Y akhir", y) ?: return
        val duration = durationInput.text.toString().trim().toLongOrNull()
        if (duration == null || duration !in 40L..2500L) {
            durationInput.error = "Masukkan durasi 40–2500 ms"
            return
        }

        val key = keys[keyIndex]
        val allProfiles = MappingStore.all(this)
        val profile = allProfiles[packageName] ?: mutableListOf()
        profile.removeAll { it.keyCode == key.first }
        profile.add(
            Mapping(
                keyCode = key.first,
                keyName = key.second,
                action = action,
                x = x,
                y = y,
                x2 = x2,
                y2 = y2,
                duration = duration
            ).normalized()
        )
        allProfiles[packageName] = profile
        MappingStore.save(this, allProfiles)
        refreshMappings()
        status.text = "Mapping ${key.second} disimpan untuk $packageName."
        Toast.makeText(this, "Mapping disimpan", Toast.LENGTH_SHORT).show()
    }

    private fun readUnitValue(input: EditText, label: String, blankFallback: Float? = null): Float? {
        val raw = input.text.toString().trim().replace(',', '.')
        if (raw.isBlank() && blankFallback != null) return blankFallback
        val value = raw.toFloatOrNull()
        if (value == null || !value.isFinite() || value !in 0f..1f) {
            input.error = "$label harus bernilai 0.0 sampai 1.0"
            return null
        }
        return value
    }

    private fun addSuggestedMappings() {
        val packageName = packageInput.text.toString().trim().ifBlank { "*" }
        val allProfiles = MappingStore.all(this)
        val profile = allProfiles[packageName] ?: mutableListOf()
        val suggestions = listOf(
            Mapping(KeyEvent.KEYCODE_BUTTON_A, "A", "TAP", 0.82f, 0.82f),
            Mapping(KeyEvent.KEYCODE_BUTTON_B, "B", "BACK"),
            Mapping(KeyEvent.KEYCODE_BUTTON_X, "X", "DOUBLE_TAP", 0.68f, 0.82f),
            Mapping(KeyEvent.KEYCODE_BUTTON_Y, "Y", "TAP", 0.90f, 0.68f),
            Mapping(KeyEvent.KEYCODE_BUTTON_L1, "L1", "SWIPE_LEFT", 0.5f, 0.5f),
            Mapping(KeyEvent.KEYCODE_BUTTON_R1, "R1", "SWIPE_RIGHT", 0.5f, 0.5f),
            Mapping(KeyEvent.KEYCODE_BUTTON_START, "START", "NOTIFICATIONS"),
            Mapping(KeyEvent.KEYCODE_BUTTON_SELECT, "SELECT", "RECENTS")
        )

        var added = 0
        suggestions.forEach { suggestion ->
            if (profile.none { it.keyCode == suggestion.keyCode }) {
                profile.add(suggestion)
                added++
            }
        }
        allProfiles[packageName] = profile
        MappingStore.save(this, allProfiles)
        refreshMappings()
        status.text = if (added > 0) "$added preset baru ditambahkan; mapping yang sudah ada tetap dipertahankan."
        else "Semua tombol preset sudah memiliki mapping. Tidak ada mapping yang diubah."
        Toast.makeText(this, "$added preset ditambahkan", Toast.LENGTH_SHORT).show()
    }

    private fun refreshMappings() {
        if (!::mappingList.isInitialized) return
        mappingList.removeAllViews()
        val profiles = MappingStore.all(this)
        if (profiles.isEmpty() || profiles.values.all { it.isEmpty() }) {
            mappingList.addView(helpText("Belum ada mapping. Buat mapping baru atau tambahkan preset rekomendasi."))
            return
        }

        val orderedProfiles = profiles.toList().sortedWith(
            compareBy<Pair<String, MutableList<Mapping>>> { if (it.first == "*") 0 else 1 }
                .thenBy { it.first }
        )
        orderedProfiles.forEach { (packageName, mappings) ->
            if (mappings.isEmpty()) return@forEach
            mappingList.addView(sectionTitle("PROFIL  •  $packageName"))
            mappings.sortedBy { it.keyName }.forEach { mapping ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(10), dp(9), dp(4), dp(9))
                    background = rounded(elevatedColor, dp(12), borderColor, dp(1))
                }

                val details = TextView(this).apply {
                    text = buildString {
                        append(mapping.keyName)
                        append("  →  ")
                        append(mapping.action)
                        append("\n")
                        append("Mulai ")
                        append("%.2f".format(Locale.US, mapping.x))
                        append(", ")
                        append("%.2f".format(Locale.US, mapping.y))
                        append("  →  ")
                        append("%.2f".format(Locale.US, mapping.x2))
                        append(", ")
                        append("%.2f".format(Locale.US, mapping.y2))
                        append("  •  ")
                        append(mapping.duration)
                        append(" ms")
                    }
                    setTextColor(primaryText)
                    textSize = 12f
                    setLineSpacing(dp(2).toFloat(), 1f)
                }
                row.addView(details, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

                val delete = smallButton("Hapus") {
                    val current = MappingStore.all(this@MainActivity)
                    current[packageName]?.removeAll { it.keyCode == mapping.keyCode }
                    if (current[packageName].isNullOrEmpty()) current.remove(packageName)
                    MappingStore.save(this@MainActivity, current)
                    refreshMappings()
                }
                row.addView(delete)
                mappingList.addView(row, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(7)
                })
            }
        }
    }

    private fun showDashboard() {
        val profiles = MappingStore.all(this)
        val mappings = profiles.values.sumOf { it.size }
        val devices = InputDevice.getDeviceIds().mapNotNull { InputDevice.getDevice(it) }
            .filter { device ->
                device.sources and (
                    InputDevice.SOURCE_GAMEPAD or
                        InputDevice.SOURCE_JOYSTICK or
                        InputDevice.SOURCE_KEYBOARD or
                        InputDevice.SOURCE_DPAD
                    ) != 0
            }
        val enabledServices = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        val serviceEnabled = enabledServices.split(':').any { flattened ->
            ComponentName.unflattenFromString(flattened)?.className ==
                GamepadAccessibilityService::class.java.name
        }

        val deviceSummary = if (devices.isEmpty()) {
            "Belum ada perangkat input yang terdeteksi."
        } else {
            devices.joinToString("\n") { device ->
                "• ${device.name}\n  Sumber input: ${device.sources}"
            }
        }
        val message = buildString {
            append("Mapping tersimpan: ")
            append(mappings)
            append("\nProfil aplikasi: ")
            append(profiles.size)
            append("\nLayanan aksesibilitas: ")
            append(if (serviceEnabled) "Aktif" else "Belum aktif")
            append("\n\nPERANGKAT INPUT\n")
            append(deviceSummary)
            append("\n\nBatasan Android: tombol Power, Home, beberapa tombol volume/media, dan input tertentu dapat ditahan sistem atau vendor. Sumbu analog hanya dibaca saat CodeMapper terbuka.")
        }

        AlertDialog.Builder(this)
            .setTitle("Dashboard CodeMapper")
            .setMessage(message)
            .setPositiveButton("OK", null)
            .setNeutralButton("Pengaturan Aksesibilitas") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .show()
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount == 0) {
            val device = InputDevice.getDevice(event.deviceId)
            val label = GamepadKeys.name(event.keyCode)
            if (captureNextKey) {
                captureNextKey = false
                if (keys.none { it.first == event.keyCode }) {
                    keys.add(event.keyCode to label)
                    keyAdapter?.clear()
                    keyAdapter?.addAll(keys.map { it.second })
                    keyAdapter?.notifyDataSetChanged()
                }
                val index = keys.indexOfFirst { it.first == event.keyCode }
                if (index >= 0) keySpinner.setSelection(index)
                status.text = "Terdeteksi: $label\nPerangkat: ${device?.name ?: "tidak diketahui"}\nKey code: ${event.keyCode}"
                return true
            }
            status.text = "Input: $label  •  ${device?.name ?: "perangkat tidak diketahui"}  •  kode ${event.keyCode}"
        }
        return super.dispatchKeyEvent(event)
    }

    override fun onGenericMotionEvent(event: MotionEvent): Boolean {
        if (event.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
            val x = event.getAxisValue(MotionEvent.AXIS_X)
            val y = event.getAxisValue(MotionEvent.AXIS_Y)
            val rx = event.getAxisValue(MotionEvent.AXIS_RX)
            val ry = event.getAxisValue(MotionEvent.AXIS_RY)
            val hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X)
            val hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y)
            status.text = "Analog: LX ${formatAxis(x)}  LY ${formatAxis(y)}\nRX ${formatAxis(rx)}  RY ${formatAxis(ry)}\nD-pad: ${formatAxis(hatX)}, ${formatAxis(hatY)} (saat aplikasi terbuka)"
        }
        // Do not consume joystick motion; games and other focused views may need the same event.
        return super.onGenericMotionEvent(event)
    }

    private fun formatAxis(value: Float): String = String.format(Locale.US, "%.2f", value)

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(14), dp(15), dp(15))
        background = rounded(surfaceColor, dp(18), borderColor, dp(1))
    }

    private fun sectionTitle(value: String): TextView = TextView(this).apply {
        text = value
        textSize = 11f
        letterSpacing = 0.06f
        setTextColor(accentColor)
        typeface = Typeface.create("sans-serif", Typeface.BOLD)
        setPadding(0, dp(8), 0, dp(8))
    }

    private fun helpText(value: String): TextView = TextView(this).apply {
        text = value
        textSize = 12f
        setTextColor(secondaryText)
        setLineSpacing(dp(2).toFloat(), 1f)
        setPadding(0, 0, 0, dp(8))
    }

    private fun field(label: String, input: View): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        addView(TextView(this@MainActivity).apply {
            text = label
            textSize = 10f
            setTextColor(secondaryText)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setPadding(0, dp(7), 0, dp(4))
        })
        addView(input, LinearLayout.LayoutParams(-1, dp(48)))
    }

    private fun editText(value: String, hintText: String, inputType: Int): EditText = EditText(this).apply {
        setText(value)
        hint = hintText
        setTextColor(primaryText)
        setHintTextColor(Color.rgb(119, 136, 162))
        textSize = 14f
        this.inputType = inputType
        setSingleLine(true)
        setPadding(dp(11), 0, dp(11), 0)
        background = rounded(elevatedColor, dp(10), borderColor, dp(1))
    }

    private fun actionButton(title: String, description: String, action: () -> Unit): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setPadding(dp(13), dp(10), dp(13), dp(10))
            background = rounded(elevatedColor, dp(12), borderColor, dp(1))
            val titleView = TextView(this@MainActivity).apply {
                text = title
                textSize = 14f
                setTextColor(primaryText)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            }
            val descriptionView = TextView(this@MainActivity).apply {
                text = description
                textSize = 11f
                setTextColor(secondaryText)
                setPadding(0, dp(3), 0, 0)
            }
            addView(titleView)
            addView(descriptionView)
            setOnClickListener { action() }
            minimumHeight = dp(54)
            layoutParams = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
            }
        }

    private fun smallButton(title: String, action: () -> Unit): Button = Button(this).apply {
        text = title
        textSize = 11f
        isAllCaps = false
        setTextColor(Color.WHITE)
        setPadding(dp(7), 0, dp(7), 0)
        background = rounded(Color.rgb(111, 49, 65), dp(9), Color.rgb(151, 68, 86), dp(1))
        minimumHeight = dp(44)
        minWidth = dp(58)
        setOnClickListener { action() }
    }

    private fun horizontalRow() = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun weightedParams() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
        marginEnd = dp(7)
    }

    private fun cardParams() = LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        topMargin = dp(11)
    }

    private fun rounded(color: Int, radius: Int, stroke: Int, strokeWidth: Int): GradientDrawable =
        GradientDrawable().apply {
            setColor(color)
            cornerRadius = radius.toFloat()
            setStroke(strokeWidth, stroke)
        }

    private fun decimalInputType() =
        InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
