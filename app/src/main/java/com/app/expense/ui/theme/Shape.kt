package com.app.expense.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp), // Buttons & Chips (SPEC.md)
    medium = RoundedCornerShape(16.dp), // Cards (SPEC.md)
    large = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp), // BottomSheets (SPEC.md)
    extraLarge = RoundedCornerShape(24.dp),
)

object AppSpacing {
    val ScreenHorizontal = 16.dp
    val CardSpacing = 12.dp
    val SectionSpacing = 20.dp
    val CardPadding = 16.dp
    val BottomSheetTopCorner = 24.dp
}
