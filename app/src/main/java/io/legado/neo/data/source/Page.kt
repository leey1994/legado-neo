package io.legado.neo.data.source

import com.google.gson.JsonElement
import org.jsoup.nodes.Document

/**
 * 抓下来的一页：要么是 HTML 文档，要么是 JSON 接口返回。
 * 规则以 `$` / `json:` 开头走 JSON，其余走 HTML；两者互不干扰。
 */
class Page(val doc: Document?, val json: JsonElement?) {

    fun root(): Any = json ?: doc ?: throw SourceException("空页面")

    val isJson: Boolean get() = json != null
}
