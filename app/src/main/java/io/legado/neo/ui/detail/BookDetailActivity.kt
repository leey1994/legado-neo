package io.legado.neo.ui.detail

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.progressindicator.LinearProgressIndicator
import io.legado.neo.R
import io.legado.neo.databinding.ActivityBookDetailBinding
import io.legado.neo.ui.reader.ReaderActivity
import io.legado.neo.ui.shelf.Book
import io.legado.neo.ui.shelf.SampleBooks
import io.legado.neo.widget.BookCoverView
import io.legado.neo.widget.OptionSheet

/** 书籍详情：hero + 简介 + 目录前四章 + 继续阅读。 */
class BookDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBookDetailBinding
    private lateinit var book: Book

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBookDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val id = intent.getIntExtra(EXTRA_BOOK_ID, 0)
        book = SampleBooks.byId(id) ?: run {
            finish()
            return
        }

        bind()

        binding.btnBack.setOnClickListener { finish() }
        binding.btnRead.setOnClickListener { openReader(0) }
        binding.btnSource.setOnClickListener { showSourceSheet() }
    }

    private fun bind() {
        binding.detailTitle.text = book.title
        binding.detailAuthor.text = getString(R.string.detail_author, book.author)
        binding.detailMeta.text = getString(R.string.detail_meta, book.chapterCount, book.progress)
        binding.detailProgress.setProgressCompat(book.progress, false)
        binding.detailIntro.text = book.intro
        binding.detailTocCount.text = getString(R.string.detail_toc_count_n, book.chapterCount)
        binding.detailCover.bind(book.title, book.author, book.startColor, book.endColor)

        val count = minOf(4, SampleBooks.chapters.size)
        for (index in 0 until count) {
            binding.detailTocList.addView(chapterRow(index))
        }
    }

    private fun chapterRow(index: Int): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(13), dp(2), dp(13))
            isClickable = true
            setOnClickListener { openReader(index) }
        }
        row.addView(TextView(this).apply {
            text = SampleBooks.chapters.getOrElse(index) { "第${index + 1}章" }
            textSize = 14f
            setTextColor(getColor(R.color.neo_on_surface))
        })
        return row
    }

    private fun openReader(chapter: Int) {
        startActivity(
            Intent(this, ReaderActivity::class.java)
                .putExtra(ReaderActivity.EXTRA_BOOK_ID, book.id)
                .putExtra(ReaderActivity.EXTRA_CHAPTER, chapter)
        )
    }

    private fun showSourceSheet() {
        val items = listOf(
            OptionSheet.Item("起点中文网", sub = "更新至第 ${book.chapterCount} 章 · 延迟 120ms"),
            OptionSheet.Item("笔趣阁", sub = "广告较多"),
            OptionSheet.Item("番茄小说", sub = "更新稍慢")
        )
        OptionSheet.show(this, getString(R.string.detail_source), "共匹配到 3 个可用书源", items)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        const val EXTRA_BOOK_ID = "bookId"
    }
}
