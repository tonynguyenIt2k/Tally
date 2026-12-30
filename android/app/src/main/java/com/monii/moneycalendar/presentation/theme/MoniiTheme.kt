package com.monii.moneycalendar.presentation.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ForestPrimary = Color(0xFF2E4C3B)
val ForestSecondary = Color(0xFF3E6750)
val ForestHeroDark = Color(0xFF1F362A)
val SageSurface = Color(0xFFF3F7F3)
val SageContainer = Color(0xFFCDE2CB)
val SageCellLight = Color(0xFFEEF3EE)
val PeachMedium = Color(0xFFFFE1C6)
val RoseHigh = Color(0xFFFFD4DE)
val ExpenseRed = Color(0xFFD92D20)
val ExpenseRedDark = Color(0xFFFF7A70)
val IncomeGreen = Color(0xFF15803D)
val IncomeGreenDark = Color(0xFF4ADE80)
val AmberWarning = Color(0xFFD97706)
val AmberWarningDark = Color(0xFFFBBF24)

// Dark-mode high-contrast heatmap cell fills
val HeatLowDark = Color(0xFF204230)
val HeatMedDark = Color(0xFF4D3822)
val HeatHighDark = Color(0xFF542533)
val DarkCellEmpty = Color(0xFF1F2F28)
val DarkCardBorder = Color(0xFF293B33)
val LightCardBorder = Color(0xFFE0EAE0)

val LocalIsDarkTheme = compositionLocalOf { false }

private val LightColors = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = Color.White,
    primaryContainer = SageContainer,
    onPrimaryContainer = Color(0xFF183123),
    secondary = ForestSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEADF),
    onSecondaryContainer = Color(0xFF1B3325),
    background = SageSurface,
    onBackground = Color(0xFF192B22),
    surface = Color.White,
    onSurface = Color(0xFF192B22),
    surfaceVariant = SageCellLight,
    onSurfaceVariant = Color(0xFF556A5E),
    outline = Color(0xFFC7D5C8),
    outlineVariant = LightCardBorder,
    error = ExpenseRed,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF83C59B),
    onPrimary = Color(0xFF10241A),
    primaryContainer = Color(0xFF264435),
    onPrimaryContainer = Color(0xFFD9F3E1),
    secondary = Color(0xFF9ACFA9),
    onSecondary = Color(0xFF142A1E),
    secondaryContainer = Color(0xFF223C2F),
    onSecondaryContainer = Color(0xFFD3EEDD),
    background = Color(0xFF0E1512),
    onBackground = Color(0xFFEBF4EE),
    surface = Color(0xFF16211C),
    onSurface = Color(0xFFEBF4EE),
    surfaceVariant = DarkCellEmpty,
    onSurfaceVariant = Color(0xFF9CB2A5),
    outline = Color(0xFF395045),
    outlineVariant = DarkCardBorder,
    error = ExpenseRedDark,
    onError = Color(0xFF3A0C09)
)

private val MoniiTypography = Typography(
    headlineLarge = TextStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp),
    headlineMedium = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold),
    bodyLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 18.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Bold),
    labelMedium = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold),
    labelSmall = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
)

fun categoryColor(name: String): Color = when (name) {
    "FOOD" -> Color(0xFFEA580C)
    "DRINK" -> Color(0xFFB45309)
    "TRANSPORT" -> Color(0xFF0284C7)
    "SHOPPING" -> Color(0xFF9333EA)
    "HOUSING" -> Color(0xFF2E4C3B)
    "ENTERTAINMENT" -> Color(0xFFDB2777)
    "HEALTH" -> Color(0xFF0D9488)
    "SALARY" -> Color(0xFF16A34A)
    "BONUS" -> Color(0xFF22C55E)
    else -> Color(0xFF64748B)
}

@Composable
fun MoniiTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalIsDarkTheme provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = MoniiTypography,
            content = content
        )
    }
}
