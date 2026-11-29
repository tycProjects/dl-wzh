package com.tradepilot.ai

import java.util.Locale

object Indicators {

    fun ema(v: List<Double>, period: Int): List<Double> {
        if (v.isEmpty()) return v
        val k = 2.0 / (period + 1)
        val out = ArrayList<Double>(v.size)
        var e = v[0]
        for (x in v) {
            e = x * k + e * (1 - k)
            out.add(e)
        }
        return out
    }

    /** Wilder's RSI. */
    fun rsi(c: List<Double>, period: Int = 14): Double {
        if (c.size <= period) return 50.0
        var gain = 0.0
        var loss = 0.0
        for (i in 1..period) {
            val d = c[i] - c[i - 1]
            if (d >= 0) gain += d else loss -= d
        }
        gain /= period
        loss /= period
        for (i in period + 1 until c.size) {
            val d = c[i] - c[i - 1]
            gain = (gain * (period - 1) + maxOf(d, 0.0)) / period
            loss = (loss * (period - 1) + maxOf(-d, 0.0)) / period
        }
        return if (loss == 0.0) 100.0 else 100 - 100 / (1 + gain / loss)
    }

    private fun f1(x: Double) = String.format(Locale.US, "%.1f", x)

    fun analyze(symbol: String, candles: List<Candle>, strategy: Strategy): Analysis? {
        if (candles.size < 35) return null
        val closes = candles.map { it.close }
        val price = closes.last()
        val e12 = ema(closes, 12)
        val e26 = ema(closes, 26)
        val e50 = ema(closes, 50)
        val macdLine = List(closes.size) { e12[it] - e26[it] }
        val macd = macdLine.last()
        val sig = ema(macdLine, 9).last()
        val hist = macd - sig
        val rsiV = rsi(closes)
        val a12 = e12.last()
        val a26 = e26.last()
        val a50 = e50.last()

        val trend = when {
            price > a50 && a12 > a26 -> "Uptrend"
            price < a50 && a12 < a26 -> "Downtrend"
            else -> "Sideways"
        }

        var score = 0
        val reasons = mutableListOf<String>()
        when {
            rsiV < 35 -> { score++; reasons.add("RSI ${f1(rsiV)} is oversold (<35): potential rebound.") }
            rsiV > 70 -> { score--; reasons.add("RSI ${f1(rsiV)} is overbought (>70): pullback risk.") }
            else -> reasons.add("RSI ${f1(rsiV)} is neutral (35–70).")
        }
        if (hist > 0) { score++; reasons.add("MACD histogram is positive: bullish momentum.") }
        else { score--; reasons.add("MACD histogram is negative: bearish momentum.") }
        if (a12 > a26) { score++; reasons.add("EMA12 is above EMA26: short-term trend is up.") }
        else { score--; reasons.add("EMA12 is below EMA26: short-term trend is down.") }
        if (price > a50) { score++; reasons.add("Price is above EMA50: longer-term bias is up.") }
        else { score--; reasons.add("Price is below EMA50: longer-term bias is down.") }

        val signal = when (strategy) {
            Strategy.COMPOSITE -> if (score >= 2) SignalType.BUY else if (score <= -2) SignalType.SELL else SignalType.HOLD
            Strategy.TREND -> if (trend == "Uptrend" && hist > 0) SignalType.BUY
            else if (a12 < a26 && hist < 0) SignalType.SELL else SignalType.HOLD
            Strategy.REVERSION -> if (rsiV < 30) SignalType.BUY else if (rsiV > 70) SignalType.SELL else SignalType.HOLD
        }
        return Analysis(symbol, price, rsiV, macd, sig, hist, a12, a26, a50, trend, signal, score, reasons)
    }
}
