package com.shadowtrader.ai.domain

import com.shadowtrader.ai.data.Candle

data class IndicatorSummary(
    val rsi14: Double?,
    val sma20: Double?,
    val sma50: Double?,
    val macd: Double?,
    val volatilityPercent: Double?
)

object Indicators {
    fun calculate(candles: List<Candle>): IndicatorSummary {
        val closes = candles.map { it.close }
        fun sma(period: Int): Double? =
            if (closes.size >= period) closes.takeLast(period).average() else null

        val rsi = if (closes.size >= 15) {
            val changes = closes.zipWithNext { a, b -> b - a }.takeLast(14)
            val gains = changes.filter { it > 0 }.sum() / 14.0
            val losses = -changes.filter { it < 0 }.sum() / 14.0
            if (losses == 0.0) 100.0 else 100.0 - (100.0 / (1.0 + gains / losses))
        } else null

        val macd = if (closes.size >= 26) {
            ema(closes, 12) - ema(closes, 26)
        } else null

        val volatility = if (closes.size >= 2) {
            val mean = closes.average()
            if (mean == 0.0) null else {
                val variance = closes.map { (it - mean) * (it - mean) }.average()
                kotlin.math.sqrt(variance) / mean * 100.0
            }
        } else null

        return IndicatorSummary(rsi, sma(20), sma(50), macd, volatility)
    }

    private fun ema(values: List<Double>, period: Int): Double {
        val multiplier = 2.0 / (period + 1.0)
        return values.drop(1).fold(values.first()) { previous, value ->
            (value - previous) * multiplier + previous
        }
    }
}
