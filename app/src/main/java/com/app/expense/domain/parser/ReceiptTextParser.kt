package com.app.expense.domain.parser

import com.app.expense.domain.model.Category
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.KeywordLearning
import com.app.expense.domain.model.MoneyFormatter
import com.app.expense.domain.model.TransactionType
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

data class ParsedReceipt(
    val amount: Long?,
    val type: TransactionType,
    val merchantName: String,
    val note: String,
    val suggestedCategoryId: Long?,
    val detectedDateMillis: Long?,
    val rawText: String,
)

/**
 * Pure Kotlin on-device receipt & e-wallet/banking transfer screenshot parser.
 * Extracts the final payable total (skipping cash tendered, change, tax IDs, phone numbers,
 * invoice IDs, and dates), merchant/description note, date, and suggested category using
 * strictly Long precision (never Float/Double).
 */
@Singleton
class ReceiptTextParser @Inject constructor() {

    private val highPriorityTotalKeywords = listOf(
        "tong thanh toan",
        "tong cong",
        "tong tien",
        "can thanh toan",
        "phai tra",
        "thanh tien",
        "so tien thanh toan",
        "tong phai tra",
        "grand total",
        "total due",
        "amount due",
        "total amount",
        "net total",
        "balance due",
        "total payment",
    )

    private val mediumPriorityTotalKeywords = listOf(
        "tong",
        "so tien",
        "khach tra",
        "da thanh toan",
        "giao dich thanh cong",
        "chuyen tien thanh cong",
        "total",
        "amount",
        "paid",
    )

    private val excludedLineKeywords = listOf(
        "tien thua",
        "tien thoi",
        "tra lai",
        "tien khach dua",
        "khach dua",
        "tien mat nhan",
        "cash tendered",
        "change",
        "giam gia",
        "chiet khau",
        "khuyen mai",
        "discount",
        "saving",
        "tiet kiem",
        "thue",
        "vat",
        "tax",
        "ma so thue",
        "mst",
        "hotline",
        "dien thoai",
        "sdt",
        "tel",
        "phone",
        "fax",
        "so hoa don",
        "ma hoa don",
        "ma giao dich",
        "ma gd",
        "ma don",
        "so tai khoan",
        "stk",
        "invoice",
        "order no",
        "receipt no",
        "diem tich luy",
        "point",
        "so du",
        "balance",
    )

    private val transferNoteLabels = listOf(
        "noi dung chuyen tien",
        "noi dung giao dich",
        "noi dung",
        "loi nhan",
        "mo ta",
        "dien giai",
        "description",
        "remark",
        "message",
    )

    private val nonMerchantHeaderKeywords = listOf(
        "hoa don",
        "phieu tinh tien",
        "phieu thanh toan",
        "bien lai",
        "receipt",
        "invoice",
        "tax invoice",
        "cam on",
        "xin cam on",
        "thank you",
        "mst",
        "ma so thue",
        "hotline",
        "dien thoai",
        "tel",
        "www.",
        "http",
        "dia chi",
        "address",
        "ngay",
        "date",
        "thu ngan",
        "cashier",
        "giao dich thanh cong",
        "chuyen tien thanh cong",
        "thong bao",
        "bien lai dien tu",
    )

    // Matches grouped numbers ("125.000", "1,250,000", "125 000") or decimal currency ("$15.20", "15.20")
    private val currencyAmountRegex = Regex(
        """(?<![\p{L}\p{N}])(?:[₫$€£¥]\s*|-?\s*)(\d{1,3}(?:[.,\s]\d{3})+(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(?:₫|đ|vnd|vnđ|d|k|tr|triệu|trieu|usd|eur)?(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE,
    )

    private val dmyDateRegex = Regex("""\b(\d{1,2})[/.\-](\d{1,2})[/.\-](20\d{2})\b""")
    private val ymdDateRegex = Regex("""\b(20\d{2})[/.\-](\d{1,2})[/.\-](\d{1,2})\b""")
    private val phoneLikeRegex = Regex("""^(?:0|\+?84|1800|1900)\d{6,10}$""")
    private val multiSpaceRegex = Regex("""\s+""")

    fun parse(
        rawText: String,
        currencyCode: String = CurrencyCatalog.VND.code,
        categories: List<Category> = emptyList(),
        learnedKeywords: List<KeywordLearning> = emptyList(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): ParsedReceipt {
        val lines = rawText.lines()
            .map { it.replace(multiSpaceRegex, " ").trim() }
            .filter { it.isNotEmpty() }

        if (lines.isEmpty()) {
            return ParsedReceipt(
                amount = null,
                type = TransactionType.EXPENSE,
                merchantName = "",
                note = "",
                suggestedCategoryId = null,
                detectedDateMillis = null,
                rawText = rawText,
            )
        }

        val amount = extractTotalAmount(lines, currencyCode)
        val detectedDateMillis = extractDateMillis(lines, zoneId)
        val transferNote = extractTransferDescription(lines)
        val merchantName = extractMerchantName(lines)

        val note = when {
            transferNote.isNotBlank() && merchantName.isNotBlank() &&
                !transferNote.equals(merchantName, ignoreCase = true) -> transferNote
            transferNote.isNotBlank() -> transferNote
            merchantName.isNotBlank() -> merchantName
            else -> ""
        }

        val type = detectReceiptType(lines)
        val suggestedCategoryId = suggestCategory(
            merchantName = merchantName,
            note = note,
            allLines = lines,
            transactionType = type,
            categories = categories,
            learnedKeywords = learnedKeywords,
        )

        return ParsedReceipt(
            amount = amount,
            type = type,
            merchantName = merchantName,
            note = note,
            suggestedCategoryId = suggestedCategoryId,
            detectedDateMillis = detectedDateMillis,
            rawText = rawText,
        )
    }

    private fun extractTotalAmount(lines: List<String>, currencyCode: String): Long? {
        val currency = CurrencyCatalog.byCode(currencyCode)
        var bestHighScoreAmount: Long? = null
        var bestMediumScoreAmount: Long? = null
        val fallbackCandidates = mutableListOf<Long>()

        for (i in lines.indices) {
            val line = lines[i]
            val normalized = TextNormalizer.normalizeUnaccented(line)

            if (isExcludedMetadataLine(normalized)) continue

            val isHighTotal = highPriorityTotalKeywords.any { normalized.contains(it) }
            val isMediumTotal = !isHighTotal && mediumPriorityTotalKeywords.any { kw ->
                normalized.contains(kw) && !normalized.contains("subtotal")
            }

            if (isHighTotal) {
                val sameLineAmt = extractAmountsFromLine(line, currency.code, currency.fractionDigits).maxOrNull()
                val nextLineAmt = if (sameLineAmt == null && i + 1 < lines.size) {
                    val nextNorm = TextNormalizer.normalizeUnaccented(lines[i + 1])
                    if (!isExcludedMetadataLine(nextNorm)) {
                        extractAmountsFromLine(lines[i + 1], currency.code, currency.fractionDigits).maxOrNull()
                    } else null
                } else null
                val chosen = sameLineAmt ?: nextLineAmt
                if (chosen != null && (bestHighScoreAmount == null || chosen >= bestHighScoreAmount)) {
                    bestHighScoreAmount = chosen
                }
                continue
            }

            if (isMediumTotal) {
                val sameLineAmt = extractAmountsFromLine(line, currency.code, currency.fractionDigits).maxOrNull()
                val nextLineAmt = if (sameLineAmt == null && i + 1 < lines.size) {
                    val nextNorm = TextNormalizer.normalizeUnaccented(lines[i + 1])
                    if (!isExcludedMetadataLine(nextNorm)) {
                        extractAmountsFromLine(lines[i + 1], currency.code, currency.fractionDigits).maxOrNull()
                    } else null
                } else null
                val chosen = sameLineAmt ?: nextLineAmt
                if (chosen != null && (bestMediumScoreAmount == null || chosen >= bestMediumScoreAmount)) {
                    bestMediumScoreAmount = chosen
                }
                continue
            }

            // Collect well-formatted monetary numbers as fallback (e.g. "-45.000 VND" or "125,000đ")
            val lineAmounts = extractAmountsFromLine(line, currency.code, currency.fractionDigits, strictFormatted = true)
            fallbackCandidates.addAll(lineAmounts)
        }

        return bestHighScoreAmount
            ?: bestMediumScoreAmount
            ?: fallbackCandidates.maxOrNull()
    }

    private fun isExcludedMetadataLine(normalized: String): Boolean {
        if (highPriorityTotalKeywords.any { normalized.contains(it) }) return false
        return excludedLineKeywords.any { normalized.contains(it) }
    }

    private fun extractAmountsFromLine(
        line: String,
        currencyCode: String,
        fractionDigits: Int,
        strictFormatted: Boolean = false,
    ): List<Long> {
        // Strip dates and clock times first so "23/12/2026" or "14:30" never get parsed as money
        val cleanedLine = line
            .replace(dmyDateRegex, " ")
            .replace(ymdDateRegex, " ")
            .replace(Regex("""\b\d{1,2}:\d{2}(?::\d{2})?\b"""), " ")

        val results = mutableListOf<Long>()
        val isVnd = currencyCode.equals(CurrencyCatalog.VND.code, ignoreCase = true)

        for (match in currencyAmountRegex.findAll(cleanedLine)) {
            val fullToken = match.value.trim()
            val numStr = match.groupValues[1].trim()
            val digitsOnly = numStr.filter { it.isDigit() }
            if (digitsOnly.isEmpty() || digitsOnly.length > 12) continue

            // Ignore phone numbers (e.g. 0901234567, 19001234)
            if (phoneLikeRegex.matches(digitsOnly) && !fullToken.contains("đ", true) && !fullToken.contains("vnd", true)) {
                continue
            }

            // Ignore standalone calendar years like 2024..2030 without currency/separator
            if (digitsOnly.length == 4 && digitsOnly.startsWith("20") && numStr == digitsOnly &&
                !hasCurrencyMarker(fullToken)
            ) {
                continue
            }

            val hasGroupingOrDecimal = numStr.contains('.') || numStr.contains(',') || numStr.contains(' ')
            val hasMarker = hasCurrencyMarker(fullToken)
            if (strictFormatted && !hasGroupingOrDecimal && !hasMarker) {
                continue
            }

            val minorAmount = parseReceiptNumber(fullToken, numStr, currencyCode, fractionDigits)
            if (minorAmount == null || minorAmount <= 0L) continue

            // Filter tiny quantity numbers on VND receipts (e.g. "2" cups, "1" item, "10"%)
            if (isVnd && minorAmount < 1_000L && !hasMarker) continue

            results.add(minorAmount)
        }
        return results
    }

    private fun hasCurrencyMarker(token: String): Boolean {
        val lower = token.lowercase()
        return lower.contains("₫") ||
            lower.contains("đ") ||
            lower.contains("vnd") ||
            lower.contains("vnđ") ||
            lower.contains("$") ||
            lower.contains("€") ||
            lower.contains("£") ||
            lower.contains("¥") ||
            lower.endsWith("k") ||
            lower.contains("tr")
    }

    private fun parseReceiptNumber(
        fullToken: String,
        numPart: String,
        currencyCode: String,
        fractionDigits: Int,
    ): Long? {
        val lower = fullToken.lowercase()
        val factor = CurrencyCatalog.byCode(currencyCode).minorUnitFactor

        if (lower.endsWith("k")) {
            val clean = numPart.replace(" ", "").replace(',', '.')
            val parts = clean.split('.')
            val whole = parts[0].toLongOrNull() ?: return null
            val frac = parts.getOrNull(1)?.take(3)?.padEnd(3, '0')?.toLongOrNull() ?: 0L
            return (whole * 1_000L + frac) * factor
        }

        if (fractionDigits == 0) {
            // For VND/JPY/KRW: handle "125.000", "125,000", "125 000", and strip ".00" decimal cents if printed
            val trimmed = numPart.trim()
            val withoutTrailingDecimals = if (
                Regex("""^\d{1,3}(?:[.,\s]\d{3})+[.,]\d{2}$""").matches(trimmed) ||
                Regex("""^\d+[.,]00$""").matches(trimmed)
            ) {
                trimmed.dropLast(3)
            } else {
                trimmed
            }
            val digits = withoutTrailingDecimals.filter { it.isDigit() }
            return digits.toLongOrNull()
        }

        return MoneyFormatter.parseToMinorUnits(numPart.replace(" ", ""), currencyCode)
    }

    private fun extractDateMillis(lines: List<String>, zoneId: ZoneId): Long? {
        val today = LocalDate.now(zoneId)
        for (line in lines) {
            dmyDateRegex.find(line)?.let { m ->
                val day = m.groupValues[1].toIntOrNull()
                val month = m.groupValues[2].toIntOrNull()
                val year = m.groupValues[3].toIntOrNull()
                if (day != null && month != null && year != null) {
                    val date = runCatching { LocalDate.of(year, month, day) }.getOrNull()
                    if (date != null && !date.isAfter(today.plusDays(1)) && year >= 2020) {
                        return date.atTime(LocalTime.now(zoneId))
                            .atZone(zoneId)
                            .toInstant()
                            .toEpochMilli()
                    }
                }
            }
            ymdDateRegex.find(line)?.let { m ->
                val year = m.groupValues[1].toIntOrNull()
                val month = m.groupValues[2].toIntOrNull()
                val day = m.groupValues[3].toIntOrNull()
                if (day != null && month != null && year != null) {
                    val date = runCatching { LocalDate.of(year, month, day) }.getOrNull()
                    if (date != null && !date.isAfter(today.plusDays(1)) && year >= 2020) {
                        return date.atTime(LocalTime.now(zoneId))
                            .atZone(zoneId)
                            .toInstant()
                            .toEpochMilli()
                    }
                }
            }
        }
        return null
    }

    private fun extractTransferDescription(lines: List<String>): String {
        for (i in lines.indices) {
            val line = lines[i]
            val norm = TextNormalizer.normalizeUnaccented(line)
            val matchedLabel = transferNoteLabels.firstOrNull { norm.startsWith(it) || norm.contains("$it:") }
            if (matchedLabel != null) {
                val afterColon = line.substringAfter(':', "").trim()
                if (afterColon.length >= 2) return afterColon.take(80)
                if (i + 1 < lines.size) {
                    val nextLine = lines[i + 1].trim()
                    if (nextLine.any { it.isLetter() } && nextLine.length >= 2) {
                        return nextLine.take(80)
                    }
                }
            }
        }
        return ""
    }

    private fun extractMerchantName(lines: List<String>): String {
        for (line in lines.take(6)) {
            val norm = TextNormalizer.normalizeUnaccented(line)
            if (line.length < 3 || line.length > 60) continue
            if (!line.any { it.isLetter() }) continue
            val digitRatio = line.count { it.isDigit() }.toFloat() / line.length.toFloat()
            if (digitRatio > 0.45f) continue
            if (nonMerchantHeaderKeywords.any { norm.contains(it) }) continue
            if (excludedLineKeywords.any { norm.startsWith(it) }) continue
            return line.take(50)
        }
        return ""
    }

    private fun detectReceiptType(lines: List<String>): TransactionType {
        val joined = lines.take(10).joinToString(" ")
        val norm = TextNormalizer.normalizeUnaccented(joined)
        val isIncomingTransfer = norm.contains("nhan tien thanh cong") ||
            norm.contains("tien vao") ||
            norm.contains("hoan tien thanh cong") ||
            norm.contains("refunded")
        return if (isIncomingTransfer) TransactionType.INCOME else TransactionType.EXPENSE
    }

    private fun suggestCategory(
        merchantName: String,
        note: String,
        allLines: List<String>,
        transactionType: TransactionType,
        categories: List<Category>,
        learnedKeywords: List<KeywordLearning>,
    ): Long? {
        if (categories.isEmpty()) return null
        val targetType = when (transactionType) {
            TransactionType.INCOME -> CategoryType.INCOME
            TransactionType.EXPENSE -> CategoryType.EXPENSE
            TransactionType.TRANSFER -> return null
        }
        val activeCats = categories.filter { !it.isArchived && it.type == targetType }
        if (activeCats.isEmpty()) return null
        val validIds = activeCats.map { it.id }.toSet()

        // Search priority: merchant + note first, then first 15 lines of receipt body
        val primaryText = "$merchantName $note".trim()
        val secondaryText = allLines.take(15).joinToString(" ")

        for (searchText in listOf(primaryText, secondaryText)) {
            if (searchText.isBlank()) continue
            val candidates = TextNormalizer.extractCandidatePhrases(searchText)
            if (candidates.isEmpty()) continue

            // Priority 1: User's learned keywords
            if (learnedKeywords.isNotEmpty()) {
                val candidateSet = candidates.toSet()
                val learned = learnedKeywords
                    .asSequence()
                    .filter { it.categoryId in validIds }
                    .filter { entry ->
                        TextNormalizer.normalizeAccented(entry.keyword) in candidateSet ||
                            TextNormalizer.normalizeUnaccented(entry.keyword) in candidateSet
                    }
                    .sortedWith(
                        compareByDescending<KeywordLearning> { it.hitCount }
                            .thenByDescending { it.lastUsedAt },
                    )
                    .firstOrNull()
                if (learned != null) return learned.categoryId
            }

            // Priority 2: Built-in KeywordDictionary
            val key = KeywordDictionary.findCategoryNameKey(candidates, targetType)
            if (key != null) {
                activeCats.firstOrNull { it.nameKey == key }?.let { return it.id }
            }
        }
        return null
    }
}
