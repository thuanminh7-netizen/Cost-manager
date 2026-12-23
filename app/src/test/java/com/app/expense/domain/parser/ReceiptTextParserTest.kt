package com.app.expense.domain.parser

import com.app.expense.data.local.SeedData
import com.app.expense.data.local.entity.toDomain
import com.app.expense.domain.model.Category
import com.app.expense.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

class ReceiptTextParserTest {

    private lateinit var parser: ReceiptTextParser
    private lateinit var categories: List<Category>

    @Before
    fun setUp() {
        parser = ReceiptTextParser()
        categories = SeedData.defaultCategories.mapIndexed { idx, entity ->
            entity.copy(id = (idx + 1).toLong()).toDomain()
        }
    }

    private fun categoryId(key: String): Long =
        categories.first { it.nameKey == key }.id

    @Test
    fun `parses Highlands Coffee receipt ignoring cash tendered and change`() {
        val rawReceipt = """
            HIGHLANDS COFFEE
            123 Le Loi, Q1, TP.HCM
            Hotline: 19001755
            Ngay: 22/12/2026 09:15
            Phin Sua Da (L)      45.000
            Tra Sen Vang (M)     45.000
            Giam gia             10.000
            TONG CONG            80.000 đ
            Tien khach dua      100.000 đ
            Tien thua            20.000 đ
            Xin cam on quy khach!
        """.trimIndent()

        val result = parser.parse(rawReceipt, "VND", categories, zoneId = ZoneOffset.UTC)
        assertEquals(80_000L, result.amount)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("HIGHLANDS COFFEE", result.merchantName)
        assertEquals(categoryId("cat_coffee_drinks"), result.suggestedCategoryId)
        assertNotNull(result.detectedDateMillis)
        val parsedDate = Instant.ofEpochMilli(result.detectedDateMillis!!).atZone(ZoneOffset.UTC).toLocalDate()
        assertEquals(LocalDate.of(2026, 12, 22), parsedDate)
    }

    @Test
    fun `parses Bach Hoa Xanh supermarket receipt with next-line total and MST`() {
        val rawReceipt = """
            HOA DON BAN LE
            BACH HOA XANH
            MST: 0310471746
            DT: 02838125960
            Rau cai xanh          18.000
            Thit heo 500g        127.500
            Sua tuoi Vinamilk    100.000
            TONG THANH TOAN
            245.500 VND
            21/12/2026 17:45
        """.trimIndent()

        val result = parser.parse(rawReceipt, "VND", categories, zoneId = ZoneOffset.UTC)
        assertEquals(245_500L, result.amount)
        assertEquals("BACH HOA XANH", result.merchantName)
        assertEquals(categoryId("cat_groceries"), result.suggestedCategoryId)
    }

    @Test
    fun `parses Vietnamese banking transfer screenshot with description`() {
        val rawScreenshot = """
            Giao dich thanh cong
            -1.250.000 VND
            So tai khoan: 0123456789
            Ma giao dich: FT2635612345
            Noi dung: Thanh toan tien dien thang 12
            Ngay: 20/12/2026
        """.trimIndent()

        val result = parser.parse(rawScreenshot, "VND", categories, zoneId = ZoneOffset.UTC)
        assertEquals(1_250_000L, result.amount)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("Thanh toan tien dien thang 12", result.note)
        assertEquals(categoryId("cat_bills"), result.suggestedCategoryId)
    }

    @Test
    fun `parses English USD receipt picking Grand Total over subtotal and tax`() {
        val rawReceipt = """
            STARBUCKS RESERVE
            Date: 2026-12-22
            Iced Latte       $6.50
            Croissant        $7.50
            Subtotal        $14.00
            Tax              $1.20
            Grand Total     $15.20
            Thank you!
        """.trimIndent()

        val result = parser.parse(rawReceipt, "USD", categories, zoneId = ZoneOffset.UTC)
        assertEquals(1_520L, result.amount)
        assertEquals("STARBUCKS RESERVE", result.merchantName)
        assertEquals(categoryId("cat_coffee_drinks"), result.suggestedCategoryId)
    }

    @Test
    fun `handles empty or unreadable receipt gracefully`() {
        val result = parser.parse("   \n  ", "VND", categories)
        assertNull(result.amount)
        assertEquals("", result.note)
        assertNull(result.suggestedCategoryId)
    }
}
