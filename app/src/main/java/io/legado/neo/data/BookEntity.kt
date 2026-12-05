package io.legado.neo.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 书架条目。id 暂时沿用本地示例数据，接入书源后改为 bookUrl 的哈希。 */
@Entity(tableName = "books")
data class BookEntity(
    @PrimaryKey val id: Long,
    val title: String,
    val author: String,
    val groupName: String,
    val intro: String,
    val startColor: String,
    val endColor: String,
    val chapterCount: Int,
    val lastChapter: Int,
    val progress: Int,
    val updatedAt: Long
)
