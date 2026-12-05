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

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_chapter, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val index = arguments?.getInt(ARG_INDEX) ?: 0
        val theme = ReaderTheme.current
        view.setBackgroundColor(Color.parseColor(theme.bg))

        val text = view.findViewById<TextView>(R.id.chapter_text)
        text.setTextColor(Color.parseColor(theme.ink))
        text.text = SampleBooks.chapterText(index)
    }

    companion object {
        private const val ARG_INDEX = "chapterIndex"

        fun newInstance(index: Int): ChapterFragment = ChapterFragment().apply {
            arguments = Bundle().apply { putInt(ARG_INDEX, index) }
        }
    }
}
