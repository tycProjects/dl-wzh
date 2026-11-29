package com.tradepilot.ai

import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.button.MaterialButtonToggleGroup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MarketsFragment : Fragment(R.layout.fragment_markets) {

    companion object {
        var pending: String? = null
    }

    private val ui = { render() }
    private var symbol = "BTCUSDT"
    private var interval = "15m"
    private var job: Job? = null
    private var analysis: Analysis? = null
    private lateinit var rows: CoinRows

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        pending?.let { symbol = it; pending = null }
        rows = CoinRows(v.findViewById(R.id.ll_pairs), Market.symbols) { select(it) }
        rows.selected = symbol

        val intervals = mapOf(R.id.i5m to "5m", R.id.i15m to "15m", R.id.i1h to "1h", R.id.i4h to "4h", R.id.i1d to "1d")
        val tg = v.findViewById<MaterialButtonToggleGroup>(R.id.tg_interval)
        tg.addOnButtonCheckedListener { _, id, checked ->
            if (checked) {
                interval = intervals[id] ?: "15m"
                restart()
            }
        }
        tg.check(R.id.i15m)

        v.findViewById<View>(R.id.btn_buy).setOnClickListener { toast(Paper.buy(symbol, Paper.str(R.string.reason_manual)).message) }
        v.findViewById<View>(R.id.btn_sell).setOnClickListener { toast(Paper.sell(symbol, Paper.str(R.string.reason_manual)).message) }
        v.findViewById<View>(R.id.tv_error).setOnClickListener { restart() }
    }

    override fun onStart() {
        super.onStart()
        Bus.add(ui)
        restart()
        render()
    }

    override fun onStop() {
        Bus.remove(ui)
        job?.cancel()
        super.onStop()
    }

    private fun select(sym: String) {
        symbol = sym
        rows.selected = sym
        analysis = null
        bindAnalysis()
        restart()
        render()
    }

    private fun restart() {
        if (view == null) return
        job?.cancel()
        job = viewLifecycleOwner.lifecycleScope.launch {
            while (isActive) {
                load()
                delay(30_000)
            }
        }
    }

    private suspend fun load() {
        val v = view ?: return
        val progress = v.findViewById<ProgressBar>(R.id.progress)
        val err = v.findViewById<TextView>(R.id.tv_error)
        progress.isVisible = true
        val sym = symbol
        val itv = interval
        try {
            val c = io { Market.klines(sym, itv, 120) }
            if (sym != symbol || itv != interval) return
            v.findViewById<ChartView>(R.id.chart).showCandles(c)
            analysis = Indicators.analyze(sym, c, Paper.prefs.strategy)
            err.isVisible = false
            bindAnalysis()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            err.text = getString(R.string.err_market, e.message ?: "") + "\n" + getString(R.string.tap_retry)
            err.isVisible = true
        } finally {
            progress.isVisible = false
        }
    }

    private fun bindAnalysis() {
        val v = view ?: return
        val a = analysis
        v.findViewById<TextView>(R.id.tv_an_title).text = getString(R.string.an_title, Paper.prefs.strategy.label)
        val badge = v.findViewById<TextView>(R.id.tv_signal)
        if (a == null) {
            badge.text = "—"
            listOf(R.id.tv_trend, R.id.tv_rsi, R.id.tv_macd, R.id.tv_ema, R.id.tv_explain).forEach { v.findViewById<TextView>(it).text = "" }
            return
        }
        badge.text = a.signal.name
        badge.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(requireContext(), when (a.signal) {
                SignalType.BUY -> R.color.tp_green
                SignalType.SELL -> R.color.tp_red
                SignalType.HOLD -> R.color.tp_amber
            }))
        badge.setTextColor(ContextCompat.getColor(requireContext(), if (a.signal == SignalType.SELL) R.color.tp_text else R.color.tp_on_green))
        v.findViewById<TextView>(R.id.tv_trend).text = getString(R.string.an_trend, a.trend)
        v.findViewById<TextView>(R.id.tv_rsi).text = getString(R.string.an_rsi, String.format("%.1f", a.rsi))
        v.findViewById<TextView>(R.id.tv_macd).text = getString(R.string.an_macd, String.format("%.4f", a.macd), String.format("%.4f", a.macdSignal), String.format("%.4f", a.hist))
        v.findViewById<TextView>(R.id.tv_ema).text = getString(R.string.an_ema, a.ema12.price(), a.ema26.price(), a.ema50.price())
        v.findViewById<TextView>(R.id.tv_explain).text = a.reasons.joinToString("\n") { "• $it" }
    }

    private fun render() {
        val v = view ?: return
        rows.update()
        val p = Market.prices[symbol]
        v.findViewById<TextView>(R.id.tv_sel).text =
            symbolLabel(symbol) + "  " + (if (p != null) "\$" + p.price() else "—")
    }
}
