package com.example.simplekeyboard

import android.content.res.ColorStateList
import android.graphics.Color
import android.inputmethodservice.InputMethodService
import android.view.ContextThemeWrapper
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.MaterialColors
import com.google.android.material.R as MaterialR

private const val TOTAL_WEIGHT = 10f   // every row is laid out to this total width
private const val SIDE_WEIGHT = 1.5f   // width of shift / backspace keys

class SimpleKeyboardService : InputMethodService() {

    private enum class Mode { LETTERS, SYMBOLS, EMOJI }
    private enum class Style { LETTER, SPECIAL, ACCENT }

    private var mode = Mode.LETTERS
    private var shifted = false
    private var capsLock = false
    private var emojiCategory = 0
    private var keyboardHeightDp = KeyboardPrefs.DEFAULT_HEIGHT_DP

    // Total height is split across four key rows: 12dp is root padding, 6dp per row is key margin.
    private fun keyHeightDp(): Int = (keyboardHeightDp - 12) / 4 - 6

    private lateinit var root: LinearLayout

    // Material 3 theme; DynamicColors applies wallpaper-based colors on Android 12+.
    private val themed by lazy {
        DynamicColors.wrapContextIfAvailable(
            ContextThemeWrapper(this, R.style.Theme_SimpleKeyboard)
        )
    }

    private val letterRows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
    // AUTO-REPAIR: disabled -- unresolved reference '_' (was: private val symbolRows = listOf("1234567890", "@#$_&-+()/", "*\"':;!?,."))

    override fun onCreateInputView(): View {
        root = LinearLayout(themed).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(themeColor(MaterialR.attr.colorSurfaceVariant))
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }
        keyboardHeightDp = KeyboardPrefs.getHeightDp(this)
        render()
        return root
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        mode = Mode.LETTERS
        shifted = false
        capsLock = false
        keyboardHeightDp = KeyboardPrefs.getHeightDp(this)
        if (::root.isInitialized) render()
    }

    // ---------- Rendering ----------

    private fun render() {
        root.removeAllViews()
        if (mode == Mode.EMOJI) root.addView(buildEmojiPanel()) else buildKeyboard()
    }

    private fun buildKeyboard() {
        val rows = if (mode == Mode.LETTERS) letterRows else symbolRows

        rows.forEachIndexed { index, row ->
            val line = newRow()
            val hasSideKeys = index == 2
            val letterWeight = if (hasSideKeys) {
                (TOTAL_WEIGHT - SIDE_WEIGHT * 2) / row.length
            } else {
                TOTAL_WEIGHT / row.length
            }

            if (hasSideKeys) {
                if (mode == Mode.LETTERS) {
                    line.addView(key(shiftLabel(), SIDE_WEIGHT, Style.SPECIAL) { toggleShift() })
                } else {
                    line.addView(spacer(SIDE_WEIGHT))
                }
            }

            row.forEach { ch ->
                line.addView(key(displayChar(ch), letterWeight, Style.LETTER) { typeLetter(ch) })
            }

            if (hasSideKeys) {
                line.addView(key("⌫", SIDE_WEIGHT, Style.SPECIAL) { deleteChar() })
            }
            root.addView(line)
        }

        val bottom = newRow()
        bottom.addView(
            key(if (mode == Mode.LETTERS) "?123" else "ABC", 1.5f, Style.SPECIAL) { toggleSymbols() }
        )
        bottom.addView(key("😀", 1f, Style.SPECIAL) { openEmoji() })
        bottom.addView(key(",", 1f, Style.LETTER) { commit(",") })
        bottom.addView(key("space", 4f, Style.LETTER) { commit(" ") })
        bottom.addView(key(".", 1f, Style.LETTER) { commit(".") })
        bottom.addView(key("⏎", 1.5f, Style.ACCENT) { performEnter() })
        root.addView(bottom)
    }

    private fun buildEmojiPanel(): View {
        val panel = LinearLayout(themed).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(keyboardHeightDp - 12)
            )
        }

        val grid = RecyclerView(themed).apply {
            layoutManager = GridLayoutManager(themed, 8)
            adapter = EmojiAdapter(EmojiData.categories[emojiCategory].emojis) { commit(it) }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
        }

        val tabRow = LinearLayout(themed).apply { orientation = LinearLayout.HORIZONTAL }
        EmojiData.categories.forEachIndexed { index, category ->
            tabRow.addView(
                key(category.icon, 1f, if (index == emojiCategory) Style.ACCENT else Style.SPECIAL) {
                    emojiCategory = index
                    render()
                }.fixedSize(44, 44)
            )
        }

        val tabs = HorizontalScrollView(themed).apply {
            isHorizontalScrollBarEnabled = false
            addView(tabRow)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val bar = LinearLayout(themed).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            addView(key("ABC", 1f, Style.SPECIAL) { closeEmoji() }.fixedSize(64, 44))
            addView(tabs)
            addView(key("⌫", 1f, Style.SPECIAL) { deleteChar() }.fixedSize(64, 44))
        }

        panel.addView(grid)
        panel.addView(bar)
        return panel
    }

    private fun newRow() = LinearLayout(themed).apply {
        orientation = LinearLayout.HORIZONTAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    private fun keyParams(weight: Float) = LinearLayout.LayoutParams(0, dp(keyHeightDp()), weight).apply {
        setMargins(dp(3), dp(3), dp(3), dp(3))
    }

    private fun key(label: String, weight: Float, style: Style, onClick: () -> Unit): MaterialButton =
        MaterialButton(themed).apply {
            text = label
            isAllCaps = false
            textSize = if (style == Style.LETTER) 20f else 16f

            val (background, foreground) = when (style) {
                Style.LETTER -> themeColor(MaterialR.attr.colorSurface) to
                        themeColor(MaterialR.attr.colorOnSurface)
                Style.SPECIAL -> themeColor(MaterialR.attr.colorSecondaryContainer) to
                        themeColor(MaterialR.attr.colorOnSecondaryContainer)
                Style.ACCENT -> themeColor(MaterialR.attr.colorPrimary) to
                        themeColor(MaterialR.attr.colorOnPrimary)
            }
            backgroundTintList = ColorStateList.valueOf(background)
            setTextColor(foreground)

            cornerRadius = dp(12)
            insetTop = 0
            insetBottom = 0
            minHeight = 0
            minWidth = 0
            setPadding(0, 0, 0, 0)
            layoutParams = keyParams(weight)
            setOnClickListener { onClick() }
        }

    private fun spacer(weight: Float) = View(themed).apply { layoutParams = keyParams(weight) }

    private fun <T : View> T.fixedSize(widthDp: Int, heightDp: Int): T = apply {
        layoutParams = LinearLayout.LayoutParams(dp(widthDp), dp(heightDp))
    }

    private fun themeColor(attr: Int): Int = MaterialColors.getColor(themed, attr, Color.GRAY)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // ---------- Labels ----------

    private fun shiftLabel() = if (capsLock) "⇪" else "⇧"

    private fun displayChar(ch: Char): String =
        if (mode == Mode.LETTERS && shifted) ch.uppercaseChar().toString() else ch.toString()

    // ---------- Actions ----------

    private fun commit(text: CharSequence) {
        currentInputConnection?.commitText(text, 1)
    }

    private fun typeLetter(ch: Char) {
        commit(displayChar(ch))
        // One-shot shift turns off after a single letter; caps lock stays on.
        if (shifted && !capsLock) {
            shifted = false
            render()
        }
    }

    private fun toggleShift() {
        when {
            capsLock -> {
                capsLock = false
                shifted = false
            }
            shifted -> capsLock = true   // second tap enables caps lock
            else -> shifted = true
        }
        render()
    }

    private fun toggleSymbols() {
        mode = if (mode == Mode.SYMBOLS) Mode.LETTERS else Mode.SYMBOLS
        shifted = false
        capsLock = false
        render()
    }

    private fun openEmoji() {
        mode = Mode.EMOJI
        render()
    }

    private fun closeEmoji() {
        mode = Mode.LETTERS
        render()
    }

    private fun deleteChar() {
        currentInputConnection?.deleteSurroundingText(1, 0)
    }

    private fun performEnter() {
        val info = currentInputEditorInfo
        val imeOptions = info?.imeOptions ?: 0
        val action = imeOptions and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0

        if (!noEnterAction &&
            action != EditorInfo.IME_ACTION_NONE &&
            action != EditorInfo.IME_ACTION_UNSPECIFIED
        ) {
            currentInputConnection?.performEditorAction(action)
        } else {
            sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
        }
    }
}
