package io.legado.neo.ui.source

import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.lifecycle.lifecycleScope
import io.legado.neo.R
import io.legado.neo.data.NeoApp
import io.legado.neo.data.SourceEntity
import io.legado.neo.data.source.SourceEngine
import io.legado.neo.data.source.SourceImporter
import io.legado.neo.data.source.SourceJson
import io.legado.neo.data.toEntity
import io.legado.neo.data.toSource
import io.legado.neo.databinding.ActivitySourceManagerBinding
import kotlinx.coroutines.launch

/** 书源管理：列表 + 启停开关 + 导入 + 点一下测试 + 长按删除。 */
class SourceManagerActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySourceManagerBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySourceManagerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnImport.setOnClickListener { showImportDialog() }

        lifecycleScope.launch {
            NeoApp.database(this@SourceManagerActivity).sourceDao().observeAll().collect { list ->
                render(list)
            }
        }
    }

    private fun render(list: List<SourceEntity>) {
        binding.labelSummary.text = "共 ${list.size} 个书源 · 启用 ${list.count { it.enabled }} 个"
        binding.sourceList.removeAllViews()
        if (list.isEmpty()) {
            binding.sourceList.addView(TextView(this).apply {
                text = "还没有书源。点右上角「导入」，粘贴 Legado 书源 JSON 或直接给一个链接。"
                textSize = 13f
                setTextColor(getColor(R.color.neo_on_surface_variant))
                setPadding(0, dp(20), 0, 0)
            })
            return
        }
        list.forEach { binding.sourceList.addView(row(it)) }
    }

    private fun row(source: SourceEntity): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(12))
            isClickable = true
            setOnClickListener { showTestDialog(source) }
            setOnLongClickListener {
                confirmDelete(source)
                true
            }
        }

        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        head.addView(TextView(this).apply {
            text = source.name
            textSize = 15f
            setTextColor(getColor(R.color.neo_on_surface))
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(SwitchCompat(this).apply {
            isChecked = source.enabled
            setOnCheckedChangeListener { _, checked ->
                lifecycleScope.launch {
                    NeoApp.database(this@SourceManagerActivity).sourceDao()
                        .updateEnabled(source.url, checked)
                }
            }
        })
        row.addView(head)

        row.addView(TextView(this).apply {
            text = source.url
            textSize = 11.5f
            setTextColor(getColor(R.color.neo_on_surface_variant))
            setPadding(0, dp(3), 0, 0)
        })

        val group = source.groupName.ifEmpty { "未分组" }
        val net = listOfNotNull(
            source.charset.takeIf { it.isNotBlank() }?.let { "编码 $it" },
            source.header.takeIf { it.isNotBlank() }?.let { "自定义头" }
        ).joinToString(" · ")
        row.addView(TextView(this).apply {
            text = "$group · 搜索规则 ${if (source.searchListRule.isEmpty()) "缺失" else "已配置"}" +
                if (net.isEmpty()) "" else " · $net"
            textSize = 11.5f
            setTextColor(getColor(R.color.neo_on_surface_variant))
            setPadding(0, dp(2), 0, 0)
        })

        row.addView(View(this).apply {
            setBackgroundColor(getColor(R.color.neo_surface_sunken))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)
            ).apply { topMargin = dp(14) }
        })

        return row
    }

    /** 点一下书源就跑一次搜索：返回条数即“这条链路通没通”。 */
    private fun showTestDialog(source: SourceEntity) {
        val input = EditText(this).apply {
            hint = "书名关键词"
            setText(DEFAULT_TEST_KEYWORD)
            setSingleLine()
            textSize = 14f
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), 0)
            addView(TextView(this@SourceManagerActivity).apply {
                text = "用这个关键词跑一次搜索，能返回结果就说明搜索规则可用。"
                textSize = 12f
                setTextColor(getColor(R.color.neo_on_surface_variant))
            })
            addView(input)
        }

        AlertDialog.Builder(this)
            .setTitle("测试书源 · ${source.name}")
            .setView(container)
            .setNegativeButton("取消", null)
            .setPositiveButton("开始测试") { _, _ ->
                val keyword = input.text?.toString().orEmpty().trim()
                if (keyword.isEmpty()) {
                    toast("先输入关键词")
                    return@setPositiveButton
                }
                runTest(source, keyword)
            }
            .show()
    }

    private fun runTest(source: SourceEntity, keyword: String) {
        toast("正在请求 ${source.name} …")
        lifecycleScope.launch {
            val outcome = runCatching { SourceEngine().search(source.toSource(), keyword) }
            outcome.fold(
                onSuccess = { hits ->
                    if (hits.isEmpty()) {
                        AlertDialog.Builder(this@SourceManagerActivity)
                            .setTitle("返回 0 条")
                            .setMessage("请求成功但没解析出书名，检查 searchUrl 与列表 / 书名规则。")
                            .setPositiveButton("知道了", null)
                            .show()
                    } else {
                        val sample = hits.take(5).joinToString("\n") { hit ->
                            "· ${hit.title}" + if (hit.author.isBlank()) "" else " / ${hit.author}"
                        }
                        AlertDialog.Builder(this@SourceManagerActivity)
                            .setTitle("返回 ${hits.size} 条")
                            .setMessage(sample)
                            .setPositiveButton("知道了", null)
                            .show()
                    }
                },
                onFailure = { error ->
                    AlertDialog.Builder(this@SourceManagerActivity)
                        .setTitle("测试失败")
                        .setMessage(error.message ?: error.javaClass.simpleName)
                        .setPositiveButton("知道了", null)
                        .show()
                }
            )
        }
    }

    private fun confirmDelete(source: SourceEntity) {
        AlertDialog.Builder(this)
            .setTitle("删除书源")
            .setMessage("${source.name}\n删除后需要重新导入。")
            .setNegativeButton("取消", null)
            .setPositiveButton("删除") { _, _ ->
                lifecycleScope.launch {
                    NeoApp.database(this@SourceManagerActivity).sourceDao().delete(source.url)
                    toast("已删除")
                }
            }
            .show()
    }

    private fun showImportDialog() {
        val padding = dp(20)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padding, dp(8), padding, 0)
        }
        container.addView(TextView(this).apply {
            text = "粘贴单个 JSON / JSON 数组，或直接填一个以 https 开头的链接（远程书源合集）。"
            textSize = 12f
            setTextColor(getColor(R.color.neo_on_surface_variant))
        })

        val input = EditText(this).apply {
            hint = "https://example.com/sources.json"
            gravity = Gravity.TOP or Gravity.START
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 8
            maxLines = 12
            textSize = 12f
            setTextColor(getColor(R.color.neo_on_surface))
            setHintTextColor(getColor(R.color.neo_on_surface_variant))
            setPadding(0, dp(10), 0, dp(10))
        }
        container.addView(
            ScrollView(this).apply {
                addView(input)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(220)
                )
            }
        )

        AlertDialog.Builder(this)
            .setTitle("导入书源")
            .setView(container)
            .setNegativeButton("取消", null)
            .setPositiveButton("导入") { _, _ ->
                val raw = input.text?.toString().orEmpty().trim()
                if (raw.isEmpty()) {
                    toast("先粘贴 JSON 或链接")
                    return@setPositiveButton
                }
                if (raw.startsWith("http://") || raw.startsWith("https://")) {
                    toast("正在下载书源…")
                }
                lifecycleScope.launch {
                    val loaded = runCatching { SourceImporter.load(raw) }.getOrNull()
                    if (loaded == null) {
                        toast("下载失败，检查链接或网络")
                        return@launch
                    }
                    val sources = SourceJson.parse(loaded)
                    if (sources.isEmpty()) {
                        toast("没有解析到有效书源")
                        return@launch
                    }
                    NeoApp.database(this@SourceManagerActivity).sourceDao()
                        .upsertAll(sources.map { it.toEntity() })
                    toast("已导入 ${sources.size} 个书源")
                }
            }
            .show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun toast(text: String) {
        Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
    }

    companion object {
        private const val DEFAULT_TEST_KEYWORD = "斗破苍穹"
    }
}
