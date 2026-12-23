package com.app.expense.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class BillingCycleRange(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val startMillis: Long,
    val endMillis: Long,
    val periodKey: String,
    val anchorMonth: YearMonth,
) {
    val totalDays: Int
        get() = (ChronoUnit.DAYS.between(startDate, endDate) + 1).toInt().coerceAtLeast(1)
}

/**
 * Computes custom billing cycles based on the user's configured [cycleStartDay] (1..28).
 */
object BillingCycleCalculator {

    fun forDate(
        referenceDate: LocalDate = LocalDate.now(),
        cycleStartDay: Int = 1,
        periodOffset: Int = 0,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): BillingCycleRange {
        val clampedDay = cycleStartDay.coerceIn(1, 28)

        val currentCycleAnchor: YearMonth = if (clampedDay == 1) {
            YearMonth.from(referenceDate)
        } else if (referenceDate.dayOfMonth >= clampedDay) {
            YearMonth.from(referenceDate)
        } else {
            YearMonth.from(referenceDate).minusMonths(1)
        }

        val targetAnchor = currentCycleAnchor.plusMonths(periodOffset.toLong())
        val startDate = targetAnchor.atDay(clampedDay)
        val endDate = if (clampedDay == 1) {
            targetAnchor.atEndOfMonth()
        } else {
            targetAnchor.plusMonths(1).atDay(clampedDay).minusDays(1)
        }

        val startMillis = startDate.atStartOfDay(zoneId).toInstant().toEpochMilli()
        val endMillis = endDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
        val periodKey = "%04d-%02d".format(targetAnchor.year, targetAnchor.monthValue)

        return BillingCycleRange(
            startDate = startDate,
            endDate = endDate,
            startMillis = startMillis,
            endMillis = endMillis,
            periodKey = periodKey,
            anchorMonth = targetAnchor,
        )
    }

    fun toLocalDate(timestampMillis: Long, zoneId: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(timestampMillis).atZone(zoneId).toLocalDate()
}
