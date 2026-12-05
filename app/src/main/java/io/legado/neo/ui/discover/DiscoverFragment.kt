package io.legado.neo.ui.discover

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import io.legado.neo.R
import io.legado.neo.data.BookEntity
import io.legado.neo.data.ChapterEntity
import io.legado.neo.data.NeoApp
import io.legado.neo.data.SourceEntity
import io.legado.neo.data.source.SearchHit
import io.legado.neo.data.source.SourceEngine
import io.legado.neo.data.toSource
import io.legado.neo.databinding.FragmentDiscoverBinding
import io.legado.neo.ui.detail.BookDetailActivity
import io.legado.neo.ui.search.SearchActivity
import io.legado.neo.ui.source.SourceManagerActivity
import kotlinx.coroutines.launch

/** 发现：按分组浏览书源；有 exploreUrl 的源直接列出可点的发现入口。 */
class DiscoverFragment : Fragment() {

    private var _binding: FragmentDiscoverBinding? = null
    private val binding get() = _binding!!
    private val engine = SourceEngine()

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDiscoverBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.labelSubtitle.setTextColor(requireContext().getColor(R.color.neo_on_surface_variant))
        binding.btnSearch.setTextColor(requireContext().getColor(R.color.neo_on_surface))
        binding.btnManage.setTextColor(requireContext().getColor(R.color.neo_on_surface))

        binding.btnSearch.setOnClickListener {
            startActivity(Intent(requireContext(), SearchActivity::class.java))
        }
        binding.btnManage.setOnClickListener {
            startActivity(Intent(requireContext(), SourceManagerActivity::class.java))
        }

        viewLifecycleOwner.lifecycleScope.launch {
            NeoApp.database(requireContext()).sourceDao().observeAll().collect { list -> render(list) }
        }
    }

    private fun render(list: List<SourceEntity>) {
        val enabled = list.count { it.enabled }
        val withExplore = list.count { it.exploreUrl.isNotBlank() }
        binding.labelSubtitle.text = "书源 · ${list.size} 个 · 启用 $enabled 个 · 可发现 $withExplore 个"
        binding.sourceGroups.removeAllViews()

        if (list.isEmpty()) {
            binding.sourceGroups.addView(hint("还没有书源，点下方「管理书源」导入"))
            return
        }

        list.groupBy { it.groupName.ifEmpty { "未分组" } }.forEach { (group, items) ->
            binding.sourceGroups.addView(groupHeader(group, items.size))
            items.forEach { binding.sourceGroups.addView(sourceBlock(it)) }
        }
    }

    private fun sourceBlock(source: SourceEntity): View {
        val ctx = requireContext()
        val block = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = ctx.getDrawable(R.drawable.bg_chip)
        }
        block.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }

        block.addView(TextView(ctx).apply {
            text = source.name
            textSize = 15f
            setTextColor(ctx.getColor(R.color.neo_on_surface))
            setOnClickListener { openSearch(source) }
        })
        block.addView(TextView(ctx).apply {
            text = source.url
            textSize = 11.5f
            setTextColor(ctx.getColor(R.color.neo_on_surface_variant))
            setPadding(0, dp(3), 0, 0)
        })

        val entries = source.toSource().exploreEntries()
        if (entries.isEmpty()) {
            block.addView(TextView(ctx).apply {
                text = if (source.searchListRule.isEmpty()) "只能搜索，没有发现地址" else "点书名去搜索"
                textSize = 11f
                setTextColor(ctx.getColor(R.color.neo_on_surface_variant))
                setPadding(0, dp(4), 0, 0)
            })
            block.setOnClickListener { openSearch(source) }
            return block
        }

        val chips = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }
        entries.take(4).forEach { entry ->
            chips.addView(TextView(ctx).apply {
                text = entry.name
                textSize = 12f
                setTextColor(ctx.getColor(R.color.neo_on_surface))
                setPadding(dp(10), dp(5), dp(10), dp(5))
                background = ctx.getDrawable(R.drawable.bg_pill)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = dp(6) }
                setOnClickListener { loadEntry(source, entry.name, entry.url) }
            })
        }
        block.addView(chips)
        return block
    }

    private fun openSearch(source: SourceEntity) {
        Toast.makeText(requireContext(), "用「搜索」按${source.name}搜书名", Toast.LENGTH_SHORT).show()
        startActivity(Intent(requireContext(), SearchActivity::class.java))
    }

    /** 点发现入口：拉第一页，弹列表；选一本就入库并进详情。 */
    private fun loadEntry(source: SourceEntity, entryName: String, entryUrl: String) {
        val ctx = requireContext()
        Toast.makeText(ctx, "正在加载 $entryName …", Toast.LENGTH_SHORT).show()
        viewLifecycleOwner.lifecycleScope.launch {
            val hits = runCatching { engine.explore(source.toSource(), entryUrl, 1) }.getOrNull()
            if (!isAdded) return@launch
            if (hits == null) {
                Toast.makeText(ctx, "加载失败，检查网络或书源规则", Toast.LENGTH_SHORT).show()
                return@launch
            }
            if (hits.isEmpty()) {
                Toast.makeText(ctx, "这个入口没解析出书（只支持搜索规则的书源会这样）", Toast.LENGTH_SHORT).show()
                return@launch
            }
            val shown = hits.take(20)
            val labels = shown.map {
                (it.title + if (it.author.isBlank()) "" else "  ·  ${it.author}") as CharSequence
            }.toTypedArray()
            AlertDialog.Builder(ctx)
                .setTitle("${source.name} · $entryName（${hits.size} 本）")
                .setItems(labels) { _, which -> ingest(source, shown[which]) }
                .setNegativeButton("关闭", null)
                .show()
        }
    }

    /** 入库：先抓目录，失败也不拦着，详情页可以再点更新。 */
    private fun ingest(source: SourceEntity, hit: SearchHit) {
        viewLifecycleOwner.lifecycleScope.launch {
            val ctx = requireContext()
            val database = NeoApp.database(ctx)
            val bookSource = source.toSource()
            val toc = runCatching { engine.toc(bookSource, hit.bookUrl) }.getOrDefault(emptyList())
            val info = runCatching { engine.info(bookSource, hit.bookUrl) }.getOrNull()
            val bookId = hit.bookUrl.hashCode().toLong() and 0xFFFFFFFFL
            val intro = info?.intro?.takeIf { it.length >= 12 }
                ?: "来自${hit.source}。目录已抓取 ${toc.size} 章。"
            database.bookDao().upsertAll(
                listOf(
                    BookEntity(
                        id = bookId,
                        title = hit.title,
                        author = hit.author.ifEmpty { "佚名" },
                        groupName = source.groupName.ifEmpty { "未分组" },
                        intro = intro,
                        startColor = "#4B6A5C",
                        endColor = "#6F89AD",
                        chapterCount = toc.size,
                        lastChapter = 0,
                        progress = 0,
                        updatedAt = System.currentTimeMillis(),
                        sourceName = source.name,
                        coverUrl = info?.cover.orEmpty().ifEmpty { hit.cover },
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
            Toast.makeText(ctx, "已加入书架:${hit.title}", Toast.LENGTH_SHORT).show()
            startActivity(
                Intent(ctx, BookDetailActivity::class.java)
                    .putExtra(BookDetailActivity.EXTRA_BOOK_ID, bookId)
            )
        }
    }

    private fun hint(text: String): TextView = TextView(requireContext()).apply {
        this.text = text
        textSize = 13f
        setTextColor(requireContext().getColor(R.color.neo_on_surface_variant))
        setPadding(0, dp(20), 0, 0)
    }

    private fun groupHeader(name: String, count: Int): TextView = TextView(requireContext()).apply {
        text = "$name · $count"
        textSize = 12f
        setTextColor(requireContext().getColor(R.color.neo_on_surface_variant))
        setPadding(0, dp(16), 0, dp(6))
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
