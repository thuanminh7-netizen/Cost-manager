package com.app.expense.di

import android.content.Context
import androidx.room.Room
import com.app.expense.data.local.AppDatabase
import com.app.expense.data.local.SeedData
import com.app.expense.data.local.dao.BackupDao
import com.app.expense.data.local.dao.BudgetDao
import com.app.expense.data.local.dao.CategoryDao
import com.app.expense.data.local.dao.KeywordLearningDao
import com.app.expense.data.local.dao.QuickPresetDao
import com.app.expense.data.local.dao.RecurringRuleDao
import com.app.expense.data.local.dao.TransactionDao
import com.app.expense.data.local.dao.WalletDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideAppDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(
            context,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME,
        )
            .addCallback(SeedData.createSeedCallback())
            .build()

    @Provides
    fun provideWalletDao(database: AppDatabase): WalletDao = database.walletDao()

    @Provides
    fun provideCategoryDao(database: AppDatabase): CategoryDao = database.categoryDao()

    @Provides
    fun provideTransactionDao(database: AppDatabase): TransactionDao = database.transactionDao()

    @Provides
    fun provideBudgetDao(database: AppDatabase): BudgetDao = database.budgetDao()

    @Provides
    fun provideRecurringRuleDao(database: AppDatabase): RecurringRuleDao = database.recurringRuleDao()

    @Provides
    fun provideQuickPresetDao(database: AppDatabase): QuickPresetDao = database.quickPresetDao()

    @Provides
    fun provideKeywordLearningDao(database: AppDatabase): KeywordLearningDao = database.keywordLearningDao()

    @Provides
    fun provideBackupDao(database: AppDatabase): BackupDao = database.backupDao()
}
