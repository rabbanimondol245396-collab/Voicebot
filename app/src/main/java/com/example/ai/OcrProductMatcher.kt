package com.example.ai

import com.example.model.Product
import com.example.model.ProductSize
import com.example.model.PronunciationCorrection
import kotlin.math.max
import kotlin.math.min

data class OcrMatchResult(
    val product: Product,
    val matchedSize: ProductSize? = null,
    val matchedSnippet: String = "",
    val confidenceScore: Int = 0
)

/**
 * Fully offline on-device OCR matcher.
 * Maps English/mixed bottle label text (from ML Kit Text Recognition) to Bengali product records
 * using generic active ingredient matching, formulation codes, phonetic Bengali-to-Latin
 * transliteration, consonant-skeleton similarity, and the user's pronunciation dictionary.
 */
class OcrProductMatcher(
    private val chatbotEngine: ChatbotEngine = ChatbotEngine()
) {
    private val ignoreOcrTokens = setOf(
        "warning", "danger", "poison", "caution", "keep", "out", "reach", "children",
        "shake", "well", "before", "use", "read", "label", "directions", "storage",
        "batch", "mfg", "exp", "date", "net", "vol", "volume", "weight", "contents",
        "syngenta", "bayer", "auto", "crop", "care", "ltd", "limited", "bangladesh",
        "price", "mrp", "tk", "bdt", "ml", "gm", "kg", "ltr", "liter", "litre",
        "fungicide", "insecticide", "herbicide", "miticide", "pesticide", "water",
        "spray", "for", "and", "the", "with", "only", "made", "pack", "bottle"
    )

    private val ignoreProductGenericTokens = setOf(
        "ইসি", "এসসি", "ডব্লিউপি", "ডব্লিউজি", "ডব্লিউডিপি", "এফএফ", "এসএল", "জিআর", "এসপি",
        "টপ", "গোল্ড", "প্লাস", "সুপার", "ম্যাক্স", "প্রো", "ডানা", "দানা"
    )

    fun matchProduct(
        ocrText: String,
        products: List<Product>,
        pronunciations: List<PronunciationCorrection> = emptyList()
    ): OcrMatchResult? {
        val raw = ocrText.trim()
        if (raw.length < 3 || products.isEmpty()) return null

        val normalizedOcr = normalizeEnglishText(raw)
        val ocrTokens = normalizedOcr.split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 2 && !ignoreOcrTokens.contains(it) }
            .distinct()

        if (ocrTokens.isEmpty()) return null

        val compactOcr = ocrTokens.joinToString("")
        val ocrSkeletons = ocrTokens.map { it to consonantSkeleton(it) }

        var bestProduct: Product? = null
        var bestScore = 0
        var bestMatchedSnippet = ""

        for (product in products) {
            var score = 0
            val matchedTerms = mutableListOf<String>()

            // 1. Generic active ingredient / chemical formula matching (very reliable on bottles)
            if (product.genericName.isNotBlank()) {
                val genericWords = product.genericName.lowercase()
                    .split(Regex("[^a-z0-9]+"))
                    .filter { it.length >= 4 && !it.all { ch -> ch.isDigit() } && !setOf("200g", "125g", "250g", "345g").contains(it) }
                    .distinct()

                for (chem in genericWords) {
                    val chemNorm = normalizeEnglishText(chem)
                    val hit = ocrTokens.any { token ->
                        token == chemNorm ||
                            (token.length >= 5 && chemNorm.length >= 5 && levenshteinSimilarity(token, chemNorm) >= 0.80)
                    }
                    if (hit) {
                        score += 11
                        matchedTerms.add(chem)
                    }
                }
            }

            // 2. Transliterate Bengali product name tokens to Latin phonetic equivalents + formulation codes
            val transliteratedName = transliterateBengaliToLatin(product.name)
            val nameTokens = transliteratedName.split(Regex("[^a-z0-9]+"))
                .filter { it.isNotBlank() }
            val originalNameParts = product.name.split(Regex("[\\s/+]+"))
                .map { it.trim() }
                .filter { it.isNotBlank() }

            var brandWordHits = 0
            var formulationHits = 0

            for (idx in nameTokens.indices) {
                val token = nameTokens[idx]
                val originalPart = originalNameParts.getOrNull(idx) ?: ""
                val isGenericModifier = ignoreProductGenericTokens.contains(originalPart)
                val isNumericOrFormulation = token.all { it.isDigit() } ||
                    setOf("ec", "sc", "wp", "wg", "wdp", "wdg", "ff", "sl", "sp", "gr").contains(token)

                if (isNumericOrFormulation) {
                    if (ocrTokens.contains(token) || compactOcr.contains(token)) {
                        score += if (token.length >= 3) 6 else 3
                        formulationHits++
                        matchedTerms.add(token.uppercase())
                    }
                    continue
                }

                if (token.length < 3) continue
                val prodSkeleton = consonantSkeleton(token)
                if (prodSkeleton.length < 2) continue

                var tokenMatched = false
                var bestTokenSim = 0.0

                // Check concatenated brand names like "AmistarTop"
                if (token.length >= 5 && compactOcr.contains(token)) {
                    tokenMatched = true
                    bestTokenSim = 1.0
                } else {
                    for ((ocrTok, ocrSkel) in ocrSkeletons) {
                        if (ocrTok.length < 3) continue
                        val phonSim = levenshteinSimilarity(ocrTok, token)
                        val skelExact = prodSkeleton.length >= 3 && ocrSkel == prodSkeleton
                        val skelSim = if (prodSkeleton.length >= 4 && ocrSkel.length >= 4) {
                            levenshteinSimilarity(ocrSkel, prodSkeleton)
                        } else 0.0

                        // Require solid phonetic alignment so short 3-letter consonant skeletons don't false-match
                        val strongMatch = when {
                            phonSim >= 0.78 -> true
                            skelExact && phonSim >= 0.55 -> true
                            skelExact && prodSkeleton.length >= 4 -> true
                            skelSim >= 0.85 && phonSim >= 0.65 -> true
                            else -> false
                        }
                        if (strongMatch) {
                            tokenMatched = true
                            bestTokenSim = max(bestTokenSim, max(phonSim, if (skelExact) 0.9 else skelSim))
                        }
                    }
                }

                if (tokenMatched) {
                    val pts = when {
                        isGenericModifier -> 5
                        bestTokenSim >= 0.90 -> 12
                        else -> 10
                    }
                    score += pts
                    if (!isGenericModifier) {
                        brandWordHits++
                    }
                    matchedTerms.add(originalPart.ifBlank { token })
                }
            }

            // 3. Pronunciation dictionary aliases (both Bengali transliterated and custom English entries)
            val productAliases = pronunciations.filter {
                it.productId == product.id || it.correctProductName.equals(product.name, ignoreCase = true)
            }
            for (alias in productAliases) {
                val aliasLatin = transliterateBengaliToLatin(alias.misheardWord)
                val aliasTokens = aliasLatin.split(Regex("[^a-z0-9]+")).filter { it.length >= 4 }
                for (aTok in aliasTokens) {
                    val aSkel = consonantSkeleton(aTok)
                    val aliasHit = ocrSkeletons.any { (ocrTok, ocrSkel) ->
                        ocrTok.length >= 4 && (
                            levenshteinSimilarity(ocrTok, aTok) >= 0.80 ||
                                (aSkel.length >= 4 && ocrSkel == aSkel && levenshteinSimilarity(ocrTok, aTok) >= 0.60)
                            )
                    }
                    if (aliasHit) {
                        score += 9
                        matchedTerms.add(alias.misheardWord)
                        break
                    }
                }
            }

            // Bonus when brand + formulation/generic reinforce each other
            if (brandWordHits >= 1 && formulationHits >= 1) {
                score += 4
            }

            // Threshold >= 10 prevents random background words (e.g. a lone "Top" or "50") from matching
            if (score >= 10 && score > bestScore) {
                bestScore = score
                bestProduct = product
                bestMatchedSnippet = matchedTerms.distinct().joinToString(" • ")
            }
        }

        val matched = bestProduct ?: return null
        val matchedSize = chatbotEngine.extractRequestedSize(raw, matched.sizes)
        return OcrMatchResult(
            product = matched,
            matchedSize = matchedSize,
            matchedSnippet = bestMatchedSnippet,
            confidenceScore = bestScore
        )
    }

    internal fun transliterateBengaliToLatin(input: String): String {
        val bnDigits = mapOf(
            '০' to '0', '১' to '1', '২' to '2', '৩' to '3', '৪' to '4',
            '৫' to '5', '৬' to '6', '৭' to '7', '৮' to '8', '৯' to '9'
        )
        var text = input.lowercase().map { bnDigits[it] ?: it }.joinToString("")

        // Common agrochemical English abbreviations written in Bengali
        text = text
            .replace("ডব্লিউডিপি", "wdp")
            .replace("ডব্লিউডিজি", "wdg")
            .replace("ডব্লিউপি", "wp")
            .replace("ডব্লিউজি", "wg")
            .replace("ইসি", "ec")
            .replace("এসসি", "sc")
            .replace("এফএফ", "ff")
            .replace("এসএল", "sl")
            .replace("এসপি", "sp")
            .replace("জিআর", "gr")
            .replace("টপ", "top")
            .replace("গোল্ড", "gold")
            .replace("প্লাস", "plus")
            .replace("সুপার", "super")
            .replace("ম্যাক্স", "max")
            .replace("প্রো", "pro")
            .replace("ভ্যাক্স", "vaks")
            .replace("ফ্যাক্স", "faks")
            .replace("্যা", "e")
            .replace("্য", "")
            .replace("ক্স", "ks")
            .replace("ক্ষ", "ks")
            .replace("জ্ঞ", "g")

        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            val ch = text[i]
            val mapped = when (ch) {
                'অ' -> "a"
                'আ', 'া' -> "a"
                'ই', 'ঈ', 'ি', 'ী' -> "i"
                'উ', 'ঊ', 'ু', 'ূ' -> "u"
                'ঋ', 'ৃ' -> "ri"
                'এ', 'ে' -> "e"
                'ঐ', 'ৈ' -> "oi"
                'ও', 'ো' -> "o"
                'ঔ', 'ৌ' -> "ou"
                'ক' -> "k"
                'খ' -> "kh"
                'গ' -> "g"
                'ঘ' -> "gh"
                'ঙ', 'ং' -> "ng"
                'চ' -> "ch"
                'ছ' -> "ch"
                'জ', 'য' -> "j"
                'ঝ' -> "jh"
                'ঞ' -> "n"
                'ট', 'ত' -> "t"
                'ঠ', 'থ' -> "th"
                'ড', 'দ' -> "d"
                'ঢ', 'ধ' -> "dh"
                'ণ', 'ন' -> "n"
                'প' -> "p"
                'ফ' -> "f"
                'ব' -> "b"
                'ভ' -> "v"
                'ম' -> "m"
                'র', 'ড়', 'ঢ়' -> "r"
                'ল' -> "l"
                'শ', 'ষ', 'স' -> "s"
                'হ' -> "h"
                'য়' -> "y"
                'ৎ' -> "t"
                '্', 'ঁ', 'ঃ' -> ""
                else -> ch.toString()
            }
            sb.append(mapped)
            i++
        }
        return normalizeEnglishText(sb.toString())
    }

    private fun normalizeEnglishText(text: String): String {
        return text.lowercase()
            .replace("ph", "f")
            .replace("bh", "v")
            .replace("w", "v")
            .replace("q", "k")
            .replace("x", "ks")
            .replace(Regex("c(?=[ei])"), "s")
            .replace("c", "k")
            .replace("z", "j")
            .replace(Regex("([a-z])\\1+"), "$1")
    }

    private fun consonantSkeleton(normalizedWord: String): String {
        val vowels = setOf('a', 'e', 'i', 'o', 'u', 'y')
        return normalizedWord.filter { it !in vowels && it.isLetterOrDigit() }
    }

    private fun levenshteinSimilarity(s1: String, s2: String): Double {
        if (s1 == s2) return 1.0
        if (s1.isEmpty() || s2.isEmpty()) return 0.0
        val maxLen = max(s1.length, s2.length)
        val dp = Array(s1.length + 1) { IntArray(s2.length + 1) }
        for (i in 0..s1.length) dp[i][0] = i
        for (j in 0..s2.length) dp[0][j] = j
        for (i in 1..s1.length) {
            for (j in 1..s2.length) {
                val cost = if (s1[i - 1] == s2[j - 1]) 0 else 1
                dp[i][j] = min(dp[i - 1][j] + 1, min(dp[i][j - 1] + 1, dp[i - 1][j - 1] + cost))
            }
        }
        return (maxLen - dp[s1.length][s2.length]).toDouble() / maxLen.toDouble()
    }
}
