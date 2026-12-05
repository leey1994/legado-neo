package io.legado.neo.data.source

import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.jsoup.Jsoup
import java.io.ByteArrayInputStream
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.Charset
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

/** 书源执行器：拉页 → 规则取数 → 纯文本。全部在 IO 线程。 */
class SourceEngine(private val client: OkHttpClient = DEFAULT) {

    suspend fun search(source: BookSource, keyword: String, page: Int = 1): List<SearchHit> =
        withContext(Dispatchers.IO) {
            val url = buildSearchUrl(source, keyword, page) ?: return@withContext emptyList()
            val env = envOf(source, baseUrl = source.baseUrl, key = keyword, page = page)
            val fetched = fetch(url, source)
            hits(source = source, root = fetched.root(), env = env)
        }

    /**
     * 发现页：按书源自己的 `exploreUrl` 入口拉列表。
     * 优先用 `ruleExplore`（发现专用），缺失的字段逐个回退到搜索规则。
     */
    suspend fun explore(source: BookSource, entryUrl: String, page: Int = 1): List<SearchHit> =
        withContext(Dispatchers.IO) {
            val listRule = source.exploreListRule.ifEmpty { source.searchListRule }
            if (listRule.isEmpty()) return@withContext emptyList()
            val env = envOf(source, baseUrl = source.baseUrl, page = page)
            val url = JsRuntime.interpolate(entryUrl, env).replace("%s", page.toString())
            val fetched = fetch(url, source)
            hits(
                source = source,
                root = fetched.root(),
                env = env,
                listRule = listRule,
                nameRule = source.exploreNameRule.ifEmpty { source.searchNameRule },
                authorRule = source.exploreAuthorRule.ifEmpty { source.searchAuthorRule },
                urlRule = source.exploreUrlRule.ifEmpty { source.searchUrlRule },
                coverRule = source.exploreCoverRule.ifEmpty { source.searchCoverRule }
            )
        }

    private fun hits(
        source: BookSource,
        root: Any,
        env: JsRuntime.Env,
        listRule: String = source.searchListRule,
        nameRule: String = source.searchNameRule,
        authorRule: String = source.searchAuthorRule,
        urlRule: String = source.searchUrlRule,
        coverRule: String = source.searchCoverRule
    ): List<SearchHit> =
        RuleParser.queryAny(root, listRule).map { item ->
            SearchHit(
                title = RuleParser.value(item, nameRule, env).trim(),
                author = RuleParser.value(item, authorRule, env).trim(),
                bookUrl = resolve(source.baseUrl, RuleParser.value(item, urlRule, env)),
                cover = resolve(source.baseUrl, RuleParser.value(item, coverRule, env)),
                source = source.name,
                sourceUrl = source.baseUrl.trimEnd('/')
            )
        }.filter { it.title.isNotEmpty() && it.bookUrl.isNotEmpty() }

    /** 详情页补简介 / 封面；没配规则或拓不到就返回 null，不阻断加书架。 */
    suspend fun info(source: BookSource, bookUrl: String): BookInfo? =
        withContext(Dispatchers.IO) {
            if (source.infoIntroRule.isEmpty() && source.infoCoverRule.isEmpty()) {
                return@withContext null
            }
            runCatching {
                val page = fetch(bookUrl, source)
                val root = page.root()
                val env = envOf(source, baseUrl = bookUrl)
                val intro = if (source.infoIntroRule.isEmpty()) "" else
                    RuleParser.value(root, source.infoIntroRule, env).trim()
                val cover = if (source.infoCoverRule.isEmpty()) "" else
                    resolve(source.baseUrl, RuleParser.value(root, source.infoCoverRule, env))
                if (intro.isEmpty() && cover.isEmpty()) null else BookInfo(intro, cover)
            }.getOrNull()
        }

    suspend fun toc(source: BookSource, bookUrl: String): List<ChapterDraft> =
        withContext(Dispatchers.IO) {
            val page = fetch(bookUrl, source)
            val root = page.root()
            val env = envOf(source, baseUrl = bookUrl)
            RuleParser.queryAny(root, source.tocListRule).map { item ->
                ChapterDraft(
                    title = RuleParser.value(item, source.tocTitleRule, env).trim()
                        .ifEmpty { "未命名章节" },
                    url = resolve(bookUrl, RuleParser.value(item, source.tocUrlRule, env))
                )
            }.filter { it.url.isNotEmpty() }
        }

    suspend fun content(source: BookSource, chapterUrl: String): String =
        withContext(Dispatchers.IO) {
            val page = fetch(chapterUrl, source)
            val env = envOf(source, baseUrl = chapterUrl)
            val raw = RuleParser.value(page.root(), source.contentRule, env)
            val html = raw.ifEmpty { page.doc?.body()?.html().orEmpty() }
            toPlainText(html)
        }

    /**
     * 拼接搜索地址：`{{}}` 先求值，`%s` 再按顺序填 关键字 → 页码。
     * 只有 1 个占位符的书源没有翻页，页码 > 1 直接返回 null（不浪费一次请求）。
     */
    fun buildSearchUrl(source: BookSource, keyword: String, page: Int): String? {
        val env = envOf(source, baseUrl = source.baseUrl, key = keyword, page = page)
        val template = JsRuntime.interpolate(source.searchUrl, env)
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

    private fun envOf(
        source: BookSource,
        baseUrl: String = source.baseUrl,
        key: String = "",
        page: Int = 1,
        result: String = ""
    ): JsRuntime.Env = JsRuntime.Env(
        baseUrl = baseUrl,
        result = result,
        key = key,
        page = page,
        sourceName = source.name,
        sourceUrl = source.baseUrl
    )

    private fun fetch(url: String, source: BookSource): Page {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", UA)
            .header("Accept", "text/html,application/xhtml+xml,application/json")
        // 站点自定义头（Referer 防盗链、Cookie、特制 UA 等）覆盖默认值
        source.headers().forEach { (key, value) ->
            runCatching { builder.header(key, value) }
        }
        // 书源没写死 Cookie 时，用持久化 cookie 里的登录态补上
        if (source.headers().keys.none { it.equals("Cookie", true) }) {
            val cookie = CookieStore.header(url)
            if (cookie.isNotEmpty()) runCatching { builder.header("Cookie", cookie) }
        }
        val request = builder.get().build()

        val (bytes, contentType) = try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) throw SourceException("HTTP ${response.code} · $url")
                val body = response.body?.bytes() ?: ByteArray(0)
                body to response.header("Content-Type").orEmpty()
            }
        } catch (e: SourceException) {
            throw e
        } catch (e: Exception) {
            throw SourceException("请求失败 · $url", e)
        }

        val text = decode(bytes, contentType, source.charset)
        val head = text.trimStart()
        val looksJson = contentType.contains("json", true) || head.startsWith("{") || head.startsWith("[")
        if (looksJson) {
            val parsed = runCatching { JsonParser.parseString(text) }.getOrNull()
            if (parsed != null) return Page(null, parsed)
        }
        return Page(Jsoup.parse(text, url), null)
    }

    /**
     * 编码优先取书源的 charset，其次 Content-Type，最后用替换符密度猜 GBK。
     * 有站点不报 Content-Encoding 却直接回 gzip 字节，先按魔数解包再解码。
     */
    private fun decode(bytes: ByteArray, contentType: String, override: String): String {
        val body = gunzipIfNeeded(bytes)
        val preferred = override.trim()
        val declared = if (preferred.isNotEmpty()) {
            preferred
        } else {
            Regex("(?i)charset=([\\w-]+)").find(contentType)?.groupValues?.get(1)
        }
        if (declared != null) {
            return runCatching { String(body, Charset.forName(declared)) }
                .getOrElse { String(body, Charsets.UTF_8) }
        }
        val utf8 = String(body, Charsets.UTF_8)
        val broken = utf8.count { it == '\uFFFD' }
        return if (broken > 3) {
            runCatching { String(body, Charset.forName("GBK")) }.getOrElse { utf8 }
        } else {
            utf8
        }
    }

    private fun gunzipIfNeeded(bytes: ByteArray): ByteArray {
        if (bytes.size < 2) return bytes
        if (bytes[0] != 0x1F.toByte() || bytes[1] != 0x8B.toByte()) return bytes
        return runCatching {
            GZIPInputStream(ByteArrayInputStream(bytes)).use { it.readBytes() }
        }.getOrDefault(bytes)
    }

    private fun toPlainText(html: String): String {
        if (html.isBlank()) return ""
        val doc = Jsoup.parse(html)
        doc.select("script, style, ins, iframe").remove()
        val paragraphs = doc.select("p")
        val text = if (paragraphs.isNotEmpty()) {
            paragraphs.joinToString("\n") { it.text().trim() }
        } else {
            doc.select("br").forEach { it.after("\n") }
            doc.text()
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
            .cookieJar(CookieStore)
            .build()
    }
}
