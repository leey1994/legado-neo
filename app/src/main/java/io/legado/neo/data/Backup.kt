package io.legado.neo.data

import org.json.JSONArray
import org.json.JSONObject

/** 整库备份：一个 JSON 装书源、书架与目录，章正文不导出（重抓更省体积）。 */
object Backup {

    private const val FORMAT = "legado-neo"
    const val VERSION = 1

    data class ImportResult(val books: Int, val chapters: Int, val sources: Int)

    suspend fun export(database: NeoDatabase): String {
        val root = JSONObject()
            .put("format", FORMAT)
            .put("version", VERSION)
            .put("exportedAt", System.currentTimeMillis())

        root.put("books", JSONArray().apply {
            database.bookDao().listAll().forEach { put(bookJson(it)) }
        })
        root.put("chapters", JSONArray().apply {
            database.chapterDao().listAll().forEach { chapter ->
                put(
                    JSONObject()
                        .put("bookId", chapter.bookId)
                        .put("index", chapter.chapterIndex)
                        .put("title", chapter.title)
                        .put("url", chapter.url)
                )
            }
        })
        root.put("sources", JSONArray().apply {
            database.sourceDao().listAll().forEach { put(sourceJson(it)) }
        })

        return root.toString(2)
    }

    suspend fun import(database: NeoDatabase, json: String): ImportResult {
        val root = JSONObject(json)
        require(root.optString("format") == FORMAT) { "不是 Legado Neo 备份文件" }

        val version = root.optInt("version", 1)
        require(version <= VERSION) { "备份版本 v$version 高于当前支持的 v$VERSION" }

        val books = parseBooks(root.optJSONArray("books"))
        val chapters = parseChapters(root.optJSONArray("chapters"))
        val sources = parseSources(root.optJSONArray("sources"))

        if (books.isNotEmpty()) database.bookDao().upsertAll(books)
        if (chapters.isNotEmpty()) database.chapterDao().upsertAll(chapters)
        if (sources.isNotEmpty()) database.sourceDao().upsertAll(sources)

        return ImportResult(books.size, chapters.size, sources.size)
    }

    // ---- 写出 ----

    private fun bookJson(book: BookEntity): JSONObject = JSONObject()
        .put("id", book.id)
        .put("title", book.title)
        .put("author", book.author)
        .put("groupName", book.groupName)
        .put("intro", book.intro)
        .put("startColor", book.startColor)
        .put("endColor", book.endColor)
        .put("chapterCount", book.chapterCount)
        .put("lastChapter", book.lastChapter)
        .put("progress", book.progress)
        .put("updatedAt", book.updatedAt)
        .put("sourceName", book.sourceName)
        .put("lastOffset", book.lastOffset)
        .put("coverUrl", book.coverUrl)
        .put("bookUrl", book.bookUrl)

    private fun sourceJson(source: SourceEntity): JSONObject = JSONObject()
        .put("url", source.url)
        .put("name", source.name)
        .put("groupName", source.groupName)
        .put("searchUrl", source.searchUrl)
        .put("searchListRule", source.searchListRule)
        .put("searchNameRule", source.searchNameRule)
        .put("searchAuthorRule", source.searchAuthorRule)
        .put("searchUrlRule", source.searchUrlRule)
        .put("searchCoverRule", source.searchCoverRule)
        .put("tocListRule", source.tocListRule)
        .put("tocTitleRule", source.tocTitleRule)
        .put("tocUrlRule", source.tocUrlRule)
        .put("contentRule", source.contentRule)
        .put("infoIntroRule", source.infoIntroRule)
        .put("infoCoverRule", source.infoCoverRule)
        .put("charset", source.charset)
        .put("header", source.header)
        .put("enabled", source.enabled)

    // ---- 读入 ----

    private fun parseBooks(array: JSONArray?): List<BookEntity> {
        if (array == null) return emptyList()
        val list = ArrayList<BookEntity>(array.length())
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: continue
            val title = obj.optString("title")
            if (title.isBlank()) continue
            list.add(
                BookEntity(
                    id = obj.optLong("id"),
                    title = title,
                    author = obj.optString("author", "佚名"),
                    groupName = obj.optString("groupName", "未分组"),
                    intro = obj.optString("intro"),
                    startColor = obj.optString("startColor", "#4B6A5C"),
                    endColor = obj.optString("endColor", "#1D2F28"),
                    chapterCount = obj.optInt("chapterCount"),
                    lastChapter = obj.optInt("lastChapter"),
                    progress = obj.optInt("progress"),
                    updatedAt = obj.optLong("updatedAt", System.currentTimeMillis()),
                    sourceName = obj.optString("sourceName"),
                    lastOffset = obj.optInt("lastOffset"),
                    coverUrl = obj.optString("coverUrl"),
                    bookUrl = obj.optString("bookUrl")
                )
            )
        }
        return list
    }

    private fun parseChapters(array: JSONArray?): List<ChapterEntity> {
        if (array == null) return emptyList()
        val list = ArrayList<ChapterEntity>(array.length())
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: continue
            list.add(
                ChapterEntity(
                    bookId = obj.optLong("bookId"),
                    chapterIndex = obj.optInt("index"),
                    title = obj.optString("title"),
                    content = "",
                    url = obj.optString("url")
                )
            )
        }
        return list
    }

    private fun parseSources(array: JSONArray?): List<SourceEntity> {
        if (array == null) return emptyList()
        val list = ArrayList<SourceEntity>(array.length())
        for (index in 0 until array.length()) {
            val obj = array.optJSONObject(index) ?: continue
            val url = obj.optString("url").trimEnd('/')
            if (url.isBlank()) continue
            list.add(
                SourceEntity(
                    url = url,
                    name = obj.optString("name", url),
                    groupName = obj.optString("groupName"),
                    searchUrl = obj.optString("searchUrl"),
                    searchListRule = obj.optString("searchListRule"),
                    searchNameRule = obj.optString("searchNameRule"),
                    searchAuthorRule = obj.optString("searchAuthorRule"),
                    searchUrlRule = obj.optString("searchUrlRule"),
                    searchCoverRule = obj.optString("searchCoverRule"),
                    tocListRule = obj.optString("tocListRule"),
                    tocTitleRule = obj.optString("tocTitleRule"),
                    tocUrlRule = obj.optString("tocUrlRule"),
                    contentRule = obj.optString("contentRule"),
                    infoIntroRule = obj.optString("infoIntroRule"),
                    infoCoverRule = obj.optString("infoCoverRule"),
                    charset = obj.optString("charset"),
                    header = obj.optString("header"),
                    enabled = obj.optBoolean("enabled", true)
                )
            )
        }
        return list
    }
}
