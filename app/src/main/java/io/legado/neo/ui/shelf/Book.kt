package io.legado.neo.ui.shelf

import io.legado.neo.data.BookEntity

/** 界面层书籍模型，与数据库实体解耦。 */
data class Book(
    val id: Long,
    val title: String,
    val author: String,
    val group: String,
    val progress: Int,
    val startColor: String,
    val endColor: String,
    val intro: String,
    val chapterCount: Int,
    val lastChapter: Int = 0,
    val coverUrl: String = "",
    val sourceName: String = "",
    val bookUrl: String = "",
    val updatedAt: Long = 0
)

fun BookEntity.toBook(): Book = Book(
    id = id,
    title = title,
    author = author,
    group = groupName,
    progress = progress,
    startColor = startColor,
    endColor = endColor,
    intro = intro,
    chapterCount = chapterCount,
    lastChapter = lastChapter,
    coverUrl = coverUrl,
    sourceName = sourceName,
    bookUrl = bookUrl,
    updatedAt = updatedAt
)
