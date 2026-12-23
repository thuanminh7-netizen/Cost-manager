package com.app.expense.data.local

import com.app.expense.domain.model.BudgetBucket
import com.app.expense.domain.model.CategoryType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeedDataTest {

    @Test
    fun `defaultCategories matches SPEC section 4_2 exact counts and buckets`() {
        val categories = SeedData.defaultCategories

        assertEquals(23, categories.size)
        assertEquals(23, categories.map { it.nameKey }.distinct().size)

        val need = categories.filter { it.type == CategoryType.EXPENSE && it.bucket == BudgetBucket.NEED }
        val want = categories.filter { it.type == CategoryType.EXPENSE && it.bucket == BudgetBucket.WANT }
        val saving = categories.filter { it.type == CategoryType.EXPENSE && it.bucket == BudgetBucket.SAVING }
        val income = categories.filter { it.type == CategoryType.INCOME && it.bucket == BudgetBucket.NONE }

        assertEquals(7, need.size)
        assertEquals(7, want.size)
        assertEquals(3, saving.size)
        assertEquals(6, income.size)
        assertTrue(categories.none { it.isCustom })
        assertTrue(categories.none { it.isArchived })
    }
}
