package io.legado.neo.data.source

import org.jsoup.nodes.Element

/**
 * Legado 风格规则的受限实现。
 *
 * 语法：选择器段用 @ 串联，末段可为属性指令。
 * - 选择器：`tag.li` / `class.book-list` / `id.content` / `css:.list > li`
 * - 索引：`class.book-list.0`
 * - 属性：`text` / `ownText` / `html` / `href` / `src` / `abs:href` / `abs:src` / `attr(data-id)`
 *
 * 例：`class.book-list@tag.li` 取列表，`tag.a@abs:href` 取绝对链接。
 */
object RuleParser {

    private val TERMINALS = setOf(
        "text", "ownText", "html", "href", "src", "abs:href", "abs:src"
    )

    private val INDEX_PATTERN = Regex("^(.*)\\.(\\d+)$")

    fun segments(rule: String): List<String> =
        rule.split("@").map { it.trim() }.filter { it.isNotEmpty() }

    fun isTerminal(segment: String): Boolean =
        segment in TERMINALS || segment.startsWith("attr(")

    /** 按选择器链下钻；遇到属性段自动截断。 */
    fun query(root: Element, rule: String): List<Element> {
        var nodes: List<Element> = listOf(root)
        for (segment in segments(rule)) {
            if (isTerminal(segment)) break
            nodes = nodes.flatMap { node -> select(node, segment) }
            if (nodes.isEmpty()) return emptyList()
        }
        return nodes
    }

    /** 取第一个命中节点的属性值；没命中返回空串。 */
    fun value(root: Element, rule: String): String {
        val all = segments(rule)
        if (all.isEmpty()) return ""
        val last = all.last()
        val terminal = if (isTerminal(last)) last else "text"
        val selector = if (isTerminal(last)) all.dropLast(1).joinToString("@") else rule
        val node = query(root, selector).firstOrNull() ?: return ""
        return read(node, terminal)
    }

    private fun select(node: Element, segment: String): List<Element> {
        val match = INDEX_PATTERN.find(segment)
        val raw = match?.groupValues?.get(1) ?: segment
        val index = match?.groupValues?.get(2)?.toIntOrNull()

        val hits: List<Element> = when {
            raw.startsWith("css:") -> node.select(raw.removePrefix("css:"))
            raw.startsWith("class.") -> node.getElementsByClass(raw.removePrefix("class."))
            raw.startsWith("id.") -> listOfNotNull(node.getElementById(raw.removePrefix("id.")))
            raw.startsWith("tag.") -> node.getElementsByTag(raw.removePrefix("tag."))
            else -> node.select(raw)
        }
        return if (index == null) hits else listOfNotNull(hits.getOrNull(index))
    }

    private fun read(node: Element, terminal: String): String = when {
        terminal == "text" -> node.text()
        terminal == "ownText" -> node.ownText()
        terminal == "html" -> node.html()
        terminal == "href" -> node.attr("href")
        terminal == "src" -> node.attr("src")
        terminal == "abs:href" -> node.absUrl("href").ifEmpty { node.attr("href") }
        terminal == "abs:src" -> node.absUrl("src").ifEmpty { node.attr("src") }
        terminal.startsWith("attr(") -> node.attr(terminal.removePrefix("attr(").removeSuffix(")"))
        else -> node.text()
    }
}
