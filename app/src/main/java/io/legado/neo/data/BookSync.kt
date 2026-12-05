package io.legado.neo.data

import android.content.Context
import io.legado.neo.data.source.SourceEngine
import io.legado.neo.data.toSource

/** 目录维护：重抓目录、沿用已缓存正文与阅读位置。 */
object BookSync {

    data class TocUpdate(
        val ok: Boolean,
        val total: Int = 0,
        val added: Int = 0,
        val message: String = ""
    )

    suspend fun updateToc(context: Context, bookId: Long): TocUpdate {
        val database = NeoApp.database(context)
        val book = database.bookDao().get(bookId)
            ?: return TocUpdate(false, message = "书不存在")
        if (book.bookUrl.isBlank()) {
            return TocUpdate(false, message = "缺少书籍地址，请重新在搜索里添加这本书")
        }

        val source = database.sourceDao().enabled()
            .firstOrNull { it.name == book.sourceName }?.toSource()
            ?: return TocUpdate(false, message = "书源「${book.sourceName}」未启用")

        val toc = runCatching { SourceEngine().toc(source, book.bookUrl) }.getOrNull()
        if (toc.isNullOrEmpty()) {
            return TocUpdate(false, message = "目录抓取失败，原目录未动")
        }

        val old = database.chapterDao().all(bookId)
        val contentByTitle = old.associate { it.title to it.content }
        val offsetByTitle = old.associate { it.title to it.chapterIndex }
        val lastTitle = old.firstOrNull { it.chapterIndex == book.lastChapter }?.title

        database.chapterDao().deleteByBook(bookId)
        database.chapterDao().upsertAll(
            toc.mapIndexed { index, draft ->
                ChapterEntity(
                    bookId = bookId,
                    chapterIndex = index,
                    title = draft.title,
                    content = contentByTitle[draft.title].orEmpty(),
                    url = draft.url
                )
            }
        )

        val newLast = lastTitle?.let { title ->
            toc.indexOfFirst { it.title == title }.takeIf { it >= 0 }
        } ?: offsetByTitle.isEmpty().let { 0 }

        val now = System.currentTimeMillis()
        database.bookDao().updateSource(bookId, book.sourceName, toc.size, book.coverUrl, now)
        database.bookDao().updateReadingState(bookId, newLast, book.progress, 0, now)

        val delta = (toc.size - old.size).coerceAtLeast(0)
        return TocUpdate(true, toc.size, delta, "目录已更新")
    }
}
