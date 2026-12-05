package io.legado.neo.ui.me

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import io.legado.neo.BuildConfig
import io.legado.neo.R
import io.legado.neo.data.Backup
import io.legado.neo.data.NeoApp
import io.legado.neo.databinding.FragmentMeBinding
import io.legado.neo.ui.reader.ReaderSettingsSheet
import io.legado.neo.ui.reader.ReaderTheme
import io.legado.neo.ui.source.SourceCheckActivity
import io.legado.neo.ui.source.SourceManagerActivity
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 我的：真实可用的设置入口。 */
class MeFragment : Fragment() {

    private var _binding: FragmentMeBinding? = null
    private val binding get() = _binding!!

    /** 系统文件选择器：导出不申请存储权限，落用户自己选的位置。 */
    private val createDocument = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) writeBackup(uri) }

    private val openDocument = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) readBackup(uri) }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val ctx = requireContext()
        binding.labelDesc.setTextColor(ctx.getColor(R.color.neo_on_surface_variant))
        binding.labelVersion.setTextColor(ctx.getColor(R.color.neo_on_surface_variant))
        binding.labelVersion.text = "Legado Neo ${BuildConfig.VERSION_NAME} · 本地阅读，无账号"

        addRow("阅读设置", "字号与行际，实时生效") { showReaderSettings() }
        addRow("阅读背景", ReaderTheme.current.label) { cycleTheme() }
        addRow("书源管理", "导入、查看与删除书源") {
            startActivity(Intent(ctx, SourceManagerActivity::class.java))
        }
        addRow("书源体检", "批量测启用源，标出不通的") {
            startActivity(Intent(ctx, SourceCheckActivity::class.java))
        }
        addRow("导出备份", "书源 + 书架 + 目录 → JSON") { createDocument.launch(backupName()) }
        addRow("恢复备份", "从 JSON 覆盖导入，正文按需重抓") {
            openDocument.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
        }
        addRow("清理正文缓存", "已抓取的章节正文") { clearContentCache() }
        addRow("关于", "开源阅读器 UI 重构版本") { toast("Legado Neo ${BuildConfig.VERSION_NAME}") }
    }

    private fun backupName(): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
        return "legado-neo-$stamp.json"
    }

    private fun writeBackup(uri: Uri) {
        viewLifecycleOwner.lifecycleScope.launch {
            val ctx = context ?: return@launch
            val json = runCatching { Backup.export(NeoApp.database(ctx)) }.getOrNull()
            if (json == null) {
                toast("导出失败：读库出错")
                return@launch
            }
            val written = runCatching {
                ctx.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                } != null
            }.getOrDefault(false)
            toast(
                if (written) "已导出 ${json.length} 字符" else "写入失败，换个位置再试"
            )
        }
    }

    private fun readBackup(uri: Uri) {
        viewLifecycleOwner.lifecycleScope.launch {
            val ctx = context ?: return@launch
            val text = runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (text.isNullOrBlank()) {
                toast("读取失败或文件为空")
                return@launch
            }
            val result = runCatching { Backup.import(NeoApp.database(ctx), text) }
            result.fold(
                onSuccess = { counts ->
                    toast("已恢复：${counts.books} 本 / ${counts.chapters} 章 / ${counts.sources} 个书源")
                },
                onFailure = { error ->
                    toast("不是有效的备份：${error.message ?: "解析失败"}")
                }
            )
        }
    }

    private fun showReaderSettings() {
        ReaderTheme.load(requireContext())
        ReaderSettingsSheet.show(requireContext()) {
            toast("已应用字号 ${ReaderTheme.fontSizeSp}sp")
        }
    }

    private fun cycleTheme() {
        val theme = ReaderTheme.next(requireContext())
        refreshRow("阅读背景", theme.label)
        toast("阅读背景：${theme.label}")
    }

    private fun clearContentCache() {
        viewLifecycleOwner.lifecycleScope.launch {
            val count = NeoApp.database(requireContext()).chapterDao().clearContents()
            toast("已清理 $count 章正文缓存")
        }
    }

    private fun addRow(title: String, sub: String, onClick: () -> Unit) {
        val ctx = requireContext()
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(14), dp(15), dp(14), dp(15))
            background = ctx.getDrawable(R.drawable.bg_chip)
            isClickable = true
            setOnClickListener { onClick() }
        }
        row.layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = dp(8) }

        val texts = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        texts.addView(TextView(ctx).apply {
            text = title
            textSize = 15f
            setTextColor(ctx.getColor(R.color.neo_on_surface))
            tag = "title"
        })
        texts.addView(TextView(ctx).apply {
            text = sub
            textSize = 11.5f
            setTextColor(ctx.getColor(R.color.neo_on_surface_variant))
            setPadding(0, dp(3), 0, 0)
            tag = "sub"
        })
        row.addView(texts)
        row.addView(TextView(ctx).apply {
            text = "›"
            textSize = 18f
            setTextColor(ctx.getColor(R.color.neo_on_surface_variant))
        })

        binding.meGroups.addView(row)
    }

    private fun refreshRow(title: String, sub: String) {
        for (index in 0 until binding.meGroups.childCount) {
            val row = binding.meGroups.getChildAt(index) as? LinearLayout ?: continue
            val texts = row.getChildAt(0) as? LinearLayout ?: continue
            val titleView = texts.getChildAt(0) as? TextView ?: continue
            if (titleView.text?.toString() != title) continue
            val subView = texts.getChildAt(1) as? TextView ?: continue
            subView.text = sub
            return
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun toast(text: String) {
        Toast.makeText(requireContext(), text, Toast.LENGTH_SHORT).show()
    }
}
