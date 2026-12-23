package com.app.expense.domain.model

enum class WalletType {
    CASH,
    BANK,
    E_WALLET,
    CREDIT_CARD,
    SAVINGS,
}

data class Wallet(
    val id: Long = 0L,
    val name: String,
    val type: WalletType,
    val initialBalance: Long,
    val currencyCode: String,
    val iconName: String,
    val colorHex: String,
    val includeInTotal: Boolean = true,
    val sortOrder: Int = 0,
    val isArchived: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
)

data class WalletWithBalance(
    val wallet: Wallet,
    val currentBalance: Long,
)
