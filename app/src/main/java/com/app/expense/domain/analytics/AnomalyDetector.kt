package com.app.expense.domain.analytics

import com.app.expense.domain.model.BillingCycleRange
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

data class CategoryAnomaly(
    val categoryId: Long,
    val currentMtd: Long,
    val avgBaselineMtd: Long,
    val percentIncrease: Int,
    val absoluteIncrease: Long,
)

/**
 * Rolling Baseline Anomaly Detector (SPEC.md Section 5.3).
 * Compares each category's cycle month-to-date spend against the average over the same
 * elapsed day count `d` across up to 3 previous cycles. Alerts only when spend spikes >25%
 * AND absolute increase exceeds [minAbsoluteIncrease].
 */
@Singleton
class AnomalyDetector @Inject constructor() {

    fun detect(
        currentCycle: BillingCycleRange,
        currentCycleTransactions: List<Transaction>,
        previousCyclesWithTransactions: List<Pair<BillingCycleRange, List<Transaction>>>,
        minAbsoluteIncrease: Long,
        today: LocalDate = LocalDate.now(),
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<CategoryAnomaly> {
        val validPriorCycles = previousCyclesWithTransactions
            .take(3)
            .filter { (_, txs) -> txs.any { it.type == TransactionType.EXPENSE } }
        if (validPriorCycles.isEmpty()) return emptyList()

        val elapsedDays = when {
            today.isBefore(currentCycle.startDate) -> 1
            today.isAfter(currentCycle.endDate) -> currentCycle.totalDays
            else -> (ChronoUnit.DAYS.between(currentCycle.startDate, today) + 1L)
                .toInt()
                .coerceIn(1, currentCycle.totalDays)
        }

        val currentCutoffMillis = cutoffMillisForElapsedDays(currentCycle, elapsedDays, zoneId)
        val currentMtdByCategory = sumExpensesByCategoryUpTo(currentCycleTransactions, currentCutoffMillis)
        if (currentMtdByCategory.isEmpty()) return emptyList()

        val priorMtdMaps = validPriorCycles.map { (priorCycle, txs) ->
            val priorCutoff = cutoffMillisForElapsedDays(priorCycle, elapsedDays, zoneId)
            sumExpensesByCategoryUpTo(txs, priorCutoff)
        }

        val priorCycleCount = priorMtdMaps.size.toLong()
        val anomalies = mutableListOf<CategoryAnomaly>()

        for ((categoryId, currentMtd) in currentMtdByCategory) {
            val totalPrior = priorMtdMaps.fold(0L) { acc, map -> acc + (map[categoryId] ?: 0L) }
            val avgBaselineMtd = totalPrior / priorCycleCount
            if (avgBaselineMtd <= 0L) continue

            val absoluteIncrease = currentMtd - avgBaselineMtd
            if (absoluteIncrease <= minAbsoluteIncrease) continue

            val ratioIncrease = absoluteIncrease.toDouble() / avgBaselineMtd.toDouble()
            if (ratioIncrease > 0.25) {
                anomalies.add(
                    CategoryAnomaly(
                        categoryId = categoryId,
                        currentMtd = currentMtd,
                        avgBaselineMtd = avgBaselineMtd,
                        percentIncrease = (ratioIncrease * 100.0).roundToInt(),
                        absoluteIncrease = absoluteIncrease,
                    ),
                )
            }
        }

        return anomalies.sortedByDescending { it.percentIncrease }
    }

    private fun cutoffMillisForElapsedDays(
        cycle: BillingCycleRange,
        elapsedDays: Int,
        zoneId: ZoneId,
    ): Long {
        val clampedDays = elapsedDays.coerceIn(1, cycle.totalDays)
        val cutoffDate = cycle.startDate.plusDays((clampedDays - 1).toLong())
        return cutoffDate.plusDays(1).atStartOfDay(zoneId).toInstant().toEpochMilli() - 1L
    }

    private fun sumExpensesByCategoryUpTo(
        transactions: List<Transaction>,
        cutoffMillis: Long,
    ): Map<Long, Long> {
        val totals = mutableMapOf<Long, Long>()
        for (tx in transactions) {
            if (tx.type == TransactionType.EXPENSE && tx.categoryId != null && tx.timestamp <= cutoffMillis) {
                totals[tx.categoryId] = (totals[tx.categoryId] ?: 0L) + tx.amount
            }
        }
        return totals
    }
}
