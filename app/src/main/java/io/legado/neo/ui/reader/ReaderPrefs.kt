package io.legado.neo.ui.reader

import android.content.Context

/** 阅读器本地偏好：字号、行距、背景、字体、段距、语速、翻页方向、音量键、每本书的阅读进度。 */
object ReaderPrefs {

    private const val NAME = "neo_reader"

    private fun sp(context: Context) =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun chapter(context: Context, bookId: Long): Int =
        sp(context).getInt("ch_$bookId", 0)

    fun saveChapter(context: Context, bookId: Long, chapter: Int) {
        sp(context).edit().putInt("ch_$bookId", chapter).apply()
    }

    fun fontSize(context: Context): Int = sp(context).getInt("font_size", 17)

    fun saveFontSize(context: Context, value: Int) {
        sp(context).edit().putInt("font_size", value).apply()
    }

    fun lineSpacing(context: Context): Float =
        sp(context).getFloat("line_spacing", 1.85f)

    fun saveLineSpacing(context: Context, value: Float) {
        sp(context).edit().putFloat("line_spacing", value).apply()
    }

    fun themeIndex(context: Context): Int = sp(context).getInt("theme_index", 0)

    fun saveThemeIndex(context: Context, value: Int) {
        sp(context).edit().putInt("theme_index", value).apply()
    }

    /** true = 衬线（宋体风），false = 系统无衬线。 */
    fun serif(context: Context): Boolean = sp(context).getBoolean("serif", false)

    fun saveSerif(context: Context, value: Boolean) {
        sp(context).edit().putBoolean("serif", value).apply()
    }

    /** 段落间距：0 = 紧排，1 = 一个空行（默认），2 = 两个空行。 */
    fun paragraphGap(context: Context): Int =
        sp(context).getInt("paragraph_gap", GAP_DEFAULT).coerceIn(GAP_MIN, GAP_MAX)

    fun saveParagraphGap(context: Context, value: Int) {
        sp(context).edit().putInt("paragraph_gap", value.coerceIn(GAP_MIN, GAP_MAX)).apply()
    }

    /** 朗读语速，0.7x – 2.0x，步长 0.05。 */
    fun speechRate(context: Context): Float =
        sp(context).getFloat("speech_rate", 1.0f).coerceIn(RATE_MIN, RATE_MAX)

    fun saveSpeechRate(context: Context, value: Float) {
        sp(context).edit().putFloat("speech_rate", value.coerceIn(RATE_MIN, RATE_MAX)).apply()
    }

    /** 0 = 横向翻章，1 = 纵向滑动。 */
    fun pageMode(context: Context): Int = sp(context).getInt("page_mode", 0)

    fun savePageMode(context: Context, value: Int) {
        sp(context).edit().putInt("page_mode", value.coerceIn(0, 1)).apply()
    }

    /** 音量键翻章开关，默认开：音量下 = 下一章，上 = 上一章。 */
    fun volumeKeys(context: Context): Boolean = sp(context).getBoolean("volume_keys", true)

    fun saveVolumeKeys(context: Context, value: Boolean) {
        sp(context).edit().putBoolean("volume_keys", value).apply()
    }

    const val RATE_MIN = 0.7f
    const val RATE_MAX = 2.0f
    const val RATE_STEP = 0.05f
    const val RATE_STEPS = 26

    const val GAP_MIN = 0
    const val GAP_MAX = 2
    const val GAP_DEFAULT = 1
}
