package com.app.expense.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormatterTest {

    @Test
    fun `format VND zero decimal currency uses dot grouping and suffix symbol`() {
        assertEquals("0 ₫", MoneyFormatter.format(0L, "VND"))
        assertEquals("35.000 ₫", MoneyFormatter.format(35_000L, "VND"))
        assertEquals("3.500.000 ₫", MoneyFormatter.format(3_500_000L, "VND"))
        assertEquals("-120.500 ₫", MoneyFormatter.format(-120_500L, "VND"))
        assertEquals("+500.000 ₫", MoneyFormatter.format(500_000L, "VND", showPlusSign = true))
    }

    @Test
    fun `format USD minor units cents preserves exact two decimal precision`() {
        assertEquals("$0.00", MoneyFormatter.format(0L, "USD"))
        assertEquals("$0.05", MoneyFormatter.format(5L, "USD"))
        assertEquals("$1,250.99", MoneyFormatter.format(125_099L, "USD"))
        assertEquals("-$42.10", MoneyFormatter.format(-4_210L, "USD"))
    }

    @Test
    fun `parseToMinorUnits parses integer VND and decimal USD accurately`() {
        assertEquals(0L, MoneyFormatter.parseToMinorUnits("", "VND"))
        assertEquals(1_500_000L, MoneyFormatter.parseToMinorUnits("1500000", "VND"))
        assertEquals(1_500_000L, MoneyFormatter.parseToMinorUnits("1.500.000", "VND"))
        assertEquals(12_550L, MoneyFormatter.parseToMinorUnits("125.5", "USD"))
        assertEquals(12_505L, MoneyFormatter.parseToMinorUnits("125.05", "USD"))
        assertEquals(12_500L, MoneyFormatter.parseToMinorUnits("125", "USD"))
        assertEquals(1_250_99L, MoneyFormatter.parseToMinorUnits("1,250.99", "USD"))
    }

    @Test
    fun `suggestForLocale resolves expected default currencies`() {
        assertEquals("VND", CurrencyCatalog.suggestForLocale("VN", "vi").code)
        assertEquals("VND", CurrencyCatalog.suggestForLocale("US", "vi").code)
        assertEquals("USD", CurrencyCatalog.suggestForLocale("US", "en").code)
        assertEquals("JPY", CurrencyCatalog.suggestForLocale("JP", "ja").code)
        assertEquals("EUR", CurrencyCatalog.suggestForLocale("DE", "de").code)
    }
}
