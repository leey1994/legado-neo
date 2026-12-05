package io.legado.neo.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface BookDao {

    @Query("SELECT * FROM books ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<BookEntity>>

    @Query("SELECT * FROM books WHERE id = :id")
    fun observe(id: Long): Flow<BookEntity?>

    @Query("SELECT * FROM books WHERE id = :id")
    suspend fun get(id: Long): BookEntity?

    @Query("SELECT * FROM books ORDER BY updatedAt DESC")
    suspend fun listAll(): List<BookEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(books: List<BookEntity>)

    @Query("UPDATE books SET lastChapter = :chapter, progress = :progress, lastOffset = :offset, updatedAt = :time WHERE id = :id")
    suspend fun updateReadingState(id: Long, chapter: Int, progress: Int, offset: Int, time: Long)

    @Query("UPDATE books SET lastOffset = :offset WHERE id = :id")
    suspend fun updateOffset(id: Long, offset: Int)

    @Query("UPDATE books SET sourceName = :source, chapterCount = :chapters, coverUrl = :cover, bookUrl = :bookUrl, updatedAt = :time WHERE id = :id")
    suspend fun updateSource(id: Long, source: String, chapters: Int, cover: String, bookUrl: String, time: Long)

    @Query("UPDATE books SET groupName = :name WHERE id = :id")
    suspend fun updateGroup(id: Long, name: String)

    @Query("UPDATE books SET groupName = :name WHERE groupName = :old")
    suspend fun renameGroup(old: String, name: String)

    @Query("DELETE FROM books WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT COUNT(*) FROM books")
    suspend fun count(): Int
}
