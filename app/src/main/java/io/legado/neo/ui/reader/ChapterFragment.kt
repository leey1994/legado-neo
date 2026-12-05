package io.legado.neo.ui.reader

import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import io.legado.neo.R
import io.legado.neo.data.NeoApp
import io.legado.neo.data.source.SourceEngine
import io.legado.neo.data.source.SourceRegistry
import io.legado.neo.data.toSource
import kotlinx.coroutines.launch

/** 单章阅读页：正文懒加载 + 章内字符偏移的保存与恢复 + 失败可点重试。 */
class ChapterFragment : Fragment() {

    private var scrollView: ScrollView? = null
    private var textView: TextView? = null
    private var bookId: Long = 0L
    private var chapterIndex: Int = 0

    private var rawContent: String = ""
    private var pendingOffset = 0
    private val handler = Handler(Looper.getMainLooper())
    private val saveTask = Runnable { persistOffset() }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_chapter, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        bookId = arguments?.getLong(ARG_BOOK_ID) ?: 0L
        chapterIndex = arguments?.getInt(ARG_INDEX) ?: 0

        val sv = view as ScrollView
        scrollView = sv
        val text = sv.getChildAt(0) as TextView
        textView = text
        text.text = "载入中…"
        refreshStyle()

        sv.setOnScrollChangeListener { _, _, scrollY, _, _ ->
            val layout = text.layout ?: return@setOnScrollChangeListener
            if (layout.lineCount <= 0) return@setOnScrollChangeListener
            pendingOffset = layout.getLineStart(layout.getLineForVertical(scrollY))
            scheduleSave()
        }

        loadChapter()
    }

    private fun loadChapter() {
        val context = context ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val database = NeoApp.database(context)
            val chapter = database.chapterDao().get(bookId, chapterIndex)
            if (chapter == null) {
                textView?.text = "章节不存在。"
                return@launch
            }
            if (chapter.content.isNotEmpty()) {
                show(chapter.content)
                return@launch
            }
            if (chapter.url.isEmpty()) {
                hint("本章暂无正文。")
                return@launch
            }

            textView?.text = "正在抓取正文…"
            val book = database.bookDao().get(bookId)
            val stored = book?.sourceName?.let { name ->
                database.sourceDao().enabled().firstOrNull { it.name == name }
            }
            val source = stored?.toSource() ?: SourceRegistry.byName(book?.sourceName)
            if (source == null) {
                hint("找不到对应的书源。")
                return@launch
            }
            val result = runCatching { SourceEngine().content(source, chapter.url) }
            result.onSuccess { content ->
                if (content.isBlank()) {
                    hint("正文为空，可能书源规则已失效。点此重试。")
                } else {
                    database.chapterDao().updateContent(bookId, chapterIndex, content)
                    show(content)
                }
            }
            result.onFailure { error ->
                hint("正文抓取失败：${error.message}\n点此重试。")
            }
        }
    }

    /** 失败态：给一行可点击重试的提示，不把异常吞掉。 */
    private fun hint(message: String) {
        val text = textView ?: return
        rawContent = ""
        text.text = message
        text.setTextColor(Color.parseColor(ReaderTheme.current.muted))
        text.setOnClickListener {
            text.setOnClickListener(null)
            text.text = "正在抓取正文…"
            loadChapter()
        }
    }

    private fun show(content: String) {
        textView?.setOnClickListener(null)
        rawContent = content
        render()
        pendingOffset = 0
        restoreOffset()
    }

    /** 按当前字体 / 段距重排正文，并尽量维持滚动锚点。 */
    private fun render() {
        val text = textView ?: return
        if (rawContent.isEmpty()) return
        val layout = text.layout
        val anchor = if (layout != null && text.text.isNotEmpty()) {
            layout.getLineStart(layout.getLineForVertical(scrollView?.scrollY ?: 0))
        } else {
            pendingOffset
        }

        text.text = ReaderTheme.formatBody(rawContent)
        text.typeface = ReaderTheme.typeface
        text.setTextColor(Color.parseColor(ReaderTheme.current.ink))
        text.textSize = ReaderTheme.fontSizeSp.toFloat()
        text.setLineSpacing(0f, ReaderTheme.lineSpacing)

        val anchorOffset = anchor.coerceIn(0, text.text.length)
        text.post {
            val current = text.layout ?: return@post
            val line = current.getLineForOffset(anchorOffset)
            scrollView?.scrollTo(0, current.getLineTop(line))
        }
        pendingOffset = anchorOffset
    }

    /** 只在“上次读到本章”时恢复位置，避免跳章后莫名滚到中间。 */
    private fun restoreOffset() {
        val context = context ?: return
        viewLifecycleOwner.lifecycleScope.launch {
            val book = NeoApp.database(context).bookDao().get(bookId) ?: return@launch
            if (book.lastChapter != chapterIndex || book.lastOffset <= 0) return@launch
            val target = book.lastOffset
            textView?.post {
                val text = textView ?: return@post
                val layout = text.layout ?: return@post
                val offset = target.coerceIn(0, text.text.length)
                val line = layout.getLineForOffset(offset)
                scrollView?.scrollTo(0, layout.getLineTop(line))
                pendingOffset = offset
            }
        }
    }

    private fun scheduleSave() {
        handler.removeCallbacks(saveTask)
        handler.postDelayed(saveTask, 600L)
    }

    private fun persistOffset() {
        if (!isAdded) return
        val context = context ?: return
        val offset = pendingOffset
        viewLifecycleOwner.lifecycleScope.launch {
            runCatching {
                NeoApp.database(context).bookDao().updateOffset(bookId, offset)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(saveTask)
        if (isAdded) persistOffset()
    }

    override fun onDestroyView() {
        handler.removeCallbacks(saveTask)
        scrollView = null
        textView = null
        super.onDestroyView()
    }

    /** 字号、行距、字体、段距、背景变化时由 Activity 调用，不重建页面。 */
    fun refreshStyle() {
        val theme = ReaderTheme.current
        view?.setBackgroundColor(Color.parseColor(theme.bg))
        textView?.let { text ->
            text.setTextColor(Color.parseColor(theme.ink))
            text.textSize = ReaderTheme.fontSizeSp.toFloat()
            text.setLineSpacing(0f, ReaderTheme.lineSpacing)
            text.typeface = ReaderTheme.typeface
        }
        if (rawContent.isNotEmpty()) render()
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
