package com.faris.island.ai

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.AccelerateInterpolator
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.faris.island.IslandApplication
import com.faris.island.core.IslandBus
import com.faris.island.data.IslandSettings
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.cancel

/**
 * Dedicated typing Activity. Overlay windows cannot host a reliable IME; this one can.
 * The card is pinned to the bottom and lifts above the soft keyboard via window insets.
 */
class AiComposerActivity : Activity() {

    private lateinit var edit: EditText
    private lateinit var card: LinearLayout
    private lateinit var cardLp: FrameLayout.LayoutParams

    /**
     * STAGE224 (temuan audit): scope milik activity untuk jalur kirim saat settings belum siap.
     * Scope ad-hoc lama tidak pernah dibatalkan; yang ini dibatalkan di [onDestroy].
     */
    private val sendScope = kotlinx.coroutines.CoroutineScope(
        kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Main.immediate
    )

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Dibuka dari overlay, window sering belum punya fokus saat onCreate: kursor dan keyboard
        // baru bisa aktif setelah window benar-benar mendapat fokus.
        if (hasFocus && ::edit.isInitialized) {
            edit.requestFocus()
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(edit, InputMethodManager.SHOW_FORCED)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Window harus bisa menerima fokus dan input; overlay Island tidak boleh memblokirnya.
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)
        window.setSoftInputMode(
            android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
        super.onCreate(savedInstanceState)
        if (!com.faris.island.security.AccessGate.isUnlocked()) { finish(); return }
        IslandBus.setAiTyping(true)
        // The panel behind would collide with this card and the keyboard; hide it while typing.
        com.faris.island.service.IslandAccessibilityService.setOverlayHidden(true)

        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(true)
        }
        // The composer window is only as tall as its card, with no full-screen dim, in every mode.
        // Tap outside closes it.
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        window.setGravity(Gravity.BOTTOM)
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        setFinishOnTouchOutside(true)

        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.TRANSPARENT)
            fitsSystemWindows = true
        }

        card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#F2141418"))
                cornerRadius = 18 * density
                setStroke(dp(1), Color.parseColor("#22FFFFFF"))
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            elevation = 10 * density
        }

        card.addView(TextView(this).apply {
            text = com.faris.island.core.Lang.t("Tulis perintah AI")
            setTextColor(Color.parseColor("#FFECECF1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, 0, 0, dp(8))
        })

        val counterView = TextView(this).apply {
            text = "0"
            setTextColor(Color.parseColor("#FF8B8B9A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
        }

        edit = EditText(this).apply {
            hint = intent.getStringExtra(EXTRA_HINT) ?: "Tanya apa saja…"
            setHintTextColor(Color.parseColor("#FF8B8B9A"))
            setTextColor(Color.parseColor("#FFECECF1"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setBackgroundColor(Color.parseColor("#FF1C1C22"))
            setPadding(dp(12), dp(12), dp(12), dp(12))
            minLines = 2
            maxLines = 6
            gravity = Gravity.TOP or Gravity.START
            // No TYPE_TEXT_FLAG_MULTI_LINE: with it, the keyboard turns Enter into a newline and the
            // Send action never fires. Plain text keeps the Send/Search key on the IME.
            inputType = InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            imeOptions = EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_FULLSCREEN
            setText(intent.getStringExtra(EXTRA_PREFILL).orEmpty())
            setSelection(text?.length ?: 0)
            setOnEditorActionListener { _, actionId, _ ->
                if (actionId == EditorInfo.IME_ACTION_SEND) {
                    submit(); true
                } else false
            }
            addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) {}
                override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    counterView.text = "${s?.length ?: 0}"
                }
            })
        }
        card.addView(
            edit,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
            setPadding(0, dp(10), 0, 0)
        }
        row.addView(counterView)
        row.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 0, 1f)
        })
        row.addView(TextView(this).apply {
            text = com.faris.island.core.Lang.t("Batal")
            setTextColor(Color.parseColor("#FF8B8B9A"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            setOnClickListener { finishQuiet() }
        })
        row.addView(TextView(this).apply {
            text = com.faris.island.core.Lang.t("Kirim")
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#FF7C5CFC"))
                cornerRadius = 12 * density
            }
            setPadding(dp(18), dp(10), dp(18), dp(10))
            setOnClickListener { submit() }
        })
        card.addView(row)

        cardLp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM
            leftMargin = dp(12)
            rightMargin = dp(12)
            bottomMargin = dp(12)
        }
        root.addView(card, cardLp)
        setContentView(root)

        // STAGE169: entrance — the card rises a short distance and fades in as one piece.
        // View-level animation only (no window animation, no blur, no extra layer): the system
        // animator-duration scale ("Remove animations") flattens this automatically.
        if (!com.faris.island.core.DeviceProfile.staticGlass) {
            card.translationY = dp(30).toFloat()
            card.alpha = 0f
            card.animate()
                .translationY(0f)
                .alpha(1f)
                .setDuration(230L)
                .setInterpolator(DecelerateInterpolator(1.1f))
                .start()
        }

        // Lift the card above the IME when insets change (resize is not enough on all OEMs).
        root.setOnApplyWindowInsetsListener { _, insets ->
            val imeBottom = if (Build.VERSION.SDK_INT >= 30) {
                insets.getInsets(WindowInsets.Type.ime()).bottom
            } else {
                @Suppress("DEPRECATION")
                insets.systemWindowInsetBottom
            }
            val nav = if (Build.VERSION.SDK_INT >= 30) {
                insets.getInsets(WindowInsets.Type.navigationBars()).bottom
            } else 0
            val lift = maxOf(imeBottom - nav, 0)
            cardLp.bottomMargin = dp(12) + lift
            card.layoutParams = cardLp
            insets
        }
        root.requestApplyInsets()

        edit.post {
            edit.requestFocus()
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(edit, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    override fun onDestroy() {
        // STAGE224: batalkan scope kirim milik activity (tidak ada coroutine yang tertinggal).
        sendScope.cancel()
        IslandBus.endExternalAi()
        com.faris.island.service.IslandAccessibilityService.setOverlayHidden(false)
        super.onDestroy()
    }

    private fun submit() {
        val text = edit.text?.toString().orEmpty().trim()
        if (text.isEmpty() && AiSession.pending.value.isEmpty()) {
            finishQuiet()
            return
        }
        val app = application as? IslandApplication
        // Never block the main thread. The in-memory snapshot is almost always ready; only a cold
        // start before the first read falls back to a short wait off the UI thread. The old
        // runBlocking froze the UI for up to 800 ms and then sent the request with EMPTY default
        // settings (no API key), which showed up as a confusing "key missing" error.
        val repo = app?.settingsRepository
        val ready = repo?.snapshot
        if (ready != null || repo == null) {
            AiSession.send(text, ready ?: IslandSettings())
        } else {
            sendScope.launch {
                val loaded = withTimeoutOrNull(3_000) { repo.settings.firstOrNull() }
                if (loaded != null) AiSession.send(text, loaded)
            }
        }
        finishQuiet()
    }

    private fun finishQuiet() {
        IslandBus.setAiTyping(true)
        finish()
    }

    /**
     * STAGE169: close animation for every path out of the composer (Batal, Kirim, tap di luar).
     * The card slides back down and fades out, then the activity really finishes. Overridden
     * finish() so setFinishOnTouchOutside(true) also gets the same motion. The animation is a
     * single ViewPropertyAnimator on the card layer — cheap, no blur, and automatically skipped
     * when the system "Remove animations" scale is zero or the static Low-End surface is active.
     */
    private var finishing = false

    override fun finish() {
        if (finishing || !::card.isInitialized) {
            finishing = true
            super.finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
            return
        }
        finishing = true
        val animateOut = !com.faris.island.core.DeviceProfile.staticGlass &&
            android.provider.Settings.Global.getFloat(
                contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) > 0f
        if (!animateOut) {
            super.finish()
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
            return
        }
        card.animate()
            .translationY(34f * resources.displayMetrics.density)
            .alpha(0f)
            .setDuration(190L)
            .setInterpolator(AccelerateInterpolator(0.9f))
            .withEndAction {
                super.finish()
                @Suppress("DEPRECATION")
                overridePendingTransition(0, 0)
            }
            .start()
    }

    companion object {
        const val EXTRA_HINT = "hint"
        const val EXTRA_PREFILL = "prefill"

        fun intent(
            context: android.content.Context,
            hint: String,
            prefill: String = ""
        ): Intent =
            Intent(context, AiComposerActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra(EXTRA_HINT, hint)
                .putExtra(EXTRA_PREFILL, prefill)
    }
}
