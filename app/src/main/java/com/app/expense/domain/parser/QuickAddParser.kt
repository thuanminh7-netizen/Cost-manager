package com.app.expense.domain.parser

import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.KeywordLearning
import com.app.expense.domain.model.MoneyFormatter
import com.app.expense.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

data class ParsedTransaction(
    val amount: Long?,
    val type: TransactionType,
    val suggestedCategoryId: Long?,
    val cleanNote: String,
    val suggestMultiply1000: Boolean,
)

/**
 * Offline 1-line natural transaction parser (SPEC.md Section 5.1).
 * Handles expressions (`40+15`, `35k+15k`), Vietnamese & English shorthand (`35k`, `3tr5`, `25k5`,
 * `1tr050`, `1.5m`), VND `x1.000` hints, income detection, and hybrid category matching
 * (`keyword_learning` first, then built-in `KeywordDictionary`).
 * Uses strictly Long precision — never Float or Double.
 */
@Singleton
class QuickAddParser @Inject constructor() {

    private data class AmountMatch(
        val amountMinorUnits: Long,
        val range: IntRange,
        val hasUnitSuffix: Boolean,
        val hasThousandGrouping: Boolean,
    )

    private val singleTermPattern =
        """(?:\d+\s*(?:tr|triệu|trieu|m)\s*\d{1,3}|\d+(?:[.,]\d+)?\s*(?:tr|triệu|trieu|m)|\d+\s*k\s*\d{1,2}|\d+(?:[.,]\d+)?\s*k|\d{1,3}(?:[.,]\d{3})+|\d+(?:[.,]\d+)?)"""

    // Step 1: Arithmetic expression of 2+ monetary terms (e.g. "40+15", "35k+15k", "1tr5 - 200k")
    private val expressionRegex = Regex(
        """(?<![\p{L}\p{N}])($singleTermPattern(?:\s*[+-]\s*$singleTermPattern)+)(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE,
    )

    // Step 2a: Compound million ("3tr5", "1tr25", "1tr050", "2 triệu 5")
    private val compoundMillionRegex = Regex(
        """(?<![\p{L}\p{N}])(\d+)\s*(?:tr|triệu|trieu|m)\s*(\d{1,3})(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE,
    )

    // Step 2b: Simple million ("15tr", "1.5tr", "2,5 triệu", "3m")
    private val simpleMillionRegex = Regex(
        """(?<![\p{L}\p{N}])(\d+(?:[.,]\d+)?)\s*(?:tr|triệu|trieu|m)(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE,
    )

    // Step 2c: Compound thousand ("25k5", "35k50")
    private val compoundThousandRegex = Regex(
        """(?<![\p{L}\p{N}])(\d+)\s*k\s*(\d{1,2})(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE,
    )

    // Step 2d: Simple thousand ("35k", "12.5k")
    private val simpleThousandRegex = Regex(
        """(?<![\p{L}\p{N}])(\d+(?:[.,]\d+)?)\s*k(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE,
    )

    // Step 2e: Grouped pure number ("1.500.000", "45,000")
    private val groupedNumberRegex = Regex(
        """(?<![\p{L}\p{N}])(\d{1,3}(?:[.,]\d{3})+)(?![\p{L}\p{N}])""",
    )

    // Step 2f: Plain number ("45", "150000", "12.50")
    private val plainNumberRegex = Regex(
        """(?<![\p{L}\p{N}])(\d+(?:[.,]\d+)?)(?![\p{L}\p{N}])""",
    )

    private val expressionTokenSplitRegex = Regex("""([+-])""")
    private val multiSpaceRegex = Regex("""\s+""")

    // Preceding calendar/ordinal tokens that should not be mistaken for a monetary amount
    private val nonMoneyPrecedingWords = setOf(
        "thang", "ngay", "nam", "quan", "tang", "so", "lan", "tuan",
        "month", "day", "year", "no", "floor",
    )

    fun parse(
        input: String,
        currencyCode: String = CurrencyCatalog.VND.code,
        categories: List<Category> = emptyList(),
        learnedKeywords: List<KeywordLearning> = emptyList(),
        forcedType: TransactionType? = null,
    ): ParsedTransaction {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) {
            return ParsedTransaction(
                amount = null,
                type = forcedType ?: TransactionType.EXPENSE,
                suggestedCategoryId = null,
                cleanNote = "",
                suggestMultiply1000 = false,
            )
        }

        val currency = CurrencyCatalog.byCode(currencyCode)
        val amountMatch = extractAmount(trimmed, currency.code, currency.minorUnitFactor)

        val cleanNote = if (amountMatch != null) {
            buildString {
                append(trimmed.substring(0, amountMatch.range.first))
                append(' ')
                append(trimmed.substring(amountMatch.range.last + 1))
            }.replace(multiSpaceRegex, " ").trim()
        } else {
            trimmed.replace(multiSpaceRegex, " ")
        }

        val hasNoteText = cleanNote.any { it.isLetter() }
        val suggestMultiply1000 = currency.code.equals(CurrencyCatalog.VND.code, ignoreCase = true) &&
            amountMatch != null &&
            !amountMatch.hasUnitSuffix &&
            !amountMatch.hasThousandGrouping &&
            hasNoteText &&
            amountMatch.amountMinorUnits in 1L..999L

        val detectedType = forcedType ?: detectTransactionType(cleanNote)

        val suggestedCategoryId = if (detectedType == TransactionType.TRANSFER) {
            null
        } else {
            suggestCategoryId(
                cleanNote = cleanNote,
                transactionType = detectedType,
                categories = categories,
                learnedKeywords = learnedKeywords,
            )
        }

        return ParsedTransaction(
            amount = amountMatch?.amountMinorUnits,
            type = detectedType,
            suggestedCategoryId = suggestedCategoryId,
            cleanNote = cleanNote,
            suggestMultiply1000 = suggestMultiply1000,
        )
    }

    private fun extractAmount(
        input: String,
        currencyCode: String,
        minorUnitFactor: Long,
    ): AmountMatch? {
        // 1. Check simple +/- expression first (e.g. "40+15", "35k+15k", "100k-20k")
        expressionRegex.findAll(input).lastOrNull()?.let { match ->
            val exprText = match.groupValues[1]
            val evaluated = evaluateExpression(exprText, currencyCode, minorUnitFactor)
            if (evaluated != null && evaluated.first > 0L) {
                return AmountMatch(
                    amountMinorUnits = evaluated.first,
                    range = match.range,
                    hasUnitSuffix = evaluated.second,
                    hasThousandGrouping = false,
                )
            }
        }

        // 2. Compound million (e.g. "3tr5", "1tr25", "1tr050")
        compoundMillionRegex.findAll(input).lastOrNull()?.let { match ->
            val whole = match.groupValues[1].toLongOrNull() ?: return@let
            val frac = match.groupValues[2].padEnd(3, '0').toLongOrNull() ?: return@let
            val majorUnits = whole * 1_000_000L + frac * 1_000L
            if (majorUnits > 0L) {
                return AmountMatch(
                    amountMinorUnits = majorUnits * minorUnitFactor,
                    range = match.range,
                    hasUnitSuffix = true,
                    hasThousandGrouping = false,
                )
            }
        }

        // 3. Simple million (e.g. "15tr", "1.5 triệu", "2m")
        simpleMillionRegex.findAll(input).lastOrNull()?.let { match ->
            val majorUnits = parseScaledNumber(match.groupValues[1], 1_000_000L, 6)
            if (majorUnits != null && majorUnits > 0L) {
                return AmountMatch(
                    amountMinorUnits = majorUnits * minorUnitFactor,
                    range = match.range,
                    hasUnitSuffix = true,
                    hasThousandGrouping = false,
                )
            }
        }

        // 4. Compound thousand (e.g. "25k5" = 25_500)
        compoundThousandRegex.findAll(input).lastOrNull()?.let { match ->
            val whole = match.groupValues[1].toLongOrNull() ?: return@let
            val frac = match.groupValues[2].padEnd(3, '0').toLongOrNull() ?: return@let
            val majorUnits = whole * 1_000L + frac
            if (majorUnits > 0L) {
                return AmountMatch(
                    amountMinorUnits = majorUnits * minorUnitFactor,
                    range = match.range,
                    hasUnitSuffix = true,
                    hasThousandGrouping = false,
                )
            }
        }

        // 5. Simple thousand (e.g. "35k", "12.5k")
        simpleThousandRegex.findAll(input).lastOrNull()?.let { match ->
            val majorUnits = parseScaledNumber(match.groupValues[1], 1_000L, 3)
            if (majorUnits != null && majorUnits > 0L) {
                return AmountMatch(
                    amountMinorUnits = majorUnits * minorUnitFactor,
                    range = match.range,
                    hasUnitSuffix = true,
                    hasThousandGrouping = false,
                )
            }
        }

        // 6. Grouped pure number (e.g. "1.500.000", "45,000")
        groupedNumberRegex.findAll(input).lastOrNull()?.let { match ->
            val digits = match.groupValues[1].filter { it.isDigit() }
            val majorUnits = digits.toLongOrNull()
            if (majorUnits != null && majorUnits > 0L) {
                return AmountMatch(
                    amountMinorUnits = majorUnits * minorUnitFactor,
                    range = match.range,
                    hasUnitSuffix = false,
                    hasThousandGrouping = true,
                )
            }
        }

        // 7. Plain number (skip calendar/ordinal numbers like "tháng 12" when another or none applies)
        val plainMatches = plainNumberRegex.findAll(input).toList()
        if (plainMatches.isNotEmpty()) {
            val preferred = plainMatches.lastOrNull { m -> !isPrecededByNonMoneyWord(input, m.range.first) }
                ?: return null
            val rawNum = preferred.groupValues[1]
            val minorUnits = MoneyFormatter.parseToMinorUnits(rawNum, currencyCode)
            if (minorUnits > 0L) {
                return AmountMatch(
                    amountMinorUnits = minorUnits,
                    range = preferred.range,
                    hasUnitSuffix = false,
                    hasThousandGrouping = false,
                )
            }
        }

        return null
    }

    /**
     * Evaluates simple `+` / `-` expressions like `40+15`, `35k+15k`, `1tr5-200k`.
     * Returns Pair(totalMinorUnits, anyTermHadSuffix) or null if invalid.
     */
    private fun evaluateExpression(
        expr: String,
        currencyCode: String,
        minorUnitFactor: Long,
    ): Pair<Long, Boolean>? {
        val parts = mutableListOf<String>()
        var lastEnd = 0
        for (opMatch in expressionTokenSplitRegex.findAll(expr)) {
            parts.add(expr.substring(lastEnd, opMatch.range.first).trim())
            parts.add(opMatch.value)
            lastEnd = opMatch.range.last + 1
        }
        parts.add(expr.substring(lastEnd).trim())

        if (parts.size < 3 || parts.any { it.isEmpty() }) return null

        var runningTotal = 0L
        var anySuffix = false
        var currentSign = 1L

        for (i in parts.indices) {
            val token = parts[i]
            if (i % 2 == 1) {
                currentSign = if (token == "-") -1L else 1L
            } else {
                val parsed = parseSingleTerm(token, currencyCode, minorUnitFactor) ?: return null
                runningTotal += currentSign * parsed.first
                if (parsed.second) anySuffix = true
            }
        }

        return if (runningTotal > 0L) runningTotal to anySuffix else null
    }

    private fun parseSingleTerm(
        term: String,
        currencyCode: String,
        minorUnitFactor: Long,
    ): Pair<Long, Boolean>? {
        compoundMillionRegex.matchEntire(term)?.let { m ->
            val whole = m.groupValues[1].toLongOrNull() ?: return null
            val frac = m.groupValues[2].padEnd(3, '0').toLongOrNull() ?: return null
            return (whole * 1_000_000L + frac * 1_000L) * minorUnitFactor to true
        }
        simpleMillionRegex.matchEntire(term)?.let { m ->
            val major = parseScaledNumber(m.groupValues[1], 1_000_000L, 6) ?: return null
            return major * minorUnitFactor to true
        }
        compoundThousandRegex.matchEntire(term)?.let { m ->
            val whole = m.groupValues[1].toLongOrNull() ?: return null
            val frac = m.groupValues[2].padEnd(3, '0').toLongOrNull() ?: return null
            return (whole * 1_000L + frac) * minorUnitFactor to true
        }
        simpleThousandRegex.matchEntire(term)?.let { m ->
            val major = parseScaledNumber(m.groupValues[1], 1_000L, 3) ?: return null
            return major * minorUnitFactor to true
        }
        groupedNumberRegex.matchEntire(term)?.let { m ->
            val major = m.groupValues[1].filter { it.isDigit() }.toLongOrNull() ?: return null
            return major * minorUnitFactor to false
        }
        val minor = MoneyFormatter.parseToMinorUnits(term, currencyCode)
        return if (minor > 0L) minor to false else null
    }

    /**
     * Exact Long scaling for decimals like "1.5" * 1_000_000 -> 1_500_000 without Float/Double.
     */
    private fun parseScaledNumber(raw: String, multiplier: Long, scaleDigits: Int): Long? {
        val sepIdx = maxOf(raw.indexOf('.'), raw.indexOf(','))
        if (sepIdx < 0) {
            val whole = raw.toLongOrNull() ?: return null
            return whole * multiplier
        }
        val whole = raw.substring(0, sepIdx).toLongOrNull() ?: return null
        val fracStr = raw.substring(sepIdx + 1)
            .filter { it.isDigit() }
            .take(scaleDigits)
            .padEnd(scaleDigits, '0')
        val frac = fracStr.toLongOrNull() ?: 0L
        return whole * multiplier + frac
    }

    private fun isPrecededByNonMoneyWord(input: String, matchStart: Int): Boolean {
        val before = input.substring(0, matchStart).trimEnd()
        if (before.isEmpty()) return false
        val lastWord = before.substringAfterLast(' ')
        val normalized = TextNormalizer.normalizeUnaccented(lastWord)
        return normalized in nonMoneyPrecedingWords
    }

    private fun detectTransactionType(cleanNote: String): TransactionType {
        if (cleanNote.isBlank()) return TransactionType.EXPENSE
        val candidates = TextNormalizer.extractCandidatePhrases(cleanNote)
        for (phrase in candidates) {
            if (phrase in KeywordDictionary.accentedIncomeTriggerKeywords) {
                return TransactionType.INCOME
            }
            val unaccented = TextNormalizer.normalizeUnaccented(phrase)
            if (unaccented in KeywordDictionary.incomeTriggerKeywords) {
                return TransactionType.INCOME
            }
        }
        return TransactionType.EXPENSE
    }

    private fun suggestCategoryId(
        cleanNote: String,
        transactionType: TransactionType,
        categories: List<Category>,
        learnedKeywords: List<KeywordLearning>,
    ): Long? {
        if (cleanNote.isBlank() || categories.isEmpty()) return null

        val targetCategoryType = when (transactionType) {
            TransactionType.INCOME -> CategoryType.INCOME
            TransactionType.EXPENSE -> CategoryType.EXPENSE
            TransactionType.TRANSFER -> return null
        }

        val matchingCategories = categories.filter { !it.isArchived && it.type == targetCategoryType }
        if (matchingCategories.isEmpty()) return null
        val validCategoryIds = matchingCategories.map { it.id }.toSet()

        val candidatePhrases = TextNormalizer.extractCandidatePhrases(cleanNote)
        if (candidatePhrases.isEmpty()) return null

        // Priority 1: Lookup user's keyword_learning table (sorted by hit_count DESC, last_used_at DESC)
        if (learnedKeywords.isNotEmpty()) {
            val candidateSet = candidatePhrases.toSet()
            val bestLearned = learnedKeywords
                .asSequence()
                .filter { it.categoryId in validCategoryIds }
                .filter { entry ->
                    val keyAccented = TextNormalizer.normalizeAccented(entry.keyword)
                    val keyUnaccented = TextNormalizer.normalizeUnaccented(entry.keyword)
                    keyAccented in candidateSet || keyUnaccented in candidateSet
                }
                .sortedWith(
                    compareByDescending<KeywordLearning> { it.hitCount }
                        .thenByDescending { it.lastUsedAt },
                )
                .firstOrNull()

            if (bestLearned != null) {
                return bestLearned.categoryId
            }
        }

        // Priority 2: Built-in bilingual KeywordDictionary
        val matchedNameKey = KeywordDictionary.findCategoryNameKey(
            candidatePhrases = candidatePhrases,
            categoryType = targetCategoryType,
        )
        if (matchedNameKey != null) {
            val category = matchingCategories.firstOrNull { it.nameKey == matchedNameKey }
            if (category != null) return category.id
        }

        // Priority 3: Direct match against user's custom category names
        val unaccentedCandidates = candidatePhrases.map { TextNormalizer.normalizeUnaccented(it) }.toSet()
        return matchingCategories
            .firstOrNull { cat ->
                cat.isCustom && TextNormalizer.normalizeUnaccented(cat.nameKey) in unaccentedCandidates
            }
            ?.id
    }
}
