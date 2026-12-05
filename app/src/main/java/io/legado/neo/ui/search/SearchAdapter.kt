package io.legado.neo.ui.search

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import io.legado.neo.R
import io.legado.neo.data.source.SearchHit
import io.legado.neo.widget.BookCoverView

class SearchAdapter(
    private val onAdd: (SearchHit) -> Unit
) : RecyclerView.Adapter<SearchAdapter.Holder>() {

    private val items = mutableListOf<SearchHit>()

    fun submit(list: List<SearchHit>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_search_result, parent, false)
        return Holder(view)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
        private val cover: BookCoverView = view.findViewById(R.id.result_cover)
        private val title: TextView = view.findViewById(R.id.result_title)
        private val meta: TextView = view.findViewById(R.id.result_meta)
        private val source: TextView = view.findViewById(R.id.result_source)
        private val add: TextView = view.findViewById(R.id.result_add)

        fun bind(hit: SearchHit) {
            val context = itemView.context
            cover.bind(hit.title, hit.author, "#4B6A5C", "#1D2F28", hit.cover)
            title.text = hit.title
            meta.text = if (hit.author.isEmpty()) "作者未知" else hit.author
            source.text = "书源 · ${hit.source}"

            title.setTextColor(context.getColor(R.color.neo_on_surface))
            meta.setTextColor(context.getColor(R.color.neo_on_surface_variant))
            source.setTextColor(context.getColor(R.color.neo_on_surface_variant))
            add.setTextColor(context.getColor(R.color.neo_on_surface))

            add.setOnClickListener { onAdd(hit) }
            itemView.setOnClickListener { onAdd(hit) }
        }
    }
}
