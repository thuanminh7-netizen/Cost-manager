package com.app.expense.data.remote

import com.app.expense.data.local.entity.CategoryEntity
import com.app.expense.data.local.entity.TransactionEntity
import com.app.expense.data.local.entity.WalletEntity
import com.app.expense.data.security.PinHasher
import com.app.expense.domain.model.BudgetBucket
import com.app.expense.domain.model.CategoryType
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.WalletType
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets

class BackupAndSecurityTest {

    @Test
    fun `CsvExportImportManager writes UTF-8 BOM and round-trips Vietnamese notes cleanly`() {
        val csvManager = CsvExportImportManager()
        val wallet = WalletEntity(1L, "Tiền mặt", WalletType.CASH, 0L, "VND", "payments", "#0F766E", true, 0, false, 1_000L)
        val cat = CategoryEntity(1L, "cat_food_dining", false, CategoryType.EXPENSE, BudgetBucket.NEED, "restaurant", "#EA580C", 1, false)
        val tx = TransactionEntity(
            id = 10L,
            type = TransactionType.EXPENSE,
            amount = 45_000L,
            walletId = 1L,
            categoryId = 1L,
            note = "Bún bò Huế, quán \"Cô Ba\"",
            timestamp = 1_766_400_000_000L,
            createdAt = 1_000L,
            updatedAt = 1_000L,
        )

        val csvBytes = csvManager.exportToCsvBytes(
            transactions = listOf(tx),
            walletsById = mapOf(1L to wallet),
            categoriesById = mapOf(1L to cat),
        )

        // Verify UTF-8 BOM prefix for Microsoft Excel Vietnamese compatibility
        assertArrayEquals(CsvExportImportManager.UTF8_BOM, csvBytes.copyOfRange(0, 3))

        val parsed = csvManager.parseCsvTransactions(
            rawBytes = csvBytes,
            wallets = listOf(wallet),
            categories = listOf(cat),
        )
        assertEquals(1, parsed.size)
        assertEquals(45_000L, parsed.first().amount)
        assertEquals(TransactionType.EXPENSE, parsed.first().type)
        assertEquals("Bún bò Huế, quán \"Cô Ba\"", parsed.first().note)
        assertEquals(1L, parsed.first().walletId)
        assertEquals(1L, parsed.first().categoryId)
    }

    @Test
    fun `PinHasher produces salted SHA-256 hashes and verifies constant-time equality`() {
        val salt1 = PinHasher.generateSalt()
        val salt2 = PinHasher.generateSalt()
        val hash1 = PinHasher.hashPin("1234", salt1)
        val hash2 = PinHasher.hashPin("1234", salt2)

        assertEquals(32, hash1.size)
        assertFalse(hash1.contentEquals(hash2))
        assertTrue(PinHasher.verifyPin("1234", salt1, hash1))
        assertFalse(PinHasher.verifyPin("4321", salt1, hash1))
    }

    @Test
    fun `BackupSerializer computes deterministic SHA-256 hex digest`() {
        val serializer = BackupSerializer()
        val digest = serializer.sha256Hex("hello cost manager")
        assertEquals(64, digest.length)
        assertEquals(digest, serializer.sha256Hex("hello cost manager"))
        assertTrue(
            String(CsvExportImportManager.UTF8_BOM, StandardCharsets.UTF_8) == "\uFEFF",
        )
    }
}
