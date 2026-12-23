package com.app.expense.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.app.expense.R
import com.app.expense.domain.model.WalletType
import com.app.expense.domain.model.WalletWithBalance
import com.app.expense.ui.components.AppIconMapper
import com.app.expense.ui.components.EmptyState
import com.app.expense.ui.components.MoneyText
import com.app.expense.ui.theme.AppSpacing
import com.app.expense.ui.theme.AppTheme

@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val haptic = LocalHapticFeedback.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = AppSpacing.ScreenHorizontal,
            end = AppSpacing.ScreenHorizontal,
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.CardSpacing),
    ) {
        item(key = "home_header", contentType = "header") {
            HomeHeader(
                cycleStartDay = uiState.cycleStartDay,
                isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                onTogglePrivacy = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    viewModel.togglePrivacyMode()
                },
            )
        }

        item(key = "balance_hero_card", contentType = "hero_card") {
            TotalBalanceCard(
                totalBalance = uiState.totalBalance,
                periodIncome = uiState.periodIncome,
                periodExpense = uiState.periodExpense,
                currencyCode = uiState.currencyCode,
                isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
            )
        }

        if (uiState.wallets.isNotEmpty()) {
            item(key = "wallets_section_header", contentType = "section_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.home_wallets_section_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            items(
                items = uiState.wallets,
                key = { it.wallet.id },
                contentType = { "wallet_item" },
            ) { walletItem ->
                WalletBalanceRowCard(
                    item = walletItem,
                    isPrivacyModeEnabled = uiState.isPrivacyModeEnabled,
                )
            }
        }

        item(key = "recent_section_header", contentType = "section_header") {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.home_recent_section_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        item(key = "recent_empty_state", contentType = "empty_state") {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                EmptyState(
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    title = stringResource(R.string.home_empty_transactions_title),
                    subtitle = stringResource(R.string.home_empty_transactions_subtitle),
                )
            }
        }
    }
}

@Composable
private fun HomeHeader(
    cycleStartDay: Int,
    isPrivacyModeEnabled: Boolean,
    onTogglePrivacy: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.home_cycle_subtitle, cycleStartDay),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        IconButton(onClick = onTogglePrivacy) {
            Icon(
                imageVector = if (isPrivacyModeEnabled) {
                    Icons.Rounded.VisibilityOff
                } else {
                    Icons.Rounded.Visibility
                },
                contentDescription = stringResource(R.string.home_privacy_toggle_cd),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TotalBalanceCard(
    totalBalance: Long,
    periodIncome: Long,
    periodExpense: Long,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
) {
    val extendedColors = AppTheme.extendedColors

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.home_total_balance),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                )
                MoneyText(
                    amountMinorUnits = totalBalance,
                    currencyCode = currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onPrimary,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SummaryMiniTile(
                    label = stringResource(R.string.home_income_label),
                    amountMinorUnits = periodIncome,
                    currencyCode = currencyCode,
                    isPrivacyModeEnabled = isPrivacyModeEnabled,
                    icon = Icons.Rounded.ArrowDownward,
                    accentColor = extendedColors.incomeGreen,
                    modifier = Modifier.weight(1f),
                )
                SummaryMiniTile(
                    label = stringResource(R.string.home_expense_label),
                    amountMinorUnits = periodExpense,
                    currencyCode = currencyCode,
                    isPrivacyModeEnabled = isPrivacyModeEnabled,
                    icon = Icons.Rounded.ArrowUpward,
                    accentColor = extendedColors.expenseRed,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SummaryMiniTile(
    label: String,
    amountMinorUnits: Long,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        shape = RoundedCornerShape(12.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                MoneyText(
                    amountMinorUnits = amountMinorUnits,
                    currencyCode = currencyCode,
                    isHidden = isPrivacyModeEnabled,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun WalletBalanceRowCard(
    item: WalletWithBalance,
    isPrivacyModeEnabled: Boolean,
) {
    val accent = AppIconMapper.parseHexColor(item.wallet.colorHex)
    val walletTypeLabel = when (item.wallet.type) {
        WalletType.CASH -> stringResource(R.string.wallet_type_cash)
        WalletType.BANK -> stringResource(R.string.wallet_type_bank)
        WalletType.E_WALLET -> stringResource(R.string.wallet_type_e_wallet)
        WalletType.CREDIT_CARD -> stringResource(R.string.wallet_type_credit_card)
        WalletType.SAVINGS -> stringResource(R.string.wallet_type_savings)
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = AppIconMapper.iconFor(item.wallet.iconName),
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.wallet.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = walletTypeLabel,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            MoneyText(
                amountMinorUnits = item.currentBalance,
                currencyCode = item.wallet.currencyCode,
                isHidden = isPrivacyModeEnabled,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
