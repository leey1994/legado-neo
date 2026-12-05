package io.legado.neo.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SourceDao {

    @Query("SELECT * FROM sources ORDER BY name")
    fun observeAll(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources WHERE enabled = 1 ORDER BY name")
    fun observeEnabled(): Flow<List<SourceEntity>>

    @Query("SELECT * FROM sources WHERE enabled = 1 ORDER BY name")
    suspend fun enabled(): List<SourceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(sources: List<SourceEntity>)

    @Query("UPDATE sources SET enabled = :enabled WHERE url = :url")
    suspend fun updateEnabled(url: String, enabled: Boolean)

    @Query("DELETE FROM sources WHERE url = :url")
    suspend fun delete(url: String)

    @Query("SELECT * FROM sources ORDER BY name")
    suspend fun listAll(): List<SourceEntity>

    @Query("SELECT COUNT(*) FROM sources")
    suspend fun count(): Int
}
