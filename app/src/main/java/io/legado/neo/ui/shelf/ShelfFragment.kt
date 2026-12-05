package io.legado.neo.ui.shelf

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import io.legado.neo.R
import io.legado.neo.data.BookSync
import io.legado.neo.data.NeoApp
import io.legado.neo.data.TxtImporter
import io.legado.neo.ui.detail.BookDetailActivity
import io.legado.neo.ui.reader.ReaderActivity
import io.legado.neo.ui.search.SearchActivity
import io.legado.neo.widget.OptionSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 书架：分组 chips 由真实数据生成，3 列网格，长按出操作弹层。 */
class ShelfFragment : Fragment() {

    private lateinit var listView: RecyclerView
    private lateinit var emptyState: View
    private lateinit var countView: TextView
    private lateinit var groups: ChipGroup

    private var allBooks: List<Book> = emptyList()
    private var currentGroup: String = GROUP_ALL
    private var renderedGroups: List<String> = emptyList()
    private var sortMode: SortMode = SortMode.RECENT

    private val openTxt = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) importTxt(uri) }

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
        books.map { groupDisplay(it.group) }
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
        val filtered = if (group == GROUP_ALL) {
            allBooks
        } else {
            allBooks.filter { groupDisplay(it.group) == group }
        }
        val list = sort(filtered)
        adapter.submit(list)
        val hasData = list.isNotEmpty()
        listView.visibility = if (hasData) View.VISIBLE else View.GONE
        emptyState.visibility = if (hasData) View.GONE else View.VISIBLE
        countView.text = if (group == GROUP_ALL) {
            getString(R.string.shelf_all_books_n, list.size) + " · " + sortMode.label
        } else {
            "$group · ${list.size} 本 · ${sortMode.label}"
        }
    }

    private fun sort(books: List<Book>): List<Book> = when (sortMode) {
        SortMode.RECENT -> books.sortedByDescending { it.updatedAt }
        SortMode.TITLE -> books.sortedBy { it.title }
        SortMode.PROGRESS -> books.sortedWith(compareByDescending<Book> { it.progress }.thenBy { it.title })
        SortMode.ADDED -> books.sortedBy { it.id }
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
            OptionSheet.Item("移动到分组", sub = "当前在「${groupDisplay(book.group)}」") {
                showMoveToGroup(book)
            },
            OptionSheet.Item(getString(R.string.opt_cache_all)) { toast("到详情页底部「缓存全部章节」") },
            OptionSheet.Item(getString(R.string.opt_remove), danger = true) { removeBook(book) }
        )
        OptionSheet.show(requireContext(), book.title, book.author + " · " + book.progress + "%", items)
    }

    // ---------- 分组管理 ----------

    private fun showMoveToGroup(book: Book) {
        val others = allBooks.map { it.group }.distinct().filter { groupDisplay(it) != groupDisplay(book.group) }
        val items = ArrayList<OptionSheet.Item>()
        others.forEach { raw ->
            items.add(OptionSheet.Item(groupDisplay(raw), sub = countIn(raw)) {
                setGroup(book, raw)
            })
        }
        items.add(OptionSheet.Item("新建分组…") { promptNewGroup { name -> setGroup(book, name) } })
        items.add(OptionSheet.Item("移回未分组") { setGroup(book, "") })
        OptionSheet.show(requireContext(), "移动到分组", book.title, items)
    }

    private fun countIn(raw: String): String = "${allBooks.count { it.group == raw }} 本"

    private fun setGroup(book: Book, raw: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            NeoApp.database(requireContext()).bookDao().updateGroup(book.id, raw)
            toast("「${book.title}」已移到「${groupDisplay(raw)}」")
        }
    }

    private fun promptNewGroup(onDone: (String) -> Unit) {
        val input = EditText(requireContext()).apply {
            hint = "分组名，例如：在追 / 看完 / 待读"
            textSize = 15f
        }
        AlertDialog.Builder(requireContext())
            .setTitle("新建分组")
            .setView(input)
            .setNegativeButton("取消", null)
            .setPositiveButton("确定") { _, _ ->
                val name = input.text?.toString().orEmpty().trim()
                if (name.isEmpty()) {
                    toast("分组名不能为空")
                    return@setPositiveButton
                }
                onDone(name)
            }
            .show()
    }

    private fun showGroupManager() {
        val raws = allBooks.map { it.group }.distinct()
        if (raws.isEmpty()) {
            toast("书架还没有书")
            return
        }
        val items = raws.map { raw ->
            OptionSheet.Item(groupDisplay(raw), sub = countIn(raw)) { showGroupActions(raw) }
        }
        OptionSheet.show(requireContext(), "分组管理", "点一组改名、合并或清空", items)
    }

    private fun showGroupActions(raw: String) {
        val others = allBooks.map { it.group }.distinct().filter { it != raw }
        val items = ArrayList<OptionSheet.Item>()
        items.add(OptionSheet.Item("重命名") { renameGroup(raw) })
        if (others.isNotEmpty()) {
            items.add(OptionSheet.Item("合并到…") { mergeGroup(raw, others) })
        }
        items.add(OptionSheet.Item("全部移回未分组", danger = raw.isNotBlank()) {
            viewLifecycleOwner.lifecycleScope.launch {
                NeoApp.database(requireContext()).bookDao().renameGroup(raw, "")
                toast("「${groupDisplay(raw)}」已清空")
            }
        })
        OptionSheet.show(requireContext(), groupDisplay(raw), countIn(raw), items)
    }

    private fun renameGroup(raw: String) {
        val input = EditText(requireContext()).apply {
            setText(groupDisplay(raw))
            setSelection(text.length)
            textSize = 15f
        }
        AlertDialog.Builder(requireContext())
            .setTitle("重命名分组")
            .setView(input)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                val name = input.text?.toString().orEmpty().trim()
                val target = if (name == GROUP_NONE) "" else name
                if (target == raw) return@setPositiveButton
                viewLifecycleOwner.lifecycleScope.launch {
                    NeoApp.database(requireContext()).bookDao().renameGroup(raw, target)
                    toast("已改名为「${groupDisplay(target)}」")
                }
            }
            .show()
    }

    private fun mergeGroup(raw: String, targets: List<String>) {
        val items = targets.map { target ->
            OptionSheet.Item(groupDisplay(target), sub = countIn(target)) {
                viewLifecycleOwner.lifecycleScope.launch {
                    NeoApp.database(requireContext()).bookDao().renameGroup(raw, target)
                    toast("已合并到「${groupDisplay(target)}」")
                }
            }
        }
        OptionSheet.show(requireContext(), "合并到", "「${groupDisplay(raw)}」里的书会一起移过去", items)
    }

    // ---------- 目录更新 / 删除 ----------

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
            } 个分组") { showGroupManager() },
            OptionSheet.Item(getString(R.string.action_sort), sub = "当前：${sortMode.label}") {
                sortMode = sortMode.next()
                applyFilter(currentGroup)
                toast("排序：${sortMode.label}")
            },
            OptionSheet.Item("导入书架", sub = "本地 TXT，整本入库可离线读") { openTxt.launch(
                arrayOf("text/plain", "application/octet-stream", "*/*")
            ) },
            OptionSheet.Item("查看日志") { toast("构建日志在 ci/last-build.log") }
        )
        OptionSheet.show(requireContext(), getString(R.string.action_more), null, items)
    }

    /** 本地 TXT：解析章节后整本入库，正文直接可读。 */
    private fun importTxt(uri: Uri) {
        toast("正在读取 TXT…")
        viewLifecycleOwner.lifecycleScope.launch {
            val ctx = requireContext()
            val pair = runCatching {
                withContext(Dispatchers.IO) { TxtImporter.read(ctx, uri) }
            }.getOrNull()
            if (pair == null) {
                toast("读取失败")
                return@launch
            }
            val (name, bytes) = pair
            if (bytes.isEmpty()) {
                toast("文件为空或超过 40MB")
                return@launch
            }
            val imported = runCatching {
                withContext(Dispatchers.IO) {
                    TxtImporter.importInto(NeoApp.database(ctx), name, bytes)
                }
            }.getOrNull()
            if (imported == null) {
                toast("解析失败，确认是纯文本小说")
                return@launch
            }
            toast("已导入《${imported.title}》${imported.chapters} 章")
        }
    }

    private fun toast(text: String) {
        Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
    }

    private fun groupDisplay(raw: String): String = raw.ifBlank { GROUP_NONE }

    private enum class SortMode(val label: String) {
        RECENT("最近阅读"),
        TITLE("书名"),
        PROGRESS("进度"),
        ADDED("添加顺序");

        fun next(): SortMode = entries[(ordinal + 1) % entries.size]
    }

    private companion object {
        const val GROUP_ALL = "全部"
        const val GROUP_NONE = "未分组"
    }
}
