package com.tradepilot.ai

import android.os.Handler
import android.os.Looper
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** Live public market data (Binance market-data endpoints, no API key needed). */
object Market {
    val symbols = listOf("BTCUSDT", "ETHUSDT", "SOLUSDT", "BNBUSDT", "XRPUSDT")
    val prices = ConcurrentHashMap<String, Double>()
    val change24 = ConcurrentHashMap<String, Double>()

    @Volatile var live = false
    @Volatile var lastError: String? = null

    private const val REST = "https://data-api.binance.vision"
    private const val WS = "wss://data-stream.binance.vision"

    private val rest = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(15, TimeUnit.SECONDS).build()
    private val wsClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(20, TimeUnit.SECONDS).build()
    private val handler = Handler(Looper.getMainLooper())
    private var started = false
    private var socket: WebSocket? = null

    private val poll = object : Runnable {
        override fun run() {
            if (!live) refreshRest()
            handler.postDelayed(this, 15_000)
        }
    }

    fun start() {
        if (started) return
        started = true
        refreshRest()
        connect()
        handler.postDelayed(poll, 15_000)
    }

    private fun reconnectLater() {
        live = false
        Bus.fire()
        handler.postDelayed({ connect() }, 4_000)
    }

    private fun connect() {
        val streams = symbols.joinToString("/") { it.lowercase() + "@miniTicker" }
        val req = Request.Builder().url("$WS/stream?streams=$streams").build()
        socket = wsClient.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                live = true
                lastError = null
                Bus.fire()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                try {
                    val d = JSONObject(text).getJSONObject("data")
                    val s = d.getString("s")
                    val c = d.getString("c").toDouble()
                    val o = d.getString("o").toDouble()
                    prices[s] = c
                    if (o > 0) change24[s] = (c - o) / o * 100
                    Bus.fire()
                } catch (e: Exception) {
                    // ignore malformed frame
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                lastError = t.message
                reconnectLater()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                reconnectLater()
            }
        })
    }

    /** REST snapshot: instant first prices and fallback while the socket is down. */
    fun refreshRest() {
        Thread {
            try {
                val url = "$REST/api/v3/ticker/24hr".toHttpUrl().newBuilder()
                    .addQueryParameter("symbols", JSONArray(symbols).toString()).build()
                rest.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (r.isSuccessful) {
                        val a = JSONArray(r.body!!.string())
                        for (i in 0 until a.length()) {
                            val o = a.getJSONObject(i)
                            prices[o.getString("symbol")] = o.getString("lastPrice").toDouble()
                            change24[o.getString("symbol")] = o.getString("priceChangePercent").toDouble()
                        }
                        Bus.fire()
                    } else {
                        lastError = "HTTP ${r.code}"
                    }
                }
            } catch (e: Exception) {
                lastError = e.message
            }
        }.start()
    }

    /** Blocking. Call from a background thread. Throws IOException on network problems. */
    fun klines(symbol: String, interval: String, limit: Int = 120): List<Candle> {
        val url = "$REST/api/v3/klines".toHttpUrl().newBuilder()
            .addQueryParameter("symbol", symbol)
            .addQueryParameter("interval", interval)
            .addQueryParameter("limit", limit.toString()).build()
        rest.newCall(Request.Builder().url(url).build()).execute().use { r ->
            if (!r.isSuccessful) throw IOException("Market data HTTP ${r.code}")
            val arr = JSONArray(r.body!!.string())
            return List(arr.length()) { i ->
                val k = arr.getJSONArray(i)
                Candle(k.getLong(0), k.getString(1).toDouble(), k.getString(2).toDouble(),
                    k.getString(3).toDouble(), k.getString(4).toDouble(), k.getString(5).toDouble())
            }
        }
    }
}
