package io.legado.neo.ui.reader

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentActivity
import androidx.viewpager2.adapter.FragmentStateAdapter

class ChapterPagerAdapter(
    activity: FragmentActivity,
    private val bookId: Long,
    private val chapterCount: Int
) : FragmentStateAdapter(activity) {

    override fun getItemCount(): Int = chapterCount

    override fun createFragment(position: Int): Fragment = ChapterFragment.newInstance(bookId, position)
}
