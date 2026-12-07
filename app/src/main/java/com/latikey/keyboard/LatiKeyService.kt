package com.latikey.keyboard

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.text.InputType
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import com.latikey.keyboard.data.KeyHeight
import com.latikey.keyboard.data.KeyboardPrefs
import com.latikey.keyboard.data.WordDictionary
import com.latikey.keyboard.theme.KeyKind
import com.latikey.keyboard.theme.KeyboardTheme

/**
 * Servicio del teclado. Todo ocurre en el dispositivo:
 * las pulsaciones nunca salen del teléfono.
 */
class LatiKeyService : InputMethodService() {

    private enum class Layer { LETTERS, SYMBOLS }
    private enum class ShiftState { OFF, ONCE, LOCKED }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: KeyboardPrefs
    private lateinit var dictionary: WordDictionary
    private var kbTheme: KeyboardTheme = KeyboardTheme.DARK

    private var rootView: View? = null
    private var keysContainer: LinearLayout? = null
    private var suggestionBar: View? = null
    private var suggestionViews: List<TextView> = emptyList()
    private var dividerViews: List<View> = emptyList()
    private var suggestionsEnabled = false
    private var hapticsEnabled = true
    private var rowHeightDp = KeyHeight.NORMAL.dp

    private var layer = Layer.LETTERS
    private var shift = ShiftState.OFF
    private var lastShiftTap = 0L

    private val textKeys = mutableListOf<Pair<Button, TextKey>>()
    private var shiftButton: ImageView? = null
    private var popup: PopupWindow? = null

    private val repeatDelete = object : Runnable {
        override fun run() {
            deleteBackward()
            handler.postDelayed(this, 50)
        }
    }

    // ---------------------------------------------------------------- ciclo de vida

    override fun onCreate() {
        super.onCreate()
        prefs = KeyboardPrefs(this)
        dictionary = WordDictionary(this)
    }

    override fun onCreateInputView(): View {
        val view = layoutInflater.inflate(R.layout.keyboard_view, null)
        rootView = view
        keysContainer = view.findViewById(R.id.keys_container)
        suggestionBar = view.findViewById(R.id.suggestion_bar)

        suggestionViews = listOf(R.id.suggestion_1, R.id.suggestion_2, R.id.suggestion_3).map { id ->
            view.findViewById<TextView>(id).also { tv ->
                tv.setOnClickListener { v ->
                    haptic(v)
                    (v.tag as? String)?.let { applySuggestion(it) }
                }
            }
        }
        dividerViews = listOf(R.id.divider_1, R.id.divider_2).map { view.findViewById<View>(it) }

        applyTheme(force = true)
        return view
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (keysContainer == null) return

        applyTheme(force = false)
        loadPreferences()
        suggestionsEnabled = prefs.suggestionsEnabled && computeSuggestionsEnabled(info)

        if (!restarting) {
            val cls = (info?.inputType ?: 0) and InputType.TYPE_MASK_CLASS
            val numeric = cls == InputType.TYPE_CLASS_NUMBER || cls == InputType.TYPE_CLASS_PHONE
            shift = ShiftState.OFF
            showLayer(if (numeric) Layer.SYMBOLS else Layer.LETTERS)
        }
        refreshAutoCapitalization()
        updateSuggestions()
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int,
    ) {
        super.onUpdateSelection(
            oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd,
        )
        if (keysContainer == null) return
        refreshAutoCapitalization()
        updateSuggestions()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        dismissPopup()
        handler.removeCallbacks(repeatDelete)
        super.onFinishInputView(finishingInput)
    }

    // ---------------------------------------------------------------- tema, cristal y desenfoque

    private fun applyTheme(force: Boolean) {
        val newTheme = KeyboardTheme.resolve(this, prefs.themeMode, prefs.glassEffect, blurSupported())
        if (!force && newTheme == kbTheme) return
        kbTheme = newTheme

        rootView?.background = GradientDrawable().apply {
            setColor(kbTheme.background)
            val r = dp(18).toFloat()
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            if (kbTheme.glass) setStroke(hairline(), kbTheme.stroke)
        }
        suggestionViews.forEach { it.setTextColor(kbTheme.suggestionText) }
        dividerViews.forEach { it.setBackgroundColor(kbTheme.divider) }

        applyWindowEffects(kbTheme.blur)
        showLayer(layer)
    }

    /** El desenfoque del fondo requiere Android 12+ y que el sistema lo tenga activado. */
    private fun blurSupported(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return runCatching {
            (getSystemService(Context.WINDOW_SERVICE) as WindowManager).isCrossWindowBlurEnabled
        }.getOrDefault(false)
    }

    /** Ventana translúcida (para que se vea el fondo redondeado) y, si procede, desenfoque. */
    private fun applyWindowEffects(blur: Boolean) {
        val w = window?.window ?: return
        runCatching {
            w.setFormat(PixelFormat.TRANSLUCENT)
            w.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                w.setBackgroundBlurRadius(if (blur) dp(40) else 0)
            }
        }
    }

    /** Lee los ajustes guardados cada vez que se abre el teclado. */
    private fun loadPreferences() {
        hapticsEnabled = prefs.haptics
        suggestionBar?.visibility = if (prefs.suggestionsEnabled) View.VISIBLE else View.GONE
        val newHeight = prefs.keyHeight.dp
        if (newHeight != rowHeightDp) {
            rowHeightDp = newHeight
            showLayer(layer)
        }
    }

    private fun haptic(v: View) {
        if (hapticsEnabled) v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    private fun keyBackground(kind: KeyKind) =
        kbTheme.keyBackground(kind, dp(9).toFloat(), hairline())

    // ---------------------------------------------------------------- construcción de teclas

    private fun showLayer(newLayer: Layer) {
        val container = keysContainer ?: return
        dismissPopup()
        layer = newLayer
        container.removeAllViews()
        textKeys.clear()
        shiftButton = null

        val rows = if (layer == Layer.LETTERS) KeyboardLayouts.letters else KeyboardLayouts.symbols
        rows.forEach { row -> container.addView(buildRow(row)) }
        updateShiftUi()

        // Transición suave entre capas
        container.alpha = 0f
        container.animate().alpha(1f).setDuration(120).start()
    }

    private fun buildRow(row: List<KeySpec>): LinearLayout =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(rowHeightDp),
            )
            row.forEach { spec -> addView(buildKey(spec)) }
        }

    private fun styledButton(): Button =
        Button(this).apply {
            isAllCaps = false
            setTextColor(kbTheme.keyText)
            textSize = 22f
            minWidth = 0
            minHeight = 0
            minimumWidth = 0
            minimumHeight = 0
            includeFontPadding = false
            setPadding(0, 0, 0, 0)
            stateListAnimator = null
        }

    private fun buildKey(spec: KeySpec): View {
        val view: View = when (spec) {
            is TextKey -> buildTextKey(spec)
            is ActionKey ->
                if (iconFor(spec.action) != 0) buildIconKey(spec) else buildLabelKey(spec)
        }
        view.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, spec.weight)
            .apply { setMargins(dp(3), dp(4), dp(3), dp(4)) }

        if (spec !is ActionKey || spec.action != KeyAction.DELETE) attachPressAnimation(view)
        return view
    }

    private fun buildTextKey(spec: TextKey): Button {
        val button = styledButton().apply {
            text = labelFor(spec)
            background = keyBackground(KeyKind.NORMAL)
        }
        textKeys.add(button to spec)
        button.setOnClickListener {
            haptic(it)
            typeText(labelFor(spec))
        }
        if (spec.alternates.isNotEmpty()) {
            button.setOnLongClickListener {
                showAlternates(button, spec)
                true
            }
        }
        return button
    }

    /** Teclas con texto: 123, ABC y la barra espaciadora. */
    private fun buildLabelKey(spec: ActionKey): Button {
        val isSpace = spec.action == KeyAction.SPACE
        val button = styledButton().apply {
            text = spec.label
            textSize = if (isSpace) 13f else 16f
            setTextColor(if (isSpace) kbTheme.suggestionText else kbTheme.keyText)
            background = keyBackground(if (isSpace) KeyKind.NORMAL else KeyKind.FUNCTION)
        }
        bindAction(button, spec.action)
        return button
    }

    /** Teclas con icono dibujado (sin emojis): mayúsculas, borrar e intro. */
    private fun buildIconKey(spec: ActionKey): ImageView {
        val icon = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER
            setImageResource(iconFor(spec.action))
            imageTintList = ColorStateList.valueOf(kbTheme.keyText)
            background = keyBackground(KeyKind.FUNCTION)
            isClickable = true
            contentDescription = when (spec.action) {
                KeyAction.SHIFT -> "Mayúsculas"
                KeyAction.DELETE -> "Borrar"
                else -> "Intro"
            }
        }
        bindAction(icon, spec.action)
        return icon
    }

    private fun iconFor(action: KeyAction): Int = when (action) {
        KeyAction.SHIFT -> shiftIcon()
        KeyAction.DELETE -> R.drawable.ic_backspace
        KeyAction.ENTER -> R.drawable.ic_return
        else -> 0
    }

    private fun shiftIcon(): Int = when (shift) {
        ShiftState.OFF -> R.drawable.ic_shift
        ShiftState.ONCE -> R.drawable.ic_shift_filled
        ShiftState.LOCKED -> R.drawable.ic_caps_lock
    }

    private fun bindAction(view: View, action: KeyAction) {
        when (action) {
            KeyAction.DELETE -> {
                view.setOnTouchListener { v, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            v.isPressed = true
                            animatePress(v, true)
                            haptic(v)
                            dismissPopup()
                            deleteBackward()
                            handler.postDelayed(repeatDelete, 400)
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            v.isPressed = false
                            animatePress(v, false)
                            handler.removeCallbacks(repeatDelete)
                        }
                    }
                    true
                }
            }

            KeyAction.SHIFT -> {
                shiftButton = view as? ImageView
                view.setOnClickListener {
                    haptic(it)
                    val now = SystemClock.uptimeMillis()
                    val next = when (shift) {
                        ShiftState.OFF -> ShiftState.ONCE
                        ShiftState.ONCE ->
                            if (now - lastShiftTap < DOUBLE_TAP_MS) ShiftState.LOCKED else ShiftState.OFF
                        ShiftState.LOCKED -> ShiftState.OFF
                    }
                    lastShiftTap = now
                    setShift(next)
                }
            }

            KeyAction.SPACE -> {
                view.setOnClickListener {
                    haptic(it)
                    typeText(" ")
                }
                // Pulsación larga en la barra espaciadora: cambiar de teclado
                view.setOnLongClickListener {
                    haptic(it)
                    (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showInputMethodPicker()
                    true
                }
            }

            KeyAction.ENTER -> view.setOnClickListener {
                haptic(it)
                dismissPopup()
                handleEnter()
            }

            KeyAction.TO_SYMBOLS -> view.setOnClickListener { showLayer(Layer.SYMBOLS) }
            KeyAction.TO_LETTERS -> view.setOnClickListener { showLayer(Layer.LETTERS) }
        }
    }

    // ---------------------------------------------------------------- animaciones

    private fun animatePress(v: View, pressed: Boolean) {
        val scale = if (pressed) 0.92f else 1f
        v.animate().cancel()
        v.animate()
            .scaleX(scale)
            .scaleY(scale)
            .setDuration(if (pressed) 60L else 140L)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    /** La tecla se hunde un poco al tocarla y vuelve suavemente al soltarla. */
    private fun attachPressAnimation(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> animatePress(v, true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> animatePress(v, false)
            }
            false
        }
    }

    // ---------------------------------------------------------------- mayúsculas

    private fun labelFor(key: TextKey): String =
        if (layer == Layer.LETTERS && shift != ShiftState.OFF) key.text.uppercase() else key.text

    private fun setShift(state: ShiftState) {
        shift = state
        updateShiftUi()
    }

    private fun updateShiftUi() {
        textKeys.forEach { (button, key) -> button.text = labelFor(key) }
        shiftButton?.let { b ->
            b.setImageResource(shiftIcon())
            if (shift == ShiftState.OFF) {
                b.background = keyBackground(KeyKind.FUNCTION)
                b.imageTintList = ColorStateList.valueOf(kbTheme.keyText)
            } else {
                b.background = keyBackground(KeyKind.ACTIVE)
                b.imageTintList = ColorStateList.valueOf(kbTheme.activeIcon)
            }
        }
    }

    /** Activa la mayúscula al empezar una frase, según el campo de texto. */
    private fun refreshAutoCapitalization() {
        if (shift == ShiftState.LOCKED) return
        val info = currentInputEditorInfo ?: return
        val ic = currentInputConnection ?: return
        val caps = if (info.inputType != InputType.TYPE_NULL) ic.getCursorCapsMode(info.inputType) else 0
        val target = if (caps != 0) ShiftState.ONCE else ShiftState.OFF
        if (target != shift) setShift(target)
    }

    // ---------------------------------------------------------------- sugerencias

    private fun computeSuggestionsEnabled(info: EditorInfo?): Boolean {
        val type = info?.inputType ?: return false
        if ((type and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false
        if ((type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) != 0) return false
        val variation = type and InputType.TYPE_MASK_VARIATION
        return variation !in setOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI,
        )
    }

    /** Letras que hay justo antes del cursor (la palabra que se está escribiendo). */
    private fun currentWordPrefix(): String {
        val before = currentInputConnection?.getTextBeforeCursor(32, 0)?.toString() ?: return ""
        var i = before.length
        while (i > 0 && before[i - 1].isLetter()) i--
        return before.substring(i)
    }

    private fun matchCase(word: String, prefix: String): String = when {
        prefix.length > 1 && prefix.all { it.isUpperCase() } -> word.uppercase()
        prefix.isNotEmpty() && prefix.first().isUpperCase() -> word.replaceFirstChar { it.uppercase() }
        else -> word
    }

    private fun updateSuggestions() {
        val prefix = if (suggestionsEnabled) currentWordPrefix() else ""
        val found = if (prefix.isEmpty()) {
            emptyList()
        } else {
            dictionary.suggest(prefix, suggestionViews.size).map { matchCase(it, prefix) }
        }
        suggestionViews.forEachIndexed { i, tv ->
            val word = found.getOrNull(i)
            tv.text = word.orEmpty()
            tv.tag = word
            tv.isClickable = word != null
        }
    }

    private fun applySuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val prefix = currentWordPrefix()
        ic.beginBatchEdit()
        if (prefix.isNotEmpty()) ic.deleteSurroundingText(prefix.length, 0)
        ic.commitText("$word ", 1)
        ic.endBatchEdit()
        if (shift == ShiftState.ONCE) setShift(ShiftState.OFF)
        refreshAutoCapitalization()
        updateSuggestions()
    }

    // ---------------------------------------------------------------- escritura

    private fun typeText(text: String) {
        dismissPopup()
        currentInputConnection?.commitText(text, 1)
        if (shift == ShiftState.ONCE) setShift(ShiftState.OFF)
        refreshAutoCapitalization()
        updateSuggestions()
    }

    private fun deleteBackward() {
        val ic = currentInputConnection ?: return
        if (ic.getSelectedText(0).isNullOrEmpty()) {
            sendKey(KeyEvent.KEYCODE_DEL)
        } else {
            ic.commitText("", 1)
        }
        refreshAutoCapitalization()
        updateSuggestions()
    }

    private fun handleEnter() {
        val ic = currentInputConnection ?: return
        val info = currentInputEditorInfo
        val options = info?.imeOptions ?: 0
        val action = options and EditorInfo.IME_MASK_ACTION
        val noEnterAction = (options and EditorInfo.IME_FLAG_NO_ENTER_ACTION) != 0
        val hasAction = action != EditorInfo.IME_ACTION_NONE &&
            action != EditorInfo.IME_ACTION_UNSPECIFIED

        if (info != null && !noEnterAction && hasAction) {
            ic.performEditorAction(action)
        } else {
            sendKey(KeyEvent.KEYCODE_ENTER)
        }
    }

    private fun sendKey(keyCode: Int) {
        val ic = currentInputConnection ?: return
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    }

    // ---------------------------------------------------------------- acentos (pulsación larga)

    private fun showAlternates(anchor: View, key: TextKey) {
        dismissPopup()

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                setColor(kbTheme.popupBackground)
                cornerRadius = dp(12).toFloat()
            }
        }

        key.alternates.forEach { alt ->
            val label = if (layer == Layer.LETTERS && shift != ShiftState.OFF) alt.uppercase() else alt
            val altButton = styledButton().apply {
                text = label
                background = keyBackground(KeyKind.NORMAL)
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(48))
                    .apply { setMargins(dp(2), dp(2), dp(2), dp(2)) }
                setOnClickListener {
                    haptic(it)
                    typeText(label)
                }
            }
            row.addView(altButton)
        }

        val window = PopupWindow(
            row,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
        ).apply { isOutsideTouchable = true }

        popup = window
        window.showAsDropDown(anchor, 0, -(anchor.height + dp(60)))
    }

    private fun dismissPopup() {
        popup?.dismiss()
        popup = null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    /** Grosor de línea fino (aprox. 0,75 dp) para los bordes de cristal. */
    private fun hairline(): Int = maxOf(1, (resources.displayMetrics.density * 0.75f).toInt())

    private companion object {
        const val DOUBLE_TAP_MS = 350L
    }
}
