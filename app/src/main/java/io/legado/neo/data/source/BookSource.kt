package io.legado.neo.data.source

import com.google.gson.JsonParser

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
    val charset: String = "",
    val header: String = "",
    val group: String = "",
    /** 发现页地址，格式如 `首页::https://x.com/list?page={{page}}`，换行多条。 */
    val exploreUrl: String = "",
    /** 发现页专用规则（Legado 的 `ruleExplore`），为空时回退到搜索规则。 */
    val exploreListRule: String = "",
    val exploreNameRule: String = "",
    val exploreAuthorRule: String = "",
    val exploreUrlRule: String = "",
    val exploreCoverRule: String = ""
) {
    fun headers(): Map<String, String> = parseHeaders(header)

    /** 发现页入口：`分组::url` 或只有 url；按行拆分，空行跳过。 */
    fun exploreEntries(): List<ExploreEntry> = exploreUrl.split('\n')
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .mapNotNull { line ->
            val separator = line.indexOf("::")
            val name = if (separator >= 0) line.substring(0, separator).trim() else ""
            val url = if (separator >= 0) line.substring(separator + 2).trim() else line
            if (url.isEmpty()) null else ExploreEntry(name.ifEmpty { "发现" }, url)
        }
}

data class ExploreEntry(val name: String, val url: String)

/**
 * 解析 Legado 的 `header` 字段，两种写法都吃：
 * - JSON：`{"User-Agent":"...","Referer":"..."}`
 * - 行式：`User-Agent: ...` 换行再写一条
 * 解析失败返回空表，只用默认 UA。
 */
fun parseHeaders(raw: String): Map<String, String> {
    val text = raw.trim()
    if (text.isEmpty()) return emptyMap()

    if (text.startsWith("{")) {
        return runCatching {
            val obj = JsonParser.parseString(text).asJsonObject
            obj.entrySet().mapNotNull { entry ->
                val value = entry.value
                if (value.isJsonPrimitive) entry.key to value.asString else null
            }.toMap()
        }.getOrDefault(emptyMap())
    }

    return text.split('\n', '\r', ';')
        .mapNotNull { line ->
            val separator = line.indexOfFirst { it == ':' || it == '=' }
            if (separator <= 0) return@mapNotNull null
            val key = line.substring(0, separator).trim()
            val value = line.substring(separator + 1).trim()
            if (key.isEmpty() || value.isEmpty()) null else key to value
        }
        .toMap()
}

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
