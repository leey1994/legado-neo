package io.legado.neo.ui.reader

import android.content.Context

/** 阅读器本地偏好：字号、行距、背景、语速、每本书的阅读进度。 */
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

    /** 朗读语速，0.7x – 2.0x，步长 0.05。 */
    fun speechRate(context: Context): Float =
        sp(context).getFloat("speech_rate", 1.0f).coerceIn(RATE_MIN, RATE_MAX)

    fun saveSpeechRate(context: Context, value: Float) {
        sp(context).edit().putFloat("speech_rate", value.coerceIn(RATE_MIN, RATE_MAX)).apply()
    }

    const val RATE_MIN = 0.7f
    const val RATE_MAX = 2.0f
    const val RATE_STEP = 0.05f
    const val RATE_STEPS = 26
}
