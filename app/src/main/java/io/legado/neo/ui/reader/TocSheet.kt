package io.legado.neo.ui.reader

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import io.legado.neo.R

/**
 * 目录弹层：RecyclerView 虚拟列表 + 章节搜索。
 * 上千章也不会像一次性铺满 LinearLayout 那样卡住主线程。
 */
object TocSheet {

    fun show(context: Context, titles: List<String>, current: Int, onPick: (Int) -> Unit) {
        val dialog = BottomSheetDialog(context, R.style.Theme_Neo_BottomSheet)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(context.getColor(R.color.neo_surface))
            setPadding(context.dp(18), context.dp(10), context.dp(18), 0)
        }

        root.addView(handle(context))

        root.addView(TextView(context).apply {
            text = "目录"
            textSize = 18f
            setTextColor(context.getColor(R.color.neo_on_surface))
        })

        root.addView(TextView(context).apply {
            text = "共 ${titles.size} 章 · 当前第 ${current + 1} 章"
            textSize = 12.5f
            setTextColor(context.getColor(R.color.neo_on_surface_variant))
            setPadding(0, context.dp(4), 0, context.dp(10))
        })

        val search = EditText(context).apply {
            hint = "搜索章节"
            textSize = 13f
            setSingleLine(true)
            setPadding(context.dp(12), context.dp(8), context.dp(12), context.dp(8))
            setTextColor(context.getColor(R.color.neo_on_surface))
            setHintTextColor(context.getColor(R.color.neo_on_surface_variant))
            background = context.getDrawable(R.drawable.bg_chip)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = context.dp(10) }
        }
        root.addView(search)

        val adapter = TocAdapter { index ->
            dialog.dismiss()
            onPick(index)
        }
        adapter.submit(titles, current)

        val recycler = RecyclerView(context).apply {
            layoutManager = LinearLayoutManager(context)
            this.adapter = adapter
            itemAnimator = null
            clipToPadding = false
            setPadding(0, 0, 0, context.dp(24))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                (context.resources.displayMetrics.heightPixels * 0.66f).toInt()
            )
        }
        root.addView(recycler)

        // 打开时直接滚到当前章
        recycler.post { if (current in titles.indices) recycler.scrollToPosition(current) }

        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                adapter.filter(s?.toString().orEmpty())
            }
        })

        dialog.setContentView(root)
        dialog.show()
        runCatching { dialog.behavior.state = BottomSheetBehavior.STATE_EXPANDED }
    }

    private class TocAdapter(
        private val onPick: (Int) -> Unit
    ) : RecyclerView.Adapter<TocAdapter.Holder>() {

        private val all = ArrayList<Pair<Int, String>>()
        private val visible = ArrayList<Pair<Int, String>>()
        private var current = -1

        fun submit(titles: List<String>, current: Int) {
            all.clear()
            titles.forEachIndexed { index, title -> all.add(index to title) }
            visible.clear()
            visible.addAll(all)
            this.current = current
            notifyDataSetChanged()
        }

        fun filter(query: String) {
            visible.clear()
            if (query.isBlank()) {
                visible.addAll(all)
            } else {
                val keyword = query.trim()
                all.forEach { pair ->
                    if (pair.second.contains(keyword, ignoreCase = true)) visible.add(pair)
                }
            }
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val context = parent.context
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(context.dp(2), context.dp(13), context.dp(2), context.dp(13))
                isClickable = true
                isFocusable = true
            }
            val title = TextView(context).apply {
                textSize = 14f
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val badge = TextView(context).apply {
                text = "在读"
                textSize = 11f
                visibility = View.GONE
            }
            row.addView(title)
            row.addView(badge)
            return Holder(row, title, badge)
        }

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val item = visible[position]
            val context = holder.itemView.context
            holder.title.text = item.second
            holder.title.setTextColor(context.getColor(R.color.neo_on_surface))
            val isCurrent = item.first == current
            holder.badge.visibility = if (isCurrent) View.VISIBLE else View.GONE
            holder.badge.setTextColor(context.getColor(R.color.neo_primary))
            holder.title.alpha = if (isCurrent) 1f else 0.82f
            holder.itemView.setOnClickListener { onPick(item.first) }
        }

        override fun getItemCount(): Int = visible.size

        class Holder(
            itemView: View,
            val title: TextView,
            val badge: TextView
        ) : RecyclerView.ViewHolder(itemView)
    }

    private fun handle(context: Context): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(context.dp(36), context.dp(4)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            topMargin = context.dp(6)
            bottomMargin = context.dp(10)
        }
        background = android.graphics.drawable.GradientDrawable().apply {
            cornerRadius = context.dp(2).toFloat()
            setColor(0x33000000)
        }
    }

    private fun Context.dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
