package io.legado.neo.ui.shelf

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import io.legado.neo.R
import io.legado.neo.data.BookSync
import io.legado.neo.data.NeoApp
import io.legado.neo.ui.detail.BookDetailActivity
import io.legado.neo.ui.reader.ReaderActivity
import io.legado.neo.ui.search.SearchActivity
import io.legado.neo.widget.OptionSheet
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** 书架：分组 chips 由真实数据生成，3 列网格，长按出操作弹层。 */
class ShelfFragment : Fragment() {

    private lateinit var listView: RecyclerView
    private lateinit var emptyState: View
    private lateinit var countView: TextView
    private lateinit var groups: ChipGroup

    private var allBooks: List<Book> = emptyList()
    private var currentGroup: String = GROUP_ALL
    private var renderedGroups: List<String> = emptyList()

    private val adapter = BookAdapter(
        onClick = { book -> openDetail(book) },
        onLongClick = { book -> showBookSheet(book) }
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View = inflater.inflate(R.layout.fragment_shelf, container, false)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        listView = view.findViewById(R.id.books)
        emptyState = view.findViewById(R.id.empty_state)
        countView = view.findViewById(R.id.shelf_count)
        groups = view.findViewById(R.id.groups)

        listView.layoutManager = GridLayoutManager(requireContext(), 3)
        listView.adapter = adapter

        view.findViewById<View>(R.id.btn_more).setOnClickListener { showShelfMenu() }
        view.findViewById<View>(R.id.btn_search).setOnClickListener {
            startActivity(Intent(requireContext(), SearchActivity::class.java))
        }

        applyFilter(GROUP_ALL)
        observeBooks()
    }

    private fun observeBooks() {
        val dao = NeoApp.database(requireContext()).bookDao()
        viewLifecycleOwner.lifecycleScope.launch {
            dao.observeAll()
                .map { list -> list.map { it.toBook() } }
                .collect { list ->
                    allBooks = list
                    rebuildGroups(list)
                    applyFilter(currentGroup)
                }
        }
    }

    /** 分组来自 books.groupName，增删书籍后自动增减 chip。 */
    private fun rebuildGroups(books: List<Book>) {
        val names = ArrayList<String>()
        names.add(GROUP_ALL)
        books.map { it.group.ifBlank { "未分组" } }
            .distinct()
            .sorted()
            .forEach { names.add(it) }

        if (names == renderedGroups) return
        renderedGroups = names

        groups.removeAllViews()
        names.forEach { name ->
            val chip = layoutInflater.inflate(R.layout.item_group_chip, groups, false) as Chip
            chip.text = name
            chip.isCheckable = true
            chip.setOnClickListener {
                currentGroup = name
                applyFilter(name)
                syncChips()
            }
            groups.addView(chip)
        }
        syncChips()
    }

    private fun syncChips() {
        for (index in 0 until groups.childCount) {
            val chip = groups.getChildAt(index) as? Chip ?: continue
            chip.isChecked = chip.text.toString() == currentGroup
        }
    }

    private fun applyFilter(group: String) {
        currentGroup = group
        val list = if (group == GROUP_ALL) allBooks else allBooks.filter { it.group == group }
        adapter.submit(list)
        val hasData = list.isNotEmpty()
        listView.visibility = if (hasData) View.VISIBLE else View.GONE
        emptyState.visibility = if (hasData) View.GONE else View.VISIBLE
        countView.text = if (group == GROUP_ALL) {
            getString(R.string.shelf_all_books_n, list.size)
        } else {
            "$group · ${list.size} 本"
        }
    }

    fun scrollToTop() {
        if (::listView.isInitialized) listView.scrollToPosition(0)
    }

    private fun openDetail(book: Book) {
        startActivity(
            Intent(requireContext(), BookDetailActivity::class.java)
                .putExtra(BookDetailActivity.EXTRA_BOOK_ID, book.id)
        )
    }

    /** 继续阅读跳回上次读到的章，而不是先进详情页。 */
    private fun openReader(book: Book) {
        startActivity(
            Intent(requireContext(), ReaderActivity::class.java)
                .putExtra(ReaderActivity.EXTRA_BOOK_ID, book.id)
                .putExtra(ReaderActivity.EXTRA_CHAPTER, book.lastChapter)
        )
    }

    private fun showBookSheet(book: Book) {
        val items = listOf(
            OptionSheet.Item(getString(R.string.opt_continue_reading)) { openReader(book) },
            OptionSheet.Item(getString(R.string.opt_book_detail)) { openDetail(book) },
            OptionSheet.Item(
                getString(R.string.opt_toc),
                sub = getString(R.string.detail_toc_count_n, book.chapterCount)
            ) { openDetail(book) },
            OptionSheet.Item(getString(R.string.opt_update_toc)) { updateToc(book) },
            OptionSheet.Item(getString(R.string.opt_cache_all)) { toast("到详情页底部「缓存全部章节」") },
            OptionSheet.Item(getString(R.string.opt_remove), danger = true) { removeBook(book) }
        )
        OptionSheet.show(requireContext(), book.title, book.author + " · " + book.progress + "%", items)
    }

    /** 重抓目录：已缓存正文按标题沿用，阅读位置跟到新章节下标。 */
    private fun updateToc(book: Book) {
        toast("正在更新「${book.title}」目录…")
        viewLifecycleOwner.lifecycleScope.launch {
            val context = context ?: return@launch
            val result = BookSync.updateToc(context, book.id)
            val message = if (result.ok) {
                "目录已更新：共 ${result.total} 章" + if (result.added > 0) "，新增 ${result.added} 章" else "，无新增"
            } else {
                result.message
            }
            toast(message)
        }
    }

    private fun removeBook(book: Book) {
        viewLifecycleOwner.lifecycleScope.launch {
            NeoApp.database(requireContext()).bookDao().delete(book.id)
            toast("已移出书架")
        }
    }

    private fun showShelfMenu() {
        val items = listOf(
            OptionSheet.Item(getString(R.string.group_manage), sub = "当前 ${
                (renderedGroups.size - 1).coerceAtLeast(0)
            } 个分组") {
                toast("分组来自加书时的标记，暂不支持手动改名")
            },
            OptionSheet.Item(getString(R.string.action_sort)) { toast("按最近阅读排序，无需切换") },
            OptionSheet.Item("导入书架") { toast("本地导入待接入") },
            OptionSheet.Item("查看日志") { toast("构建日志在 ci/last-build.log") }
        )
        OptionSheet.show(requireContext(), getString(R.string.action_more), null, items)
    }

    private fun toast(text: String) {
        Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
    }

    private companion object {
        const val GROUP_ALL = "全部"
    }
}
