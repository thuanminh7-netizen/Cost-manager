package com.app.expense.domain.parser

import com.app.expense.domain.model.BillingCycleCalculator
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class CalculatorAndCycleTest {

    @Test
    fun `calculator handles VND 000 shortcut and chained arithmetic in Long precision`() {
        var state = CalculatorEngine.clear()
        state = CalculatorEngine.appendDigit(state, "3", "VND")
        state = CalculatorEngine.appendDigit(state, "5", "VND")
        state = CalculatorEngine.appendDigit(state, "000", "VND")
        assertEquals(35_000L, CalculatorEngine.previewAmount(state, "VND"))

        state = CalculatorEngine.applyOperator(state, CalcOperator.ADD, "VND")
        state = CalculatorEngine.appendDigit(state, "1", "VND")
        state = CalculatorEngine.appendDigit(state, "5", "VND")
        state = CalculatorEngine.appendDigit(state, "000", "VND")
        assertEquals(50_000L, CalculatorEngine.previewAmount(state, "VND"))

        state = CalculatorEngine.applyOperator(state, CalcOperator.MULTIPLY, "VND")
        state = CalculatorEngine.appendDigit(state, "2", "VND")
        state = CalculatorEngine.evaluate(state, "VND")
        assertEquals(100_000L, CalculatorEngine.previewAmount(state, "VND"))

        state = CalculatorEngine.applyOperator(state, CalcOperator.DIVIDE, "VND")
        state = CalculatorEngine.appendDigit(state, "4", "VND")
        state = CalculatorEngine.evaluate(state, "VND")
        assertEquals(25_000L, CalculatorEngine.previewAmount(state, "VND"))
    }

    @Test
    fun `calculator handles USD decimal minor units without floating point drift`() {
        var state = CalculatorEngine.clear()
        state = CalculatorEngine.appendDigit(state, "1", "USD")
        state = CalculatorEngine.appendDigit(state, "2", "USD")
        state = CalculatorEngine.appendDigit(state, ".", "USD")
        state = CalculatorEngine.appendDigit(state, "5", "USD")
        state = CalculatorEngine.appendDigit(state, "0", "USD")
        assertEquals(1_250L, CalculatorEngine.previewAmount(state, "USD"))

        state = CalculatorEngine.applyOperator(state, CalcOperator.MULTIPLY, "USD")
        state = CalculatorEngine.appendDigit(state, "3", "USD")
        state = CalculatorEngine.evaluate(state, "USD")
        assertEquals(3_750L, CalculatorEngine.previewAmount(state, "USD"))
    }

    @Test
    fun `billing cycle calculator computes standard and custom payday ranges`() {
        val standard = BillingCycleCalculator.forDate(
            referenceDate = LocalDate.of(2026, 12, 23),
            cycleStartDay = 1,
            periodOffset = 0,
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(LocalDate.of(2026, 12, 1), standard.startDate)
        assertEquals(LocalDate.of(2026, 12, 31), standard.endDate)
        assertEquals("2026-12", standard.periodKey)

        // Today is Dec 3, payday is 5th -> active cycle is Nov 5 .. Dec 4
        val beforePayday = BillingCycleCalculator.forDate(
            referenceDate = LocalDate.of(2026, 12, 3),
            cycleStartDay = 5,
            periodOffset = 0,
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(LocalDate.of(2026, 11, 5), beforePayday.startDate)
        assertEquals(LocalDate.of(2026, 12, 4), beforePayday.endDate)
        assertEquals("2026-11", beforePayday.periodKey)

        // Next cycle offset +1 -> Dec 5 .. Jan 4
        val nextCycle = BillingCycleCalculator.forDate(
            referenceDate = LocalDate.of(2026, 12, 3),
            cycleStartDay = 5,
            periodOffset = 1,
            zoneId = ZoneOffset.UTC,
        )
        assertEquals(LocalDate.of(2026, 12, 5), nextCycle.startDate)
        assertEquals(LocalDate.of(2027, 1, 4), nextCycle.endDate)
        assertEquals("2026-12", nextCycle.periodKey)
    }
}
