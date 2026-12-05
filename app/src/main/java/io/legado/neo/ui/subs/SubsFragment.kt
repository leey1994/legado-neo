package io.legado.neo.ui.subs

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import io.legado.neo.R
import io.legado.neo.data.BookEntity
import io.legado.neo.data.NeoApp
import io.legado.neo.databinding.FragmentSubsBinding
import kotlinx.coroutines.launch

/** 订阅：追更看板——在读、未读、已读的分布。 */
class SubsFragment : Fragment() {

    private var _binding: FragmentSubsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSubsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext()
        listOf(binding.statFollowing, binding.statUnread, binding.statDone, binding.labelList).forEach {
            it.setTextColor(ctx.getColor(R.color.neo_on_surface_variant))
        }
        binding.labelList.text = "正在追的书"

        viewLifecycleOwner.lifecycleScope.launch {
            NeoApp.database(ctx).bookDao().observeAll().collect { list -> render(list) }
        }
    }

    private fun render(list: List<BookEntity>) {
        binding.statFollowing.text = list.count { it.progress in 1..99 }.toString()
        binding.statUnread.text = list.count { it.progress == 0 }.toString()
        binding.statDone.text = list.count { it.progress >= 100 }.toString()

        binding.subsList.removeAllViews()
        val following = list.filter { it.progress in 1..99 }.sortedByDescending { it.updatedAt }
        if (following.isEmpty()) {
            binding.subsList.addView(TextView(requireContext()).apply {
                text = "还没有在读的书。从书架打开一本，进度会自动记在这里。"
                textSize = 13f
                setTextColor(requireContext().getColor(R.color.neo_on_surface_variant))
                setPadding(0, dp(14), 0, 0)
            })
            return
        }
        following.forEach { binding.subsList.addView(row(it)) }
    }

    private fun row(book: BookEntity): View {
        val ctx = requireContext()
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(14), 0, dp(14))
        }
        row.addView(TextView(ctx).apply {
            text = book.title
            textSize = 15f
            setTextColor(ctx.getColor(R.color.neo_on_surface))
        })
        row.addView(TextView(ctx).apply {
            text = "${book.author} · 第 ${book.lastChapter + 1} 章 / ${book.chapterCount} 章 · ${book.progress}%"
            textSize = 12f
            setTextColor(ctx.getColor(R.color.neo_on_surface_variant))
            setPadding(0, dp(4), 0, 0)
        })
        return row
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
