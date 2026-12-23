package com.app.expense.ui.components

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Work
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.app.expense.R
import com.app.expense.domain.model.Category

/**
 * Maps database `icon_name` values exclusively to Material Icons Rounded (SPEC.md Section 3).
 */
object AppIconMapper {
    fun iconFor(name: String): ImageVector = when (name) {
        "payments" -> Icons.Rounded.Payments
        "account_balance" -> Icons.Rounded.AccountBalance
        "account_balance_wallet" -> Icons.Rounded.AccountBalanceWallet
        "credit_card" -> Icons.Rounded.CreditCard
        "savings" -> Icons.Rounded.Savings
        "restaurant" -> Icons.Rounded.Restaurant
        "shopping_cart" -> Icons.Rounded.ShoppingCart
        "directions_car" -> Icons.Rounded.DirectionsCar
        "home" -> Icons.Rounded.Home
        "receipt_long" -> Icons.AutoMirrored.Rounded.ReceiptLong
        "medical_services" -> Icons.Rounded.MedicalServices
        "school" -> Icons.Rounded.School
        "local_cafe" -> Icons.Rounded.LocalCafe
        "celebration" -> Icons.Rounded.Celebration
        "shopping_bag" -> Icons.Rounded.ShoppingBag
        "movie" -> Icons.Rounded.Movie
        "flight" -> Icons.Rounded.Flight
        "card_giftcard" -> Icons.Rounded.CardGiftcard
        "more_horiz" -> Icons.Rounded.MoreHoriz
        "trending_up" -> Icons.AutoMirrored.Rounded.TrendingUp
        "shield" -> Icons.Rounded.Shield
        "work" -> Icons.Rounded.Work
        "emoji_events" -> Icons.Rounded.EmojiEvents
        "laptop" -> Icons.Rounded.Laptop
        "replay" -> Icons.Rounded.Replay
        "storefront" -> Icons.Rounded.Storefront
        "attach_money" -> Icons.Rounded.AttachMoney
        else -> Icons.Rounded.Category
    }

    fun parseHexColor(hex: String, fallback: Color = Color(0xFF0F766E)): Color {
        val cleaned = hex.removePrefix("#")
        return try {
            val parsed = cleaned.toLong(16)
            when (cleaned.length) {
                6 -> Color((0xFF000000L or parsed).toInt())
                8 -> Color(parsed.toInt())
                else -> fallback
            }
        } catch (_: NumberFormatException) {
            fallback
        }
    }
}

@Composable
fun Category.localizedName(): String {
    if (isCustom) return nameKey
    val resId = categoryStringRes(nameKey) ?: return nameKey
    return stringResource(resId)
}

@StringRes
fun categoryStringRes(nameKey: String): Int? = when (nameKey) {
    "cat_food_dining" -> R.string.cat_food_dining
    "cat_groceries" -> R.string.cat_groceries
    "cat_transport" -> R.string.cat_transport
    "cat_housing" -> R.string.cat_housing
    "cat_bills" -> R.string.cat_bills
    "cat_health" -> R.string.cat_health
    "cat_education" -> R.string.cat_education
    "cat_coffee_drinks" -> R.string.cat_coffee_drinks
    "cat_dining_out" -> R.string.cat_dining_out
    "cat_shopping" -> R.string.cat_shopping
    "cat_entertainment" -> R.string.cat_entertainment
    "cat_travel" -> R.string.cat_travel
    "cat_gifts" -> R.string.cat_gifts
    "cat_expense_other" -> R.string.cat_expense_other
    "cat_savings" -> R.string.cat_savings
    "cat_investment" -> R.string.cat_investment
    "cat_emergency_fund" -> R.string.cat_emergency_fund
    "cat_salary" -> R.string.cat_salary
    "cat_bonus" -> R.string.cat_bonus
    "cat_side_income" -> R.string.cat_side_income
    "cat_refund" -> R.string.cat_refund
    "cat_selling" -> R.string.cat_selling
    "cat_income_other" -> R.string.cat_income_other
    else -> null
}

@StringRes
fun currencyNameRes(code: String): Int = when (code.uppercase()) {
    "VND" -> R.string.currency_vnd_name
    "USD" -> R.string.currency_usd_name
    "EUR" -> R.string.currency_eur_name
    "JPY" -> R.string.currency_jpy_name
    "GBP" -> R.string.currency_gbp_name
    "SGD" -> R.string.currency_sgd_name
    "KRW" -> R.string.currency_krw_name
    "AUD" -> R.string.currency_aud_name
    else -> R.string.currency_vnd_name
}
