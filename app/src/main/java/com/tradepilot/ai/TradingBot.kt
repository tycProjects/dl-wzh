package com.tradepilot.ai

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TradingBot {
    @Volatile var state = BotState.STOPPED
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var job: Job? = null
    private var monitor: Job? = null
    private val lines = ArrayDeque<String>()

    /** Always-on SL/TP watcher so stop-loss and take-profit also protect manual positions. */
    fun init() {
        if (monitor?.isActive == true) return
        monitor = scope.launch {
            while (isActive) {
                try {
                    for (m in Paper.checkExits()) log(m)
                } catch (e: Exception) {
                    // keep watching
                }
                delay(3_000)
            }
        }
    }

    fun log(msg: String) {
        val t = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        synchronized(lines) {
            lines.addFirst("$t  $msg")
            while (lines.size > 80) lines.removeLast()
        }
        Bus.fire()
    }

    fun logLines(): List<String> = synchronized(lines) { lines.toList() }

    /** Returns an error message, or null on success. */
    fun start(): String? {
        if (Paper.prefs.emergency) return Paper.str(R.string.bot_clear_emergency)
        if (Paper.prefs.pairs.isEmpty()) return Paper.str(R.string.bot_need_pair)
        if (state == BotState.RUNNING) return null
        state = BotState.RUNNING
        if (job?.isActive != true) job = scope.launch { loop() }
        log(Paper.str(R.string.log_started, Paper.prefs.strategy.label, Paper.prefs.pairs.size))
        Bus.fire()
        return null
    }

    fun pause() {
        if (state == BotState.RUNNING) {
            state = BotState.PAUSED
            log(Paper.str(R.string.log_paused))
        }
    }

    fun stop() {
        state = BotState.STOPPED
        job?.cancel()
        job = null
        log(Paper.str(R.string.log_stopped))
    }

    fun emergencyStop() {
        state = BotState.STOPPED
        job?.cancel()
        job = null
        Paper.prefs.emergency = true
        scope.launch(Dispatchers.IO) {
            for (p in Paper.db.positions()) Paper.sell(p.symbol, Paper.str(R.string.reason_emergency))
            log(Paper.str(R.string.log_emergency))
        }
    }

    private suspend fun loop() {
        while (scope.isActive) {
            if (state == BotState.RUNNING) {
                try {
                    if (Paper.dailyLossHit()) {
                        log(Paper.str(R.string.log_daily))
                        stop()
                        return
                    }
                    withContext(Dispatchers.IO) { analyzeAll() }
                } catch (e: Exception) {
                    log(Paper.str(R.string.log_error, e.message ?: e.javaClass.simpleName))
                }
            }
            delay(30_000)
        }
    }

    private fun analyzeAll() {
        val strategy = Paper.prefs.strategy
        for (sym in Paper.prefs.pairs) {
            if (state != BotState.RUNNING) return
            var a: Analysis? = null
            try {
                a = Indicators.analyze(sym, Market.klines(sym, "5m", 120), strategy)
            } catch (e: Exception) {
                log(Paper.str(R.string.log_net, symbolLabel(sym), e.message ?: ""))
            }
            if (a == null) continue
            val holding = Paper.db.positions().any { it.symbol == sym }
            when {
                a.signal == SignalType.BUY && !holding -> {
                    val r = Paper.buy(sym, "${strategy.label}: ${a.summary}")
                    log("${symbolLabel(sym)} BUY · ${r.message}")
                }
                a.signal == SignalType.SELL && holding -> {
                    val r = Paper.sell(sym, "${strategy.label}: ${a.summary}")
                    log("${symbolLabel(sym)} SELL · ${r.message}")
                }
                else -> log("${symbolLabel(sym)} ${a.signal.name} · ${a.summary}")
            }
        }
    }
}
