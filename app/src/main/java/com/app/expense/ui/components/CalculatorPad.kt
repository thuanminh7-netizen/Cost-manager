package com.app.expense.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.app.expense.R
import com.app.expense.domain.parser.CalcOperator

/**
 * Built-in Calculator Numpad for Quick-Add BottomSheet (SPEC.md Section 6.2).
 * Includes +, -, ×, ÷, 000 shortcut (for 0-decimal currencies like VND) or '.' (for decimal currencies),
 * clear, backspace, equals, and a prominent SAVE button with haptic feedback.
 */
@Composable
fun CalculatorPad(
    showTripleZero: Boolean,
    hasPendingOperation: Boolean,
    saveButtonLabel: String,
    isSaveEnabled: Boolean,
    onDigitClick: (String) -> Unit,
    onOperatorClick: (CalcOperator) -> Unit,
    onBackspaceClick: () -> Unit,
    onClearClick: () -> Unit,
    onEqualsClick: () -> Unit,
    onSaveClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val keyHeight = 46.dp
    val spacing = 6.dp

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(spacing),
    ) {
        // Row 1: 7 8 9 ÷
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            DigitKey("7", Modifier.weight(1f).height(keyHeight)) { onDigitClick("7") }
            DigitKey("8", Modifier.weight(1f).height(keyHeight)) { onDigitClick("8") }
            DigitKey("9", Modifier.weight(1f).height(keyHeight)) { onDigitClick("9") }
            OperatorKey(CalcOperator.DIVIDE.symbol, Modifier.weight(1f).height(keyHeight)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOperatorClick(CalcOperator.DIVIDE)
            }
        }

        // Row 2: 4 5 6 ×
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            DigitKey("4", Modifier.weight(1f).height(keyHeight)) { onDigitClick("4") }
            DigitKey("5", Modifier.weight(1f).height(keyHeight)) { onDigitClick("5") }
            DigitKey("6", Modifier.weight(1f).height(keyHeight)) { onDigitClick("6") }
            OperatorKey(CalcOperator.MULTIPLY.symbol, Modifier.weight(1f).height(keyHeight)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOperatorClick(CalcOperator.MULTIPLY)
            }
        }

        // Row 3: 1 2 3 -
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            DigitKey("1", Modifier.weight(1f).height(keyHeight)) { onDigitClick("1") }
            DigitKey("2", Modifier.weight(1f).height(keyHeight)) { onDigitClick("2") }
            DigitKey("3", Modifier.weight(1f).height(keyHeight)) { onDigitClick("3") }
            OperatorKey(CalcOperator.SUBTRACT.symbol, Modifier.weight(1f).height(keyHeight)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOperatorClick(CalcOperator.SUBTRACT)
            }
        }

        // Row 4: [000 or .] 0 ⌫ +
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            val auxKey = if (showTripleZero) "000" else "."
            DigitKey(auxKey, Modifier.weight(1f).height(keyHeight)) { onDigitClick(auxKey) }
            DigitKey("0", Modifier.weight(1f).height(keyHeight)) { onDigitClick("0") }
            Surface(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onBackspaceClick()
                },
                modifier = Modifier
                    .weight(1f)
                    .height(keyHeight),
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Backspace,
                        contentDescription = stringResource(R.string.quick_add_calc_backspace_cd),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            OperatorKey(CalcOperator.ADD.symbol, Modifier.weight(1f).height(keyHeight)) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOperatorClick(CalcOperator.ADD)
            }
        }

        // Row 5: C | [= if pending] | Prominent SAVE
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
        ) {
            FilledTonalButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClearClick()
                },
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp),
                shape = MaterialTheme.shapes.small,
                contentPadding = PaddingValues(0.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Text(
                    text = "C",
                    style = MaterialTheme.typography.titleMedium,
                )
            }

            if (hasPendingOperation) {
                OperatorKey(
                    label = "=",
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onEqualsClick()
                    },
                )
            }

            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSaveClick()
                },
                enabled = isSaveEnabled,
                modifier = Modifier
                    .weight(if (hasPendingOperation) 2f else 3f)
                    .height(50.dp),
                shape = MaterialTheme.shapes.small,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "  $saveButtonLabel",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun DigitKey(
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFeatureSettings = "tnum",
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun OperatorKey(
    label: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = containerColor,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
            )
        }
    }
}
