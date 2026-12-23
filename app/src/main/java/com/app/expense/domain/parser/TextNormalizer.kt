package com.app.expense.domain.parser

import java.text.Normalizer
import java.util.Locale

/**
 * Vietnamese & English text normalization helper for keyword extraction and matching.
 */
object TextNormalizer {

    private val combiningMarksRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val nonWordRegex = Regex("[^\\p{L}\\p{N}\\s]+")
    private val whitespaceRegex = Regex("\\s+")

    fun normalizeAccented(input: String): String =
        input.trim()
            .lowercase(Locale.ROOT)
            .replace(whitespaceRegex, " ")

    fun removeVietnameseAccents(input: String): String {
        val preProcessed = input
            .replace('đ', 'd')
            .replace('Đ', 'D')
        val decomposed = Normalizer.normalize(preProcessed, Normalizer.Form.NFD)
        return combiningMarksRegex.replace(decomposed, "")
    }

    fun normalizeUnaccented(input: String): String =
        removeVietnameseAccents(normalizeAccented(input))
            .replace(nonWordRegex, " ")
            .replace(whitespaceRegex, " ")
            .trim()

    fun extractWordTokens(input: String): List<String> =
        input.replace(nonWordRegex, " ")
            .trim()
            .split(whitespaceRegex)
            .filter { it.isNotEmpty() }

    /**
     * Generates candidate phrases (3-gram, 2-gram, 1-gram) in both accented and unaccented forms,
     * ordered longest-first so multi-word phrases outrank generic single words.
     */
    fun extractCandidatePhrases(cleanNote: String): List<String> {
        val accentedTokens = extractWordTokens(normalizeAccented(cleanNote))
        val unaccentedTokens = extractWordTokens(normalizeUnaccented(cleanNote))
        val candidates = LinkedHashSet<String>()

        fun addNGrams(tokens: List<String>) {
            for (n in minOf(3, tokens.size) downTo 1) {
                for (i in 0..(tokens.size - n)) {
                    val phrase = tokens.subList(i, i + n).joinToString(" ")
                    if (phrase.length >= 2) {
                        candidates.add(phrase)
                    }
                }
            }
        }

        addNGrams(accentedTokens)
        addNGrams(unaccentedTokens)
        return candidates.toList()
    }

    /**
     * Extracts primary meaningful keywords from a transaction note to persist into `keyword_learning`.
     */
    fun extractLearningKeywords(cleanNote: String): List<String> {
        val unaccented = normalizeUnaccented(cleanNote)
        val accented = normalizeAccented(cleanNote).replace(nonWordRegex, " ").trim()
        val results = LinkedHashSet<String>()

        if (accented.length in 2..40) results.add(accented)
        if (unaccented.length in 2..40) results.add(unaccented)

        val tokens = extractWordTokens(unaccented)
            .filter { token -> token.length >= 2 && token !in STOP_WORDS && token.any { it.isLetter() } }
        if (tokens.size >= 2) {
            results.add("${tokens[0]} ${tokens[1]}")
        }
        tokens.take(3).forEach { results.add(it) }

        return results.toList()
    }

    private val STOP_WORDS = setOf(
        "va", "cua", "cho", "di", "mua", "tra", "tien", "thang", "ngay", "nam",
        "hom", "nay", "qua", "tai", "voi", "tu", "den", "la", "co", "khong",
        "the", "for", "and", "with", "from", "to", "at", "in", "on", "of",
    )
}
