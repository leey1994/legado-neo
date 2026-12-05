package io.legado.neo.ui.reader

import android.content.Context

/** 阅读器本地偏好：字号、行距、背景、每本书的阅读进度。 */
object ReaderPrefs {

    private const val NAME = "neo_reader"

    private fun sp(context: Context) =
        context.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun chapter(context: Context, bookId: Int): Int =
        sp(context).getInt("ch_$bookId", 0)

    fun saveChapter(context: Context, bookId: Int, chapter: Int) {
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
}
