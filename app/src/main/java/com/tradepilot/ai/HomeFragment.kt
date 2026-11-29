package com.tradepilot.ai

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class HomeFragment : Fragment(R.layout.fragment_home) {

    private val ui = { render() }
    private lateinit var rows: CoinRows

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        rows = CoinRows(v.findViewById(R.id.ll_coins), listOf("BTCUSDT", "ETHUSDT", "SOLUSDT")) {
            (activity as? MainActivity)?.openMarkets(it)
        }
        val chart = v.findViewById<ChartView>(R.id.chart)
        val err = v.findViewById<TextView>(R.id.tv_chart_err)
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    try {
                        val c = io { Market.klines("BTCUSDT", "1h", 72) }
                        chart.showLine(c.map { it.close })
                        err.isVisible = false
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        err.text = getString(R.string.err_market, e.message ?: "")
                        err.isVisible = true
                    }
                    delay(60_000)
                }
            }
        }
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

    private fun render() {
        val v = view ?: return
        val p = Paper.prefs
        val eq = Paper.equity()
        val total = eq - p.startBalance
        v.findViewById<TextView>(R.id.tv_equity).text = eq.usd()
        v.findViewById<TextView>(R.id.tv_total_pnl).apply {
            text = "${total.signedUsd()} (${(total / p.startBalance * 100).pct()})"
            setTextColor(pnlColor(context, total))
        }
        v.findViewById<TextView>(R.id.tv_cash).text = p.cash.usd()
        val today = Paper.dailyPnl()
        v.findViewById<TextView>(R.id.tv_today).apply {
            text = today.signedUsd()
            setTextColor(pnlColor(context, today))
        }
        v.findViewById<TextView>(R.id.tv_open).text = Paper.db.positions().size.toString()
        v.findViewById<TextView>(R.id.tv_conn).apply {
            text = getString(if (Market.live) R.string.live else R.string.offline)
            backgroundTintList = android.content.res.ColorStateList.valueOf(
                ContextCompat.getColor(context, if (Market.live) R.color.tp_green else R.color.tp_amber))
        }
        v.findViewById<TextView>(R.id.tv_bot_state).text =
            getString(R.string.bot_status, botStateLabel(TradingBot.state)) +
                if (p.emergency) " · " + getString(R.string.emergency_active) else ""
        rows.update()
    }
}

fun Fragment.botStateLabel(s: BotState): String = getString(
    when (s) {
        BotState.RUNNING -> R.string.state_running
        BotState.PAUSED -> R.string.state_paused
        BotState.STOPPED -> R.string.state_stopped
    }
)

fun Fragment.toast(msg: String) {
    android.widget.Toast.makeText(requireContext(), msg, android.widget.Toast.LENGTH_SHORT).show()
}
