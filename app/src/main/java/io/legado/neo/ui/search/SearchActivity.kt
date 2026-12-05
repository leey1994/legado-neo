package io.legado.neo.ui.search

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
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

/** 搜索：多书源并发 → 去重合并 → 加书架（连同目录、简介与封面落库）。 */
class SearchActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySearchBinding
    private val engine = SourceEngine()
    private val adapter = SearchAdapter { hit -> addToShelf(hit) }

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
        binding.btnSearch.setOnClickListener { search() }
        binding.btnSources.setOnClickListener {
            startActivity(Intent(this, SourceManagerActivity::class.java))
        }
        binding.inputKeyword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                search()
                true
            } else {
                false
            }
        }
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
                binding.labelStatus.text = "已启用 $count 个书源"
            }
        }
    }

    private fun search() {
        val keyword = binding.inputKeyword.text?.toString()?.trim().orEmpty()
        if (keyword.isEmpty()) {
            toast("先输入书名或作者")
            return
        }
        binding.progress.visibility = View.VISIBLE
        binding.labelStatus.text = "搜索中：$keyword"

        lifecycleScope.launch {
            val sources = NeoApp.database(this@SearchActivity).sourceDao().enabled().map { it.toSource() }
            if (sources.isEmpty()) {
                binding.progress.visibility = View.GONE
                binding.labelStatus.text = "没有启用的书源，先去「书源」导入"
                return@launch
            }

            val hitLists = coroutineScope {
                sources.map { source ->
                    async { runCatching { engine.search(source, keyword) }.getOrDefault(emptyList()) }
                }.awaitAll()
            }
            val hits = hitLists.flatten().distinctBy { it.title + "|" + it.author }

            binding.progress.visibility = View.GONE
            adapter.submit(hits)
            binding.labelStatus.text = when {
                hits.isEmpty() -> "$keyword · ${sources.size} 个书源均无结果"
                else -> "$keyword · ${sources.size} 个书源 · ${hits.size} 条"
            }
        }
    }

    private fun addToShelf(hit: SearchHit) {
        binding.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            val database = NeoApp.database(this@SearchActivity)
            val enabled = database.sourceDao().enabled()
            val sourceEntity = enabled.firstOrNull { it.url == hit.sourceUrl }
                ?: enabled.firstOrNull { it.name == hit.source }
            if (sourceEntity == null) {
                binding.progress.visibility = View.GONE
                toast("找不到书源：${hit.source}")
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
                        coverUrl = cover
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
            toast("已加入书架：${hit.title}（${toc.size} 章）")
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
}
