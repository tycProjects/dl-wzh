package com.tradepilot.ai

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class Db(ctx: Context) : SQLiteOpenHelper(ctx, "tradepilot.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE orders(id INTEGER PRIMARY KEY AUTOINCREMENT, symbol TEXT, side TEXT, qty REAL, price REAL, fee REAL, pnl REAL, reason TEXT, time INTEGER)")
        db.execSQL("CREATE TABLE positions(symbol TEXT PRIMARY KEY, qty REAL, entry REAL, sl REAL, tp REAL, opened INTEGER)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

    fun insertOrder(o: Order) {
        val cv = ContentValues().apply {
            put("symbol", o.symbol); put("side", o.side); put("qty", o.qty); put("price", o.price)
            put("fee", o.fee); put("pnl", o.pnl); put("reason", o.reason); put("time", o.time)
        }
        writableDatabase.insert("orders", null, cv)
    }

    fun orders(limit: Int): List<Order> {
        val out = ArrayList<Order>()
        readableDatabase.rawQuery(
            "SELECT id,symbol,side,qty,price,fee,pnl,reason,time FROM orders ORDER BY id DESC LIMIT ?",
            arrayOf(limit.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(Order(c.getLong(0), c.getString(1), c.getString(2), c.getDouble(3), c.getDouble(4),
                    c.getDouble(5), c.getDouble(6), c.getString(7) ?: "", c.getLong(8)))
            }
        }
        return out
    }

    fun realizedSince(t: Long): Double =
        readableDatabase.rawQuery("SELECT COALESCE(SUM(pnl),0) FROM orders WHERE side='SELL' AND time>=?", arrayOf(t.toString()))
            .use { if (it.moveToFirst()) it.getDouble(0) else 0.0 }

    fun positions(): List<Position> {
        val out = ArrayList<Position>()
        readableDatabase.rawQuery("SELECT symbol,qty,entry,sl,tp,opened FROM positions ORDER BY opened", null).use { c ->
            while (c.moveToNext()) {
                out.add(Position(c.getString(0), c.getDouble(1), c.getDouble(2), c.getDouble(3), c.getDouble(4), c.getLong(5)))
            }
        }
        return out
    }

    fun upsertPosition(p: Position) {
        val cv = ContentValues().apply {
            put("symbol", p.symbol); put("qty", p.qty); put("entry", p.entry)
            put("sl", p.stopLoss); put("tp", p.takeProfit); put("opened", p.openedAt)
        }
        writableDatabase.insertWithOnConflict("positions", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deletePosition(symbol: String) {
        writableDatabase.delete("positions", "symbol=?", arrayOf(symbol))
    }

    fun clearAll() {
        writableDatabase.delete("orders", null, null)
        writableDatabase.delete("positions", null, null)
    }
}
