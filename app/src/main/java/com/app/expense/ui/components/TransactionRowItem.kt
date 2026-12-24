package com.app.expense.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.app.expense.R
import com.app.expense.domain.model.TransactionType
import com.app.expense.domain.model.TransactionWithDetails
import com.app.expense.ui.theme.AppTheme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val ShortDateTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM • HH:mm")

@Composable
fun TransactionRowItem(
    details: TransactionWithDetails,
    currencyCode: String,
    isPrivacyModeEnabled: Boolean,
    showDateInSubtitle: Boolean = false,
    showCardContainer: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tx = details.transaction
    val extendedColors = AppTheme.extendedColors

    val isTransfer = tx.type == TransactionType.TRANSFER
    val categoryName = details.category?.localizedName() ?: ""
    val fromWalletName = details.wallet?.name.orEmpty()
    val toWalletName = details.toWallet?.name.orEmpty()

    val primaryTitle = when {
        tx.note.isNotBlank() -> tx.note
        isTransfer -> stringResource(R.string.history_transfer_label, fromWalletName, toWalletName)
        categoryName.isNotBlank() -> categoryName
        else -> fromWalletName
    }

    val timeText = Instant.ofEpochMilli(tx.timestamp)
        .atZone(ZoneId.systemDefault())
        .let { zdt ->
            if (showDateInSubtitle) zdt.format(ShortDateTimeFormatter) else zdt.format(TimeFormatter)
        }

    val subtitleParts = buildList {
        if (isTransfer) {
            if (tx.note.isNotBlank()) {
                add(stringResource(R.string.history_transfer_label, fromWalletName, toWalletName))
            }
        } else {
            if (categoryName.isNotBlank() && primaryTitle != categoryName) {
                add(categoryName)
            }
            if (fromWalletName.isNotBlank()) {
                add(fromWalletName)
            }
        }
        add(timeText)
    }

    val iconVector = if (isTransfer) {
        Icons.Rounded.SwapHoriz
    } else {
        AppIconMapper.iconFor(details.category?.iconName ?: "category")
    }

    val accentColor = if (isTransfer) {
        MaterialTheme.colorScheme.primary
    } else {
        AppIconMapper.parseHexColor(
            hex = details.category?.colorHex ?: "#0F766E",
            fallback = MaterialTheme.colorScheme.primary,
        )
    }

    val amountColor = when (tx.type) {
        TransactionType.INCOME -> extendedColors.incomeGreen
        TransactionType.EXPENSE -> extendedColors.expenseRed
        TransactionType.TRANSFER -> MaterialTheme.colorScheme.onSurface
    }

    val signedAmount = when (tx.type) {
        TransactionType.EXPENSE -> -tx.amount
        TransactionType.INCOME -> tx.amount
        TransactionType.TRANSFER -> tx.amount
    }

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = primaryTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitleParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            MoneyText(
                amountMinorUnits = signedAmount,
                currencyCode = details.wallet?.currencyCode ?: currencyCode,
                isHidden = isPrivacyModeEnabled,
                showPlusSign = tx.type == TransactionType.INCOME,
                style = MaterialTheme.typography.titleSmall,
                color = amountColor,
            )
        }
    }

    if (showCardContainer) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            rowContent()
        }
    } else {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            color = Color.Transparent,
        ) {
            rowContent()
        }
    }
}
