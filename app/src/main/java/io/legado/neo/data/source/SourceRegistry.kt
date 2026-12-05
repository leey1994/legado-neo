package io.legado.neo.data.source

/** 内置书源。演示源指向仓库静态页，保证无第三方依赖也能跑通全链路。 */
object SourceRegistry {

    private const val DEMO_BASE =
        "https://raw.githubusercontent.com/leey1994/legado-neo/main/android/demo-source/"

    val demo: BookSource = BookSource(
        name = "演示书源",
        baseUrl = DEMO_BASE,
        searchUrl = DEMO_BASE + "search.html",
        searchListRule = "class.book-list@tag.li",
        searchNameRule = "class.book-name@text",
        searchAuthorRule = "class.author@text",
        searchUrlRule = "tag.a@abs:href",
        searchCoverRule = "",
        tocListRule = "class.chapter-list@tag.li",
        tocTitleRule = "tag.a@text",
        tocUrlRule = "tag.a@abs:href",
        contentRule = "id.content@html"
    )

    val all: List<BookSource> = listOf(demo)

    fun byName(name: String?): BookSource? {
        if (name.isNullOrEmpty()) return demo
        return all.firstOrNull { it.name == name }
    }
}
