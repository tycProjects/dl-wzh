package com.tradepilot.ai

import java.util.Locale

data class Candle(val time: Long, val open: Double, val high: Double, val low: Double, val close: Double, val volume: Double)

enum class SignalType { BUY, SELL, HOLD }

enum class Strategy(val label: String) {
    COMPOSITE("AI Composite"),
    TREND("Trend Following (EMA+MACD)"),
    REVERSION("Mean Reversion (RSI)")
}

enum class BotState { STOPPED, RUNNING, PAUSED }

data class Analysis(
    val symbol: String,
    val price: Double,
    val rsi: Double,
    val macd: Double,
    val macdSignal: Double,
    val hist: Double,
    val ema12: Double,
    val ema26: Double,
    val ema50: Double,
    val trend: String,
    val signal: SignalType,
    val score: Int,
    val reasons: List<String>
) {
    val summary: String
        get() = String.format(Locale.US, "RSI %.0f · %s · score %+d", rsi, trend, score)
}

data class Order(
    val id: Long, val symbol: String, val side: String, val qty: Double, val price: Double,
    val fee: Double, val pnl: Double, val reason: String, val time: Long
)

data class Position(
    val symbol: String, val qty: Double, val entry: Double,
    val stopLoss: Double, val takeProfit: Double, val openedAt: Long
)

data class TradeResult(val ok: Boolean, val message: String)
