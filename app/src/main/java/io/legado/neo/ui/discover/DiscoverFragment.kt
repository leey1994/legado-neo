package io.legado.neo.ui.discover

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import io.legado.neo.R
import io.legado.neo.data.NeoApp
import io.legado.neo.data.SourceEntity
import io.legado.neo.databinding.FragmentDiscoverBinding
import io.legado.neo.ui.search.SearchActivity
import io.legado.neo.ui.source.SourceManagerActivity
import kotlinx.coroutines.launch

/** 发现：按分组浏览已导入书源。 */
class DiscoverFragment : Fragment() {

    private var _binding: FragmentDiscoverBinding? = null
    private val binding get() = _binding!!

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
        binding.labelSubtitle.text = "书源 · ${list.size} 个 · 启用 $enabled 个"
        binding.sourceGroups.removeAllViews()

        if (list.isEmpty()) {
            binding.sourceGroups.addView(hint("还没有书源，点下方「管理书源」粘贴 JSON 导入"))
            return
        }

        list.groupBy { it.groupName.ifEmpty { "未分组" } }.forEach { (group, items) ->
            binding.sourceGroups.addView(groupHeader(group, items.size))
            items.forEach { binding.sourceGroups.addView(sourceRow(it)) }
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

    private fun sourceRow(source: SourceEntity): View {
        val ctx = requireContext()
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = ctx.getDrawable(R.drawable.bg_chip)
            isClickable = true
            setOnClickListener {
                startActivity(Intent(ctx, SearchActivity::class.java))
            }
        }
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }
        row.layoutParams = params

        row.addView(TextView(ctx).apply {
            text = source.name
            textSize = 15f
            setTextColor(ctx.getColor(R.color.neo_on_surface))
        })
        row.addView(TextView(ctx).apply {
            text = source.url
            textSize = 11.5f
            setTextColor(ctx.getColor(R.color.neo_on_surface_variant))
            setPadding(0, dp(3), 0, 0)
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
