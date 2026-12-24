package com.app.expense.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.app.expense.domain.model.ThemeMode

@Immutable
data class ExtendedColors(
    val incomeGreen: Color,
    val incomeContainer: Color,
    val expenseRed: Color,
    val expenseContainer: Color,
    val warningAmber: Color,
    val warningContainer: Color,
    val transferBlue: Color,
    val transferContainer: Color,
    val heroGradientStart: Color,
    val heroGradientEnd: Color,
)

private val LightExtendedColors = ExtendedColors(
    incomeGreen = IncomeGreenLight,
    incomeContainer = IncomeContainerLight,
    expenseRed = ExpenseRedLight,
    expenseContainer = ExpenseContainerLight,
    warningAmber = WarningAmberLight,
    warningContainer = WarningContainerLight,
    transferBlue = TransferBlueLight,
    transferContainer = TransferContainerLight,
    heroGradientStart = HeroGradientStartLight,
    heroGradientEnd = HeroGradientEndLight,
)

private val DarkExtendedColors = ExtendedColors(
    incomeGreen = IncomeGreenDark,
    incomeContainer = IncomeContainerDark,
    expenseRed = ExpenseRedDark,
    expenseContainer = ExpenseContainerDark,
    warningAmber = WarningAmberDark,
    warningContainer = WarningContainerDark,
    transferBlue = TransferBlueDark,
    transferContainer = TransferContainerDark,
    heroGradientStart = HeroGradientStartDark,
    heroGradientEnd = HeroGradientEndDark,
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = PrimaryLight,
    onSecondary = OnPrimaryLight,
    secondaryContainer = SurfaceVariantLight,
    onSecondaryContainer = OnSurfaceLight,
    tertiary = WarningAmberLight,
    onTertiary = Color.White,
    tertiaryContainer = WarningContainerLight,
    onTertiaryContainer = WarningAmberLight,
    error = ExpenseRedLight,
    onError = Color.White,
    errorContainer = ExpenseContainerLight,
    onErrorContainer = ExpenseRedLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
)

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = PrimaryDark,
    onSecondary = OnPrimaryDark,
    secondaryContainer = SurfaceVariantDark,
    onSecondaryContainer = OnSurfaceDark,
    tertiary = WarningAmberDark,
    onTertiary = Color.Black,
    tertiaryContainer = WarningContainerDark,
    onTertiaryContainer = WarningAmberDark,
    error = ExpenseRedDark,
    onError = Color.Black,
    errorContainer = ExpenseContainerDark,
    onErrorContainer = ExpenseRedDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
)

object AppTheme {
    val extendedColors: ExtendedColors
        @Composable
        get() = LocalExtendedColors.current
}

@Composable
fun CostManagerTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
