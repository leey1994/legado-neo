package io.legado.neo.data

import androidx.room.Entity
import androidx.room.PrimaryKey

/** 书架条目。id 由 bookUrl 推导，保证同一本书稳定。 */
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
    val updatedAt: Long,
    val sourceName: String = "",
    val lastOffset: Int = 0,
    val coverUrl: String = "",
    /** 书籍详情页地址，更新目录 / 重拓正文都要用它。 */
    val bookUrl: String = ""
)
