package com.app.expense.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Pure Kotlin helper calculating the next execution timestamp for recurring rules.
 */
object RecurringScheduleCalculator {

    fun computeInitialNextRunAt(
        frequency: RecurrenceFrequency,
        dayOfPeriod: Int,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val targetDate = when (frequency) {
            RecurrenceFrequency.DAILY -> today
            RecurrenceFrequency.WEEKLY -> {
                val targetDow = dayOfPeriod.coerceIn(1, 7)
                val diff = (targetDow - today.dayOfWeek.value + 7) % 7
                today.plusDays(diff.toLong())
            }
            RecurrenceFrequency.MONTHLY -> {
                val ym = YearMonth.from(today)
                val clampedDay = dayOfPeriod.coerceIn(1, ym.lengthOfMonth())
                val candidate = ym.atDay(clampedDay)
                if (candidate.isBefore(today)) {
                    val nextYm = ym.plusMonths(1)
                    nextYm.atDay(dayOfPeriod.coerceIn(1, nextYm.lengthOfMonth()))
                } else {
                    candidate
                }
            }
            RecurrenceFrequency.YEARLY -> {
                val clampedDay = dayOfPeriod.coerceIn(1, today.lengthOfMonth())
                val candidate = today.withDayOfMonth(clampedDay)
                if (candidate.isBefore(today)) candidate.plusYears(1) else candidate
            }
        }
        return targetDate.atTime(9, 0).atZone(zoneId).toInstant().toEpochMilli()
    }

    fun computeNextRunAfter(
        currentRunAtMillis: Long,
        frequency: RecurrenceFrequency,
        dayOfPeriod: Int,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val currentDate = Instant.ofEpochMilli(currentRunAtMillis)
            .atZone(zoneId)
            .toLocalDate()

        val nextDate = when (frequency) {
            RecurrenceFrequency.DAILY -> currentDate.plusDays(1)
            RecurrenceFrequency.WEEKLY -> currentDate.plusWeeks(1)
            RecurrenceFrequency.MONTHLY -> {
                val nextYm = YearMonth.from(currentDate).plusMonths(1)
                nextYm.atDay(dayOfPeriod.coerceIn(1, nextYm.lengthOfMonth()))
            }
            RecurrenceFrequency.YEARLY -> {
                val nextYearDate = currentDate.plusYears(1)
                val nextYm = YearMonth.from(nextYearDate)
                nextYm.atDay(dayOfPeriod.coerceIn(1, nextYm.lengthOfMonth()))
            }
        }
        return nextDate.atTime(9, 0).atZone(zoneId).toInstant().toEpochMilli()
    }
}
