package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.model.KnowledgeEntry
import kotlinx.coroutines.flow.Flow

@Dao
interface KnowledgeDao {
    @Query("SELECT * FROM knowledge_base ORDER BY id DESC")
    fun getAllKnowledgeFlow(): Flow<List<KnowledgeEntry>>

    @Query("SELECT * FROM knowledge_base ORDER BY id DESC")
    suspend fun getAllKnowledge(): List<KnowledgeEntry>

    @Query("SELECT * FROM knowledge_base WHERE id = :id LIMIT 1")
    suspend fun getKnowledgeById(id: Long): KnowledgeEntry?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKnowledge(entry: KnowledgeEntry): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertKnowledgeList(entries: List<KnowledgeEntry>)

    @Update
    suspend fun updateKnowledge(entry: KnowledgeEntry)

    @Delete
    suspend fun deleteKnowledge(entry: KnowledgeEntry)

    @Query("DELETE FROM knowledge_base WHERE id = :id")
    suspend fun deleteKnowledgeById(id: Long)

    @Query("SELECT * FROM knowledge_base WHERE syncId = :syncId LIMIT 1")
    suspend fun getKnowledgeBySyncId(syncId: String): KnowledgeEntry?

    @Query("DELETE FROM knowledge_base WHERE syncId = :syncId")
    suspend fun deleteKnowledgeBySyncId(syncId: String)

    @Query("DELETE FROM knowledge_base")
    suspend fun clearAll()
}
