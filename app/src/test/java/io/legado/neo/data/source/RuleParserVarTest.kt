package io.legado.neo.data.source

import org.jsoup.Jsoup
import org.junit.Assert.assertEquals
import org.junit.Test

class RuleParserVarTest {

    @Test
    fun putThenGetSameSource() {
        val doc = Jsoup.parse("<div id=\"x\">hello</div>")
        val env = JsRuntime.Env(sourceUrl = "https://demo.example")
        assertEquals("", RuleParser.value(doc, "@put:{k:\"id.x@text\"}", env))
        assertEquals("hello", RuleParser.value(doc, "@get:{k}", env))
    }

    @Test
    fun variablesAreIsolatedPerSource() {
        val envA = JsRuntime.Env(sourceUrl = "https://a.example")
        val envB = JsRuntime.Env(sourceUrl = "https://b.example")
        RuleParser.value("ignored", "@put:{token:\"@js:'AAA'\"}", envA)
        assertEquals("AAA", RuleParser.value("ignored", "@get:{token}", envA))
        assertEquals("", RuleParser.value("ignored", "@get:{token}", envB))
    }

    @Test
    fun exploreEntriesParse() {
        val source = BookSource(
            name = "demo",
            baseUrl = "https://x.example",
            searchUrl = "https://x.example/s?q=%s",
            searchListRule = "class.list@tag.li",
            tocListRule = "class.toc@tag.a",
            exploreUrl = "首页::https://x.example/list?page={{page}}\n\n排行榜::https://x.example/rank"
        )
        val entries = source.exploreEntries()
        assertEquals(2, entries.size)
        assertEquals("首页", entries[0].name)
        assertEquals("https://x.example/list?page={{page}}", entries[0].url)
        assertEquals("排行榜", entries[1].name)
    }
}
