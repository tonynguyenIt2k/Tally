package com.monii.moneycalendar.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val ForestPrimary = Color(0xFF2E4C3B)
val ForestHeroDark = Color(0xFF233A2E)
val SageSurface = Color(0xFFF7FAF7)
val SageContainer = Color(0xFFC9DFC7)
val PeachMedium = Color(0xFFFFE2C9)
val RoseHigh = Color(0xFFFFD6DF)
val ExpenseRed = Color(0xFFD92D20)
val IncomeGreen = Color(0xFF16A34A)

private val LightColors = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = Color.White,
    primaryContainer = SageContainer,
    onPrimaryContainer = Color(0xFF1D3528),
    background = SageSurface,
    surface = Color.White,
    onSurface = Color(0xFF1F3128),
    surfaceVariant = Color(0xFFF2F5F2),
    error = ExpenseRed
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8CC49E),
    onPrimary = Color(0xFF16271E),
    primaryContainer = Color(0xFF2C4A38),
    onPrimaryContainer = Color(0xFFE0F2E5),
    background = Color(0xFF111815),
    surface = Color(0xFF1A2420),
    onSurface = Color(0xFFE7F2EB),
    surfaceVariant = Color(0xFF232E29),
    error = Color(0xFFF97066)
)

@Composable
fun MoniiTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
