package com.example.ai

import com.example.model.KnowledgeEntry
import com.example.model.Product
import com.example.model.ProductSize
import com.example.model.PronunciationCorrection
import java.util.regex.Pattern
import kotlin.math.max
import kotlin.math.min

data class BotReply(
    val replyText: String,
    val matchedProduct: Product? = null,
    val matchedSize: ProductSize? = null,
    val correctionNote: String? = null,
    val isUnanswered: Boolean = false
)

class ChatbotEngine {

    // Built-in foundational phonetic variants for Bangladeshi agriculture
    private val defaultPhoneticCorrections = mapOf(
        "ভিটাবেক্স" to "ভিটাভ্যাক্স",
        "ভিটাবাক্স" to "ভিটাভ্যাক্স",
        "ভিটাভেক্স" to "ভিটাভ্যাক্স",
        "ভিটাক্স" to "ভিটাভ্যাক্স",
        "ভারটিমেক" to "ভার্টিমেক",
        "ভারতিমেক" to "ভার্টিমেক",
        "ভার্তিমেক" to "ভার্টিমেক",
        "বার্টিমেক" to "ভার্টিমেক",
        "ভার্টিমেট" to "ভার্টিমেক",
        "এমিস্টার" to "এমিস্টার টপ",
        "এমিস্টর" to "এমিস্টার টপ",
        "এমিস্টারটক" to "এমিস্টার টপ",
        "এমেস্টার" to "এমিস্টার টপ",
        "অটোস্টিন" to "অটোস্টিন",
        "অটুস্টিন" to "অটোস্টিন",
        "অটুষ্টিন" to "অটোস্টিন",
        "কারবেনডাজিম" to "কার্বেনডাজিম",
        "কারবেন" to "কার্বেনডাজিম",
        "রিডোমিল" to "রিডোমিল গোল্ড",
        "রেডোমিল" to "রিডোমিল গোল্ড",
        "রেদোমিল" to "রিডোমিল গোল্ড",
        "রিডমিল" to "রিডোমিল গোল্ড",
        "কুপ্রক্সাট" to "কুপ্রোক্সাট",
        "কুপ্রোক্সেট" to "কুপ্রোক্সাট",
        "কপার সালফেট" to "কুপ্রোক্সাট",
        "স্কোর" to "স্কোর",
        "ইসকোর" to "স্কোর",
        "নাইট্রো" to "নাইট্রো",
        "নাইত্রো" to "নাইট্রো",
        "নাইত্র" to "নাইট্রো",
        "ডেসিস" to "ডেসিস",
        "দেসিস" to "ডেসিস",
        "সোবিক্রন" to "সোবিক্রন",
        "ছবিগ্রন" to "সোবিক্রন"
    )

    /**
     * Process user's spoken or typed Bengali input with dynamic pronunciation dictionary and fuzzy matching.
     */
    fun processQuery(
        userInput: String,
        products: List<Product>,
        knowledgeBase: List<KnowledgeEntry>,
        pronunciations: List<PronunciationCorrection> = emptyList()
    ): BotReply {
        val query = userInput.trim()
        if (query.isBlank()) {
            return BotReply("জি ভাই, রাব্বানী ট্রেডার্সে আপনাকে স্বাগতম! আপনি কোন ফসলের ওষুধ বা কোন পোকার জন্য জানতে চান বলুন।")
        }

        val normalizedQuery = query.lowercase()

        // 1. Check Greetings
        if (isGreeting(normalizedQuery)) {
            return BotReply(
                replyText = "ওয়ালাইকুম আসসালাম ভাই! রাব্বানী ট্রেডার্সে আপনার স্বাগতম। আপনি যেকোনো ফসলের রোগ-বালাই, কীটনাশকের নাম, সাইজ বা দাম সম্পর্কে নির্ভয়ে আমাকে জিজ্ঞাসা করতে পারেন। আমি আপনাকে সঠিক তথ্য ও পরামর্শ দেব।"
            )
        }

        // 2. Build complete dynamic phonetic map (default + user-defined / AI-generated from database)
        val fullCorrectionsMap = linkedMapOf<String, String>()
        fullCorrectionsMap.putAll(defaultPhoneticCorrections)
        val correctionProductIdMap = mutableMapOf<String, Long>()
        for (p in pronunciations) {
            val misheard = p.misheardWord.trim()
            val correct = p.correctProductName.trim()
            if (misheard.isNotBlank() && correct.isNotBlank()) {
                fullCorrectionsMap[misheard] = correct
                if (p.productId != null) {
                    correctionProductIdMap[misheard.lowercase()] = p.productId
                }
            }
        }

        var correctedQuery = query
        var misheardOriginal: String? = null
        var misheardCorrected: String? = null
        var misheardProductId: Long? = null

        // Apply phonetic map (longest phrases first so exact multi-word entries win over substrings)
        val sortedCorrections = fullCorrectionsMap.entries.sortedByDescending { it.key.length }
        for ((misheard, correct) in sortedCorrections) {
            val misheardLower = misheard.lowercase()
            if (normalizedQuery.contains(misheardLower) && !normalizedQuery.contains(correct.lowercase())) {
                correctedQuery = correctedQuery.replace(misheard, correct, ignoreCase = true)
                misheardOriginal = misheard
                misheardCorrected = correct
                misheardProductId = correctionProductIdMap[misheardLower]
                break
            }
        }

        // 3. Match against product inventory (ID/Dictionary, Exact/Scored Substring, and Fuzzy Levenshtein)
        var bestProductMatch: Product? = null

        // Pass 0: If phonetic dictionary directly identified a product (by ID first, then name), prioritize it
        if (misheardProductId != null) {
            bestProductMatch = products.find { it.id == misheardProductId }
        }
        if (bestProductMatch == null && misheardCorrected != null) {
            bestProductMatch = products.find { it.name.equals(misheardCorrected, ignoreCase = true) }
                ?: products.find { it.name.contains(misheardCorrected, ignoreCase = true) || misheardCorrected.contains(it.name, ignoreCase = true) }
        }

        // Pass A: Direct and Scored Substring matching
        if (bestProductMatch == null) {
            val genericTokens = setOf(
                "ইসি", "এসসি", "ডব্লিউপি", "ডব্লিউজি", "ডব্লিউডিপি", "এফএফ", "এসএল", "জিআর", "এসপি", "দানা",
                "মিলি", "গ্রাম", "লিটার", "কেজি", "মিলিলিটার", "প্যাকেট", "বোতল", "ml", "gm", "kg", "ec", "sc", "wp", "wg"
            )
            val correctedLower = correctedQuery.lowercase()
            var bestScore = 0

            for (prod in products) {
                val prodNameNorm = prod.name.lowercase()
                val prodKeywords = prod.name.split(" ", "/", "+")
                    .map { it.trim() }
                    .filter {
                        it.length > 2 &&
                            !genericTokens.contains(it.lowercase()) &&
                            !it.all { ch -> ch.isDigit() || ch in '০'..'৯' || ch == '.' }
                    }

                var score = 0
                if (correctedLower.contains(prodNameNorm)) {
                    score += 10
                }
                val keywordHits = prodKeywords.count { correctedLower.contains(it.lowercase()) }
                score += keywordHits * 3
                if (prod.genericName.isNotBlank() && correctedLower.contains(prod.genericName.lowercase())) {
                    score += 4
                }
                if (score > bestScore) {
                    bestScore = score
                    bestProductMatch = prod
                }
            }
        }

        // Pass B: High-speed Fuzzy matching for misspelled or dialect Bengali words
        if (bestProductMatch == null) {
            val genericTokens = setOf(
                "ইসি", "এসসি", "ডব্লিউপি", "ডব্লিউজি", "ডব্লিউডিপি", "এফএফ", "এসএল", "জিআর", "এসপি", "দানা",
                "মিলি", "গ্রাম", "লিটার", "কেজি", "দাম", "টাকা", "কত", "নিয়ম", "মাত্রা", "ব্যবহার"
            )
            val wordsInQuery = correctedQuery.split(" ", "।", ",", "?", "!", "-")
                .map { it.trim() }
                .filter { it.length >= 3 && !genericTokens.contains(it.lowercase()) }
            var highestSim = 0.0

            for (prod in products) {
                val candidateTokens = prod.name.split(" ")
                    .map { it.trim() }
                    .filter { it.length >= 3 && !genericTokens.contains(it.lowercase()) }
                for (queryWord in wordsInQuery) {
                    for (token in candidateTokens) {
                        val sim = calculateSimilarity(queryWord.lowercase(), token.lowercase())
                        if (sim > highestSim && sim >= 0.72) {
                            highestSim = sim
                            bestProductMatch = prod
                            misheardOriginal = queryWord
                            misheardCorrected = prod.name
                        }
                    }
                }
            }
        }

        // If product matched
        if (bestProductMatch != null) {
            val product = bestProductMatch
            val correctionPrefix = if (misheardOriginal != null && misheardCorrected != null) {
                "ভাই, আপনি সম্ভবত '${misheardCorrected}' জানতে চেয়েছেন।\n\n"
            } else ""

            val isAskingPrice = isAskingPrice(normalizedQuery)
            val isAskingUsage = isAskingUsage(normalizedQuery)
            val requestedSize = extractRequestedSize(query, product.sizes)

            if (requestedSize != null) {
                val reply = buildString {
                    append(correctionPrefix)
                    append(" ${product.name}-এর ${requestedSize.sizeLabel} সাইজের দাম হলো মাত্র ${formatBengaliPrice(requestedSize.price)}।")
                    if (requestedSize.stockCount > 0) {
                        append("ধন্যবাদ")
                    }
                    if (isAskingUsage || product.usageInstructions.isNotBlank()) {
                        append("\n\nব্যবহার বিধি:\n${product.usageInstructions}")
                    } else {
                        append("\n\nএটি ব্যবহারের সঠিক নিয়ম জানতে চাইলে বলুন, আমি বলে দিচ্ছি।")
                    }
                }
                return BotReply(
                    replyText = reply,
                    matchedProduct = product,
                    matchedSize = requestedSize,
                    correctionNote = misheardCorrected
                )
            } else if (isAskingPrice) {
                val sizesSummary = if (product.sizes.isNotEmpty()) {
                    product.sizes.joinToString("\n") { s ->
                        "• ${s.sizeLabel}: ${formatBengaliPrice(s.price)}"
                    }
                } else "বর্তমানে এর সাইজ ভিত্তিক দর তালিকা সংরক্ষিত হচ্ছে।"

                val reply = buildString {
                    append(correctionPrefix)
                    append("ভাই, ${product.name} আমাদের কাছে বিভিন্ন সাইজে পাওয়া যায়:\n\n")
                    append(sizesSummary)
                    append("\n\nআপনি নির্দিষ্ট কোন সাইজটি নিতে চাচ্ছেন বলুন? আর এটি প্রয়োগের মাত্রা ও নিয়মও জানিয়ে দিতে পারব।")
                }
                return BotReply(
                    replyText = reply,
                    matchedProduct = product,
                    correctionNote = misheardCorrected
                )
            } else if (isAskingUsage) {
                val reply = buildString {
                    append(correctionPrefix)
                    append("ভাই, ${product.name} প্রয়োগের সঠিক নিয়ম ও মাত্রা হলো:\n\n")
                    append("উপাদান: ${product.genericName.ifEmpty { "প্রমাণিত কৃষি ফর্মুলেশন" }}\n")
                    append("যেসব কাজ করে: ${product.targetPests}\n\n")
                    append("ব্যবহার বিধি:\n${product.usageInstructions}\n\n")
                    append("সতর্কতা: অবশ্যই বিকেলের দিকে এবং মুখে মাস্ক পরে স্প্রে করবেন।")
                }
                return BotReply(
                    replyText = reply,
                    matchedProduct = product,
                    correctionNote = misheardCorrected
                )
            } else {
                val sizesList = product.sizes.joinToString(", ") { "${it.sizeLabel} (${formatBengaliPrice(it.price)})" }
                val reply = buildString {
                    append(correctionPrefix)
                    append("জি ভাই ${product.name} (${product.category}) সম্পর্কে তথ্য\n\n")
                    if (product.genericName.isNotBlank()) {
                        append("কার্যকর উপাদান: ${product.genericName}\n")
                    }
                    if (product.targetPests.isNotBlank()) {
                        append("রোগ/পোকা দমন: ${product.targetPests}\n")
                    }
                    if (sizesList.isNotBlank()) {
                        append("উপলব্ধ সাইজ ও দাম: $sizesList\n\n")
                    }
                    append("ব্যবহার বিধি: ${product.usageInstructions}")
                }
                return BotReply(
                    replyText = reply,
                    matchedProduct = product,
                    correctionNote = misheardCorrected
                )
            }
        }

        // 4. Search in Knowledge Base (Pest & Disease guidance)
        var bestKnowledgeMatch: KnowledgeEntry? = null
        var highestMatchScore = 0

        for (kb in knowledgeBase) {
            var score = 0
            val qLower = normalizedQuery
            val topicLower = kb.topic.lowercase()
            val cropLower = kb.crop.lowercase()
            val pestLower = kb.pestOrDisease.lowercase()

            if (cropLower.isNotBlank() && qLower.contains(cropLower)) score += 3
            if (pestLower.isNotBlank() && qLower.contains(pestLower)) score += 4
            if (topicLower.isNotBlank() && qLower.contains(topicLower)) score += 3

            val genericKbKeywords = setOf("পোকা", "রোগ", "ওষুধ", "গাছ", "পাতা", "ফল")
            for (kw in kb.keywords) {
                val kwTrim = kw.trim().lowercase()
                if (kwTrim.isNotBlank() && qLower.contains(kwTrim)) {
                    score += if (genericKbKeywords.contains(kwTrim)) 1 else 2
                }
            }

            if (kb.question.isNotBlank()) {
                val questionStopWords = setOf("কী", "কি", "কেন", "কখন", "কোন", "কেমন", "দিব", "করব", "হয়", "হচ্ছে", "জন্য", "এর", "দাম", "কত", "হবে", "যায়", "পাওয়া")
                val kbQTokens = kb.question.lowercase()
                    .split(" ", "?", "।", ",", "!")
                    .map { it.trim() }
                    .filter { it.length >= 3 && !questionStopWords.contains(it) }
                val overlapCount = kbQTokens.count { qLower.contains(it) }
                if (overlapCount >= 2) {
                    score += overlapCount
                } else if (kb.question.trim().equals(qLower, ignoreCase = true)) {
                    score += 5
                }
            }

            if (score > highestMatchScore) {
                highestMatchScore = score
                bestKnowledgeMatch = kb
            }
        }

        if (bestKnowledgeMatch != null && highestMatchScore >= 2) {
            val kb = bestKnowledgeMatch
            val reply = buildString {
                append("জি ভাই। আপনার প্রশ্নের সমাধান \n\n")
                append("বিষয়: ${kb.topic} (${kb.crop})\n\n")
                append(kb.answer)
                append("\n\nআমাদের রাব্বানী ট্রেডার্সে উল্লেখিত সব ওষুধ পর্যাপ্ত পরিমাণে রয়েছে। কোনো ওষুধের দাম বা সাইজ জানতে চাইলে বলুন।")
            }
            return BotReply(replyText = reply)
        }

        // 5. Barcode query helper
        val digitMatch = Pattern.compile("\\b\\d{8,14}\\b").matcher(query)
        if (digitMatch.find()) {
            val code = digitMatch.group()
            val found = products.find { it.barcode == code }
            if (found != null) {
                val sizes = found.sizes.joinToString(", ") { "${it.sizeLabel} ${formatBengaliPrice(it.price)}" }
                return BotReply(
                    replyText = "বারকোড দিয়ে পণ্যটি সনাক্ত করা হয়েছে: ${found.name}।\nউপলব্ধ সাইজ ও দাম: $sizes\nব্যবহার বিধি: ${found.usageInstructions}",
                    matchedProduct = found
                )
            }
        }

        // 6. Friendly Fallback
        return BotReply(
            replyText = "ভাই, আপনার কথাটি বুঝতে পেরেছি। তবে আপনি কি নির্দিষ্ট কোনো ফসলের (যেমন: ধান, আলু, বেগুন, মরিচ) রোগ-বালাইয়ের কথা বলছেন, নাকি কোনো কীটনাশকের (যেমন: এমিস্টার টপ, ভার্টিমেক, স্কোর, রিডোমিল গোল্ড, অটোস্টিন) দাম ও ব্যবহার জানতে চাচ্ছেন? একটু বুঝিয়ে বললে আমি সাথে সাথে সঠিক উত্তর দেব।",
            isUnanswered = true
        )
    }

    private fun isGreeting(text: String): Boolean {
        return text.contains("সালাম") ||
                text.contains("আসসালামু") ||
                text.contains("হ্যালো") ||
                text.contains("নমস্কার") ||
                text.contains("কেমন আছেন") ||
                text.contains("সুপ্রভাত") ||
                text.contains("হাই")
    }

    private fun isAskingPrice(text: String): Boolean {
        return text.contains("দাম") ||
                text.contains("টাকা") ||
                text.contains("রেট") ||
                text.contains("কত") ||
                text.contains("খরচ") ||
                text.contains("মূল্য") ||
                text.contains("দর")
    }

    private fun isAskingUsage(text: String): Boolean {
        return text.contains("ব্যবহার") ||
                text.contains("কিভাবে") ||
                text.contains("নিয়ম") ||
                text.contains("মাত্রা") ||
                text.contains("ডোজ") ||
                text.contains("স্প্রে") ||
                text.contains("কখন")
    }

    fun extractRequestedSize(query: String, sizes: List<ProductSize>): ProductSize? {
        if (sizes.isEmpty()) return null

        val bengaliDigits = mapOf(
            '0' to '০', '1' to '১', '2' to '২', '3' to '৩', '4' to '৪',
            '5' to '৫', '6' to '৬', '7' to '৭', '8' to '৮', '9' to '৯'
        )
        val withBengaliDigits = query.lowercase().map { bengaliDigits[it] ?: it }.joinToString("")

        val normalizedQuery = withBengaliDigits
            .replace(Regex("(?<=[০-৯\\s])ml\\b"), " মিলি")
            .replace(Regex("(?<=[০-৯\\s])gm\\b"), " গ্রাম")
            .replace(Regex("(?<=[০-৯\\s])g\\b"), " গ্রাম")
            .replace(Regex("(?<=[০-৯\\s])kg\\b"), " কেজি")
            .replace(Regex("(?<=[০-৯\\s])(liter|litre|ltr|l)\\b"), " লিটার")
            .replace("মিলিলিটার", "মিলি")
            .replace("মিলিগ্রাম", "গ্রাম")
            .replace("এমএল", "মিলি")
            .replace(Regex("\\s+"), " ")

        // Sort sizes longest-first so "২৫০ মিলি" / "১০০০ মিলি" is evaluated before "৫০ মিলি" / "১০০ মিলি"
        val sortedSizes = sizes.sortedByDescending { it.sizeLabel.length }

        for (size in sortedSizes) {
            val label = size.sizeLabel.lowercase().trim()
            if (label.isEmpty()) continue

            val exactBoundaryRegex = Regex("(?<![০-৯.])${Regex.escape(label)}")
            if (exactBoundaryRegex.containsMatchIn(normalizedQuery)) {
                return size
            }

            val parts = label.split(" ").filter { it.isNotBlank() }
            if (parts.size >= 2) {
                val numPart = parts[0]
                val unitPart = parts[1]
                val numBoundaryRegex = Regex("(?<![০-৯.])${Regex.escape(numPart)}(?![০-৯.])")
                if (numBoundaryRegex.containsMatchIn(normalizedQuery) && normalizedQuery.contains(unitPart)) {
                    return size
                }
            }
        }
        return null
    }

    fun formatBengaliPrice(amount: Double): String {
        val intVal = amount.toLong()
        val bengaliDigits = mapOf(
            '0' to '০', '1' to '১', '2' to '২', '3' to '৩', '4' to '৪',
            '5' to '৫', '6' to '৬', '7' to '৭', '8' to '৮', '9' to '৯'
        )
        val str = intVal.toString()
        val bnStr = str.map { bengaliDigits[it] ?: it }.joinToString("")
        return " $bnStr টাকা"
    }

    /**
     * Levenshtein Distance based String Similarity (0.0 to 1.0)
     */
    private fun calculateSimilarity(s1: String, s2: String): Double {
        if (s1 == s2) return 1.0
        if (s1.isEmpty() || s2.isEmpty()) return 0.0

        val maxLen = max(s1.length, s2.length)
        val distance = levenshteinDistance(s1, s2)
        return (maxLen - distance).toDouble() / maxLen.toDouble()
    }

    private fun levenshteinDistance(s1: String, s2: String): Int {
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }

        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j

        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = min(
                    dp[i - 1][j] + 1,       // deletion
                    min(
                        dp[i][j - 1] + 1,   // insertion
                        dp[i - 1][j - 1] + cost // substitution
                    )
                )
            }
        }
        return dp[s1.length][s2.length]
    }
}
