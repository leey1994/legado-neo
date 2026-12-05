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
import com.google.android.material.chip.ChipGroup
import io.legado.neo.R
import io.legado.neo.data.NeoApp
import io.legado.neo.ui.detail.BookDetailActivity
import io.legado.neo.ui.search.SearchActivity
import io.legado.neo.widget.OptionSheet
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class ShelfFragment : Fragment() {

    private lateinit var listView: RecyclerView
    private lateinit var emptyState: View
    private lateinit var countView: TextView
    private lateinit var groups: ChipGroup

    private var allBooks: List<Book> = emptyList()
    private var currentGroup: String = "全部"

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

        groups.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: R.id.chip_all
            applyFilter(
                when (id) {
                    R.id.chip_suspense -> "悬疑"
                    R.id.chip_scifi -> "科幻"
                    R.id.chip_fantasy -> "玄幻"
                    R.id.chip_weird -> "志怪"
                    R.id.chip_done -> "完结"
                    else -> "全部"
                }
            )
        }

        applyFilter("全部")
        observeBooks()
    }

    private fun observeBooks() {
        val dao = NeoApp.database(requireContext()).bookDao()
        viewLifecycleOwner.lifecycleScope.launch {
            dao.observeAll()
                .map { list -> list.map { it.toBook() } }
                .collect { list ->
                    allBooks = list
                    applyFilter(currentGroup)
                }
        }
    }

    private fun applyFilter(group: String) {
        currentGroup = group
        val list = if (group == "全部") allBooks else allBooks.filter { it.group == group }
        adapter.submit(list)
        val hasData = list.isNotEmpty()
        listView.visibility = if (hasData) View.VISIBLE else View.GONE
        emptyState.visibility = if (hasData) View.GONE else View.VISIBLE
        countView.text = getString(R.string.shelf_all_books_n, list.size)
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

    private fun showBookSheet(book: Book) {
        val items = listOf(
            OptionSheet.Item(getString(R.string.opt_continue_reading)) { openDetail(book) },
            OptionSheet.Item(getString(R.string.opt_book_detail)) { openDetail(book) },
            OptionSheet.Item(
                getString(R.string.opt_toc),
                sub = getString(R.string.detail_toc_count_n, book.chapterCount)
            ) { openDetail(book) },
            OptionSheet.Item(getString(R.string.opt_update_toc)) { toast("已加入目录更新队列") },
            OptionSheet.Item(getString(R.string.opt_cache_all)) { toast("已加入缓存队列") },
            OptionSheet.Item(getString(R.string.opt_remove), danger = true) { removeBook(book) }
        )
        OptionSheet.show(requireContext(), book.title, book.author + " · " + book.progress + "%", items)
    }

    private fun removeBook(book: Book) {
        viewLifecycleOwner.lifecycleScope.launch {
            NeoApp.database(requireContext()).bookDao().delete(book.id)
            toast("已移出书架")
        }
    }

    private fun showShelfMenu() {
        val items = listOf(
            OptionSheet.Item(getString(R.string.group_manage)) { toast("分组管理") },
            OptionSheet.Item(getString(R.string.action_sort)) { toast("排序") },
            OptionSheet.Item("导入书架") { toast("导入书架") },
            OptionSheet.Item("查看日志") { toast("查看日志") }
        )
        OptionSheet.show(requireContext(), getString(R.string.action_more), null, items)
    }

    private fun toast(text: String) {
        Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
    }
}
