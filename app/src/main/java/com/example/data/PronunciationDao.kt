package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.model.PronunciationCorrection
import kotlinx.coroutines.flow.Flow

@Dao
interface PronunciationDao {
    @Query("SELECT * FROM pronunciation_dictionary ORDER BY misheardWord ASC")
    fun getAllCorrectionsFlow(): Flow<List<PronunciationCorrection>>

    @Query("SELECT * FROM pronunciation_dictionary ORDER BY misheardWord ASC")
    suspend fun getAllCorrections(): List<PronunciationCorrection>

    @Query("SELECT * FROM pronunciation_dictionary WHERE id = :id LIMIT 1")
    suspend fun getCorrectionById(id: Long): PronunciationCorrection?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCorrection(correction: PronunciationCorrection): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCorrections(corrections: List<PronunciationCorrection>)

    @Update
    suspend fun updateCorrection(correction: PronunciationCorrection)

    @Delete
    suspend fun deleteCorrection(correction: PronunciationCorrection)

    @Query("DELETE FROM pronunciation_dictionary WHERE id = :id")
    suspend fun deleteCorrectionById(id: Long)

    @Query("SELECT * FROM pronunciation_dictionary WHERE (productId IS NOT NULL AND productId = :productId) OR correctProductName = :productName")
    suspend fun getCorrectionsForProduct(productId: Long, productName: String): List<PronunciationCorrection>

    @Query("DELETE FROM pronunciation_dictionary WHERE (productId IS NOT NULL AND productId = :productId) OR correctProductName = :productName")
    suspend fun deleteCorrectionsForProduct(productId: Long, productName: String)

    @Query("SELECT * FROM pronunciation_dictionary WHERE syncId = :syncId LIMIT 1")
    suspend fun getCorrectionBySyncId(syncId: String): PronunciationCorrection?

    @Query("DELETE FROM pronunciation_dictionary WHERE syncId = :syncId")
    suspend fun deleteCorrectionBySyncId(syncId: String)

    @Query("DELETE FROM pronunciation_dictionary")
    suspend fun clearAll()
}
