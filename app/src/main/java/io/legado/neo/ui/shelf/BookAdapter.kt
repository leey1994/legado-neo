package io.legado.neo.ui.shelf

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.progressindicator.LinearProgressIndicator
import io.legado.neo.R
import io.legado.neo.widget.BookCoverView

class BookAdapter(
    private val onClick: (Book) -> Unit,
    private val onLongClick: (Book) -> Unit
) : RecyclerView.Adapter<BookAdapter.Holder>() {

    private val items = mutableListOf<Book>()

    fun submit(list: List<Book>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_book, parent, false)
        return Holder(view)
    }

    override fun onBindViewHolder(holder: Holder, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
        private val cover: BookCoverView = view.findViewById(R.id.cover)
        private val title: TextView = view.findViewById(R.id.book_title)
        private val meta: TextView = view.findViewById(R.id.book_meta)
        private val chapter: TextView = view.findViewById(R.id.book_chapter)
        private val progress: LinearProgressIndicator = view.findViewById(R.id.book_progress)

        fun bind(book: Book) {
            val context = itemView.context
            cover.bind(book.title, book.author, book.startColor, book.endColor, book.coverUrl)
            cover.contentDescription =
                context.getString(R.string.cover_desc, book.title, book.author, book.progress)
            title.text = book.title
            meta.text = context.getString(R.string.reading_progress_pair, book.author, book.progress)

            chapter.text = when {
                book.chapterCount <= 0 -> "目录未抓取"
                book.lastChapter <= 0 && book.progress == 0 -> "未开始 · 共 ${book.chapterCount} 章"
                book.lastChapter >= book.chapterCount - 1 -> "已到最后一章 · 共 ${book.chapterCount} 章"
                else -> "第 ${book.lastChapter + 1} 章 · 共 ${book.chapterCount} 章"
            }

            progress.setProgressCompat(book.progress, false)

            itemView.setOnClickListener { onClick(book) }
            itemView.setOnLongClickListener {
                onLongClick(book)
                true
            }
        }
    }
}
