package com.app.expense.domain.model

import kotlin.math.abs

data class CurrencyOption(
    val code: String,
    val symbol: String,
    val fractionDigits: Int,
    val symbolAfterAmount: Boolean,
    val thousandSeparator: Char,
    val decimalSeparator: Char,
    val defaultSmallExpenseThreshold: Long,
) {
    val minorUnitFactor: Long
        get() {
            var factor = 1L
            repeat(fractionDigits) { factor *= 10L }
            return factor
        }
}

object CurrencyCatalog {
    val VND = CurrencyOption(
        code = "VND",
        symbol = "₫",
        fractionDigits = 0,
        symbolAfterAmount = true,
        thousandSeparator = '.',
        decimalSeparator = ',',
        defaultSmallExpenseThreshold = 100_000L,
    )
    val USD = CurrencyOption(
        code = "USD",
        symbol = "$",
        fractionDigits = 2,
        symbolAfterAmount = false,
        thousandSeparator = ',',
        decimalSeparator = '.',
        defaultSmallExpenseThreshold = 500L, // $5.00 in cents
    )
    val EUR = CurrencyOption(
        code = "EUR",
        symbol = "€",
        fractionDigits = 2,
        symbolAfterAmount = false,
        thousandSeparator = '.',
        decimalSeparator = ',',
        defaultSmallExpenseThreshold = 500L,
    )
    val JPY = CurrencyOption(
        code = "JPY",
        symbol = "¥",
        fractionDigits = 0,
        symbolAfterAmount = false,
        thousandSeparator = ',',
        decimalSeparator = '.',
        defaultSmallExpenseThreshold = 700L,
    )
    val GBP = CurrencyOption(
        code = "GBP",
        symbol = "£",
        fractionDigits = 2,
        symbolAfterAmount = false,
        thousandSeparator = ',',
        decimalSeparator = '.',
        defaultSmallExpenseThreshold = 400L,
    )
    val SGD = CurrencyOption(
        code = "SGD",
        symbol = "S$",
        fractionDigits = 2,
        symbolAfterAmount = false,
        thousandSeparator = ',',
        decimalSeparator = '.',
        defaultSmallExpenseThreshold = 700L,
    )
    val KRW = CurrencyOption(
        code = "KRW",
        symbol = "₩",
        fractionDigits = 0,
        symbolAfterAmount = false,
        thousandSeparator = ',',
        decimalSeparator = '.',
        defaultSmallExpenseThreshold = 6_000L,
    )
    val AUD = CurrencyOption(
        code = "AUD",
        symbol = "A$",
        fractionDigits = 2,
        symbolAfterAmount = false,
        thousandSeparator = ',',
        decimalSeparator = '.',
        defaultSmallExpenseThreshold = 700L,
    )

    val supported: List<CurrencyOption> = listOf(VND, USD, EUR, JPY, GBP, SGD, KRW, AUD)

    fun byCode(code: String): CurrencyOption =
        supported.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: VND

    fun suggestForLocale(countryCode: String, languageCode: String): CurrencyOption {
        val country = countryCode.uppercase()
        val lang = languageCode.lowercase()
        return when {
            country == "VN" || lang == "vi" -> VND
            country == "JP" || lang == "ja" -> JPY
            country == "GB" -> GBP
            country == "SG" -> SGD
            country == "KR" || lang == "ko" -> KRW
            country == "AU" -> AUD
            country in EUROZONE_COUNTRIES -> EUR
            else -> USD
        }
    }

    private val EUROZONE_COUNTRIES = setOf(
        "AT", "BE", "HR", "CY", "EE", "FI", "FR", "DE", "GR", "IE",
        "IT", "LV", "LT", "LU", "MT", "NL", "PT", "SK", "SI", "ES",
    )
}

/**
 * Pure Long-precision money formatter & parser.
 * Never uses Float or Double to guarantee exact minor-unit precision (SPEC.md Constraint 1).
 */
object MoneyFormatter {
    fun format(
        amountMinorUnits: Long,
        currencyCode: String,
        showPlusSign: Boolean = false,
    ): String {
        val currency = CurrencyCatalog.byCode(currencyCode)
        val isNegative = amountMinorUnits < 0L
        val absAmount = if (amountMinorUnits == Long.MIN_VALUE) Long.MAX_VALUE else abs(amountMinorUnits)
        val factor = currency.minorUnitFactor
        val wholePart = absAmount / factor
        val fracPart = absAmount % factor

        val wholeFormatted = formatWithGrouping(wholePart, currency.thousandSeparator)
        val numberStr = if (currency.fractionDigits > 0) {
            val fracStr = fracPart.toString().padStart(currency.fractionDigits, '0')
            "$wholeFormatted${currency.decimalSeparator}$fracStr"
        } else {
            wholeFormatted
        }

        val signPrefix = when {
            isNegative -> "-"
            showPlusSign && amountMinorUnits > 0L -> "+"
            else -> ""
        }

        return if (currency.symbolAfterAmount) {
            "$signPrefix$numberStr ${currency.symbol}"
        } else {
            "$signPrefix${currency.symbol}$numberStr"
        }
    }

    /**
     * Parses a user-entered balance string into Long minor units without floating-point math.
     */
    fun parseToMinorUnits(rawInput: String, currencyCode: String): Long {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return 0L
        val currency = CurrencyCatalog.byCode(currencyCode)

        if (currency.fractionDigits == 0) {
            val digitsOnly = trimmed.filter { it.isDigit() }
            if (digitsOnly.isEmpty()) return 0L
            return digitsOnly.take(15).toLongOrNull() ?: 0L
        }

        // Support either '.' or ',' as decimal separator when fractionDigits > 0
        val cleaned = trimmed.filter { it.isDigit() || it == '.' || it == ',' }
        if (cleaned.isEmpty()) return 0L

        val lastSepIdx = maxOf(cleaned.lastIndexOf('.'), cleaned.lastIndexOf(','))
        val hasDecimalPart = lastSepIdx >= 0 && (cleaned.length - lastSepIdx - 1) in 1..currency.fractionDigits

        val wholeDigits: String
        val fracDigits: String
        if (hasDecimalPart) {
            wholeDigits = cleaned.substring(0, lastSepIdx).filter { it.isDigit() }
            fracDigits = cleaned.substring(lastSepIdx + 1).filter { it.isDigit() }
                .take(currency.fractionDigits)
                .padEnd(currency.fractionDigits, '0')
        } else {
            wholeDigits = cleaned.filter { it.isDigit() }
            fracDigits = "0".repeat(currency.fractionDigits)
        }

        val wholeVal = wholeDigits.take(12).toLongOrNull() ?: 0L
        val fracVal = fracDigits.toLongOrNull() ?: 0L
        return wholeVal * currency.minorUnitFactor + fracVal
    }

    private fun formatWithGrouping(value: Long, separator: Char): String {
        val raw = value.toString()
        if (raw.length <= 3) return raw
        val sb = StringBuilder(raw.length + raw.length / 3)
        val firstGroupLen = raw.length % 3
        for (i in raw.indices) {
            if (i > 0 && (i - firstGroupLen) % 3 == 0) {
                sb.append(separator)
            }
            sb.append(raw[i])
        }
        return sb.toString()
    }
}
