package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Knowledge Base entry for agricultural diseases, pest control, and chatbot training.
 */
@Entity(tableName = "knowledge_base")
data class KnowledgeEntry(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val topic: String,
    val question: String,
    val answer: String,
    val crop: String = "",
    val pestOrDisease: String = "",
    val keywords: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
    val syncId: String = ""
)
