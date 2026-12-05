package io.legado.neo.data

import io.legado.neo.ui.shelf.SampleBooks

/** 过渡期种子：把示例书导进 Room；接入书源后整个文件删除。 */
object LegacySeed {

    fun books(): List<BookEntity> = SampleBooks.all.map { book ->
        BookEntity(
            id = book.id.toLong(),
            title = book.title,
            author = book.author,
            groupName = book.group,
            intro = book.intro,
            startColor = book.startColor,
            endColor = book.endColor,
            chapterCount = book.chapterCount,
            lastChapter = 0,
            progress = book.progress,
            updatedAt = System.currentTimeMillis() - book.id * 60_000L
        )
    }

    fun chapters(): List<ChapterEntity> = SampleBooks.all.flatMap { book ->
        (0 until book.chapterCount).map { index ->
            ChapterEntity(
                bookId = book.id.toLong(),
                chapterIndex = index,
                title = SampleBooks.chapters.getOrElse(index) { "第${index + 1}章" },
                content = SampleBooks.chapterText(index)
            )
        }
    }
}
