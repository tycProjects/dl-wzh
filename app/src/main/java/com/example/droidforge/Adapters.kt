package com.example.droidforge

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Fmt {
    private val fmt = SimpleDateFormat("d MMM, HH:mm", Locale("ru"))
    fun date(ms: Long): String = fmt.format(Date(ms))
}

class ProjectAdapter(
    private val onOpen: (Project) -> Unit,
    private val onDelete: (Project) -> Unit
) : RecyclerView.Adapter<ProjectAdapter.VH>() {

    private var items: List<Project> = emptyList()

    fun submit(list: List<Project>) {
        items = list
        notifyDataSetChanged()
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val badge: TextView = view.findViewById(R.id.badge)
        val name: TextView = view.findViewById(R.id.name)
        val meta: TextView = view.findViewById(R.id.meta)
        val delete: ImageButton = view.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_project, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val p = items[position]
        holder.badge.text = p.name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
        holder.name.text = p.name
        holder.meta.text = "${p.type.title} · ${Fmt.date(p.updatedAt)}"
        holder.itemView.setOnClickListener { onOpen(p) }
        holder.delete.setOnClickListener { onDelete(p) }
    }
}

class HistoryAdapter : RecyclerView.Adapter<HistoryAdapter.VH>() {

    private var items: List<HistoryEntry> = emptyList()

    fun submit(list: List<HistoryEntry>) {
        items = list
        notifyDataSetChanged()
    }

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val status: TextView = view.findViewById(R.id.status)
        val name: TextView = view.findViewById(R.id.name)
        val meta: TextView = view.findViewById(R.id.meta)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_history, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val e = items[position]
        val ctx = holder.itemView.context
        holder.status.text = ctx.getString(if (e.success) R.string.status_ok else R.string.status_error)
        holder.status.setBackgroundResource(
            if (e.success) R.drawable.bg_status_ok else R.drawable.bg_status_error
        )
        holder.name.text = e.projectName
        holder.meta.text = "${e.action} · ${e.result} · ${Fmt.date(e.at)}"
    }
}
