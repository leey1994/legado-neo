package io.legado.neo.data.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceJsonTest {

    private val single = """
        {
          "bookSourceName": "演示·笔趣阁",
          "bookSourceUrl": "https://example.com",
          "bookSourceGroup": "演示分组",
          "searchUrl": "/search?key={{key}}",
          "ruleSearch": {
            "bookList": "class.book-list@tag.li",
            "name": "class.book-name@text",
            "author": "class.author@text",
            "bookUrl": "tag.a@href",
            "coverUrl": "tag.img@src"
          },
          "ruleToc": {
            "chapterList": "class.chapter-list@tag.li",
            "chapterName": "tag.a@text",
            "chapterUrl": "tag.a@href"
          },
          "ruleContent": {
            "content": "id.content@html"
          }
        }
    """.trimIndent()

    @Test
    fun parsesSingleObject() {
        val sources = SourceJson.parse(single)
        assertEquals(1, sources.size)
        val source = sources[0]
        assertEquals("演示·笔趣阁", source.name)
        assertEquals("https://example.com", source.baseUrl)
        assertEquals("演示分组", source.group)
        assertEquals("https://example.com/search?key=%s", source.searchUrl)
        assertEquals("class.book-list@tag.li", source.searchListRule)
        assertEquals("class.book-name@text", source.searchNameRule)
        assertEquals("class.chapter-list@tag.li", source.tocListRule)
        assertEquals("id.content@html", source.contentRule)
    }

    @Test
    fun parsesArray() {
        val raw = "[$single, $single]"
        assertEquals(2, SourceJson.parse(raw).size)
    }

    @Test
    fun dropsSourceWithoutSearchList() {
        val raw = """{"bookSourceName":"坏源","bookSourceUrl":"https://bad.com","ruleSearch":{}}"""
        assertTrue(SourceJson.parse(raw).isEmpty())
    }

    @Test
    fun keepsAbsoluteSearchUrl() {
        val raw = """{"bookSourceName":"源","bookSourceUrl":"https://a.com","searchUrl":"https://b.com/s?wd={{key}}","ruleSearch":{"bookList":"tag.li"}}"""
        assertEquals("https://b.com/s?wd=%s", SourceJson.parse(raw)[0].searchUrl)
    }

    @Test
    fun ignoresInvalidJson() {
        assertTrue(SourceJson.parse("not json").isEmpty())
    }

    @Test
    fun placeholderIsReplaced() {
        assertEquals("https://a.com/s?q=%s", SourceJson.normalizeSearchUrl("https://a.com", "s?q={{key}}"))
    }
}
