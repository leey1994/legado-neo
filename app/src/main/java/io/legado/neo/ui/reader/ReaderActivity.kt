package io.legado.neo.ui.reader

import android.graphics.Color
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.viewpager2.widget.ViewPager2
import io.legado.neo.R
import io.legado.neo.data.ChapterEntity
import io.legado.neo.data.NeoApp
import io.legado.neo.data.NeoDatabase
import io.legado.neo.data.source.BookSource
import io.legado.neo.data.source.SourceEngine
import io.legado.neo.data.toSource
import io.legado.neo.databinding.ActivityReaderBinding
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

/**
 * 阅读器壳：
 * - 横向：左右 1/3 切章、中间切控制层；纵向：上下 1/3 切章
 * - 章节正文、目录、进度全部来自 Room
 * - 章内偏移、TTS 朗读（可调语速、跨章续读）、后三章预缓存
 * - 音量键翻章、阅读中常亮、进度条拖动时预览章节名
 */
class ReaderActivity : AppCompatActivity() {

    private lateinit var binding: ActivityReaderBinding
    private var bookId: Long = 0L
    private var chapters: List<ChapterEntity> = emptyList()
    private var chromeVisible = true

    private var tts: TextToSpeech? = null
    private var speaking = false

    /** 自动续读时预期的页下标；onPageSelected 命中它才继续朗读。 */
    private var pendingAutoIndex = -1

    private val sourceEngine = SourceEngine()
    private val prefetching = mutableSetOf<Int>()

    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityReaderBinding.inflate(layoutInflater)
        setContentView(binding.root)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        bookId = intent.getLongExtra(EXTRA_BOOK_ID, 0L)
        val explicit = intent.getIntExtra(EXTRA_CHAPTER, -1)
        ReaderTheme.load(this)
        initTts()

        binding.btnBack.setOnClickListener { finish() }
        binding.btnToc.setOnClickListener { showToc() }
        binding.btnTocBottom.setOnClickListener { showToc() }
        binding.btnPrev.setOnClickListener { goTo(binding.pager.currentItem - 1) }
        binding.btnTheme.setOnClickListener {
            ReaderTheme.next(this)
            applyTheme()
        }
        binding.btnSettings.setOnClickListener {
            ReaderSettingsSheet.show(this) {
                applyTypography()
                applySpeechRate()
                applyPageMode()
            }
        }
        binding.btnTts.setOnClickListener { toggleTts() }

        // 拖动时只预览章节名与页码，松手才真跳：边拖边跳会连发多次抓取请求
        binding.seekProgress.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser || chapters.isEmpty()) return
                binding.labelProgress.text = "${progress + 1}/${chapters.size}"
                binding.readerChapter.text =
                    chapters.getOrNull(progress)?.title?.let { "$it（松手跳转）" } ?: ""
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) = Unit

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                val target = seekBar?.progress ?: return
                if (target != binding.pager.currentItem) {
                    binding.pager.setCurrentItem(target, true)
                } else {
                    updateChapterLabel(target)
                }
            }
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
        // 首次装载就把方向定好，避免切方向导致页号回落
        binding.pager.orientation = if (ReaderPrefs.pageMode(this) == 1) {
            ViewPager2.ORIENTATION_VERTICAL
        } else {
            ViewPager2.ORIENTATION_HORIZONTAL
        }
        binding.pager.adapter = ChapterPagerAdapter(this, bookId, chapters.size)
        binding.pager.setCurrentItem(start, false)
        updateChapterLabel(start)
        prefetch(start)

        binding.pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateChapterLabel(position)
                binding.seekProgress.progress = position
                saveState(position)
                prefetch(position)

                if (position == pendingAutoIndex) {
                    pendingAutoIndex = -1
                    continueSpeaking(position)
                } else {
                    pendingAutoIndex = -1
                    stopSpeaking()
                }
            }
        })
    }

    private fun saveState(position: Int) {
        if (chapters.isEmpty()) return
        val percent = ((position + 1) * 100) / chapters.size
        lifecycleScope.launch {
            NeoApp.database(this@ReaderActivity).bookDao()
                .updateReadingState(bookId, position, percent, 0, System.currentTimeMillis())
        }
    }

    private fun updateChapterLabel(position: Int) {
        binding.readerChapter.text = chapters.getOrNull(position)?.title ?: ""
        binding.labelProgress.text = "${position + 1}/${chapters.size}"
    }

    /** 背景变化：重设控制层配色，并让已创建的章节页直接换色，不重建。 */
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
        binding.btnTts.setTextColor(Color.parseColor(theme.muted))

        supportFragmentManager.fragments.forEach { fragment ->
            if (fragment is ChapterFragment) fragment.refreshStyle()
        }
    }

    /** 翻页方向切换：记住当前页，切完再补回，不让阅读位置丢。 */
    private fun applyPageMode() {
        val target = binding.pager.currentItem
        val orientation = if (ReaderPrefs.pageMode(this) == 1) {
            ViewPager2.ORIENTATION_VERTICAL
        } else {
            ViewPager2.ORIENTATION_HORIZONTAL
        }
        if (binding.pager.orientation == orientation) return
        binding.pager.orientation = orientation
        binding.pager.setCurrentItem(target, false)
    }

    /** 字号 / 行距 / 字体 / 段距变化：直接刷已创建的章节页。 */
    private fun applyTypography() {
        supportFragmentManager.fragments.forEach { fragment ->
            if (fragment is ChapterFragment) fragment.refreshStyle()
        }
    }

    /** 语速变化：已初始化的引擎直接改。 */
    private fun applySpeechRate() {
        if (tts == null) return
        runCatching { tts?.setSpeechRate(ReaderPrefs.speechRate(this)) }
    }

    /** 预取后三章正文写库，切过去就不用等网络。 */
    private fun prefetch(from: Int) {
        if (chapters.isEmpty()) return
        val targets = ((from + 1)..(from + PREFETCH_AHEAD)).filter { it in chapters.indices }
        if (targets.isEmpty()) return

        lifecycleScope.launch {
            val database = NeoApp.database(this@ReaderActivity)
            val book = database.bookDao().get(bookId) ?: return@launch
            val rule: BookSource = database.sourceDao().enabled()
                .firstOrNull { it.name == book.sourceName }?.toSource() ?: return@launch

            for (index in targets) {
                if (index in prefetching) continue
                val chapter = chapters.getOrNull(index) ?: continue
                if (chapter.content.isNotBlank() || chapter.url.isEmpty()) continue

                prefetching += index
                val text = runCatching { sourceEngine.content(rule, chapter.url) }
                    .getOrDefault("")
                prefetching -= index

                if (text.isNotBlank()) {
                    database.chapterDao().updateContent(bookId, index, text)
                    chapters = database.chapterDao().all(bookId)
                }
            }
        }
    }

    private fun showToc() {
        if (chapters.isEmpty()) return
        TocSheet.show(
            this,
            chapters.map { it.title },
            binding.pager.currentItem
        ) { index -> goTo(index) }
    }

    private fun goTo(position: Int) {
        if (position in chapters.indices) {
            binding.pager.setCurrentItem(position, true)
        }
    }

    /** 音量键翻章：可在设置里关掉，关掉后交回系统调音量。 */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (!ReaderPrefs.volumeKeys(this)) return super.onKeyDown(keyCode, event)
        val current = binding.pager.currentItem
        return when (keyCode) {
            KeyEvent.KEYCODE_VOLUME_DOWN -> {
                if (current < chapters.lastIndex) goTo(current + 1) else toast("已经是最后一章")
                true
            }
            KeyEvent.KEYCODE_VOLUME_UP -> {
                if (current > 0) goTo(current - 1) else toast("已经是第一章")
                true
            }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    // ---- 正文 ----

    /** 取章正文：库里有就用，没有就抓一次并回写。 */
    private suspend fun loadText(index: Int): String {
        val database = NeoApp.database(this@ReaderActivity)
        val chapter = database.chapterDao().get(bookId, index) ?: return ""
        if (chapter.content.isNotBlank()) return chapter.content
        if (chapter.url.isEmpty()) return ""

        val rule = currentSource(database) ?: return ""
        val text = runCatching { sourceEngine.content(rule, chapter.url) }.getOrDefault("")
        if (text.isNotBlank()) {
            database.chapterDao().updateContent(bookId, index, text)
            chapters = database.chapterDao().all(bookId)
        }
        return text
    }

    private suspend fun currentSource(database: NeoDatabase): BookSource? {
        val book = database.bookDao().get(bookId) ?: return null
        return database.sourceDao().enabled()
            .firstOrNull { it.name == book.sourceName }?.toSource()
    }

    // ---- TTS ----

    private fun initTts() {
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) configureTts()
        }
    }

    private fun configureTts() {
        val engine = tts ?: return
        val result = engine.setLanguage(Locale.CHINA)
        if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
        engine.setSpeechRate(ReaderPrefs.speechRate(this))
        engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) = Unit

            override fun onDone(utteranceId: String?) {
                if (utteranceId != LAST_SEGMENT) return
                runOnUiThread {
                    if (!speaking) return@runOnUiThread
                    playNextChapter()
                }
            }

            override fun onError(utteranceId: String?) {
                runOnUiThread { setSpeaking(false) }
            }
        })
    }

    /** 一章读完自动进下一章；最后一章停下来。 */
    private fun playNextChapter() {
        val next = binding.pager.currentItem + 1
        if (next > chapters.size - 1) {
            setSpeaking(false)
            toast("已读完最后一章")
            return
        }
        pendingAutoIndex = next
        // 直接跳页不带动画：平滑滚动会让 onPageSelected 晚到，反而容易被误判为手动翻页
        binding.pager.setCurrentItem(next, false)
    }

    /** 自动切章后继续朗读新章。 */
    private fun continueSpeaking(index: Int) {
        lifecycleScope.launch {
            val text = loadText(index)
            if (text.isBlank()) {
                setSpeaking(false)
                toast("下一章正文未就绪，朗读已停")
                return@launch
            }
            applySpeechRate()
            speak(text)
            setSpeaking(true)
        }
    }

    private fun toggleTts() {
        val engine = tts
        if (engine == null) {
            toast("语音引擎还在初始化，稍后再试")
            return
        }
        if (speaking) {
            stopSpeaking()
            return
        }

        val index = binding.pager.currentItem
        if (chapters.getOrNull(index) == null) return
        lifecycleScope.launch {
            val text = loadText(index)
            if (text.isBlank()) {
                toast("本章还没有正文")
                return@launch
            }
            applySpeechRate()
            speak(text)
            setSpeaking(true)
        }
    }

    /** Android TTS 单次输入有长度上限，按段排队播放，最后一段带专用 id 用于续章。 */
    private fun speak(text: String) {
        val engine = tts ?: return
        val limit = TextToSpeech.getMaxSpeechInputLength() - 64
        var start = 0
        var first = true
        while (start < text.length) {
            val end = minOf(start + limit, text.length)
            val isLast = end >= text.length
            val queue = if (first) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(
                text.substring(start, end),
                queue,
                null,
                if (isLast) LAST_SEGMENT else "seg-$start"
            )
            first = false
            start = end
        }
    }

    private fun stopSpeaking() {
        pendingAutoIndex = -1
        if (!speaking) return
        tts?.stop()
        setSpeaking(false)
    }

    private fun setSpeaking(value: Boolean) {
        speaking = value
        binding.btnTts.text = if (value) "停止" else getString(R.string.reader_tts)
    }

    override fun onStop() {
        super.onStop()
        stopSpeaking()
    }

    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        super.onDestroy()
    }

    // ---- 手势 ----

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
        val height = binding.root.height.toFloat()
        if (width <= 0f || height <= 0f) return
        if (binding.topBar.visibility == View.VISIBLE && y <= binding.topBar.bottom) return
        if (binding.bottomBar.visibility == View.VISIBLE && y >= binding.bottomBar.top) return

        // 纵向模式按上下三分之一切章，横向模式按左右三分之一
        if (ReaderPrefs.pageMode(this) == 1) {
            when {
                y < height / 3f -> goTo(binding.pager.currentItem - 1)
                y > height * 2f / 3f -> goTo(binding.pager.currentItem + 1)
                else -> toggleChrome()
            }
            return
        }

        when {
            x < width / 3f -> goTo(binding.pager.currentItem - 1)
            x > width * 2f / 3f -> goTo(binding.pager.currentItem + 1)
            else -> toggleChrome()
        }
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_BOOK_ID = "bookId"
        const val EXTRA_CHAPTER = "chapter"
        private const val LAST_SEGMENT = "seg-last"
        private const val PREFETCH_AHEAD = 3
    }
}
