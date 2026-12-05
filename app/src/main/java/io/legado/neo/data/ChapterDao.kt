package io.legado.neo.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChapterDao {

    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY chapterIndex")
    fun observeByBook(bookId: Long): Flow<List<ChapterEntity>>

    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY chapterIndex")
    suspend fun all(bookId: Long): List<ChapterEntity>

    @Query("SELECT * FROM chapters WHERE bookId = :bookId ORDER BY chapterIndex LIMIT :limit")
    suspend fun head(bookId: Long, limit: Int): List<ChapterEntity>

    @Query("SELECT * FROM chapters WHERE bookId = :bookId AND chapterIndex = :index")
    suspend fun get(bookId: Long, index: Int): ChapterEntity?

    @Query("SELECT COUNT(*) FROM chapters WHERE bookId = :bookId")
    suspend fun count(bookId: Long): Int

    @Query("SELECT COUNT(*) FROM chapters WHERE bookId = :bookId AND content != ''")
    suspend fun cachedCount(bookId: Long): Int

    @Query("SELECT COUNT(*) FROM chapters WHERE bookId = :bookId AND content = ''")
    suspend fun uncachedCount(bookId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(chapters: List<ChapterEntity>)

    @Query("UPDATE chapters SET content = :content WHERE bookId = :bookId AND chapterIndex = :index")
    suspend fun updateContent(bookId: Long, index: Int, content: String)

    @Query("SELECT * FROM chapters ORDER BY bookId, chapterIndex")
    suspend fun listAll(): List<ChapterEntity>

    @Query("DELETE FROM chapters WHERE bookId = :bookId")
    suspend fun deleteByBook(bookId: Long): Int

    @Query("UPDATE chapters SET content = ''")
    suspend fun clearContents(): Int
}
