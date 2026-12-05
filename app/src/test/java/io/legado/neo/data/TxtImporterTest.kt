package io.legado.neo.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.Charset

/** TXT 解析：章节行识别、无章节兜底、GB18030 判编码。 */
class TxtImporterTest {

    private fun utf8(text: String): ByteArray = text.toByteArray(Charsets.UTF_8)

    @Test
    fun splitsOnChapterHeadings() {
        val text = """
            第一章 开端
            内容一
            内容一续

            第二章 转折
            内容二

            第三章 结局
            内容三
        """.trimIndent()

        val parsed = TxtImporter.parse("测试小说.txt", utf8(text))

        assertEquals("测试小说", parsed.title)
        assertEquals(3, parsed.chapters.size)
        assertEquals("第一章 开端", parsed.chapters[0].title)
        assertTrue(parsed.chapters[0].content.startsWith("内容一"))
        assertEquals("第三章 结局", parsed.chapters[2].title)
        assertEquals("内容三", parsed.chapters[2].content)
    }

    @Test
    fun supportsHuiAndJieHeadings() {
        val text = """
            第一回 山门
            甲

            第二节 入城
            乙
        """.trimIndent()

        val parsed = TxtImporter.parse("回目.txt", utf8(text))
        assertEquals(2, parsed.chapters.size)
        assertEquals("第一回 山门", parsed.chapters[0].title)
        assertEquals("第二节 入城", parsed.chapters[1].title)
    }

    @Test
    fun fallsBackToSingleChapter() {
        val text = "这里没有任何章节标记。\n第二段。\n第三段。"
        val parsed = TxtImporter.parse("散文.txt", utf8(text))

        assertEquals(1, parsed.chapters.size)
        assertEquals("全文", parsed.chapters[0].title)
        assertTrue(parsed.chapters[0].content.contains("第二段"))
    }

    @Test
    fun decodesGb18030() {
        val text = "第一章 旧书\n正文内容"
        val bytes = text.toByteArray(Charset.forName("GB18030"))

        val parsed = TxtImporter.parse("旧书.txt", bytes)

        assertEquals("GB18030", parsed.encoding)
        assertTrue(parsed.chapters[0].content.contains("正文内容"))
    }

    @Test
    fun stripsUtf8Bom() {
        val bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())
        val body = utf8("第一章 带BOM\n正文\n\n第二章 收尾\n结尾")
        val parsed = TxtImporter.parse("bom.txt", bom + body)

        assertEquals("UTF-8", parsed.encoding)
        assertEquals(2, parsed.chapters.size)
        assertEquals("第一章 带BOM", parsed.chapters[0].title)
    }
}
