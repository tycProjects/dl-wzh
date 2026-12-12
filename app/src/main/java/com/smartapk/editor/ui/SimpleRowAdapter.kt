package com.smartapk.editor.ui
import android.graphics.drawable.Drawable; import android.view.LayoutInflater; import android.view.View; import android.view.ViewGroup; import android.widget.ImageView; import android.widget.TextView; import androidx.recyclerview.widget.RecyclerView; import com.smartapk.editor.R
data class RowItem(val title: String, val subtitle: String = "", val icon: Drawable? = null, val tag: Any? = null)
class SimpleRowAdapter(private var items: List<RowItem>, private val onClick: (RowItem) -> Unit) : RecyclerView.Adapter<SimpleRowAdapter.VH>() {
    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcon: ImageView = view.findViewById(R.id.ivRowIcon); val tvTitle: TextView = view.findViewById(R.id.tvRowTitle); val tvSubtitle: TextView = view.findViewById(R.id.tvRowSubtitle)
    }
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(LayoutInflater.from(parent.context).inflate(R.layout.item_simple_row, parent, false))
    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]; holder.tvTitle.text = item.title; holder.tvSubtitle.text = item.subtitle
        holder.tvSubtitle.visibility = if (item.subtitle.isEmpty()) View.GONE else View.VISIBLE
        if (item.icon != null) { holder.ivIcon.visibility = View.VISIBLE; holder.ivIcon.setImageDrawable(item.icon) } else holder.ivIcon.visibility = View.GONE
        holder.itemView.setOnClickListener { onClick(item) }
    }
    override fun getItemCount() = items.size
    fun update(newItems: List<RowItem>) { items = newItems; notifyDataSetChanged() }
}
