package com.example.model

/**
 * Format used for exporting and importing offline .backup files.
 * Contains shop metadata, products (with images & size-prices), knowledgebase,
 * pronunciation dictionary, and pending unanswered queries.
 */
data class BackupData(
    val version: Int = 2,
    val shopName: String = "রাব্বানী ট্রেডার্স",
    val exportDate: String = "",
    val products: List<Product> = emptyList(),
    val knowledgeBase: List<KnowledgeEntry> = emptyList(),
    val pronunciationDictionary: List<PronunciationCorrection> = emptyList(),
    val unansweredQueries: List<UnansweredQuery> = emptyList()
)
