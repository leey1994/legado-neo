package io.legado.neo.data.source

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
}
