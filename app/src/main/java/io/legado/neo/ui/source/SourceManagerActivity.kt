package io.legado.neo.ui.source

import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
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
import io.legado.neo.widget.OptionSheet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 书源管理：筛选 + 列表 + 启停开关 + 导入 + 测试 + 逐字段编辑 + 删除。 */
class SourceManagerActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySourceManagerBinding

    private var keyword = ""
    private var onlyEnabled = false
    private var latest: List<SourceEntity> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySourceManagerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }
        binding.btnImport.setOnClickListener { showImportDialog() }

        binding.inputFilter.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                keyword = s?.toString().orEmpty().trim()
                render(latest)
            }
        })
        binding.btnOnlyEnabled.setOnClickListener {
            onlyEnabled = !onlyEnabled
            binding.btnOnlyEnabled.text = if (onlyEnabled) "仅启用" else "全部"
            binding.btnOnlyEnabled.setTextColor(
                getColor(if (onlyEnabled) R.color.neo_primary else R.color.neo_on_surface)
            )
            render(latest)
        }

        lifecycleScope.launch {
            NeoApp.database(this@SourceManagerActivity).sourceDao().observeAll().collect { list ->
                latest = list
                render(list)
            }
        }
    }

    private fun render(list: List<SourceEntity>) {
        val filtered = list.filter { source ->
            val hit = keyword.isEmpty() ||
                source.name.contains(keyword, true) ||
                source.url.contains(keyword, true) ||
                source.groupName.contains(keyword, true)
            hit && (!onlyEnabled || source.enabled)
        }

        val explore = list.count { it.exploreUrl.isNotBlank() }
        binding.labelSummary.text = if (filtered.size == list.size) {
            "共 ${list.size} 个书源 · 启用 ${list.count { it.enabled }} 个 · 带发现 $explore 个"
        } else {
            "筛出 ${filtered.size} / ${list.size} 个 · 启用 ${list.count { it.enabled }} 个 · 带发现 $explore 个"
        }

        binding.sourceList.removeAllViews()
        if (list.isEmpty()) {
            binding.sourceList.addView(TextView(this).apply {
                text = "还没有书源。点右上角「导入」，已预填一份订阅地址，直接点导入即可。"
                textSize = 13f
                setTextColor(getColor(R.color.neo_on_surface_variant))
                setPadding(0, dp(20), 0, 0)
            })
            return
        }
        if (filtered.isEmpty()) {
            binding.sourceList.addView(TextView(this).apply {
                text = "没有匹配的书源，清空筛选词试试"
                textSize = 13f
                setTextColor(getColor(R.color.neo_on_surface_variant))
                setPadding(0, dp(20), 0, 0)
            })
            return
        }

        // 大合集（800+）首屏只渲染前 200 行，避免一次性建几千个 View 卡顿
        filtered.take(RENDER_LIMIT).forEach { binding.sourceList.addView(row(it)) }
        if (filtered.size > RENDER_LIMIT) {
            binding.sourceList.addView(TextView(this).apply {
                text = "还有 ${filtered.size - RENDER_LIMIT} 个，输入筛选词缩小范围"
                textSize = 12f
                setTextColor(getColor(R.color.neo_on_surface_variant))
                setPadding(0, dp(12), 0, dp(12))
            })
        }
    }

    private fun row(source: SourceEntity): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, dp(12))
            isClickable = true
            setOnClickListener { showSourceSheet(source) }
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
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        })

        val group = source.groupName.ifEmpty { "未分组" }
        val net = listOfNotNull(
            source.charset.takeIf { it.isNotBlank() }?.let { "编码 $it" },
            source.header.takeIf { it.isNotBlank() }?.let { "自定义头" }
        ).joinToString(" · ")
        val capabilities = listOfNotNull(
            "搜索".takeIf { source.searchListRule.isNotBlank() },
            "发现".takeIf { source.exploreUrl.isNotBlank() },
            "脚本".takeIf {
                source.searchListRule.contains("@js") ||
                    source.contentRule.contains("@js") ||
                    source.searchUrl.contains("@js")
            }
        ).joinToString(" / ").ifEmpty { "无规则" }
        row.addView(TextView(this).apply {
            text = "$group · $capabilities" + if (net.isEmpty()) "" else " · $net"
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

    private fun showSourceSheet(source: SourceEntity) {
        OptionSheet.show(
            this,
            source.name,
            source.url,
            listOf(
                OptionSheet.Item("测试搜索", sub = "跑一次关键词，看返回条数") { showTestDialog(source) },
                OptionSheet.Item("编辑规则", sub = "URL / 规则 / 编码 / 请求头") { showEditDialog(source) },
                OptionSheet.Item("删除书源", danger = true) { confirmDelete(source) }
            )
        )
    }

    /** 逐字段编辑：点一行改一行，改完即时落库。 */
    private fun showEditDialog(source: SourceEntity) {
        val fields = listOf(
            "搜索地址 searchUrl" to source.searchUrl,
            "搜索列表 list" to source.searchListRule,
            "书名 name" to source.searchNameRule,
            "作者 author" to source.searchAuthorRule,
            "详情链接 bookUrl" to source.searchUrlRule,
            "封面 coverUrl" to source.searchCoverRule,
            "目录列表 chapterList" to source.tocListRule,
            "章节名 chapterName" to source.tocTitleRule,
            "章节链接 chapterUrl" to source.tocUrlRule,
            "正文 content" to source.contentRule,
            "简介 intro" to source.infoIntroRule,
            "详情封面 infoCover" to source.infoCoverRule,
            "发现地址 exploreUrl" to source.exploreUrl,
            "发现列表 exploreList" to source.exploreListRule,
            "发现书名 exploreName" to source.exploreNameRule,
            "发现作者 exploreAuthor" to source.exploreAuthorRule,
            "发现链接 exploreBookUrl" to source.exploreUrlRule,
            "发现封面 exploreCover" to source.exploreCoverRule,
            "编码 charset" to source.charset,
            "请求头 header" to source.header
        )

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(6), dp(20), dp(6))
        }
        fields.forEach { (label, value) -> column.addView(fieldRow(source, label, value)) }

        val scroll = ScrollView(this).apply { addView(column) }

        AlertDialog.Builder(this)
            .setTitle("编辑 · ${source.name}")
            .setView(scroll)
            .setNegativeButton("关闭", null)
            .show()
    }

    private fun fieldRow(source: SourceEntity, label: String, value: String): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(10), 0, dp(10))
            isClickable = true
            setOnClickListener { editField(source, label, value) }
        }
        row.addView(TextView(this).apply {
            text = label
            textSize = 12f
            setTextColor(getColor(R.color.neo_on_surface_variant))
        })
        row.addView(TextView(this).apply {
            text = value.ifBlank { "（空）" }
            textSize = 12.5f
            setTextColor(getColor(R.color.neo_on_surface))
            setPadding(0, dp(2), 0, 0)
            maxLines = 3
            ellipsize = android.text.TextUtils.TruncateAt.END
        })
        row.addView(View(this).apply {
            setBackgroundColor(getColor(R.color.neo_surface_sunken))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1)
            ).apply { topMargin = dp(8) }
        })
        return row
    }

    private fun editField(source: SourceEntity, label: String, value: String) {
        val input = EditText(this).apply {
            setText(value)
            setSelection(value.length)
            textSize = 13f
            minLines = 2
            setPadding(0, dp(8), 0, dp(8))
        }
        AlertDialog.Builder(this)
            .setTitle(label)
            .setView(input)
            .setNegativeButton("取消", null)
            .setPositiveButton("保存") { _, _ ->
                val next = input.text?.toString().orEmpty()
                val updated = applyField(source, label, next)
                lifecycleScope.launch {
                    NeoApp.database(this@SourceManagerActivity).sourceDao()
                        .upsertAll(listOf(updated))
                    toast("已保存，建议点「测试搜索」验证")
                }
            }
            .show()
    }

    private fun applyField(source: SourceEntity, label: String, value: String): SourceEntity = when {
        label.startsWith("搜索地址") -> source.copy(searchUrl = value)
        label.startsWith("搜索列表") -> source.copy(searchListRule = value)
        label.startsWith("书名") -> source.copy(searchNameRule = value)
        label.startsWith("作者") -> source.copy(searchAuthorRule = value)
        label.startsWith("详情链接") -> source.copy(searchUrlRule = value)
        label.startsWith("详情封面") -> source.copy(infoCoverRule = value)
        label.startsWith("封面") -> source.copy(searchCoverRule = value)
        label.startsWith("目录列表") -> source.copy(tocListRule = value)
        label.startsWith("章节名") -> source.copy(tocTitleRule = value)
        label.startsWith("章节链接") -> source.copy(tocUrlRule = value)
        label.startsWith("正文") -> source.copy(contentRule = value)
        label.startsWith("简介") -> source.copy(infoIntroRule = value)
        label.startsWith("发现地址") -> source.copy(exploreUrl = value)
        label.startsWith("发现列表") -> source.copy(exploreListRule = value)
        label.startsWith("发现书名") -> source.copy(exploreNameRule = value)
        label.startsWith("发现作者") -> source.copy(exploreAuthorRule = value)
        label.startsWith("发现链接") -> source.copy(exploreUrlRule = value)
        label.startsWith("发现封面") -> source.copy(exploreCoverRule = value)
        label.startsWith("编码") -> source.copy(charset = value)
        label.startsWith("请求头") -> source.copy(header = value)
        else -> source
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
                val testKeyword = input.text?.toString().orEmpty().trim()
                if (testKeyword.isEmpty()) {
                    toast("先输入关键词")
                    return@setPositiveButton
                }
                runTest(source, testKeyword)
            }
            .show()
    }

    private fun runTest(source: SourceEntity, testKeyword: String) {
        toast("正在请求 ${source.name} …")
        lifecycleScope.launch {
            val outcome = runCatching { SourceEngine().search(source.toSource(), testKeyword) }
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
            text = "已预填一份书源订阅。直接点「导入」就是拉整套；也可以换成你自己的链接或粘贴 JSON。"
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
            setText(DEFAULT_SUBSCRIPTION)
            setSelection(text.length)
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
                    toast("正在下载书源，大合集可能要十几秒…")
                }
                lifecycleScope.launch {
                    // 下载 + 解析 + 入库全在 IO：大合集在主线程会把界面卡死
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            val loaded = SourceImporter.load(raw)
                            runCatching { SourceJson.parseDetailed(loaded) }
                                .getOrElse { SourceJson.ParseResult(emptyList(), 0) }
                                .also { parsed ->
                                    if (parsed.sources.isNotEmpty()) {
                                        NeoApp.database(this@SourceManagerActivity).sourceDao()
                                            .upsertAll(parsed.sources.map { it.toEntity() })
                                    }
                                }
                        }.getOrNull()
                    }
                    if (result == null) {
                        toast("下载失败，检查链接或网络（有的站会拦 UA）")
                        return@launch
                    }
                    if (result.sources.isEmpty()) {
                        toast("没有解析到有效书源")
                        return@launch
                    }
                    val dropped = result.dropped
                    toast(
                        "已导入 ${result.sources.size} 个书源" +
                            if (dropped > 0) "\n跳过 $dropped 个（完全没有规则的空壳）" else ""
                    )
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
        private const val RENDER_LIMIT = 200
        private const val DEFAULT_SUBSCRIPTION =
            "https://shuyuan.mgz6.com/shuyuan/6da373443c31b1ac0fe2d6be1e2f9901.json"
    }
}
