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
import io.legado.neo.data.source.SourceEngine
import io.legado.neo.data.source.SourceRegistry
import io.legado.neo.data.source.toSource
import kotlinx.coroutines.launch

/** 单章阅读页：库里有正文就直接用，没有则按章节 url 抓取并回填。 */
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
            val database = NeoApp.database(requireContext())
            val chapter = database.chapterDao().get(bookId, chapterIndex)
            if (chapter == null) {
                textView?.text = "章节不存在。"
                return@launch
            }
            if (chapter.content.isNotEmpty()) {
                textView?.text = chapter.content
                return@launch
            }
            val url = chapter.url
            if (url.isEmpty()) {
                textView?.text = "本章暂无正文。"
                return@launch
            }

            textView?.text = "正在抓取正文…"
            val book = database.bookDao().get(bookId)
            val stored = book?.sourceName?.let { name ->
                database.sourceDao().enabled().firstOrNull { it.name == name }
            }
            val source = stored?.toSource() ?: SourceRegistry.byName(book?.sourceName)
            if (source == null) {
                textView?.text = "找不到对应的书源。"
                return@launch
            }
            runCatching { SourceEngine().content(source, url) }
                .onSuccess { content ->
                    if (content.isBlank()) {
                        textView?.text = "正文为空，可能书源规则已失效。"
                    } else {
                        database.chapterDao().updateContent(bookId, chapterIndex, content)
                        textView?.text = content
                    }
                }
                .onFailure { error ->
                    textView?.text = "正文抓取失败：${error.message}"
                }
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
