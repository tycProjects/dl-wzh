package com.tradepilot.ai

import android.content.Context
import java.util.Calendar

/** Paper-trading engine. Every order here is simulated against live public prices; no real-money orders exist anywhere in this app. */
object Paper {
    lateinit var db: Db
    lateinit var prefs: Prefs
    private lateinit var app: Context
    const val FEE = 0.001 // 0.1% simulated taker fee

    @Volatile var version = 0 // bumps whenever orders/positions change

    fun init(ctx: Context) {
        app = ctx.applicationContext
        db = Db(app)
        prefs = Prefs(app)
    }

    fun str(id: Int, vararg args: Any): String = app.getString(id, *args)

    private fun price(sym: String): Double? = Market.prices[sym]

    @Synchronized
    fun equity(): Double {
        var e = prefs.cash
        for (p in db.positions()) e += p.qty * (price(p.symbol) ?: p.entry)
        return e
    }

    fun startOfDay(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun dailyPnl(): Double = db.realizedSince(startOfDay())
    fun dailyLossLimitUsd(): Double = prefs.startBalance * prefs.dailyLossPct / 100
    fun dailyLossHit(): Boolean = dailyPnl() <= -dailyLossLimitUsd()

    private fun fail(msg: String) = TradeResult(false, msg)

    @Synchronized
    fun buy(symbol: String, reason: String): TradeResult {
        val px = price(symbol) ?: return fail(str(R.string.err_no_price, symbolLabel(symbol)))
        if (prefs.emergency) return fail(str(R.string.err_emergency))
        if (dailyLossHit()) return fail(str(R.string.err_daily_loss))
        val open = db.positions()
        if (open.any { it.symbol == symbol }) return fail(str(R.string.err_holding, symbolLabel(symbol)))
        if (open.size >= prefs.maxOpen) return fail(str(R.string.err_max_pos, prefs.maxOpen))
        val usd = minOf(equity() * prefs.positionPct / 100, prefs.cash / (1 + FEE))
        if (usd < 10) return fail(str(R.string.err_cash))
        val qty = usd / px
        val fee = usd * FEE
        val now = System.currentTimeMillis()
        prefs.cash = prefs.cash - usd - fee
        db.upsertPosition(Position(symbol, qty, px, px * (1 - prefs.stopLossPct / 100), px * (1 + prefs.takeProfitPct / 100), now))
        db.insertOrder(Order(0, symbol, "BUY", qty, px, fee, 0.0, reason, now))
        version++
        Bus.fire()
        val msg = str(R.string.msg_bought, symbolLabel(symbol), usd.usd(), px.price())
        Notifier.show(app, "BUY ${symbolLabel(symbol)}", msg)
        return TradeResult(true, msg)
    }

    @Synchronized
    fun sell(symbol: String, reason: String): TradeResult {
        val p = db.positions().firstOrNull { it.symbol == symbol } ?: return fail(str(R.string.err_no_position, symbolLabel(symbol)))
        val px = price(symbol) ?: return fail(str(R.string.err_no_price, symbolLabel(symbol)))
        val proceeds = p.qty * px
        val fee = proceeds * FEE
        val pnl = proceeds - fee - p.qty * p.entry * (1 + FEE)
        prefs.cash = prefs.cash + proceeds - fee
        db.deletePosition(symbol)
        db.insertOrder(Order(0, symbol, "SELL", p.qty, px, fee, pnl, reason, System.currentTimeMillis()))
        version++
        Bus.fire()
        val msg = str(R.string.msg_sold, symbolLabel(symbol), px.price(), pnl.signedUsd(), reason)
        Notifier.show(app, "SELL ${symbolLabel(symbol)}", msg)
        return TradeResult(true, msg)
    }

    /** Stop-loss / take-profit simulation. Returns a message per position that was closed. */
    @Synchronized
    fun checkExits(): List<String> {
        val out = ArrayList<String>()
        for (p in db.positions()) {
            val px = price(p.symbol) ?: continue
            val r = when {
                px <= p.stopLoss -> sell(p.symbol, str(R.string.reason_sl))
                px >= p.takeProfit -> sell(p.symbol, str(R.string.reason_tp))
                else -> null
            }
            if (r != null) out.add(r.message)
        }
        return out
    }

    @Synchronized
    fun reset() {
        db.clearAll()
        prefs.cash = prefs.startBalance
        prefs.emergency = false
        version++
        Bus.fire()
    }
}
