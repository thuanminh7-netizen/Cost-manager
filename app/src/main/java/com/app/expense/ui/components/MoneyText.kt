package com.app.expense.ui.components

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.app.expense.R
import com.app.expense.domain.model.MoneyFormatter

/**
 * Standard monetary display component (SPEC.md Section 3):
 * - Always applies tabular figures (`fontFeatureSettings = "tnum"`) so digits align vertically.
 * - Uses strict Long minor-unit formatting via [MoneyFormatter].
 * - Supports Privacy Mode masking seamlessly.
 */
@Composable
fun MoneyText(
    amountMinorUnits: Long,
    currencyCode: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current,
    color: Color = Color.Unspecified,
    isHidden: Boolean = false,
    showPlusSign: Boolean = false,
    maxLines: Int = 1,
    textAlign: TextAlign? = null,
) {
    val displayText = if (isHidden) {
        stringResource(R.string.common_masked_amount)
    } else {
        MoneyFormatter.format(
            amountMinorUnits = amountMinorUnits,
            currencyCode = currencyCode,
            showPlusSign = showPlusSign,
        )
    }

    Text(
        text = displayText,
        modifier = modifier,
        color = color,
        style = style.copy(fontFeatureSettings = "tnum"),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        textAlign = textAlign,
    )
}
