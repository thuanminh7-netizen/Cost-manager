package com.app.expense.di

import com.app.expense.data.preferences.UserPreferencesRepositoryImpl
import com.app.expense.data.repository.BudgetRepositoryImpl
import com.app.expense.data.repository.CategoryRepositoryImpl
import com.app.expense.data.repository.KeywordLearningRepositoryImpl
import com.app.expense.data.repository.QuickPresetRepositoryImpl
import com.app.expense.data.repository.RecurringRuleRepositoryImpl
import com.app.expense.data.repository.TransactionRepositoryImpl
import com.app.expense.data.repository.WalletRepositoryImpl
import com.app.expense.domain.repository.BudgetRepository
import com.app.expense.domain.repository.CategoryRepository
import com.app.expense.domain.repository.KeywordLearningRepository
import com.app.expense.domain.repository.QuickPresetRepository
import com.app.expense.domain.repository.RecurringRuleRepository
import com.app.expense.domain.repository.TransactionRepository
import com.app.expense.domain.repository.UserPreferencesRepository
import com.app.expense.domain.repository.WalletRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindWalletRepository(impl: WalletRepositoryImpl): WalletRepository

    @Binds
    @Singleton
    abstract fun bindCategoryRepository(impl: CategoryRepositoryImpl): CategoryRepository

    @Binds
    @Singleton
    abstract fun bindTransactionRepository(impl: TransactionRepositoryImpl): TransactionRepository

    @Binds
    @Singleton
    abstract fun bindBudgetRepository(impl: BudgetRepositoryImpl): BudgetRepository

    @Binds
    @Singleton
    abstract fun bindRecurringRuleRepository(impl: RecurringRuleRepositoryImpl): RecurringRuleRepository

    @Binds
    @Singleton
    abstract fun bindQuickPresetRepository(impl: QuickPresetRepositoryImpl): QuickPresetRepository

    @Binds
    @Singleton
    abstract fun bindKeywordLearningRepository(impl: KeywordLearningRepositoryImpl): KeywordLearningRepository

    @Binds
    @Singleton
    abstract fun bindUserPreferencesRepository(impl: UserPreferencesRepositoryImpl): UserPreferencesRepository
}
