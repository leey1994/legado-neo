package io.legado.neo.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction

/** 本地 TXT 导入：识别章节行、自动判编码，正文直接入库可离线读。 */
object TxtImporter {

    private val CHAPTER_LINE = Regex(
        "^\\s*(?:第[0-9零一二三四五六七八九十百千万〇两]+[章节回卷部篇]|Chapter\\s+\\d+)[^\\n]{0,40}\\s*$",
        RegexOption.IGNORE_CASE
    )

    private const val MAX_BYTES = 40 * 1024 * 1024

    data class Parsed(val title: String, val chapters: List<Chapter>, val encoding: String)

    data class Chapter(val title: String, val content: String)

    data class Imported(val bookId: Long, val title: String, val chapters: Int)

    suspend fun read(context: Context, uri: Uri): Pair<String, ByteArray> {
        val name = displayName(context, uri) ?: "本地导入.txt"
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            while (true) {
                val read = input.read(chunk)
                if (read <= 0) break
                buffer.write(chunk, 0, read)
                if (buffer.size() > MAX_BYTES) break
            }
            buffer.toByteArray()
        } ?: ByteArray(0)
        return name to bytes
    }

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()

    fun parse(fileName: String, bytes: ByteArray): Parsed {
        val (text, encoding) = decode(bytes)
        val title = fileName
            .substringBeforeLast('.', fileName)
            .replace('_', ' ')
            .trim()
            .ifBlank { "未命名" }

        val lines = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
        val starts = ArrayList<Int>()
        lines.forEachIndexed { index, line ->
            if (CHAPTER_LINE.matches(line)) starts.add(index)
        }

        if (starts.size < 2) {
            return Parsed(title, listOf(Chapter("全文", text.trim())), encoding)
        }

        val chapters = ArrayList<Chapter>(starts.size)
        for (i in starts.indices) {
            val from = starts[i]
            val to = if (i + 1 < starts.size) starts[i + 1] else lines.size
            val heading = lines[from].trim()
            val body = lines.subList(from + 1, to).joinToString("\n").trim()
            chapters.add(Chapter(heading, body.ifBlank { "（本章无内容）" }))
        }
        return Parsed(title, chapters, encoding)
    }

    /** 正文入 Room：content 非空，阅读器不再走网络。 */
    suspend fun importInto(database: NeoDatabase, fileName: String, bytes: ByteArray): Imported {
        val parsed = parse(fileName, bytes)
        val bookId = (fileName.hashCode().toLong() shl 8) + parsed.chapters.size.toLong()
        val book = BookEntity(
            id = bookId,
            title = parsed.title,
            author = "本地文件",
            groupName = "本地导入",
            intro = "从 ${fileName} 导入，${parsed.chapters.size} 章，编码 ${parsed.encoding}。",
            startColor = "#5B6E7F",
            endColor = "#2A3542",
            chapterCount = parsed.chapters.size,
            lastChapter = 0,
            progress = 0,
            updatedAt = System.currentTimeMillis(),
            sourceName = "",
            bookUrl = ""
        )
        database.bookDao().upsertAll(listOf(book))
        database.chapterDao().upsertAll(
            parsed.chapters.mapIndexed { index, chapter ->
                ChapterEntity(
                    bookId = bookId,
                    chapterIndex = index,
                    title = chapter.title,
                    content = chapter.content,
                    url = ""
                )
            }
        )
        return Imported(bookId, parsed.title, parsed.chapters.size)
    }

    private fun decode(bytes: ByteArray): Pair<String, String> {
        if (bytes.isEmpty()) return "" to "UTF-8"
        val trimmed = bytes.dropBom()
        val utf8 = runCatching {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(trimmed))
                .toString()
        }.getOrNull()
        if (utf8 != null) return utf8 to "UTF-8"
        val gb = runCatching {
            Charset.forName("GB18030").decode(ByteBuffer.wrap(trimmed)).toString()
        }.getOrNull()
        return (gb ?: String(trimmed, Charsets.ISO_8859_1)) to "GB18030"
    }

    private fun ByteArray.dropBom(): ByteArray {
        if (size >= 3 && this[0] == 0xEF.toByte() && this[1] == 0xBB.toByte() && this[2] == 0xBF.toByte()) {
            return copyOfRange(3, size)
        }
        return this
    }
}
