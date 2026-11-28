package com.shadowtrader.ai.data

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

class MarketRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .callTimeout(20, TimeUnit.SECONDS)
        .build()

    private val api = Retrofit.Builder()
        .baseUrl("https://api.binance.com/")
        .client(client)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(BinanceApi::class.java)

    suspend fun loadCrypto(symbol: String, interval: String = "1h"): MarketResult {
        return try {
            val cleanSymbol = symbol.uppercase().filter { it.isLetterOrDigit() }
            require(cleanSymbol.length in 6..15) { "Enter a valid pair such as BTCUSDT." }

            val ticker = api.ticker24h(cleanSymbol)
            val rawCandles = api.klines(cleanSymbol, interval, 100)
            val candles = rawCandles.mapNotNull { row ->
                try {
                    Candle(
                        openTime = (row[0] as Number).toLong(),
                        open = row[1].toString().toDouble(),
                        high = row[2].toString().toDouble(),
                        low = row[3].toString().toDouble(),
                        close = row[4].toString().toDouble(),
                        volume = row[5].toString().toDouble(),
                        closeTime = (row[6] as Number).toLong()
                    )
                } catch (_: Exception) { null }
            }
            if (candles.isEmpty()) return MarketResult.Error("Provider returned no candle data.")
            MarketResult.Success(
                MarketSnapshot(
                    quote = MarketQuote(
                        symbol = ticker.symbol,
                        price = ticker.lastPrice.toDouble(),
                        changePercent = ticker.priceChangePercent.toDouble(),
                        timestamp = ticker.closeTime,
                        provider = "Binance public market API",
                        status = "LIVE"
                    ),
                    candles = candles
                )
            )
        } catch (e: Exception) {
            MarketResult.Error(e.message ?: "Market data unavailable.")
        }
    }
}
