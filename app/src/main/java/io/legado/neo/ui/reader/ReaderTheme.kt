package io.legado.neo.ui.reader

/** 阅读器四套背景，与原型 BG 严格一致。 */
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

    var index: Int = 0
        private set

    val current: Theme get() = themes[index]

    fun next(): Theme {
        index = (index + 1) % themes.size
        return current
    }
}
