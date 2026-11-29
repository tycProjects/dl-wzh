package com.tradepilot.ai

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

fun Double.price(): String = when {
    abs(this) >= 100 -> String.format(Locale.US, "%,.2f", this)
    abs(this) >= 1 -> String.format(Locale.US, "%.3f", this)
    else -> String.format(Locale.US, "%.5f", this)
}

fun Double.usd(): String = (if (this < 0) "-" else "") + "\$" + String.format(Locale.US, "%,.2f", abs(this))
fun Double.signedUsd(): String = (if (this >= 0) "+" else "-") + "\$" + String.format(Locale.US, "%,.2f", abs(this))
fun Double.pct(): String = String.format(Locale.US, "%+.2f%%", this)
fun symbolLabel(s: String): String = s.removeSuffix("USDT") + "/USDT"
fun pnlColor(ctx: Context, v: Double): Int = ContextCompat.getColor(ctx, if (v >= 0) R.color.tp_green else R.color.tp_red)
fun fmtTime(t: Long): String = SimpleDateFormat("MMM d HH:mm", Locale.getDefault()).format(Date(t))

suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

/** A list of tappable coin rows (price + 24h change) that is built once and then only updated. */
class CoinRows(container: LinearLayout, symbols: List<String>, onClick: ((String) -> Unit)?) {
    private class Holder(val root: View, val price: TextView, val change: TextView)

    private val rows = LinkedHashMap<String, Holder>()
    var selected: String? = null

    init {
        val inflater = LayoutInflater.from(container.context)
        for (s in symbols) {
            val v = inflater.inflate(R.layout.item_coin, container, false)
            v.findViewById<TextView>(R.id.tv_name).text = symbolLabel(s)
            if (onClick != null) v.setOnClickListener { onClick(s) } else v.isClickable = false
            container.addView(v)
            rows[s] = Holder(v, v.findViewById(R.id.tv_price), v.findViewById(R.id.tv_change))
        }
    }

    fun update() {
        for ((s, h) in rows) {
            val p = Market.prices[s]
            h.price.text = if (p != null) "\$" + p.price() else "—"
            val ch = Market.change24[s]
            h.change.text = ch?.pct() ?: "—"
            if (ch != null) h.change.setTextColor(pnlColor(h.root.context, ch))
            h.root.isSelected = (s == selected)
        }
    }
}
