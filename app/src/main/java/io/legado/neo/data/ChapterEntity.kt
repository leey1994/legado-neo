package io.legado.neo.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/** 章节。content 为空时按 url 懒加载并回填。 */
@Entity(
    tableName = "chapters",
    primaryKeys = ["bookId", "chapterIndex"],
    foreignKeys = [
        ForeignKey(
            entity = BookEntity::class,
            parentColumns = ["id"],
            childColumns = ["bookId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("bookId")]
)
data class ChapterEntity(
    val bookId: Long,
    val chapterIndex: Int,
    val title: String,
    val content: String,
    val url: String = ""
)
