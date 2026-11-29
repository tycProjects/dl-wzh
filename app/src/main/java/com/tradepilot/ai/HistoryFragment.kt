package com.tradepilot.ai

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView

class OrderAdapter : RecyclerView.Adapter<OrderAdapter.VH>() {
    var items: List<Order> = emptyList()
        set(value) { field = value; notifyDataSetChanged() }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val title: TextView = v.findViewById(R.id.tv_title)
        val detail: TextView = v.findViewById(R.id.tv_detail)
        val pnl: TextView = v.findViewById(R.id.tv_pnl)
        val time: TextView = v.findViewById(R.id.tv_time)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_order, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val o = items[position]
        h.title.text = "${o.side} ${symbolLabel(o.symbol)}"
        h.detail.text = "${String.format("%.6f", o.qty)} @ \$${o.price.price()} · fee ${o.fee.usd()}\n${o.reason}"
        if (o.side == "SELL") {
            h.pnl.text = o.pnl.signedUsd()
            h.pnl.setTextColor(pnlColor(h.itemView.context, o.pnl))
        } else {
            h.pnl.text = (o.qty * o.price).usd()
            h.pnl.setTextColor(androidx.core.content.ContextCompat.getColor(h.itemView.context, R.color.tp_text2))
        }
        h.time.text = fmtTime(o.time)
    }
}

class HistoryFragment : Fragment(R.layout.fragment_history) {

    private val ui = { render() }
    private val adapter = OrderAdapter()
    private var posSig: String? = null
    private var seenVersion = -1
    private val pnlViews = HashMap<String, TextView>()

    override fun onViewCreated(v: View, savedInstanceState: Bundle?) {
        val rv = v.findViewById<RecyclerView>(R.id.rv_orders)
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter
        rv.isNestedScrollingEnabled = false
    }

    override fun onStart() {
        super.onStart()
        Bus.add(ui)
        seenVersion = -1
        posSig = null
        render()
    }

    override fun onStop() {
        Bus.remove(ui)
        super.onStop()
    }

    private fun render() {
        val v = view ?: return
        val ctx = requireContext()

        if (seenVersion != Paper.version) {
            seenVersion = Paper.version
            val orders = Paper.db.orders(1000)
            adapter.items = orders
            v.findViewById<View>(R.id.tv_no_orders).isVisible = orders.isEmpty()
            val sells = orders.filter { it.side == "SELL" }.reversed()
            val total = sells.sumOf { it.pnl }
            var cum = 0.0
            val curve = arrayListOf(0.0)
            for (s in sells) { cum += s.pnl; curve.add(cum) }
            v.findViewById<TextView>(R.id.tv_realized).apply { text = total.signedUsd(); setTextColor(pnlColor(ctx, total)) }
            v.findViewById<TextView>(R.id.tv_trades).text = sells.size.toString()
            v.findViewById<TextView>(R.id.tv_winrate).text =
                if (sells.isEmpty()) "—" else String.format("%.0f%%", sells.count { it.pnl > 0 } * 100.0 / sells.size)
            val best = sells.maxByOrNull { it.pnl }
            val worst = sells.minByOrNull { it.pnl }
            v.findViewById<TextView>(R.id.tv_best).text = best?.pnl?.signedUsd() ?: "—"
            v.findViewById<TextView>(R.id.tv_worst).text = worst?.pnl?.signedUsd() ?: "—"
            v.findViewById<ChartView>(R.id.chart_pnl).showLine(if (curve.size >= 2) curve else listOf(0.0, 0.0))
        }

        val pos = Paper.db.positions()
        val sig = pos.joinToString(",") { it.symbol }
        val ll = v.findViewById<LinearLayout>(R.id.ll_positions)
        if (sig != posSig) {
            posSig = sig
            ll.removeAllViews()
            pnlViews.clear()
            v.findViewById<View>(R.id.tv_no_pos).isVisible = pos.isEmpty()
            val inflater = LayoutInflater.from(ctx)
            for (p in pos) {
                val item = inflater.inflate(R.layout.item_position, ll, false)
                item.findViewById<TextView>(R.id.tv_pos_title).text = symbolLabel(p.symbol)
                item.findViewById<TextView>(R.id.tv_pos_detail).text =
                    "${String.format("%.6f", p.qty)} @ \$${p.entry.price()}\nSL \$${p.stopLoss.price()} · TP \$${p.takeProfit.price()}"
                item.findViewById<View>(R.id.btn_close).setOnClickListener {
                    toast(Paper.sell(p.symbol, Paper.str(R.string.reason_manual)).message)
                }
                ll.addView(item)
                pnlViews[p.symbol] = item.findViewById(R.id.tv_pos_pnl)
            }
        }
        for (p in pos) {
            val px = Market.prices[p.symbol] ?: p.entry
            val pnl = (px - p.entry) * p.qty
            pnlViews[p.symbol]?.apply {
                text = "${pnl.signedUsd()} (${((px / p.entry - 1) * 100).pct()})"
                setTextColor(pnlColor(ctx, pnl))
            }
        }
    }
}
