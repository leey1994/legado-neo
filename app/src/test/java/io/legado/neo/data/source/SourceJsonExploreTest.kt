package io.legado.neo.data.source

import org.junit.Assert.assertEquals
import org.junit.Test

class SourceJsonExploreTest {

    private val json = """
    [
      {
        "bookSourceName": "只有发现",
        "bookSourceUrl": "https://explore.example",
        "bookSourceGroup": "测试",
        "exploreUrl": "首页::https://explore.example/list?page={{page}}",
        "ruleExplore": {
          "bookList": "class.list@tag.li",
          "name": "tag.a@text",
          "author": "class.author@text",
          "bookUrl": "tag.a@abs:href",
          "coverUrl": "tag.img@abs:src"
        },
        "ruleToc": { "chapterList": "class.toc@tag.a", "chapterName": "tag.a@text", "chapterUrl": "tag.a@abs:href" },
        "ruleContent": { "content": "id.content@html" }
      },
      {
        "bookSourceName": "空壳",
        "bookSourceUrl": "https://empty.example"
      }
    ]
    """.trimIndent()

    @Test
    fun keepsExploreOnlySourceAndMapsExploreRules() {
        val result = SourceJson.parseDetailed(json)
        assertEquals(1, result.sources.size)
        assertEquals(1, result.dropped)

        val source = result.sources.first()
        assertEquals("class.list@tag.li", source.exploreListRule)
        assertEquals("class.author@text", source.exploreAuthorRule)
        assertEquals("tag.img@abs:src", source.exploreCoverRule)
        assertEquals(1, source.exploreEntries().size)
        assertEquals("首页", source.exploreEntries().first().name)
    }

    @Test
    fun normalizesSearchUrlPlaceholders() {
        assertEquals(
            "https://x.example/search?q=%s&p=%s",
            SourceJson.normalizeSearchUrl("https://x.example", "/search?q={{key}}&p={{page}}")
        )
    }
}
