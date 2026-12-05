package io.legado.neo.ui.reader

import android.content.Context
import android.graphics.Typeface
import kotlin.math.roundToInt

/** 阅读器：四套背景 + 字号 / 行距 / 字体 / 段距。 */
object ReaderTheme {

    data class Theme(
        val label: String,
        val bg: String,
        val ink: String,
        val muted: String
    )

    val themes: List<Theme> = listOf(
        Theme("纸白", "#F7F6F1", "#2B2B28", "#9A978D"),
        Theme("米黄", "#F3E8D2", "#3A3226", "#A19680"),
        Theme("护眼", "#E4EEE2", "#26312A", "#7F8F84"),
        Theme("夜间", "#14171A", "#C9D1CF", "#6B7679")
    )

    const val FONT_MIN = 14
    const val FONT_MAX = 24
    const val LINE_MIN = 1.4f
    const val LINE_MAX = 2.4f

    var index: Int = 0
        private set

    var fontSizeSp: Int = 17
        private set

    var lineSpacing: Float = 1.85f
        private set

    var serif: Boolean = false
        private set

    /** 段间空行数：0 紧排 / 1 一空行 / 2 两空行。 */
    var paragraphGap: Int = ReaderPrefs.GAP_DEFAULT
        private set

    val current: Theme get() = themes[index]

    val typeface: Typeface get() = if (serif) Typeface.SERIF else Typeface.SANS_SERIF

    fun load(context: Context) {
        index = ReaderPrefs.themeIndex(context).coerceIn(0, themes.size - 1)
        fontSizeSp = ReaderPrefs.fontSize(context).coerceIn(FONT_MIN, FONT_MAX)
        lineSpacing = ReaderPrefs.lineSpacing(context).coerceIn(LINE_MIN, LINE_MAX)
        serif = ReaderPrefs.serif(context)
        paragraphGap = ReaderPrefs.paragraphGap(context)
    }

    fun next(context: Context): Theme {
        index = (index + 1) % themes.size
        ReaderPrefs.saveThemeIndex(context, index)
        return current
    }

    fun setFontSize(context: Context, value: Int) {
        fontSizeSp = value.coerceIn(FONT_MIN, FONT_MAX)
        ReaderPrefs.saveFontSize(context, fontSizeSp)
    }

    fun setLineSpacing(context: Context, value: Float) {
        lineSpacing = value.coerceIn(LINE_MIN, LINE_MAX)
        ReaderPrefs.saveLineSpacing(context, lineSpacing)
    }

    fun setSerif(context: Context, value: Boolean) {
        serif = value
        ReaderPrefs.saveSerif(context, value)
    }

    fun setParagraphGap(context: Context, value: Int) {
        paragraphGap = value.coerceIn(ReaderPrefs.GAP_MIN, ReaderPrefs.GAP_MAX)
        ReaderPrefs.saveParagraphGap(context, paragraphGap)
    }

    /** 段距渲染：把段落分隔符换成 gap+1 个换行。 */
    fun formatBody(raw: String): String {
        if (raw.isEmpty() || paragraphGap == ReaderPrefs.GAP_DEFAULT) return raw
        return raw.replace("\n\n", "\n".repeat(paragraphGap + 1))
    }

    /** 行距滑杆 0..20 映射到 1.40..2.40。 */
    fun lineSpacingToProgress(value: Float): Int =
        ((value - LINE_MIN) / 0.05f).roundToInt().coerceIn(0, 20)

    fun progressToLineSpacing(progress: Int): Float =
        (LINE_MIN + progress * 0.05f).coerceIn(LINE_MIN, LINE_MAX)
}
