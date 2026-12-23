package com.app.expense.domain.model

data class TransactionWithDetails(
    val transaction: Transaction,
    val wallet: Wallet?,
    val toWallet: Wallet?,
    val category: Category?,
)

data class QuickPresetWithDetails(
    val preset: QuickPreset,
    val wallet: Wallet?,
    val category: Category?,
)
