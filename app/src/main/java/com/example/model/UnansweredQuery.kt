package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "unanswered_queries")
data class UnansweredQuery(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val queryText: String,
    val askCount: Int = 1,
    val lastAskedAt: Long = System.currentTimeMillis(),
    val syncId: String = ""
)
