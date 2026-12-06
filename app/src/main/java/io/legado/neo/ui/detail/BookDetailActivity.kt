package io.legado.neo.ui.detail

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.legado.neo.R
import io.legado.neo.data.ChapterEntity
import io.legado.neo.data.NeoApp
import io.legado.neo.data.source.BookSource
import io.legado.neo.data.source.SearchHit
import io.legado.neo.data.source.SourceEngine
import io.legado.neo.data.toSource
import io.legado.neo.databinding.ActivityBookDetailBinding
import io.legado.neo.ui.reader.ReaderActivity
import io.legado.neo.ui.reader.TocSheet
import io.legado.neo.ui.shelf.Book
import io.legado.neo.ui.shelf.toBook
import io.legado.neo.widget.OptionSheet
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** 书籍详情：hero + 简介 + 目录前四章 + 完整目录 + 更新目录 + 真实换源（附候选章数）+ 整本缓存。 */
class BookDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityBookDetailBinding
    private var book: Book? = null
    private val engine = SourceEngine()
    private var caching = false
    private var updating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBookDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSource.setOnClickListener { searchOtherSources() }
        binding.btnUpdate.setOnClickListener { updateToc() }
        binding.btnCache.setOnClickListener { toggleCacheAll() }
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
        binding.btnSource.text = getString(R.string.detail_source)
        if (!caching) {
            binding.btnCache.text = "缓存全部章节"
            binding.btnCache.isEnabled = true
        }
        if (!updating) restoreUpdateButton()

        binding.btnRead.setOnClickListener { openReader(ui.lastChapter) }
        binding.btnRead.text = if (ui.lastChapter > 0) {
            getString(R.string.opt_continue_reading)
        } else {
            getString(R.string.detail_start_reading)
        }

        binding.detailTocCount.setOnClickListener { showFullToc(ui) }

        binding.detailTocList.removeAllViews()
        toc.forEach { chapter -> binding.detailTocList.addView(chapterRow(chapter)) }
    }

    /** 完整目录弹层：详情页只列前四章，这里给全部。 */
    private fun showFullToc(ui: Book) {
        lifecycleScope.launch {
            val chapters = NeoApp.database(this@BookDetailActivity).chapterDao().all(ui.id)
            if (chapters.isEmpty()) {
                toast("目录还是空的，试试「换源」重新抓取")
                return@launch
            }
            TocSheet.show(
                this@BookDetailActivity,
                chapters.map { it.title },
                ui.lastChapter
            ) { index -> openReader(index) }
        }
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

    // ---- 更新目录 ----

    /** 拉一次最新目录，按 URL 做增量合并：已缓存的正文不丢，章号重排。 */
    private fun updateToc() {
        val current = book ?: return
        if (updating) return
        updating = true
        binding.btnUpdate.isEnabled = false
        binding.btnUpdate.text = "检查更新…"

        lifecycleScope.launch {
            val database = NeoApp.database(this@BookDetailActivity)

            fun done(text: String) {
                updating = false
                restoreUpdateButton()
                toast(text)
            }

            val source: BookSource? = database.sourceDao().enabled()
                .firstOrNull { it.name == current.sourceName }?.toSource()
            if (source == null) {
                done("找不到书源，无法更新目录")
                return@launch
            }
            val bookUrl = current.bookUrl
            if (bookUrl.isBlank()) {
                done("这本书没有目录地址，试试换源")
                return@launch
            }

            val latest = runCatching { engine.toc(source, bookUrl) }.getOrNull()
            if (latest.isNullOrEmpty()) {
                done("目录抓取失败，稍后再试")
                return@launch
            }

            val old = database.chapterDao().all(current.id)
            val cached = old.filter { it.url.isNotBlank() }
                .associate { it.url to it.content }
            val oldUrls = cached.keys
            val added = latest.count { it.url !in oldUrls }
            val removed = oldUrls.count { url -> latest.none { it.url == url } }

            if (added == 0 && removed == 0) {
                database.bookDao().updateSource(
                    current.id, current.sourceName, latest.size, current.coverUrl, bookUrl,
                    System.currentTimeMillis()
                )
                done("已是最新，共 ${latest.size} 章")
                return@launch
            }

            database.chapterDao().deleteByBook(current.id)
            database.chapterDao().upsertAll(
                latest.mapIndexed { index, chapter ->
                    ChapterEntity(
                        bookId = current.id,
                        chapterIndex = index,
                        title = chapter.title,
                        content = cached[chapter.url].orEmpty(),
                        url = chapter.url
                    )
                }
            )

            val keep = current.lastChapter.coerceIn(0, latest.size - 1)
            database.bookDao().updateSource(
                current.id, current.sourceName, latest.size, current.coverUrl, bookUrl,
                System.currentTimeMillis()
            )
            database.bookDao().updateReadingState(
                current.id, keep, current.progress, 0, System.currentTimeMillis()
            )

            val parts = ArrayList<String>()
            if (added > 0) parts += "新增 $added 章"
            if (removed > 0) parts += "下架 $removed 章"
            val suffix = if (parts.isEmpty()) "共 ${latest.size} 章" else parts.joinToString("，")
            done("更新完成：$suffix")
            load()
        }
    }

    private fun restoreUpdateButton() {
        binding.btnUpdate.isEnabled = true
        binding.btnUpdate.text = "更新目录"
    }

    // ---- 整本缓存 ----

    /** 串行抓取尚未缓存的章，再次点击可中断。 */
    private fun toggleCacheAll() {
        if (caching) {
            caching = false
            binding.btnCache.text = "正在停止…"
            return
        }

        val current = book ?: return
        caching = true
        binding.btnCache.text = "准备缓存…"

        lifecycleScope.launch {
            val database = NeoApp.database(this@BookDetailActivity)
            val source: BookSource = database.sourceDao().enabled()
                .firstOrNull { it.name == current.sourceName }?.toSource() ?: run {
                caching = false
                binding.btnCache.text = "缓存全部章节"
                toast("找不到书源，无法缓存")
                return@launch
            }

            val chapters = database.chapterDao().all(current.id)
            val pending = chapters.filter { it.content.isBlank() && it.url.isNotEmpty() }
            if (pending.isEmpty()) {
                caching = false
                binding.btnCache.text = "缓存全部章节"
                toast("已全部缓存，无需重复")
                return@launch
            }

            var done = 0
            var failed = 0
            for (chapter in pending) {
                if (!caching) break
                val text = runCatching { engine.content(source, chapter.url) }.getOrDefault("")
                if (text.isNotBlank()) {
                    database.chapterDao().updateContent(current.id, chapter.chapterIndex, text)
                } else {
                    failed++
                }
                done++
                binding.btnCache.text = "缓存中 $done/${pending.size} · 点此停止"
            }

            val interrupted = caching
            caching = false
            binding.btnCache.text = "缓存全部章节"
            val message = if (interrupted) {
                "已缓存 $done/${pending.size} 章（手动停止）"
            } else {
                "缓存完成：$done 章，失败 $failed 章"
            }
            toast(message)
        }
    }

    // ---- 换源 ----

    /** 在所有已启用书源里搜同名书，列出可切换的源（附候选源章数）。 */
    private fun searchOtherSources() {
        val current = book ?: return
        binding.btnSource.isEnabled = false
        binding.btnSource.text = "搜索中…"

        lifecycleScope.launch {
            val database = NeoApp.database(this@BookDetailActivity)
            val sources = database.sourceDao().enabled().map { it.toSource() }
            if (sources.isEmpty()) {
                restoreSourceButton()
                toast("没有启用的书源")
                return@launch
            }

            val lists = coroutineScope {
                sources.map { source ->
                    async {
                        runCatching { engine.search(source, current.title) }.getOrDefault(emptyList())
                    }
                }.awaitAll()
            }

            val normalized = current.title.replace(" ", "")
            val candidates = lists.flatten()
                .filter { hit ->
                    val sameName = hit.title.replace(" ", "").contains(normalized) ||
                        normalized.contains(hit.title.replace(" ", ""))
                    sameName && hit.author.ifEmpty { "佚名" } == current.author
                }
                .distinctBy { it.sourceUrl }

            if (candidates.isEmpty()) {
                restoreSourceButton()
                toast("其他书源暂无此书")
                return@launch
            }

            // 搜到之后逐个拉目录：只取章数和末章标题，换源最怕选到只有几章的残源
            // 最多取 6 个候选串行查，单源 10 秒超时，保证结果按候选顺序出
            binding.btnSource.text = "查目录中…"
            val byUrl = sources.associateBy { it.baseUrl }
            val tails = ArrayList<String>()
            for (hit in candidates.take(PROBE_LIMIT)) {
                val src = byUrl[hit.sourceUrl]
                val tail = if (src == null) {
                    "目录抓取失败"
                } else {
                    val toc = runCatching {
                        withTimeoutOrNull(10_000L) { engine.toc(src, hit.bookUrl) }
                    }.getOrNull()
                    if (toc.isNullOrEmpty()) {
                        "目录抓取失败"
                    } else {
                        "共 ${toc.size} 章 · ${toc.getOrNull(toc.size - 1)?.title.orEmpty()}"
                    }
                }
                tails += tail
            }

            val items = candidates.take(PROBE_LIMIT).mapIndexed { index, hit ->
                val tail = tails.getOrNull(index).orEmpty()
                OptionSheet.Item(
                    label = hit.source,
                    sub = "${hit.author} · ${hit.title} · $tail"
                ) { switchTo(hit) }
            }

            restoreSourceButton()
            OptionSheet.show(
                this@BookDetailActivity,
                getString(R.string.detail_source),
                "共 ${candidates.size} 个源可选，当前：${current.sourceName.ifEmpty { "未知" }}",
                items
            )
        }
    }

    /** 切换书源：重建目录，阅读进度按百分比映射到新章表。 */
    private fun switchTo(hit: SearchHit) {
        val current = book ?: return
        binding.btnSource.isEnabled = false
        binding.btnSource.text = "切换中…"

        lifecycleScope.launch {
            val database = NeoApp.database(this@BookDetailActivity)
            val entities = database.sourceDao().enabled()
            val sourceEntity = entities.firstOrNull { it.url == hit.sourceUrl }
                ?: entities.firstOrNull { it.name == hit.source }
            if (sourceEntity == null) {
                restoreSourceButton()
                toast("找不到书源：${hit.source}")
                return@launch
            }

            val source = sourceEntity.toSource()
            val toc = runCatching { engine.toc(source, hit.bookUrl) }.getOrNull()
            if (toc.isNullOrEmpty()) {
                restoreSourceButton()
                toast("该源目录抓取失败，已保留原源")
                return@launch
            }

            val info = runCatching { engine.info(source, hit.bookUrl) }.getOrNull()
            val cover = info?.cover?.takeIf { it.isNotEmpty() } ?: hit.cover

            val percent = current.progress.coerceIn(0, 100)
            val newIndex = ((percent.toFloat() / 100f) * toc.size).toInt()
                .coerceIn(0, toc.size - 1)

            database.chapterDao().deleteByBook(current.id)
            database.chapterDao().upsertAll(
                toc.mapIndexed { index, chapter ->
                    ChapterEntity(
                        bookId = current.id,
                        chapterIndex = index,
                        title = chapter.title,
                        content = "",
                        url = chapter.url
                    )
                }
            )
            // 换源后 bookUrl 必须跟着换，否则后续「更新目录」会去抓旧源的地址
            database.bookDao().updateSource(
                current.id, source.name, toc.size, cover, hit.bookUrl, System.currentTimeMillis()
            )
            database.bookDao().updateReadingState(
                current.id, newIndex, percent, 0, System.currentTimeMillis()
            )

            restoreSourceButton()
            toast("已切换到「${source.name}」，共 ${toc.size} 章")
            load()
        }
    }

    private fun restoreSourceButton() {
        binding.btnSource.isEnabled = true
        binding.btnSource.text = getString(R.string.detail_source)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    companion object {
        const val EXTRA_BOOK_ID = "bookId"

        /** 换源候选最多预查 6 个目录，再多也只是回到点进去再看。 */
        private const val PROBE_LIMIT = 6
    }
}
