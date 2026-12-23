package com.app.expense.domain.usecase

import com.app.expense.domain.model.KeywordLearning
import com.app.expense.domain.model.PeriodSummary
import com.app.expense.domain.model.ThemeMode
import com.app.expense.domain.model.Transaction
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.UserPreferences
import com.app.expense.domain.repository.KeywordLearningRepository
import com.app.expense.domain.repository.TransactionRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SaveTransactionUseCaseTest {

    @Test
    fun `records learned keywords when user overrides suggested category`() = runTest {
        val fakeTxRepo = FakeTransactionRepository()
        val fakeLearningRepo = FakeKeywordLearningRepository()
        val fakePrefsRepo = FakeUserPreferencesRepository()

        val useCase = SaveTransactionUseCase(
            transactionRepository = fakeTxRepo,
            keywordLearningRepository = fakeLearningRepo,
            userPreferencesRepository = fakePrefsRepo,
        )

        val savedId = useCase(
            transaction = Transaction(
                type = TransactionType.EXPENSE,
                amount = 65_000L,
                walletId = 1L,
                categoryId = 9L, // User switched to Dining Out
                note = "Highlands với team",
            ),
            suggestedCategoryId = 8L, // Parser originally guessed Coffee
        )

        assertEquals(1L, savedId)
        assertEquals(1L, fakePrefsRepo.lastWalletId)
        assertTrue(fakeLearningRepo.recorded.any { it.first == "highlands" && it.second == 9L })
    }

    @Test
    fun `does not write keyword_learning when user keeps suggested category`() = runTest {
        val fakeTxRepo = FakeTransactionRepository()
        val fakeLearningRepo = FakeKeywordLearningRepository()
        val fakePrefsRepo = FakeUserPreferencesRepository()

        val useCase = SaveTransactionUseCase(fakeTxRepo, fakeLearningRepo, fakePrefsRepo)

        useCase(
            transaction = Transaction(
                type = TransactionType.EXPENSE,
                amount = 35_000L,
                walletId = 1L,
                categoryId = 8L,
                note = "cafe",
            ),
            suggestedCategoryId = 8L,
        )

        assertTrue(fakeLearningRepo.recorded.isEmpty())
    }

    private class FakeTransactionRepository : TransactionRepository {
        private var nextId = 1L
        val items = mutableListOf<Transaction>()

        override fun observeRecentTransactions(limit: Int): Flow<List<Transaction>> = flowOf(items.take(limit))
        override fun observeTransactionsInRange(startMillis: Long, endMillis: Long): Flow<List<Transaction>> = flowOf(items)
        override fun observePeriodSummary(startMillis: Long, endMillis: Long): Flow<PeriodSummary> = flowOf(PeriodSummary())
        override fun observeTransactionCount(): Flow<Int> = flowOf(items.size)
        override suspend fun getTransactionById(id: Long): Transaction? = items.firstOrNull { it.id == id }
        override suspend fun insertTransaction(transaction: Transaction): Long {
            val id = nextId++
            items.add(transaction.copy(id = id))
            return id
        }
        override suspend fun updateTransaction(transaction: Transaction) {}
        override suspend fun deleteTransaction(transactionId: Long) {
            items.removeAll { it.id == transactionId }
        }
    }

    private class FakeKeywordLearningRepository : KeywordLearningRepository {
        val recorded = mutableListOf<Pair<String, Long>>()
        override fun observeAllLearnedKeywords(): Flow<List<KeywordLearning>> = flowOf(emptyList())
        override suspend fun findBestMatch(keywords: List<String>): KeywordLearning? = null
        override suspend fun recordKeywordSelection(keyword: String, categoryId: Long, timestampMillis: Long) {
            recorded.add(keyword to categoryId)
        }
        override suspend fun deleteKeyword(keyword: String) {}
    }

    private class FakeUserPreferencesRepository : UserPreferencesRepository {
        var lastWalletId: Long? = null
        override val userPreferences: Flow<UserPreferences> = MutableStateFlow(UserPreferences())
        override suspend fun setThemeMode(themeMode: ThemeMode) {}
        override suspend fun setCurrencyCode(currencyCode: String) {}
        override suspend fun setCycleStartDay(day: Int) {}
        override suspend fun setOnboardingCompleted(completed: Boolean) {}
        override suspend fun setPrivacyModeEnabled(enabled: Boolean) {}
        override suspend fun setAppLockEnabled(enabled: Boolean) {}
        override suspend fun setBiometricEnabled(enabled: Boolean) {}
        override suspend fun setLanguageTag(languageTag: String) {}
        override suspend fun setSmallExpenseThreshold(thresholdMinorUnits: Long) {}
        override suspend fun setAutoBackupEnabled(enabled: Boolean) {}
        override suspend fun setLastBackupTimestamp(timestampMillis: Long) {}
        override suspend fun setDriveBannerDismissed(dismissed: Boolean) {}
        override suspend fun setLastSelectedWalletId(walletId: Long?) {
            lastWalletId = walletId
        }
    }
}
