package io.legado.neo.ui.source

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import io.legado.neo.R
import io.legado.neo.data.NeoApp
import io.legado.neo.data.source.SourceEngine
import io.legado.neo.data.toSource
import io.legado.neo.databinding.ActivitySourceCheckBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 书源体检：逐个跑一次搜索，分「可用 / 不通」，支持只看不通 + 一键停用。
 * 体检本身不自动改状态；停用必须用户按按钮确认。
 */
class SourceCheckActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySourceCheckBinding
    private val engine = SourceEngine()
    private val running = AtomicBoolean(false)

    private val results = mutableListOf<Result>()
    private var onlyBad = false

    private data class Result(
        val name: String,
        val url: String,
        val label: String,
        val color: Int,
        val healthy: Boolean
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySourceCheckBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnStart.setOnClickListener { startCheck() }
        binding.btnFilter.setOnClickListener {
            onlyBad = !onlyBad
            binding.btnFilter.text = if (onlyBad) "看全部" else "只看不通"
            render()
        }
        binding.btnDisableBad.setOnClickListener { confirmDisableBad() }
    }

    private fun startCheck() {
        if (!running.compareAndSet(false, true)) {
            toast("体检还在跑，稍等")
            return
        }
        binding.btnStart.text = "体检中…"
        binding.btnFilter.visibility = View.GONE
        binding.btnDisableBad.visibility = View.GONE
        binding.checkList.removeAllViews()
        binding.checkProgress.visibility = View.VISIBLE
        binding.checkProgress.setProgressCompat(0, false)
        results.clear()
        onlyBad = false

        lifecycleScope.launch {
            val all = NeoApp.database(this@SourceCheckActivity).sourceDao().enabled()
                .map { it.toSource() }
                .filter { it.searchListRule.isNotBlank() }
                .take(MAX_SOURCES)

            if (all.isEmpty()) {
                binding.labelSummary.text = "没有可体检的书源（需启用且配了搜索列表规则）"
                finishRun(0, 0, 0)
                return@launch
            }

            binding.checkProgress.max = all.size
            binding.labelSummary.text = "体检 ${all.size} 个启用书源 · 关键词「$KEYWORD」"

            var ok = 0
            var dead = 0
            var skipped = 0

            all.forEachIndexed { index, source ->
                if (source.searchUrl.isBlank()) {
                    results += Result(
                        source.name, source.baseUrl, "无搜索地址",
                        getColor(R.color.neo_on_surface_variant), true
                    )
                    skipped++
                } else {
                    val hits = runCatching {
                        withTimeoutOrNull(TIMEOUT_MS) { engine.search(source, KEYWORD) }
                    }.getOrNull()
                    when {
                        hits == null -> {
                            results += Result(
                                source.name, source.baseUrl, "超时 / 请求失败",
                                getColor(R.color.neo_error), false
                            )
                            dead++
                        }

                        hits.isEmpty() -> {
                            results += Result(
                                source.name, source.baseUrl, "0 条（规则不匹配）",
                                getColor(R.color.neo_on_surface_variant), false
                            )
                            dead++
                        }

                        else -> {
                            results += Result(
                                source.name, source.baseUrl, "${hits.size} 条",
                                getColor(R.color.neo_primary), true
                            )
                            ok++
                        }
                    }
                }
                render()
                binding.checkProgress.setProgressCompat(index + 1, true)
            }

            finishRun(ok, dead, skipped)
        }
    }

    private fun finishRun(ok: Int, dead: Int, skipped: Int) {
        running.set(false)
        binding.btnStart.text = "重新体检"
        binding.checkProgress.visibility = View.GONE
        binding.btnFilter.visibility = if (dead > 0) View.VISIBLE else View.GONE
        binding.btnDisableBad.visibility = if (dead > 0) View.VISIBLE else View.GONE
        binding.labelSummary.text =
            "可用 $ok · 不通 $dead" + if (skipped > 0) " · 跳过 $skipped" else ""
        render()
    }

    private fun render() {
        binding.checkList.removeAllViews()
        val shown = if (onlyBad) results.filter { !it.healthy } else results
        if (shown.isEmpty()) {
            binding.checkList.addView(TextView(this).apply {
                text = if (onlyBad) "没有不通的源" else "点右上角「开始体检」"
                textSize = 13f
                setTextColor(getColor(R.color.neo_on_surface_variant))
                setPadding(0, dp(16), 0, 0)
            })
            return
        }
        shown.forEach { result ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                setPadding(0, dp(9), 0, dp(9))
            }
            row.addView(TextView(this).apply {
                text = result.name
                textSize = 13.5f
                setTextColor(getColor(R.color.neo_on_surface))
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(TextView(this).apply {
                text = result.label
                textSize = 12f
                setTextColor(result.color)
            })
            binding.checkList.addView(row)
        }
    }

    private fun confirmDisableBad() {
        val bad = results.count { !it.healthy }
        if (bad == 0) {
            toast("没有需要停用的源")
            return
        }
        AlertDialog.Builder(this)
            .setTitle("停用 $bad 个不通的书源")
            .setMessage("只改启用状态，不删除。以后想用可以在书源页重新打开。")
            .setNegativeButton("取消", null)
            .setPositiveButton("停用") { _, _ ->
                lifecycleScope.launch {
                    val dao = NeoApp.database(this@SourceCheckActivity).sourceDao()
                    results.filter { !it.healthy }.forEach { dao.updateEnabled(it.url, false) }
                    toast("已停用 $bad 个")
                    binding.btnDisableBad.visibility = View.GONE
                    binding.btnFilter.visibility = View.GONE
                }
            }
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    private companion object {
        const val KEYWORD = "斗破苍穹"
        const val TIMEOUT_MS = 12_000L
        const val MAX_SOURCES = 60
    }
}
