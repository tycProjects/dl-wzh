package com.tradepilot.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

class BackendError(msg: String) : IOException(msg)

/**
 * Talks to YOUR FastAPI backend, which holds the DeepSeek API key.
 * No AI key is ever stored in or shipped with the app.
 */
object AiClient {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(90, TimeUnit.SECONDS).build()

    private fun base(): String {
        val b = Paper.prefs.backendUrl.trim().trimEnd('/')
        if (!b.startsWith("http://") && !b.startsWith("https://")) throw BackendError(Paper.str(R.string.err_bad_url))
        return b
    }

    private fun call(req: Request, b: String): String {
        try {
            return http.newCall(req).execute().use { r ->
                val txt = r.body?.string().orEmpty()
                if (!r.isSuccessful) {
                    val detail = runCatching { JSONObject(txt).optString("detail") }.getOrDefault("")
                    throw BackendError("HTTP ${r.code} $detail")
                }
                txt
            }
        } catch (e: BackendError) {
            throw e
        } catch (e: IllegalArgumentException) {
            throw BackendError(Paper.str(R.string.err_bad_url))
        } catch (e: IOException) {
            throw BackendError(Paper.str(R.string.err_unreachable, b, e.message ?: ""))
        }
    }

    suspend fun chat(history: List<Pair<String, String>>, context: String): String = withContext(Dispatchers.IO) {
        val b = base()
        val msgs = JSONArray()
        for ((role, content) in history) msgs.put(JSONObject().put("role", role).put("content", content))
        val body = JSONObject().put("messages", msgs).put("context", context).toString()
            .toRequestBody("application/json".toMediaType())
        val txt = call(Request.Builder().url("$b/api/chat").post(body).build(), b)
        try {
            JSONObject(txt).getString("reply")
        } catch (e: Exception) {
            throw BackendError(Paper.str(R.string.err_bad_reply))
        }
    }

    /** Returns true if the backend is reachable and has a DeepSeek key configured. */
    suspend fun health(): Boolean = withContext(Dispatchers.IO) {
        val b = base()
        val txt = call(Request.Builder().url("$b/health").build(), b)
        JSONObject(txt).optBoolean("ai_configured", false)
    }

    /** Builds a grounded market snapshot (prices + indicators + all strategies' signals) for the assistant. */
    suspend fun marketContext(): String = withContext(Dispatchers.IO) {
        val p = Paper.prefs
        val sb = StringBuilder("Paper-trading simulator snapshot (USDT pairs, 1h candles). Selected strategy: ${p.strategy.label}.\n")
        for (s in listOf("BTCUSDT", "ETHUSDT", "SOLUSDT")) {
            val px = Market.prices[s]
            sb.append("$s price=${px ?: "n/a"} 24h=")
            sb.append(Market.change24[s]?.let { String.format(Locale.US, "%.2f%%", it) } ?: "n/a")
            try {
                val candles = Market.klines(s, "1h", 120)
                val a = Indicators.analyze(s, candles, p.strategy)
                if (a != null) {
                    sb.append(String.format(Locale.US, " RSI=%.1f MACD=%.4f signal=%.4f hist=%.4f EMA12=%.2f EMA26=%.2f EMA50=%.2f trend=%s",
                        a.rsi, a.macd, a.macdSignal, a.hist, a.ema12, a.ema26, a.ema50, a.trend))
                    val per = Strategy.values().joinToString("; ") {
                        it.label + "=" + (Indicators.analyze(s, candles, it)?.signal?.name ?: "n/a")
                    }
                    sb.append(" strategy_signals[$per]")
                }
            } catch (e: Exception) {
                sb.append(" (indicators unavailable)")
            }
            sb.append('\n')
        }
        sb.append("Virtual equity=${Paper.equity().usd()} open_positions=${Paper.db.positions().size}")
        sb.toString()
    }
}
