package com.example.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Agrochemical Product representation in Rabbani Traders database.
 */
@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val name: String,
    val genericName: String = "",
    val category: String = "কীটনাশক", // কীটনাশক, ছত্রাকনাশক, আগাছানাশক, মাকড়নাশক, অনুখাদ্য ও ভিটামিন
    val sizes: List<ProductSize> = emptyList(),
    val usageInstructions: String = "",
    val targetPests: String = "",
    val description: String = "",
    val barcode: String = "",
    val imageBase64OrUri: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val syncId: String = ""
)
