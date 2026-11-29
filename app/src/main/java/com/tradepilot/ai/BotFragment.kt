package com.tradepilot.ai

import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.CompoundButton
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.slider.Slider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

object ChatStore {
    val history = ArrayList<Pair<String, String>>()
}

class BotFragment : Fragment(R.layout.fragment_bot) {

    private val ui = { render() }
    private lateinit var root: View
    private var sending: Job? = null
    private val prefs get() = Paper.prefs

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        root = v
        val svBot = v.findViewById<View>(R.id.sv_bot)
        val llAi = v.findViewById<View>(R.id.ll_ai)
        val tg = v.findViewById<MaterialButtonToggleGroup>(R.id.tg_mode)
        tg.addOnButtonCheckedListener { _, id, checked ->
            if (checked) {
                svBot.isVisible = id == R.id.btn_mode_bot
                llAi.isVisible = id == R.id.btn_mode_ai
            }
        }
        tg.check(R.id.btn_mode_bot)
        setupBot(v)
        setupAi(v)
    }

    override fun onStart() {
        super.onStart()
        Bus.add(ui)
        render()
    }

    override fun onStop() {
        Bus.remove(ui)
        super.onStop()
    }

    // ---------------------------------------------------------------- bot
    private fun setupBot(v: View) {
        val boxes = mapOf(R.id.cb_btc to "BTCUSDT", R.id.cb_eth to "ETHUSDT", R.id.cb_sol to "SOLUSDT",
            R.id.cb_bnb to "BNBUSDT", R.id.cb_xrp to "XRPUSDT")
        for ((id, sym) in boxes) {
            v.findViewById<CompoundButton>(id).apply {
                isChecked = sym in prefs.pairs
                setOnCheckedChangeListener { _, on -> prefs.pairs = if (on) prefs.pairs + sym else prefs.pairs - sym }
            }
        }

        val rg = v.findViewById<RadioGroup>(R.id.rg_strategy)
        rg.check(when (prefs.strategy) {
            Strategy.TREND -> R.id.rb_trend
            Strategy.REVERSION -> R.id.rb_reversion
            else -> R.id.rb_composite
        })
        rg.setOnCheckedChangeListener { _, id ->
            prefs.strategy = when (id) {
                R.id.rb_trend -> Strategy.TREND
                R.id.rb_reversion -> Strategy.REVERSION
                else -> Strategy.COMPOSITE
            }
        }

        fun slider(sliderId: Int, labelId: Int, resId: Int, initial: Double, unit: String, apply: (Double) -> Unit) {
            val s = v.findViewById<Slider>(sliderId)
            val t = v.findViewById<TextView>(labelId)
            s.value = initial.toFloat().coerceIn(s.valueFrom, s.valueTo)
            fun label(x: Float) { t.text = getString(resId, x.toString().removeSuffix(".0") + unit) }
            label(s.value)
            s.addOnChangeListener { _, value, fromUser ->
                label(value)
                if (fromUser) apply(value.toDouble())
            }
        }
        slider(R.id.sl_position, R.id.tv_position, R.string.risk_position, prefs.positionPct, "%") { prefs.positionPct = it }
        slider(R.id.sl_maxopen, R.id.tv_maxopen, R.string.risk_maxopen, prefs.maxOpen.toDouble(), "") { prefs.maxOpen = it.toInt() }
        slider(R.id.sl_sl, R.id.tv_sl, R.string.risk_sl, prefs.stopLossPct, "%") { prefs.stopLossPct = it }
        slider(R.id.sl_tp, R.id.tv_tp, R.string.risk_tp, prefs.takeProfitPct, "%") { prefs.takeProfitPct = it }
        slider(R.id.sl_daily, R.id.tv_daily, R.string.risk_daily, prefs.dailyLossPct, "%") { prefs.dailyLossPct = it }

        v.findViewById<View>(R.id.btn_start).setOnClickListener { TradingBot.start()?.let { toast(it) } }
        v.findViewById<View>(R.id.btn_pause).setOnClickListener { TradingBot.pause() }
        v.findViewById<View>(R.id.btn_stop).setOnClickListener { TradingBot.stop() }
        v.findViewById<View>(R.id.btn_emergency).setOnClickListener {
            if (prefs.emergency) {
                prefs.emergency = false
                TradingBot.log(getString(R.string.log_cleared))
            } else {
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.emergency_stop)
                    .setMessage(R.string.emergency_confirm)
                    .setPositiveButton(R.string.emergency_stop) { _, _ -> TradingBot.emergencyStop() }
                    .setNegativeButton(android.R.string.cancel, null)
                    .show()
            }
        }
    }

    private fun render() {
        val v = view ?: return
        val state = TradingBot.state
        v.findViewById<TextView>(R.id.tv_bot_status).text = getString(R.string.bot_status, botStateLabel(state))
        val pnl = Paper.dailyPnl()
        v.findViewById<TextView>(R.id.tv_bot_detail).text = getString(R.string.bot_detail,
            Paper.db.positions().size, prefs.maxOpen, pnl.signedUsd(), Paper.dailyLossLimitUsd().usd()) +
            if (prefs.emergency) "\n" + getString(R.string.emergency_active) else ""
        v.findViewById<MaterialButton>(R.id.btn_start).isEnabled = state != BotState.RUNNING
        v.findViewById<MaterialButton>(R.id.btn_pause).isEnabled = state == BotState.RUNNING
        v.findViewById<MaterialButton>(R.id.btn_stop).isEnabled = state != BotState.STOPPED
        v.findViewById<MaterialButton>(R.id.btn_emergency).setText(if (prefs.emergency) R.string.clear_emergency else R.string.emergency_stop)
        val log = TradingBot.logLines()
        v.findViewById<TextView>(R.id.tv_log).text = if (log.isEmpty()) getString(R.string.bot_log_empty) else log.take(30).joinToString("\n")
    }

    // ---------------------------------------------------------------- AI assistant
    private fun dp(x: Int) = (x * resources.displayMetrics.density).toInt()

    private fun addBubble(text: String, user: Boolean): TextView {
        val ll = root.findViewById<LinearLayout>(R.id.ll_chat)
        val tv = TextView(requireContext()).apply {
            this.text = text
            setTextColor(ContextCompat.getColor(context, if (user) R.color.tp_on_green else R.color.tp_text))
            setBackgroundResource(if (user) R.drawable.bg_bubble_user else R.drawable.bg_bubble_ai)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            maxWidth = (resources.displayMetrics.widthPixels * 0.82).toInt()
            if (!user) setTextIsSelectable(true)
        }
        val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            gravity = if (user) Gravity.END else Gravity.START
            bottomMargin = dp(8)
            topMargin = dp(4)
        }
        ll.addView(tv, lp)
        val sv = root.findViewById<ScrollView>(R.id.sv_chat)
        sv.post { sv.fullScroll(View.FOCUS_DOWN) }
        return tv
    }

    private fun setupAi(v: View) {
        addBubble(getString(R.string.ai_welcome), false)
        for ((role, text) in ChatStore.history) addBubble(text, role == "user")

        val et = v.findViewById<EditText>(R.id.et_msg)
        v.findViewById<View>(R.id.btn_send).setOnClickListener { send(et.text.toString().trim(), et) }
        et.setOnEditorActionListener { _, _, _ -> send(et.text.toString().trim(), et); true }
        mapOf(R.id.p_btc to R.string.q_btc, R.id.p_eth to R.string.q_eth, R.id.p_trends to R.string.q_trends,
            R.id.p_signals to R.string.q_signals, R.id.p_compare to R.string.q_compare).forEach { (id, res) ->
            v.findViewById<View>(id).setOnClickListener { send(getString(res), et) }
        }
    }

    private fun send(text: String, et: EditText) {
        if (text.isBlank() || sending?.isActive == true) return
        et.setText("")
        addBubble(text, true)
        ChatStore.history.add("user" to text)
        val thinking = addBubble(getString(R.string.thinking), false)
        sending = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val ctx = AiClient.marketContext()
                val reply = AiClient.chat(ChatStore.history.takeLast(10), ctx)
                ChatStore.history.add("assistant" to reply)
                thinking.text = reply
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ChatStore.history.removeAt(ChatStore.history.size - 1) // drop the unanswered question
                thinking.text = getString(R.string.ai_error, e.message ?: "")
            }
            root.findViewById<ScrollView>(R.id.sv_chat).post { root.findViewById<ScrollView>(R.id.sv_chat).fullScroll(View.FOCUS_DOWN) }
        }
    }
}
