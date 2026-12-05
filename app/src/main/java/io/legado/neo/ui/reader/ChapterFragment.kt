package io.legado.neo.ui.reader

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import io.legado.neo.R
import io.legado.neo.data.NeoApp
import kotlinx.coroutines.launch

/** 单章阅读页：正文按需从 Room 读取，随 RecyclerView 回收。 */
class ChapterFragment : Fragment() {

    private var textView: TextView? = null
    private var bookId: Long = 0L
    private var chapterIndex: Int = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_chapter, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        bookId = arguments?.getLong(ARG_BOOK_ID) ?: 0L
        chapterIndex = arguments?.getInt(ARG_INDEX) ?: 0

        val text = view.findViewById<TextView>(R.id.chapter_text)
        textView = text
        text.text = "载入中…"
        refreshStyle()

        viewLifecycleOwner.lifecycleScope.launch {
            val chapter = NeoApp.database(requireContext()).chapterDao().get(bookId, chapterIndex)
            textView?.text = chapter?.content ?: "本章暂无正文。"
        }
    }

    /** 字号、行距、背景变化时由 Activity 调用，不重建页面。 */
    fun refreshStyle() {
        val theme = ReaderTheme.current
        view?.setBackgroundColor(Color.parseColor(theme.bg))
        textView?.let { text ->
            text.setTextColor(Color.parseColor(theme.ink))
            text.textSize = ReaderTheme.fontSizeSp.toFloat()
            text.setLineSpacing(0f, ReaderTheme.lineSpacing)
        }
    }

    companion object {
        private const val ARG_BOOK_ID = "bookId"
        private const val ARG_INDEX = "chapterIndex"

        fun newInstance(bookId: Long, index: Int): ChapterFragment = ChapterFragment().apply {
            arguments = Bundle().apply {
                putLong(ARG_BOOK_ID, bookId)
                putInt(ARG_INDEX, index)
            }
        }
    }
}
