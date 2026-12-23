package com.app.expense.domain.analytics

import com.app.expense.domain.model.BudgetBucket
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import javax.inject.Inject
import javax.inject.Singleton

data class LatteFactorAlert(
    val transactionCount: Int,
    val totalAmount: Long,
    val thresholdAmount: Long,
)

/**
 * Latte Factor Detector (SPEC.md Section 5.3).
 * Flags small discretionary (WANT bucket) purchases <= [smallExpenseThreshold]
 * when their count reaches >= 10 within the billing cycle.
 */
@Singleton
class LatteFactorDetector @Inject constructor() {

    fun detect(
        cycleTransactions: List<Transaction>,
        categoriesById: Map<Long, Category>,
        smallExpenseThreshold: Long,
        minCount: Int = 10,
    ): LatteFactorAlert? {
        if (smallExpenseThreshold <= 0L) return null

        var count = 0
        var total = 0L

        for (tx in cycleTransactions) {
            if (tx.type != TransactionType.EXPENSE) continue
            if (tx.amount > smallExpenseThreshold) continue
            val category = tx.categoryId?.let { categoriesById[it] } ?: continue
            if (category.bucket == BudgetBucket.WANT) {
                count++
                total += tx.amount
            }
        }

        return if (count >= minCount) {
            LatteFactorAlert(
                transactionCount = count,
                totalAmount = total,
                thresholdAmount = smallExpenseThreshold,
            )
        } else {
            null
        }
    }
}
