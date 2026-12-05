package io.legado.neo.data.source

/** 书源定义：只用规则字符串，不依赖脚本引擎。 */
data class BookSource(
    val name: String,
    val baseUrl: String,
    val searchUrl: String,
    val searchListRule: String,
    val searchNameRule: String = "tag.a@text",
    val searchAuthorRule: String = "",
    val searchUrlRule: String = "tag.a@abs:href",
    val searchCoverRule: String = "tag.img@abs:src",
    val tocListRule: String,
    val tocTitleRule: String = "tag.a@text",
    val tocUrlRule: String = "tag.a@abs:href",
    val contentRule: String = "id.content@html",
    val infoIntroRule: String = "",
    val infoCoverRule: String = "",
    val group: String = ""
)

data class SearchHit(
    val title: String,
    val author: String,
    val bookUrl: String,
    val cover: String,
    val source: String,
    val sourceUrl: String = ""
)

data class ChapterDraft(
    val title: String,
    val url: String
)

data class BookInfo(
    val intro: String,
    val cover: String = ""
)

class SourceException(message: String, cause: Throwable? = null) : Exception(message, cause)
