package io.legado.neo.ui.reader

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.fragment.app.Fragment
import io.legado.neo.R
import io.legado.neo.ui.shelf.SampleBooks

/** 单章滚动阅读页；左右滑动切章由 ViewPager2 负责。 */
class ChapterFragment : Fragment() {

    private var textView: TextView? = null
    private var chapterIndex: Int = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_chapter, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        chapterIndex = arguments?.getInt(ARG_INDEX) ?: 0
        textView = view.findViewById<TextView>(R.id.chapter_text)
        textView?.text = SampleBooks.chapterText(chapterIndex)
        refreshStyle()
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
        private const val ARG_INDEX = "chapterIndex"

        fun newInstance(index: Int): ChapterFragment = ChapterFragment().apply {
            arguments = Bundle().apply { putInt(ARG_INDEX, index) }
        }
    }
}
