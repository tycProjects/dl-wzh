package com.tradepilot.ai

import android.content.Context

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("tradepilot", Context.MODE_PRIVATE)

    private fun d(k: String, def: Double): Double = sp.getString(k, null)?.toDoubleOrNull() ?: def
    private fun putD(k: String, v: Double) { sp.edit().putString(k, v.toString()).apply() }

    var startBalance: Double
        get() = d("start", 10000.0)
        set(v) { putD("start", v) }
    var cash: Double
        get() = d("cash", startBalance)
        set(v) { putD("cash", v) }
    var positionPct: Double
        get() = d("pos_pct", 20.0)
        set(v) { putD("pos_pct", v) }
    var maxOpen: Int
        get() = sp.getInt("max_open", 3)
        set(v) { sp.edit().putInt("max_open", v).apply() }
    var dailyLossPct: Double
        get() = d("daily_loss", 5.0)
        set(v) { putD("daily_loss", v) }
    var stopLossPct: Double
        get() = d("sl", 2.0)
        set(v) { putD("sl", v) }
    var takeProfitPct: Double
        get() = d("tp", 4.0)
        set(v) { putD("tp", v) }
    var strategy: Strategy
        get() = runCatching { Strategy.valueOf(sp.getString("strategy", "COMPOSITE")!!) }.getOrDefault(Strategy.COMPOSITE)
        set(v) { sp.edit().putString("strategy", v.name).apply() }
    var pairs: Set<String>
        get() = sp.getStringSet("pairs", null)?.toSet() ?: setOf("BTCUSDT", "ETHUSDT", "SOLUSDT")
        set(v) { sp.edit().putStringSet("pairs", HashSet(v)).apply() }
    var darkMode: Boolean
        get() = sp.getBoolean("dark", true)
        set(v) { sp.edit().putBoolean("dark", v).apply() }
    var notifications: Boolean
        get() = sp.getBoolean("notif", false)
        set(v) { sp.edit().putBoolean("notif", v).apply() }
    var language: String
        get() = sp.getString("lang", "en") ?: "en"
        set(v) { sp.edit().putString("lang", v).apply() }
    var backendUrl: String
        get() = sp.getString("backend", "http://10.0.2.2:8000") ?: "http://10.0.2.2:8000"
        set(v) { sp.edit().putString("backend", v).apply() }
    var emergency: Boolean
        get() = sp.getBoolean("emergency", false)
        set(v) { sp.edit().putBoolean("emergency", v).apply() }
}
