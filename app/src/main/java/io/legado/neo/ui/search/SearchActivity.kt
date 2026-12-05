package io.legado.neo.ui.search

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import io.legado.neo.R
import io.legado.neo.data.BookEntity
import io.legado.neo.data.ChapterEntity
import io.legado.neo.data.NeoApp
import io.legado.neo.data.source.SearchHit
import io.legado.neo.data.source.SourceEngine
import io.legado.neo.data.toSource
import io.legado.neo.databinding.ActivitySearchBinding
import io.legado.neo.ui.source.SourceManagerActivity
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** 搜索：多书源并发（单源超时隔离、总量封顶）→ 去重合并 → 翻页追加 → 加书架。 */
class SearchActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySearchBinding
    private val engine = SourceEngine()
    private val adapter = SearchAdapter { hit -> addToShelf(hit) }

    private var keyword = ""
    private var page = 1
    private var loading = false
    private val shown = mutableListOf<SearchHit>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySearchBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.results.layoutManager = LinearLayoutManager(this)
        binding.results.adapter = adapter

        binding.labelStatus.setTextColor(getColor(R.color.neo_on_surface_variant))
        binding.inputKeyword.setTextColor(getColor(R.color.neo_on_surface))
        binding.inputKeyword.setHintTextColor(getColor(R.color.neo_on_surface_variant))
        binding.btnSources.setTextColor(getColor(R.color.neo_on_surface))

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSearch.setOnClickListener { startSearch() }
        binding.btnMore.setOnClickListener { loadMore() }
        binding.btnSources.setOnClickListener {
            startActivity(Intent(this, SourceManagerActivity::class.java))
        }
        binding.inputKeyword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                startSearch()
                true
            } else {
                false
            }
        }

        renderRecent()
    }

    override fun onResume() {
        super.onResume()
        refreshSourceLabel()
    }

    private fun refreshSourceLabel() {
        lifecycleScope.launch {
            val count = NeoApp.database(this@SearchActivity).sourceDao().enabled().size
            binding.btnSources.text = "书源 $count"
            if (binding.labelStatus.text.isNullOrBlank() || binding.labelStatus.text.startsWith("已启用")) {
                binding.labelStatus.text = "已启用 $count 个书源，单次最多搜 $SEARCH_SOURCE_CAP 个"
            }
        }
    }

    // ---- 搜索历史 ----

    private fun recentKeywords(): List<String> =
        prefs().getString(KEY_RECENT, "").orEmpty().split(SEP).filter { it.isNotBlank() }

    private fun rememberKeyword(word: String) {
        val list = recentKeywords().toMutableList()
        list.remove(word)
        list.add(0, word)
        while (list.size > RECENT_MAX) list.removeAt(list.size - 1)
        prefs().edit().putString(KEY_RECENT, list.joinToString(SEP)).apply()
        renderRecent()
    }

    private fun renderRecent() {
        val words = recentKeywords()
        binding.chipsRecent.removeAllViews()
        val visible = words.isNotEmpty() && shown.isEmpty()
        binding.chipsRecent.visibility = if (visible) View.VISIBLE else View.GONE
        if (!visible) return

        words.forEach { word ->
            val chip = layoutInflater.inflate(R.layout.item_group_chip, binding.chipsRecent, false) as Chip
            chip.text = word
            chip.isCheckable = false
            chip.setOnClickListener {
                binding.inputKeyword.setText(word)
                binding.inputKeyword.setSelection(word.length)
                startSearch()
            }
            binding.chipsRecent.addView(chip)
        }

        val clear = layoutInflater.inflate(R.layout.item_group_chip, binding.chipsRecent, false) as Chip
        clear.text = "清空历史"
        clear.setOnClickListener {
            prefs().edit().remove(KEY_RECENT).apply()
            renderRecent()
        }
        binding.chipsRecent.addView(clear)
    }

    private fun prefs() = getSharedPreferences("neo_search", MODE_PRIVATE)

    // ---- 搜索 ----

    private fun startSearch() {
        val input = binding.inputKeyword.text?.toString()?.trim().orEmpty()
        if (input.isEmpty()) {
            toast("先输入书名或作者")
            return
        }
        keyword = input
        page = 1
        shown.clear()
        adapter.submit(emptyList())
        rememberKeyword(input)
        binding.chipsRecent.visibility = View.GONE
        runSearch(reset = true)
    }

    private fun loadMore() {
        if (loading) return
        page += 1
        runSearch(reset = false)
    }

    private fun runSearch(reset: Boolean) {
        loading = true
        binding.progress.visibility = View.VISIBLE
        binding.btnMore.visibility = View.GONE
        binding.labelStatus.text = if (reset) "搜索中:$keyword" else "加载第 $page 页…"

        lifecycleScope.launch {
            val enabledSources = NeoApp.database(this@SearchActivity).sourceDao().enabled().map { it.toSource() }
            if (enabledSources.isEmpty()) {
                loading = false
                binding.progress.visibility = View.GONE
                binding.labelStatus.text = "没有启用的书源，先去「书源」导入"
                renderRecent()
                return@launch
            }

            // 订阅动辄上百个书源，全量并发会把网络打爆，只取前 N 个
            val sources = enabledSources.take(SEARCH_SOURCE_CAP)
            val skipped = enabledSources.size - sources.size
            val capNote = if (skipped > 0) " · 只搜前 ${sources.size} 源（另 $skipped 个已启用）" else ""

            // 每源独立超时：一个站卡住不该拖住整次搜索
            val outcomes = coroutineScope {
                sources.map { source ->
                    async {
                        val outcome = runCatching {
                            withTimeoutOrNull(SOURCE_TIMEOUT_MS) {
                                engine.search(source, keyword, page)
                            }
                        }
                        SourceOutcome(
                            name = source.name,
                            hits = outcome.getOrNull(),
                            error = outcome.exceptionOrNull()?.message
                        )
                    }
                }.awaitAll()
            }

            val keys = shown.map { keyOf(it) }.toMutableSet()
            var added = 0
            for (hit in outcomes.flatMap { it.hits.orEmpty() }) {
                if (hit.title.isEmpty()) continue
                val key = keyOf(hit)
                if (keys.contains(key)) continue
                keys.add(key)
                shown.add(hit)
                added++
            }
            adapter.submit(shown.toList())

            loading = false
            binding.progress.visibility = View.GONE
            val failures = outcomes.count { it.hits == null }
            val failedNames = outcomes.filter { it.hits == null }.map { it.name }.take(3)
            val suffix = if (failures == 0) "" else " · $failures 源失败（${
                failedNames.joinToString("、")
            }${if (failures > 3) " 等" else ""}）"

            if (added > 0) {
                binding.btnMore.visibility = View.VISIBLE
                binding.btnMore.text = "继续搜索（第 ${page + 1} 页）"
                binding.labelStatus.text =
                    "$keyword · ${sources.size} 源 · 第 $page 页 · 新增 $added 条 · 共 ${shown.size} 条$suffix$capNote"
            } else if (page > 1) {
                binding.labelStatus.text = "$keyword · 第 $page 页无新结果，已到底$suffix$capNote"
                toast("没有更多结果了")
            } else {
                binding.labelStatus.text = "$keyword · ${sources.size} 个书源均无结果$suffix$capNote"
            }
            renderRecent()
        }
    }

    private fun keyOf(hit: SearchHit): String =
        hit.title + "|" + hit.author + "|" + hit.sourceUrl

    private fun addToShelf(hit: SearchHit) {
        binding.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            val database = NeoApp.database(this@SearchActivity)
            val enabled = database.sourceDao().enabled()
            val sourceEntity = enabled.firstOrNull { it.url == hit.sourceUrl }
                ?: enabled.firstOrNull { it.name == hit.source }
            if (sourceEntity == null) {
                binding.progress.visibility = View.GONE
                toast("找不到书源:${hit.source}")
                return@launch
            }

            val source = sourceEntity.toSource()
            val toc = runCatching { engine.toc(source, hit.bookUrl) }.getOrDefault(emptyList())
            val info = runCatching { engine.info(source, hit.bookUrl) }.getOrNull()
            val bookId = hit.bookUrl.hashCode().toLong() and 0xFFFFFFFFL
            val intro = info?.intro?.takeIf { it.length >= 12 }
                ?: "来自${hit.source}。目录已抓取 ${toc.size} 章，正文打开时按需加载。"
            val cover = info?.cover?.takeIf { it.isNotEmpty() } ?: hit.cover

            database.bookDao().upsertAll(
                listOf(
                    BookEntity(
                        id = bookId,
                        title = hit.title,
                        author = hit.author.ifEmpty { "佚名" },
                        groupName = "未分组",
                        intro = intro,
                        startColor = colorFor(bookId),
                        endColor = colorFor(bookId + 3),
                        chapterCount = toc.size,
                        lastChapter = 0,
                        progress = 0,
                        updatedAt = System.currentTimeMillis(),
                        sourceName = source.name,
                        coverUrl = cover,
                        bookUrl = hit.bookUrl
                    )
                )
            )
            database.chapterDao().upsertAll(
                toc.mapIndexed { index, chapter ->
                    ChapterEntity(
                        bookId = bookId,
                        chapterIndex = index,
                        title = chapter.title,
                        content = "",
                        url = chapter.url
                    )
                }
            )

            binding.progress.visibility = View.GONE
            toast("已加入书架:${hit.title}（${toc.size} 章）")
            renderRecent()
        }
    }

    /** 稳定取封面配色，避免全部一个色。 */
    private fun colorFor(seed: Long): String {
        val palette = listOf("#4B6A5C", "#C08A5A", "#6F89AD", "#A87B8C", "#8F8F5C", "#5B9490", "#7A6FA8")
        return palette[((seed % palette.size) + palette.size).toInt() % palette.size]
    }

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    /** 单源搜索结果：hits 为 null 表示超时或请求失败。 */
    private data class SourceOutcome(
        val name: String,
        val hits: List<SearchHit>?,
        val error: String?
    )

    private companion object {
        const val SOURCE_TIMEOUT_MS = 12_000L
        const val SEARCH_SOURCE_CAP = 40
        const val KEY_RECENT = "recent"
        const val SEP = "\u0001"
        const val RECENT_MAX = 8
    }
}
