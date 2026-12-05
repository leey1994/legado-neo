package io.legado.neo.data.source

import com.google.gson.JsonElement
import com.google.gson.JsonObject
import org.jsoup.nodes.Element
import org.jsoup.nodes.Node
import org.jsoup.nodes.TextNode

/**
 * Legado 风格规则的本地实现（覆盖真实书源里最常用的一层）。
 * 详细语法说明见 docs/39-rule-json-and-composition.md。
 *
 * 支持：CSS / JSON 路径 / `&&` / `||` / `##` / `@textNodes` / `@all`，
 * `@js:` 脚本（见 docs/52）、`{{ }}` 插值、`@put:{key:"规则"}` / `@get:{key}` 变量（见 docs/53）。
 */
object RuleParser {

    private val TERMINALS = setOf(
        "text", "ownText", "textNodes", "html", "all",
        "href", "src", "abs:href", "abs:src"
    )

    private val INDEX_PATTERN = Regex("^(.*)\\.(\\d+)$")

    fun segments(rule: String): List<String> =
        rule.split("@").map { it.trim() }.filter { it.isNotEmpty() }

    fun isTerminal(segment: String): Boolean =
        segment in TERMINALS || segment.startsWith("attr(")

    fun value(root: Any, rule: String): String = value(root, rule, JsRuntime.Env())

    fun value(root: Any, rule: String, env: JsRuntime.Env): String {
        val trimmed = rule.trim()
        if (trimmed.isEmpty()) return ""

        // @put 先存变量再返回空；@get 直接读变量（如 {{@get:{token}}}）
        if (trimmed.startsWith("@get")) {
            val key = braceBody(trimmed)
            return if (key.isEmpty()) "" else VarStore.get(env.sourceUrl, key)
        }
        if (trimmed.startsWith("@put")) {
            val body = braceBody(trimmed)
            val key = body.substringBefore(':', "").trim().trim('"').trim('\'')
            if (key.isNotEmpty()) {
                val expr = unquote(body.substringAfter(':', "").trim())
                if (expr.isNotEmpty()) VarStore.put(env.sourceUrl, key, value(root, expr, env))
            }
            return ""
        }

        // @js: 可能是整条规则，也可能是最后一层变换（class.list@tag.a@text@js:result.trim()）
        val jsAt = trimmed.indexOf("@js:")
        if (jsAt == 0) {
            return JsRuntime.eval(trimmed.removePrefix("@js:"), env)
        }
        if (jsAt > 0) {
            val head = trimmed.substring(0, jsAt).trim().removeSuffix("@").trim()
            val base = value(root, head, env)
            return JsRuntime.eval(trimmed.substring(jsAt + 4), env.copy(result = base))
        }

        if (trimmed.contains("{{")) {
            val expanded = JsRuntime.interpolate(trimmed, env).trim()
            if (expanded != trimmed) return value(root, expanded, env)
        }

        val merged = split(trimmed, "&&")
        if (merged.size > 1) {
            return merged.map { value(root, it, env) }
                .filter { it.isNotBlank() }
                .joinToString("\n")
        }

        for (alt in split(trimmed, "||").flatMap { split(it, "##") }) {
            val picked = valueOne(root, alt)
            if (picked.isNotBlank()) return picked
        }
        return ""
    }

    fun queryAny(root: Any, rule: String): List<Any> {
        val trimmed = rule.trim()
        if (trimmed.isEmpty()) return emptyList()

        val merged = split(trimmed, "&&")
        if (merged.size > 1) return merged.flatMap { queryAny(root, it) }

        for (alt in split(trimmed, "||").flatMap { split(it, "##") }) {
            val hits = descend(root, segments(alt))
            if (hits.isNotEmpty()) return hits
        }
        return emptyList()
    }

    fun query(root: Element, rule: String): List<Element> =
        queryAny(root, rule).filterIsInstance<Element>()

    private fun braceBody(rule: String): String {
        val open = rule.indexOf('{')
        val close = rule.lastIndexOf('}')
        if (open < 0 || close <= open) return ""
        return rule.substring(open + 1, close).trim()
    }

    private fun unquote(raw: String): String {
        if (raw.length >= 2) {
            val first = raw.first()
            val last = raw.last()
            if ((first == '"' && last == '"') || (first == '\'' && last == '\'')) {
                return raw.substring(1, raw.length - 1)
            }
        }
        return raw
    }

    private fun valueOne(root: Any, rule: String): String {
        val parts = segments(rule)
        if (parts.isEmpty()) return ""

        val last = parts.last()
        val terminal = if (isTerminal(last)) last else "text"
        val chain = if (isTerminal(last)) parts.dropLast(1) else parts

        val node = descend(root, chain).firstOrNull() ?: return ""
        return read(node, terminal)
    }

    private fun descend(root: Any, chain: List<String>): List<Any> {
        var current: List<Any> = listOf(root)
        for (segment in chain) {
            if (isTerminal(segment)) break
            current = current.flatMap { node -> select(node, segment) }
            if (current.isEmpty()) return emptyList()
        }
        return current
    }

    private fun select(node: Any, segment: String): List<Any> = when (node) {
        is Element -> selectHtml(node, segment)
        is JsonElement -> selectJson(node, segment)
        else -> emptyList()
    }

    private fun selectHtml(node: Element, segment: String): List<Any> {
        if (segment.startsWith("json:") || segment.startsWith("$")) return emptyList()
        if (segment.startsWith("xpath:") || segment.startsWith("//")) return emptyList()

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

        return if (index == null) hits.map { it as Any }
        else listOfNotNull(hits.getOrNull(index)).map { it as Any }
    }

    private fun selectJson(node: JsonElement, segment: String): List<Any> {
        if (segment.startsWith("css:") || segment.startsWith("class.") ||
            segment.startsWith("id.") || segment.startsWith("tag.")
        ) {
            return emptyList()
        }

        val match = INDEX_PATTERN.find(segment)
        val path = match?.groupValues?.get(1) ?: segment
        val tail = match?.groupValues?.get(2)?.toIntOrNull()

        val hits = jsonPath(node, path.removePrefix("json:").trim())
        return if (tail == null) hits else listOfNotNull(hits.getOrNull(tail))
    }

    private fun jsonPath(node: JsonElement, path: String): List<Any> {
        val expr = if (path.startsWith("$")) path else "$.$path"
        var current: List<JsonElement> = listOf(node)
        var i = 1

        while (i < expr.length) {
            when (val c = expr[i]) {
                '.' -> {
                    val recursive = expr.getOrNull(i + 1) == '.'
                    i += if (recursive) 2 else 1
                    val name = readName(expr, i)
                    if (name.isEmpty()) return emptyList()
                    i += name.length
                    current = current.flatMap { if (recursive) deepField(it, name) else field(it, name) }
                }

                '[' -> {
                    val end = expr.indexOf(']', i)
                    if (end < 0) return emptyList()
                    val inner = expr.substring(i + 1, end).trim()
                    i = end + 1
                    current = when {
                        inner == "*" -> current.flatMap { elements(it) }
                        inner.startsWith("'") || inner.startsWith("\"") -> {
                            val key = inner.trim('"').trim('\'')
                            current.flatMap { field(it, key) }
                        }
                        else -> {
                            val at = inner.toIntOrNull() ?: return emptyList()
                            current.mapNotNull { element ->
                                if (!element.isJsonArray) return@mapNotNull null
                                val array = element.asJsonArray
                                val real = if (at < 0) array.size() + at else at
                                if (real in 0 until array.size()) array.get(real) else null
                            }
                        }
                    }
                }

                ' ', '\n' -> i++

                else -> {
                    val name = readName(expr, i)
                    if (name.isEmpty()) return emptyList()
                    i += name.length
                    current = current.flatMap { field(it, name) }
                }
            }
        }
        return current.map { it as Any }
    }

    private fun readName(expr: String, from: Int): String {
        val builder = StringBuilder()
        var i = from
        while (i < expr.length) {
            val c = expr[i]
            if (c == '.' || c == '[') break
            builder.append(c)
            i++
        }
        return builder.toString()
    }

    private fun field(element: JsonElement, key: String): List<JsonElement> = when {
        element.isJsonObject -> {
            val obj = element.asJsonObject
            if (obj.has(key)) listOfNotNull(obj.get(key)) else emptyList()
        }

        element.isJsonArray -> element.asJsonArray.flatMap { field(it, key) }
        else -> emptyList()
    }

    private fun deepField(element: JsonElement, key: String): List<JsonElement> {
        val out = mutableListOf<JsonElement>()

        fun walk(node: JsonElement) {
            when {
                node.isJsonObject -> {
                    val obj: JsonObject = node.asJsonObject
                    obj.get(key)?.let { out += it }
                    obj.entrySet().forEach { walk(it.value) }
                }

                node.isJsonArray -> node.asJsonArray.forEach { walk(it) }
            }
        }

        walk(element)
        return out
    }

    private fun elements(element: JsonElement): List<JsonElement> =
        if (element.isJsonArray) element.asJsonArray.toList() else listOf(element)

    private fun read(node: Any, terminal: String): String = when (node) {
        is Element -> readHtml(node, terminal)
        is JsonElement -> readJson(node, terminal)
        else -> ""
    }

    private fun readHtml(node: Element, terminal: String): String = when {
        terminal == "text" -> node.text()
        terminal == "ownText" -> node.ownText()
        terminal == "textNodes" -> buildString {
            fun walk(inner: Node) {
                if (inner is TextNode) append(inner.text())
                inner.childNodes().forEach { walk(it) }
            }
            walk(node)
        }

        terminal == "html" -> node.html()
        terminal == "all" -> node.outerHtml()
        terminal == "href" -> node.attr("href")
        terminal == "src" -> node.attr("src")
        terminal == "abs:href" -> node.absUrl("href").ifEmpty { node.attr("href") }
        terminal == "abs:src" -> node.absUrl("src").ifEmpty { node.attr("src") }
        terminal.startsWith("attr(") -> node.attr(terminal.removePrefix("attr(").removeSuffix(")"))
        else -> node.text()
    }

    private fun readJson(node: JsonElement, terminal: String): String = when {
        terminal == "html" || terminal == "all" -> node.toString()
        node.isJsonPrimitive -> node.asJsonPrimitive.asString
        node.isJsonArray -> node.asJsonArray.firstOrNull()?.let { readJson(it, terminal) } ?: ""
        node.isJsonObject -> node.asJsonObject.get("name")?.let { readJson(it, terminal) } ?: ""
        else -> ""
    }

    private fun split(rule: String, delimiter: String): List<String> =
        rule.split(delimiter).map { it.trim() }.filter { it.isNotEmpty() }
}
