package io.legado.neo.data.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit

/** 书源执行器：拉页 → 规则取数 → 纯文本。全部在 IO 线程。 */
class SourceEngine(private val client: OkHttpClient = DEFAULT) {

    suspend fun search(source: BookSource, keyword: String, page: Int = 1): List<SearchHit> =
        withContext(Dispatchers.IO) {
            val url = buildSearchUrl(source, keyword, page) ?: return@withContext emptyList()
            val doc = fetch(url)
            RuleParser.query(doc, source.searchListRule).map { item ->
                SearchHit(
                    title = RuleParser.value(item, source.searchNameRule).trim(),
                    author = RuleParser.value(item, source.searchAuthorRule).trim(),
                    bookUrl = resolve(source.baseUrl, RuleParser.value(item, source.searchUrlRule)),
                    cover = resolve(source.baseUrl, RuleParser.value(item, source.searchCoverRule)),
                    source = source.name,
                    sourceUrl = source.baseUrl.trimEnd('/')
                )
            }.filter { it.title.isNotEmpty() && it.bookUrl.isNotEmpty() }
        }

    /** 详情页补简介 / 封面；没配规则或拓不到就返回 null，不阻断加书架。 */
    suspend fun info(source: BookSource, bookUrl: String): BookInfo? =
        withContext(Dispatchers.IO) {
            if (source.infoIntroRule.isEmpty() && source.infoCoverRule.isEmpty()) {
                return@withContext null
            }
            runCatching {
                val doc = fetch(bookUrl)
                val intro = if (source.infoIntroRule.isEmpty()) "" else
                    RuleParser.value(doc, source.infoIntroRule).trim()
                val cover = if (source.infoCoverRule.isEmpty()) "" else
                    resolve(source.baseUrl, RuleParser.value(doc, source.infoCoverRule))
                if (intro.isEmpty() && cover.isEmpty()) null else BookInfo(intro, cover)
            }.getOrNull()
        }

    suspend fun toc(source: BookSource, bookUrl: String): List<ChapterDraft> =
        withContext(Dispatchers.IO) {
            val doc = fetch(bookUrl)
            RuleParser.query(doc, source.tocListRule).map { item ->
                ChapterDraft(
                    title = RuleParser.value(item, source.tocTitleRule).trim().ifEmpty { "未命名章节" },
                    url = resolve(bookUrl, RuleParser.value(item, source.tocUrlRule))
                )
            }.filter { it.url.isNotEmpty() }
        }

    suspend fun content(source: BookSource, chapterUrl: String): String =
        withContext(Dispatchers.IO) {
            val doc = fetch(chapterUrl)
            val raw = RuleParser.value(doc, source.contentRule)
            toPlainText(raw.ifEmpty { doc.body()?.html().orEmpty() })
        }

    /**
     * 拼接搜索地址：`%s` 按顺序填 关键字 → 页码。
     * 只有 1 个占位符的书源没有翻页，页码 > 1 直接返回 null（不浪费一次请求）。
     */
    fun buildSearchUrl(source: BookSource, keyword: String, page: Int): String? {
        val template = source.searchUrl
        if (!template.contains("%s")) return template

        val slots = template.split("%s").size - 1
        if (page > 1 && slots < 2) return null

        val encoded = URLEncoder.encode(keyword, "UTF-8")
        val builder = StringBuilder()
        var rest = template
        var index = 0
        while (true) {
            val position = rest.indexOf("%s")
            if (position < 0) {
                builder.append(rest)
                break
            }
            builder.append(rest, 0, position)
            builder.append(if (index == 0) encoded else page.toString())
            rest = rest.substring(position + 2)
            index++
        }
        return builder.toString()
    }

    private fun fetch(url: String): Document {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept", "text/html,application/xhtml+xml")
            .get()
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw SourceException("HTTP ${response.code} · $url")
                val bytes = response.body?.bytes() ?: ByteArray(0)
                val text = decode(bytes, response.header("Content-Type").orEmpty())
                return Jsoup.parse(text, url)
            }
        } catch (e: SourceException) {
            throw e
        } catch (e: Exception) {
            throw SourceException("请求失败 · $url", e)
        }
    }

    /** 先信 header，无法判断时用替换符密度启发式识别 GBK。 */
    private fun decode(bytes: ByteArray, contentType: String): String {
        val declared = Regex("(?i)charset=([\\w-]+)").find(contentType)?.groupValues?.get(1)
        if (declared != null) {
            return runCatching { String(bytes, Charset.forName(declared)) }
                .getOrElse { String(bytes, Charsets.UTF_8) }
        }
        val utf8 = String(bytes, Charsets.UTF_8)
        val broken = utf8.count { it == '\uFFFD' }
        return if (broken > 3) {
            runCatching { String(bytes, Charset.forName("GBK")) }.getOrElse { utf8 }
        } else {
            utf8
        }
    }

    private fun toPlainText(html: String): String {
        if (html.isBlank()) return ""
        val doc = Jsoup.parse(html)
        doc.select("script, style, ins, iframe").remove()
        val paragraphs = doc.select("p")
        val text = if (paragraphs.isNotEmpty()) {
            paragraphs.joinToString("\n") { it.text().trim() }
        } else {
            doc.html().replace(Regex("(?i)<br\\s*/?>"), "\n").let { Jsoup.parse(it).text() }
        }
        return text.split("\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString("\n\n")
    }

    private fun resolve(base: String, url: String): String {
        if (url.isEmpty()) return ""
        if (url.startsWith("http://") || url.startsWith("https://")) return url
        return runCatching { URI(base).resolve(url).toString() }.getOrElse { url }
    }

    companion object {
        private const val UA =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"

        private val DEFAULT: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
