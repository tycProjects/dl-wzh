package com.shadowtrader.ai.data

data class MarketQuote(
    val symbol: String,
    val price: Double,
    val changePercent: Double,
    val timestamp: Long,
    val provider: String,
    val status: String = "LIVE"
)

data class Candle(
    val openTime: Long,
    val open: Double,
    val high: Double,
    val low: Double,
    val close: Double,
    val volume: Double,
    val closeTime: Long
)

data class MarketSnapshot(
    val quote: MarketQuote,
    val candles: List<Candle>
)

sealed class MarketResult {
    data class Success(val snapshot: MarketSnapshot) : MarketResult()
    data class Error(val message: String) : MarketResult()
}
