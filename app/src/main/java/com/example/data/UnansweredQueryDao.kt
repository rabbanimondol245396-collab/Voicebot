package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.model.UnansweredQuery
import kotlinx.coroutines.flow.Flow

@Dao
interface UnansweredQueryDao {
    @Query("SELECT * FROM unanswered_queries ORDER BY lastAskedAt DESC")
    fun getAllQueriesFlow(): Flow<List<UnansweredQuery>>

    @Query("SELECT * FROM unanswered_queries ORDER BY lastAskedAt DESC")
    suspend fun getAllQueries(): List<UnansweredQuery>

    @Query("SELECT * FROM unanswered_queries WHERE LOWER(TRIM(queryText)) = LOWER(TRIM(:text)) LIMIT 1")
    suspend fun findByText(text: String): UnansweredQuery?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQuery(query: UnansweredQuery): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertQueries(queries: List<UnansweredQuery>)

    @Update
    suspend fun updateQuery(query: UnansweredQuery)

    @Delete
    suspend fun deleteQuery(query: UnansweredQuery)

    @Query("DELETE FROM unanswered_queries WHERE id = :id")
    suspend fun deleteQueryById(id: Long)

    @Query("SELECT * FROM unanswered_queries WHERE syncId = :syncId LIMIT 1")
    suspend fun findBySyncId(syncId: String): UnansweredQuery?

    @Query("DELETE FROM unanswered_queries WHERE syncId = :syncId")
    suspend fun deleteQueryBySyncId(syncId: String)

    @Query("DELETE FROM unanswered_queries")
    suspend fun clearAll()
}
