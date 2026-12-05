package io.legado.neo.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/** 章节正文。正文体量大，不参与书架查询，单独成表。 */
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
    val content: String
)
