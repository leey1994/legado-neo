package io.legado.neo.ui.reader

import android.graphics.Color
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.SeekBar
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import io.legado.neo.R
import io.legado.neo.data.ChapterEntity
import io.legado.neo.data.NeoApp
import io.legado.neo.databinding.ActivityReaderBinding
import io.legado.neo.widget.OptionSheet
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 阅读器壳：
 * - 左右 1/3 点击切章，中间 1/3 切控制层
 * - 章节正文、目录、进度全部来自 Room
 */
class ReaderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReaderBinding
    private var bookId: Long = 0L
    private var chapters: List<ChapterEntity> = emptyList()
    private var chromeVisible = true

    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReaderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        bookId = intent.getLongExtra(EXTRA_BOOK_ID, 0L)
        val explicit = intent.getIntExtra(EXTRA_CHAPTER, -1)
        ReaderTheme.load(this)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnToc.setOnClickListener { showToc() }
        binding.btnTocBottom.setOnClickListener { showToc() }
        binding.btnPrev.setOnClickListener { goTo(binding.pager.currentItem - 1) }
        binding.btnTheme.setOnClickListener {
            ReaderTheme.next(this)
            applyTheme()
        }
        binding.btnSettings.setOnClickListener {
            ReaderSettingsSheet.show(this) { applyTypography() }
        }
        binding.seekProgress.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser && progress != binding.pager.currentItem) {
                    binding.pager.setCurrentItem(progress, true)
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit
            override fun onStopTrackingTouch(seekBar: SeekBar?) = Unit
        })

        load(explicit)
    }

    private fun load(explicit: Int) {
        lifecycleScope.launch {
            val database = NeoApp.database(this@ReaderActivity)
            val book = database.bookDao().get(bookId)
            if (book == null) {
                finish()
                return@launch
            }
            val list = database.chapterDao().all(bookId)
            if (list.isEmpty()) {
                finish()
                return@launch
            }
            chapters = list
            binding.readerTitle.text = book.title
            binding.seekProgress.max = chapters.size - 1
            installPager(if (explicit >= 0) explicit else book.lastChapter)
            applyTheme()
        }
    }

    private fun installPager(startChapter: Int) {
        val start = startChapter.coerceIn(0, chapters.size - 1)
        binding.pager.adapter = ChapterPagerAdapter(this, bookId, chapters.size)
        binding.pager.setCurrentItem(start, false)
        updateChapterLabel(start)

        binding.pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateChapterLabel(position)
                binding.seekProgress.progress = position
                saveProgress(position)
            }
        })
    }

    private fun saveProgress(position: Int) {
        if (chapters.isEmpty()) return
        val percent = ((position + 1) * 100) / chapters.size
        lifecycleScope.launch {
            NeoApp.database(this@ReaderActivity).bookDao()
                .updateProgress(bookId, position, percent, System.currentTimeMillis())
        }
    }

    private fun updateChapterLabel(position: Int) {
        binding.readerChapter.text = chapters.getOrNull(position)?.title ?: ""
        binding.labelProgress.text = "${position + 1}/${chapters.size}"
    }

    /** 背景变化：重设控制层配色，并重建页面让章节底色同步。 */
    private fun applyTheme() {
        val theme = ReaderTheme.current
        binding.readerRoot.setBackgroundColor(Color.parseColor(theme.bg))
        binding.readerTitle.setTextColor(Color.parseColor(theme.ink))
        binding.readerChapter.setTextColor(Color.parseColor(theme.muted))
        binding.labelProgress.setTextColor(Color.parseColor(theme.muted))
        binding.btnPrev.setTextColor(Color.parseColor(theme.muted))
        binding.btnTocBottom.setTextColor(Color.parseColor(theme.muted))
        binding.btnTheme.setTextColor(Color.parseColor(theme.muted))
        binding.btnSettings.setTextColor(Color.parseColor(theme.muted))

        if (chapters.isEmpty()) return
        val position = binding.pager.currentItem
        binding.pager.adapter = ChapterPagerAdapter(this, bookId, chapters.size)
        binding.pager.setCurrentItem(position, false)
    }

    /** 字号 / 行距变化：直接刷已创建的章节页，不重建。 */
    private fun applyTypography() {
        supportFragmentManager.fragments.forEach { fragment ->
            if (fragment is ChapterFragment) fragment.refreshStyle()
        }
    }

    private fun showToc() {
        if (chapters.isEmpty()) return
        val items = chapters.map { chapter ->
            OptionSheet.Item(
                chapter.title,
                sub = if (chapter.chapterIndex == binding.pager.currentItem) "当前章节" else null
            ) { goTo(chapter.chapterIndex) }
        }
        OptionSheet.show(
            this,
            getString(R.string.reader_toc),
            getString(R.string.reader_chapter_count, chapters.size),
            items
        )
    }

    private fun goTo(position: Int) {
        if (position in chapters.indices) {
            binding.pager.setCurrentItem(position, true)
        }
    }

    private fun toggleChrome() {
        chromeVisible = !chromeVisible
        if (chromeVisible) {
            binding.topBar.visibility = View.VISIBLE
            binding.bottomBar.visibility = View.VISIBLE
            binding.topBar.animate().alpha(1f).translationY(0f).setDuration(200).start()
            binding.bottomBar.animate().alpha(1f).translationY(0f).setDuration(200).start()
        } else {
            val topShift = -binding.topBar.height.toFloat()
            val bottomShift = binding.bottomBar.height.toFloat()
            binding.topBar.animate().alpha(0f).translationY(topShift).setDuration(200)
                .withEndAction {
                    if (!chromeVisible) binding.topBar.visibility = View.INVISIBLE
                }.start()
            binding.bottomBar.animate().alpha(0f).translationY(bottomShift).setDuration(200)
                .withEndAction {
                    if (!chromeVisible) binding.bottomBar.visibility = View.INVISIBLE
                }.start()
        }
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                downTime = ev.eventTime
            }

            MotionEvent.ACTION_UP -> {
                val dx = abs(ev.x - downX)
                val dy = abs(ev.y - downY)
                val duration = ev.eventTime - downTime
                if (dx < 16f && dy < 16f && duration < 350L) {
                    handleTap(ev.x, ev.y)
                }
            }
        }
        return super.dispatchTouchEvent(ev)
    }

    private fun handleTap(x: Float, y: Float) {
        val width = binding.root.width.toFloat()
        if (width <= 0f) return
        if (binding.topBar.visibility == View.VISIBLE && y <= binding.topBar.bottom) return
        if (binding.bottomBar.visibility == View.VISIBLE && y >= binding.bottomBar.top) return

        when {
            x < width / 3f -> goTo(binding.pager.currentItem - 1)
            x > width * 2f / 3f -> goTo(binding.pager.currentItem + 1)
            else -> toggleChrome()
        }
    }

    companion object {
        const val EXTRA_BOOK_ID = "bookId"
        const val EXTRA_CHAPTER = "chapter"
    }
}
