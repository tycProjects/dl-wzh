package com.latikey.keyboard

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.WindowCompat
import com.latikey.keyboard.data.KeyHeight
import com.latikey.keyboard.data.KeyboardPrefs
import com.latikey.keyboard.theme.ThemeMode

/** Pantalla de ajustes con tarjetas, estilo iOS: activación, tema, estilo, altura y opciones. */
class SettingsActivity : AppCompatActivity() {

    private data class Palette(
        val bg: Int,
        val card: Int,
        val text: Int,
        val sub: Int,
        val accent: Int,
        val track: Int,
        val divider: Int,
        val success: Int,
    )

    private lateinit var prefs: KeyboardPrefs
    private lateinit var pal: Palette

    private val badges = mutableListOf<TextView>()
    private val statuses = mutableListOf<TextView>()
    private val stepSubtitles = intArrayOf(R.string.step_enable_sub, R.string.step_select_sub)
    private val stepDone = intArrayOf(R.string.status_enabled, R.string.status_selected)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = KeyboardPrefs(this)

        val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        pal = if (night) {
            Palette(
                bg = 0xFF000000.toInt(), card = 0xFF1C1C1E.toInt(), text = 0xFFFFFFFF.toInt(),
                sub = 0xFF98989F.toInt(), accent = 0xFF0A84FF.toInt(), track = 0xFF2C2C2E.toInt(),
                divider = 0xFF38383A.toInt(), success = 0xFF30D158.toInt(),
            )
        } else {
            Palette(
                bg = 0xFFF2F2F7.toInt(), card = 0xFFFFFFFF.toInt(), text = 0xFF000000.toInt(),
                sub = 0xFF6C6C70.toInt(), accent = 0xFF0A84FF.toInt(), track = 0xFFE9E9EB.toInt(),
                divider = 0xFFE5E5EA.toInt(), success = 0xFF30D158.toInt(),
            )
        }

        window.statusBarColor = pal.bg
        window.navigationBarColor = pal.bg
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !night
            isAppearanceLightNavigationBars = !night
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(40))
        }

        // Cabecera
        root.addView(label(R.string.app_name, 36f, pal.text, bold = true))
        root.addView(label(R.string.tagline, 15f, pal.sub))

        // Activación
        root.addView(sectionTitle(R.string.section_setup))
        root.addView(
            card(
                stepRow(0, R.string.step_enable_title) {
                    startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                },
                stepRow(1, R.string.step_select_title) {
                    getSystemService(InputMethodManager::class.java).showInputMethodPicker()
                },
            ),
        )

        // Tema
        root.addView(sectionTitle(R.string.section_theme))
        root.addView(
            card(
                box(
                    segmented(
                        listOf(
                            R.string.theme_system to ThemeMode.SYSTEM,
                            R.string.theme_dark to ThemeMode.DARK,
                            R.string.theme_light to ThemeMode.LIGHT,
                        ),
                        prefs.themeMode,
                    ) { prefs.themeMode = it },
                ),
            ),
        )

        // Estilo (sólido / cristal líquido)
        root.addView(sectionTitle(R.string.section_style))
        root.addView(
            card(
                box(
                    segmented(
                        listOf(
                            R.string.style_solid to false,
                            R.string.style_glass to true,
                        ),
                        prefs.glassEffect,
                    ) { prefs.glassEffect = it },
                    label(R.string.style_note, 13f, pal.sub).apply { setPadding(dp(4), dp(10), dp(4), 0) },
                ),
            ),
        )

        // Altura de teclas
        root.addView(sectionTitle(R.string.section_height))
        root.addView(
            card(
                box(
                    segmented(
                        listOf(
                            R.string.height_compact to KeyHeight.COMPACT,
                            R.string.height_normal to KeyHeight.NORMAL,
                            R.string.height_tall to KeyHeight.TALL,
                        ),
                        prefs.keyHeight,
                    ) { prefs.keyHeight = it },
                ),
            ),
        )

        // Opciones
        root.addView(sectionTitle(R.string.section_options))
        root.addView(
            card(
                toggleRow(R.string.option_haptics, R.string.option_haptics_sub, prefs.haptics) {
                    prefs.haptics = it
                },
                toggleRow(R.string.option_suggestions, R.string.option_suggestions_sub, prefs.suggestionsEnabled) {
                    prefs.suggestionsEnabled = it
                },
            ),
        )

        // Campo de prueba
        root.addView(sectionTitle(R.string.section_try))
        root.addView(
            card(
                EditText(this).apply {
                    setHint(R.string.try_hint)
                    setHintTextColor(pal.sub)
                    setTextColor(pal.text)
                    setBackgroundColor(Color.TRANSPARENT)
                    gravity = Gravity.TOP
                    minLines = 4
                    inputType = InputType.TYPE_CLASS_TEXT or
                        InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                        InputType.TYPE_TEXT_FLAG_MULTI_LINE
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                },
            ),
        )

        // Pie
        root.addView(label(R.string.tip_switch, 13f, pal.sub).apply { setPadding(dp(4), dp(20), dp(4), 0) })
        root.addView(label(R.string.privacy_note, 13f, pal.sub).apply { setPadding(dp(4), dp(8), dp(4), 0) })

        setContentView(
            ScrollView(this).apply {
                setBackgroundColor(pal.bg)
                isFillViewport = true
                addView(root)
            },
        )
    }

    override fun onResume() {
        super.onResume()
        refreshSteps()
    }

    /** Marca como hechos los pasos de activación (se actualiza al volver de los ajustes). */
    private fun refreshSteps() {
        val imm = getSystemService(InputMethodManager::class.java)
        val enabled = imm.enabledInputMethodList.any { it.packageName == packageName }
        val current = Settings.Secure.getString(contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD).orEmpty()
        val selected = current.startsWith("$packageName/")

        listOf(enabled, selected).forEachIndexed { i, done ->
            val badge = badges.getOrNull(i) ?: return@forEachIndexed
            val status = statuses[i]
            badge.background = circle(if (done) pal.success else pal.accent)
            badge.text = if (done) "✓" else (i + 1).toString()
            status.setText(if (done) stepDone[i] else stepSubtitles[i])
            status.setTextColor(if (done) pal.success else pal.sub)
        }
    }

    // ---------------------------------------------------------------- componentes

    private fun label(textRes: Int, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            setText(textRes)
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
        }

    private fun sectionTitle(textRes: Int) = label(textRes, 12f, pal.sub).apply {
        isAllCaps = true
        letterSpacing = 0.06f
        setPadding(dp(4), dp(28), 0, dp(8))
    }

    private fun card(vararg rows: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = rounded(pal.card, 16)
        rows.forEachIndexed { i, row ->
            if (i > 0) addView(divider())
            addView(row)
        }
    }

    /** Contenedor con margen interior para controles dentro de una tarjeta. */
    private fun box(vararg views: View) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(12), dp(12), dp(12), dp(12))
        views.forEach { addView(it) }
    }

    private fun divider() = View(this).apply {
        setBackgroundColor(pal.divider)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1).apply {
            marginStart = dp(16)
        }
    }

    private fun stepRow(index: Int, titleRes: Int, onClick: () -> Unit): View {
        val badge = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { marginEnd = dp(14) }
            background = circle(pal.accent)
            text = (index + 1).toString()
        }
        val status = label(stepSubtitles[index], 13f, pal.sub)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(label(titleRes, 17f, pal.text))
            addView(status)
        }
        val chevron = TextView(this).apply {
            text = "›"
            textSize = 26f
            setTextColor(pal.sub)
        }
        badges.add(badge)
        statuses.add(status)

        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            addView(badge)
            addView(column)
            addView(chevron)
            isClickable = true
            foreground = ripple()
            setOnClickListener { onClick() }
        }
    }

    private fun toggleRow(titleRes: Int, subRes: Int, checked: Boolean, onChange: (Boolean) -> Unit): View {
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(label(titleRes, 17f, pal.text))
            addView(label(subRes, 13f, pal.sub))
        }
        val toggle = SwitchCompat(this).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, value -> onChange(value) }
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            addView(column)
            addView(toggle)
        }
    }

    /** Selector segmentado estilo iOS. */
    private fun <T> segmented(
        options: List<Pair<Int, T>>,
        selected: T,
        onSelect: (T) -> Unit,
    ): LinearLayout {
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(pal.track, 12)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }
        val segments = mutableListOf<Pair<TextView, T>>()

        fun render(current: T) {
            segments.forEach { (view, value) ->
                val on = value == current
                view.background = if (on) rounded(pal.accent, 10) else null
                view.setTextColor(if (on) Color.WHITE else pal.text)
            }
        }

        options.forEach { (textRes, value) ->
            val segment = TextView(this).apply {
                setText(textRes)
                gravity = Gravity.CENTER
                textSize = 14f
                setPadding(dp(4), dp(10), dp(4), dp(10))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    render(value)
                    onSelect(value)
                }
            }
            segments.add(segment to value)
            track.addView(segment)
        }
        render(selected)
        return track
    }

    // ---------------------------------------------------------------- utilidades

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun circle(color: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(color)
    }

    private fun ripple(): Drawable? {
        val value = TypedValue()
        theme.resolveAttribute(android.R.attr.selectableItemBackground, value, true)
        return getDrawable(value.resourceId)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
