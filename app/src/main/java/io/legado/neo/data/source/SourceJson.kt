package io.legado.neo.data.source

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * Legado 书源 JSON 导入。只取规则字段，忽略登录 / 脚本 / 并发等运行时配置。
 */
object SourceJson {

    /** 导入结果：能用的源，加上被丢弃的数量（给用户一个明白交代）。 */
    data class ParseResult(val sources: List<BookSource>, val dropped: Int)

    fun parse(raw: String): List<BookSource> = parseDetailed(raw).sources

    fun parseDetailed(raw: String): ParseResult {
        val text = raw.trim()
        if (text.isEmpty()) return ParseResult(emptyList(), 0)
        return try {
            when {
                text.startsWith("[") -> {
                    val array = JsonParser.parseString(text).asJsonArray
                    var dropped = 0
                    val sources = array.mapNotNull {
                        val source = fromObject(asObject(it))
                        if (source == null) dropped++
                        source
                    }
                    ParseResult(sources, dropped)
                }

                text.startsWith("{") -> {
                    val source = fromObject(asObject(JsonParser.parseString(text)))
                    ParseResult(listOfNotNull(source), if (source == null) 1 else 0)
                }

                else -> ParseResult(emptyList(), 0)
            }
        } catch (e: Exception) {
            ParseResult(emptyList(), 0)
        }
    }

    private fun fromObject(root: JsonObject?): BookSource? {
        if (root == null) return null
        val name = str(root, "bookSourceName")
        val base = str(root, "bookSourceUrl").trimEnd('/')
        if (name.isEmpty() || base.isEmpty()) return null

        val search = obj(root, "ruleSearch")
        val toc = obj(root, "ruleToc")
        val content = obj(root, "ruleContent")
        val info = obj(root, "ruleBookInfo")
        val explore = obj(root, "ruleExplore")

        val listRule = str(search, "bookList")
        val exploreUrl = str(root, "exploreUrl")
        // 既没搜索列表、也没发现地址的源就是空壳，不入库
        if (listRule.isEmpty() && exploreUrl.isEmpty()) return null

        return BookSource(
            name = name,
            baseUrl = base,
            searchUrl = normalizeSearchUrl(base, str(root, "searchUrl")),
            searchListRule = listRule,
            searchNameRule = str(search, "name").ifEmpty { "tag.a@text" },
            searchAuthorRule = str(search, "author"),
            searchUrlRule = str(search, "bookUrl").ifEmpty { "tag.a@abs:href" },
            searchCoverRule = str(search, "coverUrl"),
            tocListRule = str(toc, "chapterList").ifEmpty { "class.chapter-list@tag.li" },
            tocTitleRule = str(toc, "chapterName").ifEmpty { "tag.a@text" },
            tocUrlRule = str(toc, "chapterUrl").ifEmpty { "tag.a@abs:href" },
            contentRule = str(content, "content").ifEmpty { "id.content@html" },
            infoIntroRule = str(info, "intro"),
            infoCoverRule = str(info, "coverUrl"),
            charset = str(root, "charset"),
            header = str(root, "header")
                .ifEmpty { obj(root, "header")?.toString().orEmpty() }
                .ifEmpty { str(root, "headers") },
            group = str(root, "bookSourceGroup"),
            exploreUrl = exploreUrl,
            exploreListRule = str(explore, "bookList"),
            exploreNameRule = str(explore, "name"),
            exploreAuthorRule = str(explore, "author"),
            exploreUrlRule = str(explore, "bookUrl"),
            exploreCoverRule = str(explore, "coverUrl")
        )
    }

    /** `{{key}}` 统一换成 %s；相对地址拼到 baseUrl 上；丢弃 `,{"method":...}` 配置尾巴。 */
    fun normalizeSearchUrl(base: String, raw: String): String {
        if (raw.isEmpty()) return base
        val cleaned = raw.substringBefore(",{")
        val withPlaceholder = cleaned
            .replace("{{key}}", "%s")
            .replace("{{searchKey}}", "%s")
            .replace("{key}", "%s")
            .replace("{{page}}", "%s")
        return if (withPlaceholder.startsWith("http://") || withPlaceholder.startsWith("https://")) {
            withPlaceholder
        } else {
            base + if (withPlaceholder.startsWith("/")) withPlaceholder else "/$withPlaceholder"
        }
    }

    private fun asObject(element: JsonElement?): JsonObject? =
        element?.takeIf { it.isJsonObject }?.asJsonObject

    private fun obj(root: JsonObject?, key: String): JsonObject? = asObject(root?.get(key))

    private fun str(root: JsonObject?, key: String): String {
        val element = root?.get(key) ?: return ""
        if (!element.isJsonPrimitive) return ""
        return runCatching { element.asString }.getOrDefault("")
    }
}
