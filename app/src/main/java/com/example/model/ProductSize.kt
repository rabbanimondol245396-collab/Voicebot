package com.example.model

/**
 * Size-based pricing model for pesticides and fertilizers.
 * Example sizes: "৫০ মিলি", "১০০ মিলি", "২০০ মিলি", "৫০০ মিলি", "১ লিটার", "১০০ গ্রাম", "৫০০ গ্রাম", "১ কেজি"
 */
data class ProductSize(
    val sizeLabel: String = "",
    val price: Double = 0.0,
    val stockCount: Int = 0
)
