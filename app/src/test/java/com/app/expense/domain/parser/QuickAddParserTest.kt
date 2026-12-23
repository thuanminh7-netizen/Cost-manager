package com.app.expense.domain.parser

import com.app.expense.data.local.SeedData
import com.app.expense.data.local.entity.toDomain
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.KeywordLearning
import com.app.expense.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class QuickAddParserTest {

    private lateinit var parser: QuickAddParser
    private lateinit var seededCategories: List<Category>

    @Before
    fun setUp() {
        parser = QuickAddParser()
        seededCategories = SeedData.defaultCategories.mapIndexed { idx, entity ->
            entity.copy(id = (idx + 1).toLong()).toDomain()
        }
    }

    private fun categoryId(nameKey: String): Long =
        seededCategories.first { it.nameKey == nameKey }.id

    @Test
    fun `keyword dictionary contains at least 150 bilingual entries as required by SPEC`() {
        assertTrue(
            "Expected >= 150 keywords, found ${KeywordDictionary.totalKeywordCount()}",
            KeywordDictionary.totalKeywordCount() >= 150,
        )
    }

    @Test
    fun `parses simple thousand shorthand 35k with coffee category`() {
        val result = parser.parse("cafe 35k", "VND", seededCategories)
        assertEquals(35_000L, result.amount)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals(categoryId("cat_coffee_drinks"), result.suggestedCategoryId)
        assertEquals("cafe", result.cleanNote)
        assertFalse(result.suggestMultiply1000)
    }

    @Test
    fun `parses compound million shorthand 3tr5, 1tr25, 1tr050`() {
        val r1 = parser.parse("tiền nhà 3tr5", "VND", seededCategories)
        assertEquals(3_500_000L, r1.amount)
        assertEquals(TransactionType.EXPENSE, r1.type)
        assertEquals(categoryId("cat_housing"), r1.suggestedCategoryId)
        assertEquals("tiền nhà", r1.cleanNote)
        assertFalse(r1.suggestMultiply1000)

        val r2 = parser.parse("mua sam 1tr25", "VND", seededCategories)
        assertEquals(1_250_000L, r2.amount)
        assertEquals(categoryId("cat_shopping"), r2.suggestedCategoryId)

        val r3 = parser.parse("tien dien 1tr050", "VND", seededCategories)
        assertEquals(1_050_000L, r3.amount)
        assertEquals(categoryId("cat_bills"), r3.suggestedCategoryId)
    }

    @Test
    fun `parses compound thousand shorthand 25k5`() {
        val result = parser.parse("trà sữa 25k5", "VND", seededCategories)
        assertEquals(25_500L, result.amount)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals(categoryId("cat_coffee_drinks"), result.suggestedCategoryId)
        assertEquals("trà sữa", result.cleanNote)
        assertFalse(result.suggestMultiply1000)
    }

    @Test
    fun `parses simple arithmetic expressions 40+15 and 35k+15k and subtraction`() {
        val r1 = parser.parse("ăn sáng 40+15", "VND", seededCategories)
        assertEquals(55L, r1.amount)
        assertEquals(TransactionType.EXPENSE, r1.type)
        assertEquals(categoryId("cat_food_dining"), r1.suggestedCategoryId)
        assertEquals("ăn sáng", r1.cleanNote)
        assertTrue(r1.suggestMultiply1000)

        val r2 = parser.parse("ăn sáng 35k+15k", "VND", seededCategories)
        assertEquals(50_000L, r2.amount)
        assertEquals(categoryId("cat_food_dining"), r2.suggestedCategoryId)
        assertFalse(r2.suggestMultiply1000)

        val r3 = parser.parse("grab 100k - 25k", "VND", seededCategories)
        assertEquals(75_000L, r3.amount)
        assertEquals(categoryId("cat_transport"), r3.suggestedCategoryId)
        assertFalse(r3.suggestMultiply1000)
    }

    @Test
    fun `parses income with month number luong thang 12 15tr`() {
        val result = parser.parse("lương tháng 12 15tr", "VND", seededCategories)
        assertEquals(15_000_000L, result.amount)
        assertEquals(TransactionType.INCOME, result.type)
        assertEquals(categoryId("cat_salary"), result.suggestedCategoryId)
        assertEquals("lương tháng 12", result.cleanNote)
        assertFalse(result.suggestMultiply1000)
    }

    @Test
    fun `parses Vietnamese with and without accents accurately`() {
        val accented = parser.parse("bún bò 45k", "VND", seededCategories)
        assertEquals(45_000L, accented.amount)
        assertEquals(categoryId("cat_food_dining"), accented.suggestedCategoryId)

        val unaccented = parser.parse("bun bo 45k", "VND", seededCategories)
        assertEquals(45_000L, unaccented.amount)
        assertEquals(categoryId("cat_food_dining"), unaccented.suggestedCategoryId)

        val unaccentedGas = parser.parse("do xang 60k", "VND", seededCategories)
        assertEquals(60_000L, unaccentedGas.amount)
        assertEquals(categoryId("cat_transport"), unaccentedGas.suggestedCategoryId)

        val unaccentedSalary = parser.parse("luong 20tr", "VND", seededCategories)
        assertEquals(20_000_000L, unaccentedSalary.amount)
        assertEquals(TransactionType.INCOME, unaccentedSalary.type)
        assertEquals(categoryId("cat_salary"), unaccentedSalary.suggestedCategoryId)
    }

    @Test
    fun `distinguishes accented ban income from ban friend expense`() {
        val sell = parser.parse("bán tai nghe 500k", "VND", seededCategories)
        assertEquals(TransactionType.INCOME, sell.type)
        assertEquals(categoryId("cat_selling"), sell.suggestedCategoryId)

        val friend = parser.parse("ăn tối với bạn 200k", "VND", seededCategories)
        assertEquals(TransactionType.EXPENSE, friend.type)
        assertEquals(categoryId("cat_food_dining"), friend.suggestedCategoryId)
    }

    @Test
    fun `enables suggestMultiply1000 only for small VND numbers accompanied by note text`() {
        val withText = parser.parse("bún bò 45", "VND", seededCategories)
        assertEquals(45L, withText.amount)
        assertTrue(withText.suggestMultiply1000)

        val digitsOnly = parser.parse("45", "VND", seededCategories)
        assertEquals(45L, digitsOnly.amount)
        assertFalse(digitsOnly.suggestMultiply1000)

        val grouped = parser.parse("bún bò 45.000", "VND", seededCategories)
        assertEquals(45_000L, grouped.amount)
        assertFalse(grouped.suggestMultiply1000)

        val usd = parser.parse("coffee 5.50", "USD", seededCategories)
        assertEquals(550L, usd.amount)
        assertEquals(categoryId("cat_coffee_drinks"), usd.suggestedCategoryId)
        assertFalse(usd.suggestMultiply1000)
    }

    @Test
    fun `keyword_learning overrides built-in dictionary and prioritizes highest hit_count`() {
        val entertainmentId = categoryId("cat_entertainment")
        val diningOutId = categoryId("cat_dining_out")

        val learned = listOf(
            KeywordLearning(
                keyword = "highlands",
                categoryId = entertainmentId,
                hitCount = 2,
                lastUsedAt = 1_000L,
            ),
            KeywordLearning(
                keyword = "highlands",
                categoryId = diningOutId,
                hitCount = 5,
                lastUsedAt = 2_000L,
            ),
        )

        val result = parser.parse(
            input = "highlands 65k",
            currencyCode = "VND",
            categories = seededCategories,
            learnedKeywords = learned,
        )

        assertEquals(65_000L, result.amount)
        assertEquals(diningOutId, result.suggestedCategoryId)
    }

    @Test
    fun `handles English phrases and blank inputs cleanly`() {
        val bonus = parser.parse("year end bonus 2.5m", "VND", seededCategories)
        assertEquals(2_500_000L, bonus.amount)
        assertEquals(TransactionType.INCOME, bonus.type)
        assertEquals(categoryId("cat_bonus"), bonus.suggestedCategoryId)

        val empty = parser.parse("   ", "VND", seededCategories)
        assertNull(empty.amount)
        assertNull(empty.suggestedCategoryId)
        assertEquals("", empty.cleanNote)
    }
}
