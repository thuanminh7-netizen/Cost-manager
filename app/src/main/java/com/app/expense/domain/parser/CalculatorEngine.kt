package com.app.expense.domain.parser

import com.app.expense.domain.model.CurrencyCatalog
import com.app.expense.domain.model.MoneyFormatter

enum class CalcOperator(val symbol: String) {
    ADD("+"),
    SUBTRACT("-"),
    MULTIPLY("×"),
    DIVIDE("÷"),
}

data class CalculatorState(
    val leftOperand: Long = 0L,
    val pendingOperator: CalcOperator? = null,
    val currentInput: String = "",
    val hasDecimalInput: Boolean = false,
) {
    val hasPendingOperation: Boolean
        get() = pendingOperator != null
}

/**
 * Pure Long-precision calculator engine powering Quick-Add's built-in Calculator Numpad.
 * Supports +, -, ×, ÷, 000 shortcut (for 0-decimal currencies like VND), and exact minor-unit math.
 */
object CalculatorEngine {

    private const val MAX_MINOR_AMOUNT = 999_999_999_999_999L

    fun fromMinorUnits(amountMinorUnits: Long, currencyCode: String): CalculatorState {
        if (amountMinorUnits <= 0L) return CalculatorState()
        val currency = CurrencyCatalog.byCode(currencyCode)
        val input = if (currency.fractionDigits == 0) {
            amountMinorUnits.toString()
        } else {
            val factor = currency.minorUnitFactor
            val whole = amountMinorUnits / factor
            val frac = amountMinorUnits % factor
            if (frac == 0L) {
                whole.toString()
            } else {
                val fracStr = frac.toString().padStart(currency.fractionDigits, '0').trimEnd('0')
                "$whole.$fracStr"
            }
        }
        return CalculatorState(
            currentInput = input,
            hasDecimalInput = input.contains('.'),
        )
    }

    fun appendDigit(state: CalculatorState, digit: String, currencyCode: String): CalculatorState {
        val currency = CurrencyCatalog.byCode(currencyCode)
        val current = state.currentInput

        if (digit == ".") {
            if (currency.fractionDigits == 0 || state.hasDecimalInput) return state
            val next = if (current.isEmpty()) "0." else "$current."
            return state.copy(currentInput = next, hasDecimalInput = true)
        }

        if (digit == "000") {
            if (currency.fractionDigits > 0) return state
            if (current.isEmpty() || current == "0") return state
            val next = (current + "000").take(15)
            return state.copy(currentInput = next)
        }

        if (state.hasDecimalInput) {
            val decPart = current.substringAfter('.', "")
            if (decPart.length >= currency.fractionDigits) return state
            return state.copy(currentInput = current + digit)
        }

        val normalized = if (current == "0") digit else (current + digit)
        val maxWholeDigits = if (currency.fractionDigits == 0) 15 else 12
        if (normalized.length > maxWholeDigits) return state
        return state.copy(currentInput = normalized)
    }

    fun backspace(state: CalculatorState, currencyCode: String): CalculatorState {
        if (state.currentInput.isNotEmpty()) {
            val next = state.currentInput.dropLast(1)
            return state.copy(
                currentInput = next,
                hasDecimalInput = next.contains('.'),
            )
        }
        if (state.pendingOperator != null) {
            return fromMinorUnits(state.leftOperand, currencyCode)
        }
        return state
    }

    fun clear(): CalculatorState = CalculatorState()

    fun applyOperator(
        state: CalculatorState,
        operator: CalcOperator,
        currencyCode: String,
    ): CalculatorState {
        val currentVal = parseInput(state.currentInput, currencyCode)
        return when {
            state.pendingOperator == null -> {
                val left = if (state.currentInput.isNotEmpty()) currentVal else state.leftOperand
                CalculatorState(
                    leftOperand = left,
                    pendingOperator = operator,
                    currentInput = "",
                )
            }
            state.currentInput.isEmpty() -> {
                // Switching operator before typing right operand
                state.copy(pendingOperator = operator)
            }
            else -> {
                val computed = compute(
                    left = state.leftOperand,
                    right = currentVal,
                    operator = state.pendingOperator,
                    currencyCode = currencyCode,
                )
                CalculatorState(
                    leftOperand = computed,
                    pendingOperator = operator,
                    currentInput = "",
                )
            }
        }
    }

    fun evaluate(state: CalculatorState, currencyCode: String): CalculatorState {
        val result = previewAmount(state, currencyCode)
        return fromMinorUnits(result, currencyCode)
    }

    fun previewAmount(state: CalculatorState, currencyCode: String): Long {
        val op = state.pendingOperator
        val currentVal = parseInput(state.currentInput, currencyCode)
        if (op == null) return currentVal
        if (state.currentInput.isEmpty()) return state.leftOperand
        return compute(
            left = state.leftOperand,
            right = currentVal,
            operator = op,
            currencyCode = currencyCode,
        )
    }

    fun expressionLabel(state: CalculatorState, currencyCode: String): String {
        val op = state.pendingOperator ?: return ""
        val leftFormatted = MoneyFormatter.format(state.leftOperand, currencyCode)
        val rightFormatted = if (state.currentInput.isEmpty()) {
            ""
        } else {
            MoneyFormatter.format(parseInput(state.currentInput, currencyCode), currencyCode)
        }
        return "$leftFormatted ${op.symbol} $rightFormatted".trim()
    }

    fun multiplyBy1000(state: CalculatorState, currencyCode: String): CalculatorState {
        val evaluated = previewAmount(state, currencyCode)
        val multiplied = (evaluated * 1_000L).coerceAtMost(MAX_MINOR_AMOUNT)
        return fromMinorUnits(multiplied, currencyCode)
    }

    private fun parseInput(input: String, currencyCode: String): Long =
        MoneyFormatter.parseToMinorUnits(input, currencyCode)

    private fun compute(
        left: Long,
        right: Long,
        operator: CalcOperator,
        currencyCode: String,
    ): Long {
        val factor = CurrencyCatalog.byCode(currencyCode).minorUnitFactor
        val raw = when (operator) {
            CalcOperator.ADD -> left + right
            CalcOperator.SUBTRACT -> (left - right).coerceAtLeast(0L)
            CalcOperator.MULTIPLY -> {
                // Keep exact minor units: ($12.50 * 2.00) -> (1250 * 200) / 100 = 2500 ($25.00)
                if (factor == 1L) {
                    left * right
                } else {
                    (left.toBigInteger() * right.toBigInteger() / factor.toBigInteger())
                        .coerceAtMost(MAX_MINOR_AMOUNT.toBigInteger())
                        .toLong()
                }
            }
            CalcOperator.DIVIDE -> {
                if (right == 0L) {
                    left
                } else if (factor == 1L) {
                    left / right
                } else {
                    (left.toBigInteger() * factor.toBigInteger() / right.toBigInteger())
                        .coerceAtMost(MAX_MINOR_AMOUNT.toBigInteger())
                        .toLong()
                }
            }
        }
        return raw.coerceIn(0L, MAX_MINOR_AMOUNT)
    }
}
