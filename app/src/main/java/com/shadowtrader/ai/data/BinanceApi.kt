package com.shadowtrader.ai.data

import retrofit2.http.GET
import retrofit2.http.Query

interface BinanceApi {
    @GET("api/v3/ticker/24hr")
    suspend fun ticker24h(@Query("symbol") symbol: String): BinanceTicker

    @GET("api/v3/klines")
    suspend fun klines(
        @Query("symbol") symbol: String,
        @Query("interval") interval: String = "1h",
        @Query("limit") limit: Int = 100
    ): List<List<Any>>
}

data class BinanceTicker(
    val symbol: String,
    val lastPrice: String,
    val priceChangePercent: String,
    val closeTime: Long
)
