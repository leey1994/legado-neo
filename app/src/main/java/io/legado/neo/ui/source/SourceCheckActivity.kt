package io.legado.neo.ui.source

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.progressindicator.LinearProgressIndicator
import io.legado.neo.R
import io.legado.neo.data.NeoApp
import io.legado.neo.data.source.BookSource
import io.legado.neo.data.source.SourceEngine
import io.legado.neo.data.toSource
import io.legado.neo.databinding.ActivitySourceCheckBinding
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicBoolean

/**
 * 书源体检：逐个跑一次搜索，把「能返回书的」和「不通的」分出来。
 * 一个源最多 12 秒，失败不中断下一条；结果只在本页存活，不写库（避免误伤书源）。
 */
class SourceCheckActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySourceCheckBinding
    private val engine = SourceEngine()
    private val running = AtomicBoolean(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySourceCheckBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnStart.setOnClickListener { startCheck() }
    }

    private fun startCheck() {
        if (!running.compareAndSet(false, true)) {
            toast("体检还在跑，稍等")
            return
        }
        binding.btnStart.text = "体检中…"
        binding.checkList.removeAllViews()
        binding.checkProgress.visibility = View.VISIBLE
        binding.checkProgress.setProgressCompat(0, false)

        lifecycleScope.launch {
            val all = NeoApp.database(this@SourceCheckActivity).sourceDao().enabled()
                .map { it.toSource() }
                .filter { it.searchListRule.isNotBlank() }
                .take(MAX_SOURCES)

            if (all.isEmpty()) {
                binding.labelSummary.text = "没有可体检的书源（需要启用且配了搜索列表规则）"
                finishRun()
                return@launch
            }

            binding.checkProgress.max = all.size
            binding.labelSummary.text = "体检 ${all.size} 个启用书源 · 关键词「$KEYWORD」"

            var ok = 0
            var dead = 0
            var skipped = 0

            all.forEachIndexed { index, source ->
                val row = addRow(source.name)
                if (source.searchUrl.isBlank()) {
                    mark(row, "无搜索地址", getColor(R.color.neo_on_surface_variant))
                    skipped++
                } else {
                    val outcome = runCatching {
                        withTimeoutOrNull(TIMEOUT_MS) { engine.search(source, KEYWORD) }
                    }
                    val hits = outcome.getOrNull()
                    when {
                        hits == null -> {
                            mark(row, "超时 / 请求失败", getColor(R.color.neo_error))
                            dead++
                        }

                        hits.isEmpty() -> {
                            mark(row, "0 条（规则不匹配）", getColor(R.color.neo_on_surface_variant))
                            dead++
                        }

                        else -> {
                            mark(row, "${hits.size} 条", getColor(R.color.neo_primary))
                            ok++
                        }
                    }
                }
                binding.checkProgress.setProgressCompat(index + 1, true)
            }

            binding.labelSummary.text =
                "可用 $ok · 不通 $dead" + if (skipped > 0) " · 跳过 $skipped" else ""
            finishRun()
        }
    }

    private fun finishRun() {
        running.set(false)
        binding.btnStart.text = "重新体检"
        binding.checkProgress.visibility = View.GONE
    }

    private fun addRow(name: String): Pair<LinearLayout, TextView> {
        val ctx = this
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(0, dp(9), 0, dp(9))
        }
        val title = TextView(ctx).apply {
            text = name
            textSize = 13.5f
            setTextColor(ctx.getColor(R.color.neo_on_surface))
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        row.addView(title, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        val status = TextView(ctx).apply {
            text = "检测中…"
            textSize = 12f
            setTextColor(ctx.getColor(R.color.neo_on_surface_variant))
        }
        row.addView(status)
        binding.checkList.addView(row)
        return row to status
    }

    private fun mark(row: Pair<LinearLayout, TextView>, text: String, color: Int) {
        row.second.text = text
        row.second.setTextColor(color)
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
