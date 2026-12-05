package io.legado.neo.data.source

import com.google.gson.JsonParser
import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RuleParserTest {

    private val html = """
        <html><body>
          <ul class="book-list">
            <li><a class="book-name" href="/book/1">雾锁长街</a><span class="author">沈砚</span></li>
            <li><a class="book-name" href="/book/2">星陨纪年</a><span class="author">白露行舟</span></li>
          </ul>
          <div id="content"><p>第一段</p><p>第二段</p></div>
        </body></html>
    """.trimIndent()

    private val doc = Jsoup.parse(html, "https://example.com")

    private val json = JsonParser.parseString(
        """
        {
          "code": 0,
          "data": {
            "list": [
              {"name": "雾锁长街", "author": "沈砚", "url": "/book/1", "cover": "https://img/1.jpg"},
              {"name": "星陨纪年", "author": "白露行舟", "url": "/book/2", "cover": "https://img/2.jpg"}
            ],
            "total": 2
          }
        }
        """.trimIndent()
    )

    @Test
    fun listRuleSelectsAllItems() {
        val items = RuleParser.query(doc, "class.book-list@tag.li")
        assertEquals(2, items.size)
    }

    @Test
    fun textRuleReadsLabel() {
        val first = RuleParser.query(doc, "class.book-list@tag.li").first()
        assertEquals("雾锁长街", RuleParser.value(first, "class.book-name@text"))
    }

    @Test
    fun hrefRuleResolvesAbsoluteUrl() {
        val first = RuleParser.query(doc, "class.book-list@tag.li").first()
        assertEquals("https://example.com/book/1", RuleParser.value(first, "tag.a@abs:href"))
    }

    @Test
    fun indexRulePicksNthItem() {
        val second = RuleParser.query(doc, "class.book-list@tag.li.1").first()
        assertEquals("星陨纪年", RuleParser.value(second, "tag.a@text"))
    }

    @Test
    fun htmlRuleKeepsMarkup() {
        val value = RuleParser.value(doc, "id.content@html")
        assertTrue(value.contains("<p>第一段</p>"))
    }

    @Test
    fun missingRuleReturnsEmpty() {
        assertEquals("", RuleParser.value(doc, "class.not-exist@text"))
    }

    @Test
    fun cssPrefixWorks() {
        val items = RuleParser.query(doc, "css:ul.book-list > li")
        assertEquals(2, items.size)
    }

    @Test
    fun attrRuleReadsAttribute() {
        val first = RuleParser.query(doc, "class.book-list@tag.li").first()
        assertEquals("/book/1", RuleParser.value(first, "tag.a@attr(href)"))
    }

    @Test
    fun textNodesKeepsInlineSplits() {
        val node = Jsoup.parse("<div id='t'>前<span>中</span>后</div>")
        assertEquals("前中后", RuleParser.value(node, "id.t@textNodes"))
    }

    @Test
    fun allRuleKeepsOuterTag() {
        val node = Jsoup.parse("<div id='t'><p>甲</p></div>")
        assertTrue(RuleParser.value(node, "id.t@all").contains("<p>甲</p>"))
    }

    @Test
    fun fallbackRuleUsesSecondWhenFirstEmpty() {
        val first = RuleParser.query(doc, "class.book-list@tag.li").first()
        assertEquals("雾锁长街", RuleParser.value(first, "class.nothing@text||class.book-name@text"))
    }

    @Test
    fun mergeRuleCollectsBothParts() {
        val first = RuleParser.query(doc, "class.book-list@tag.li").first()
        val merged = RuleParser.value(first, "class.book-name@text&&class.author@text")
        assertTrue(merged.contains("雾锁长街"))
        assertTrue(merged.contains("沈砚"))
    }

    @Test
    fun jsonPathReadsNestedField() {
        assertEquals("雾锁长街", RuleParser.value(json, "$.data.list[0].name"))
        assertEquals("2", RuleParser.value(json, "$.data.total"))
    }

    @Test
    fun jsonStarSelectsAllItems() {
        val items = RuleParser.queryAny(json, "$.data.list[*]")
        assertEquals(2, items.size)
        assertEquals("星陨纪年", RuleParser.value(items[1], "name"))
    }

    @Test
    fun jsonFieldOverArrayAutoExpands() {
        val names = RuleParser.queryAny(json, "$.data.list.name")
        assertEquals(2, names.size)
        assertEquals("雾锁长街", RuleParser.value(names[0], "text"))
        assertEquals("星陨纪年", RuleParser.value(names[1], "text"))
    }

    @Test
    fun jsonRecursiveSearchFindsField() {
        val names = RuleParser.queryAny(json, "$..name")
        assertEquals(2, names.size)
        assertEquals("雾锁长街", RuleParser.value(names[0], "text"))
        assertEquals("星陨纪年", RuleParser.value(names[1], "text"))
    }

    @Test
    fun jsonPrefixWorksAsSegment() {
        assertEquals("/book/1", RuleParser.value(json, "json:$.data.list[0].url"))
    }

    @Test
    fun jsonHtmlTerminalReturnsRawJson() {
        val raw = RuleParser.value(json, "$.data.list[0]@all")
        assertTrue(raw.contains("\"name\""))
    }

    @Test
    fun unsupportedXpathReturnsEmpty() {
        assertEquals("", RuleParser.value(doc, "xpath://div[@id='content']"))
    }
}
