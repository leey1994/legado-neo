package io.legado.neo.ui.search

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
import io.legado.neo.data.source.SourceRegistry
import io.legado.neo.databinding.ActivitySearchBinding
import kotlinx.coroutines.launch

/** 搜索：书源搜索 → 结果列表 → 加书架（连同目录落库）。 */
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

        binding.labelStatus.text = "当前书源：${SourceRegistry.demo.name} · ${SourceRegistry.all.size} 个"
        binding.labelStatus.setTextColor(getColor(R.color.neo_on_surface_variant))
        binding.inputKeyword.setTextColor(getColor(R.color.neo_on_surface))
        binding.inputKeyword.setHintTextColor(getColor(R.color.neo_on_surface_variant))

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSearch.setOnClickListener { search() }
        binding.inputKeyword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                search()
                true
            } else {
                false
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
            val source = SourceRegistry.demo
            runCatching { engine.search(source, keyword) }
                .onSuccess { hits ->
                    binding.progress.visibility = View.GONE
                    adapter.submit(hits)
                    binding.labelStatus.text = if (hits.isEmpty()) {
                        "没有匹配结果（演示源固定返回 2 本）"
                    } else {
                        "$keyword · 共 ${hits.size} 条"
                    }
                }
                .onFailure { error ->
                    binding.progress.visibility = View.GONE
                    binding.labelStatus.text = "搜索失败：${error.message}"
                }
        }
    }

    private fun addToShelf(hit: SearchHit) {
        binding.progress.visibility = View.VISIBLE
        lifecycleScope.launch {
            val database = NeoApp.database(this@SearchActivity)
            val source = SourceRegistry.demo
            val toc = runCatching { engine.toc(source, hit.bookUrl) }.getOrDefault(emptyList())
            val bookId = (hit.bookUrl.hashCode().toLong() and 0xFFFFFFFFL)

            database.bookDao().upsertAll(
                listOf(
                    BookEntity(
                        id = bookId,
                        title = hit.title,
                        author = hit.author.ifEmpty { "佚名" },
                        groupName = "未分组",
                        intro = "来自${hit.source}。目录已抓取 ${toc.size} 章，正文打开时按需加载。",
                        startColor = "#4B6A5C",
                        endColor = "#1D2F28",
                        chapterCount = toc.size,
                        lastChapter = 0,
                        progress = 0,
                        updatedAt = System.currentTimeMillis(),
                        sourceName = source.name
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

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }
}
