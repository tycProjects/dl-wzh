package com.shadowtrader.ai.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shadowtrader.ai.ai.GeminiService
import com.shadowtrader.ai.data.MarketRepository
import com.shadowtrader.ai.data.MarketResult
import com.shadowtrader.ai.domain.Indicators
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class MarketUiState(
    val symbol: String = "BTCUSDT",
    val loading: Boolean = false,
    val status: String = "DISCONNECTED",
    val error: String? = null,
    val price: String = "Unavailable",
    val change: String = "Unavailable",
    val updated: String = "No successful update",
    val candleCount: Int = 0,
    val indicators: String = "Indicators unavailable",
    val marketContext: String? = null,
    val aiLoading: Boolean = false,
    val aiStatus: String = "Not configured",
    val aiText: String = "Connect market data and configure Gemini to request an explanation."
)

class MarketViewModel : ViewModel() {
    private val repository = MarketRepository()
    private val gemini = GeminiService()
    private val _state = MutableStateFlow(MarketUiState())
    val state: StateFlow<MarketUiState> = _state.asStateFlow()

    private var geminiKey: String = ""
    private var geminiModel: String = "gemini-2.5-flash"

    fun setGeminiConfig(key: String, model: String) {
        geminiKey = key.trim()
        geminiModel = model.trim().ifBlank { "gemini-2.5-flash" }
        _state.value = _state.value.copy(
            aiStatus = if (geminiKey.isBlank()) "Not configured" else "Key entered for this session"
        )
    }

    fun refresh(symbol: String = _state.value.symbol) {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                symbol = symbol.uppercase(),
                loading = true,
                error = null,
                status = "CONNECTING"
            )
            val result = withContext(Dispatchers.IO) {
                repository.loadCrypto(symbol)
            }
            when (result) {
                is MarketResult.Error -> _state.value = _state.value.copy(
                    loading = false,
                    status = "DISCONNECTED",
                    error = result.message,
                    price = "Unavailable",
                    change = "Unavailable",
                    updated = "No successful update",
                    candleCount = 0,
                    indicators = "Indicators unavailable",
                    marketContext = null
                )
                is MarketResult.Success -> {
                    val snap = result.snapshot
                    val indicators = Indicators.calculate(snap.candles)
                    val date = SimpleDateFormat("yyyy-MM-dd HH:mm:ss 'UTC'", Locale.US)
                        .format(Date(snap.quote.timestamp))
                    val context = buildString {
                        appendLine("Provider: ${snap.quote.provider}")
                        appendLine("Status: ${snap.quote.status}")
                        appendLine("Symbol: ${snap.quote.symbol}")
                        appendLine("Last price: ${snap.quote.price}")
                        appendLine("24h percentage change: ${snap.quote.changePercent}")
                        appendLine("Provider timestamp: $date")
                        appendLine("Candles: ${snap.candles.size}, interval: 1h")
                        appendLine("RSI14: ${indicators.rsi14}")
                        appendLine("SMA20: ${indicators.sma20}")
                        appendLine("SMA50: ${indicators.sma50}")
                        appendLine("MACD(12,26): ${indicators.macd}")
                        appendLine("Close-price dispersion percent: ${indicators.volatilityPercent}")
                        appendLine("Recent candle OHLCV: ${snap.candles.takeLast(5)}")
                    }
                    _state.value = _state.value.copy(
                        loading = false,
                        status = "LIVE",
                        error = null,
                        price = snap.quote.price.toString(),
                        change = "${snap.quote.changePercent}%",
                        updated = date,
                        candleCount = snap.candles.size,
                        indicators = "RSI14=${indicators.rsi14 ?: "N/A"} | SMA20=${indicators.sma20 ?: "N/A"} | SMA50=${indicators.sma50 ?: "N/A"} | MACD=${indicators.macd ?: "N/A"}",
                        marketContext = context
                    )
                }
            }
        }
    }

    fun requestAiAnalysis() {
        val context = _state.value.marketContext
        if (context == null) {
            _state.value = _state.value.copy(
                aiStatus = "Market data required",
                aiText = "No successful market-data response is available. Refresh market data first."
            )
            return
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(aiLoading = true, aiStatus = "Connecting")
            val result = withContext(Dispatchers.IO) {
                gemini.analyze(geminiKey, geminiModel, context)
            }
            _state.value = _state.value.copy(
                aiLoading = false,
                aiStatus = if (result.isSuccess) "Analysis received" else "Error",
                aiText = result.getOrElse { it.message ?: "Gemini request failed." }
            )
        }
    }
}
