package com.example.model

import java.util.Locale

/**
 * Shared validation and normalization helpers to prevent duplicate product names
 * across UI dialogs, repository writes, and backup imports.
 */
object ProductNameValidator {
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun sanitizeDisplayName(raw: String): String {
        return raw.trim().replace(WHITESPACE_REGEX, " ")
    }

    fun normalizeProductName(raw: String): String {
        return sanitizeDisplayName(raw).lowercase(Locale.ROOT)
    }

    fun findDuplicateProduct(
        candidateName: String,
        existingProducts: List<Product>,
        excludingProductId: Long = 0L
    ): Product? {
        val normalizedCandidate = normalizeProductName(candidateName)
        if (normalizedCandidate.isEmpty()) return null
        return existingProducts.firstOrNull { product ->
            product.id != excludingProductId &&
                normalizeProductName(product.name) == normalizedCandidate
        }
    }

    fun isDuplicateProductName(
        candidateName: String,
        existingProducts: List<Product>,
        excludingProductId: Long = 0L
    ): Boolean {
        return findDuplicateProduct(candidateName, existingProducts, excludingProductId) != null
    }
}
