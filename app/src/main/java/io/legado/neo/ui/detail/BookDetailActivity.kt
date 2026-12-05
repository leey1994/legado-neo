package io.legado.neo.ui.detail

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.legado.neo.R
import io.legado.neo.data.ChapterEntity
import io.legado.neo.data.NeoApp
import io.legado.neo.databinding.ActivityBookDetailBinding
import io.legado.neo.ui.reader.ReaderActivity
import io.legado.neo.ui.shelf.Book
import io.legado.neo.ui.shelf.toBook
import io.legado.neo.widget.OptionSheet
import kotlinx.coroutines.launch

/** 书籍详情：hero + 简介 + 目录前四章 + 继续阅读。 */
class BookDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBookDetailBinding
    private var book: Book? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBookDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSource.setOnClickListener { showSourceSheet() }
        load()
    }

    private fun load() {
        val id = intent.getLongExtra(EXTRA_BOOK_ID, 0L)
        lifecycleScope.launch {
            val database = NeoApp.database(this@BookDetailActivity)
            val entity = database.bookDao().get(id)
            if (entity == null) {
                finish()
                return@launch
            }
            val ui = entity.toBook()
            book = ui
            val currentChapter = database.chapterDao().get(id, entity.lastChapter)
            bind(ui, database.chapterDao().head(id, 4), entity.lastOffset, currentChapter)
        }
    }

    private fun bind(
        ui: Book,
        toc: List<ChapterEntity>,
        offset: Int,
        current: ChapterEntity?
    ) {
        binding.detailTitle.text = ui.title
        binding.detailAuthor.text = getString(R.string.detail_author, ui.author)
        binding.detailProgress.setProgressCompat(ui.progress, false)
        binding.detailIntro.text = ui.intro
        binding.detailTocCount.text = getString(R.string.detail_toc_count_n, ui.chapterCount)
        binding.detailCover.bind(ui.title, ui.author, ui.startColor, ui.endColor, ui.coverUrl)
        binding.detailMeta.text = metaText(ui, offset, current)

        binding.btnRead.setOnClickListener { openReader(ui.lastChapter) }
        binding.btnRead.text = if (ui.lastChapter > 0) {
            getString(R.string.opt_continue_reading)
        } else {
            getString(R.string.detail_start_reading)
        }

        binding.detailTocList.removeAllViews()
        toc.forEach { chapter -> binding.detailTocList.addView(chapterRow(chapter)) }
    }

    /** 有正文时给出“第 N/M 章 · 第 P/Q 段 · 已读 x%”，否之退化为章级进度。 */
    private fun metaText(ui: Book, offset: Int, current: ChapterEntity?): String {
        val content = current?.content.orEmpty()
        if (content.isBlank()) {
            return getString(R.string.detail_meta, ui.chapterCount, ui.progress)
        }
        val paragraphs = content.split("\n\n").filter { it.isNotBlank() }
        if (paragraphs.isEmpty()) {
            return getString(R.string.detail_meta, ui.chapterCount, ui.progress)
        }
        var consumed = 0
        var paragraphIndex = 0
        for ((index, paragraph) in paragraphs.withIndex()) {
            consumed += paragraph.length + 2
            if (offset < consumed) {
                paragraphIndex = index
                break
            }
            paragraphIndex = index
        }
        return getString(
            R.string.detail_meta_exact,
            ui.lastChapter + 1,
            ui.chapterCount,
            paragraphIndex + 1,
            paragraphs.size,
            ui.progress
        )
    }

    private fun chapterRow(chapter: ChapterEntity): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(2), dp(13), dp(2), dp(13))
            isClickable = true
            setOnClickListener { openReader(chapter.chapterIndex) }
        }
        row.addView(TextView(this).apply {
            text = chapter.title
            textSize = 14f
            setTextColor(getColor(R.color.neo_on_surface))
        })
        return row
    }

    private fun openReader(chapter: Int) {
        val current = book ?: return
        startActivity(
            Intent(this, ReaderActivity::class.java)
                .putExtra(ReaderActivity.EXTRA_BOOK_ID, current.id)
                .putExtra(ReaderActivity.EXTRA_CHAPTER, chapter)
        )
    }

    private fun showSourceSheet() {
        val current = book ?: return
        val items = listOf(
            OptionSheet.Item("起点中文网", sub = "更新至第 ${current.chapterCount} 章 · 延迟 120ms"),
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
