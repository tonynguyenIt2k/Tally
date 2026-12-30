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

// Exact Tally web preview tokens
val ForestPrimary = Color(0xFF2E4C3B)
val ForestDeep = Color(0xFF233A2E)
val ForestMid = Color(0xFF2C4839)
val ForestHeroStart = Color(0xFF345443)
val ForestNavActiveLight = Color(0xFFD3E2D2)
val ForestNavActiveTextLight = Color(0xFF1E3B2B)
val ForestNavActiveDark = Color(0xFF2B4736)
val ForestNavActiveTextDark = Color(0xFFD5F0DD)

val SageBackgroundLight = Color(0xFFF7FAF7)
val SageBackgroundDark = Color(0xFF111815)
val CardLight = Color(0xFFFFFFFF)
val CardDark = Color(0xFF1A2420)
val CardBorderLight = Color(0xFFEDF2EE)
val CardBorderDark = Color(0xFF283630)
val HeaderBorderLight = Color(0xFFE6EFE6)
val HeaderBorderDark = Color(0xFF2D3E36)

val SurfaceSubtleLight = Color(0xFFF7F9F8)
val SurfaceSubtleDark = Color(0xFF222F29)
val CellEmptyLight = Color(0xFFF2F4F7)
val CellEmptyDark = Color(0xFF232E29)
val CellEmptyTextLight = Color(0xFF5B6862)
val CellEmptyTextDark = Color(0xFF90A399)

// Exact heatmap colors
val HeatLowLight = Color(0xFFC9DFC7)
val HeatLowTextLight = Color(0xFF1D3528)
val HeatLowBadgeLight = Color(0xFF204D34)
val HeatLowDark = Color(0xFF2C4A38)
val HeatLowTextDark = Color(0xFFE0F2E5)
val HeatLowBadgeDark = Color(0xFFA7E0BA)

val HeatMidLight = Color(0xFFFFE2C9)
val HeatMidTextLight = Color(0xFF4C2A10)
val HeatMidBadgeLight = Color(0xFFB45309)
val HeatMidDark = Color(0xFF573A26)
val HeatMidTextDark = Color(0xFFFDE4CF)
val HeatMidBadgeDark = Color(0xFFFCD34D)

val HeatHighLight = Color(0xFFFFD6DF)
val HeatHighTextLight = Color(0xFF541827)
val HeatHighBadgeLight = Color(0xFFBE123C)
val HeatHighDark = Color(0xFF5A2936)
val HeatHighTextDark = Color(0xFFFFD8E2)
val HeatHighBadgeDark = Color(0xFFFDA4AF)

val ExpenseRed = Color(0xFFD92D20)
val ExpenseRedDark = Color(0xFFF97066)
val IncomeGreen = Color(0xFF16A34A)
val IncomeGreenDark = Color(0xFF4ADE80)
val AmberWarning = Color(0xFFD97706)
val AmberWarningDark = Color(0xFFFCD34D)
val FlameCoral = Color(0xFFE36B5D)
val BillBlue = Color(0xFF4C78D4)
val BillChipBgLight = Color(0xFFE3EBFF)
val BillChipBgDark = Color(0xFF2F3E6E)
val BillChipIconLight = Color(0xFF4F6AF5)
val BillChipIconDark = Color(0xFFA5B4FC)

val ArrowPillLight = Color(0xFFDFEBDD)
val ArrowPillDark = Color(0xFF2B4235)
val ArrowPillIconLight = Color(0xFF2B4A38)
val ArrowPillIconDark = Color(0xFFB9E2C4)

val DarkCardBorder = CardBorderDark
val LightCardBorder = CardBorderLight

val LocalIsDarkTheme = compositionLocalOf { false }

private val LightColors = lightColorScheme(
    primary = ForestPrimary,
    onPrimary = Color.White,
    primaryContainer = ForestNavActiveLight,
    onPrimaryContainer = ForestNavActiveTextLight,
    secondary = ForestMid,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCEBD9),
    onSecondaryContainer = Color(0xFF28543A),
    background = SageBackgroundLight,
    onBackground = Color(0xFF1D2F26),
    surface = CardLight,
    onSurface = Color(0xFF1F3128),
    surfaceVariant = SurfaceSubtleLight,
    onSurfaceVariant = Color(0xFF66796F),
    outline = Color(0xFFDCE5DC),
    outlineVariant = CardBorderLight,
    error = ExpenseRed,
    onError = Color.White
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8ED19C),
    onPrimary = Color(0xFF112319),
    primaryContainer = ForestNavActiveDark,
    onPrimaryContainer = ForestNavActiveTextDark,
    secondary = Color(0xFF9ED1B0),
    onSecondary = Color(0xFF13271D),
    secondaryContainer = Color(0xFF284233),
    onSecondaryContainer = Color(0xFFA8DFBA),
    background = SageBackgroundDark,
    onBackground = Color(0xFFE7F2EB),
    surface = CardDark,
    onSurface = Color(0xFFE7F2EB),
    surfaceVariant = SurfaceSubtleDark,
    onSurfaceVariant = Color(0xFF96ABA0),
    outline = Color(0xFF2E3F36),
    outlineVariant = CardBorderDark,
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
    "FOOD" -> Color(0xFF2F6F4E)
    "DRINK" -> Color(0xFFB45309)
    "TRANSPORT" -> Color(0xFF1D4ED8)
    "SHOPPING" -> Color(0xFFBE185D)
    "HOUSING" -> Color(0xFFDC2626)
    "ENTERTAINMENT" -> Color(0xFF6D28D9)
    "HEALTH" -> Color(0xFF0F766E)
    "SALARY" -> Color(0xFF15803D)
    "BONUS" -> Color(0xFF047857)
    else -> Color(0xFF475569)
}

fun categorySoftBg(name: String): Color = when (name) {
    "FOOD" -> Color(0xFFE3F0E6)
    "DRINK" -> Color(0xFFFEF3C7)
    "TRANSPORT" -> Color(0xFFDBEAFE)
    "SHOPPING" -> Color(0xFFFCE7F3)
    "HOUSING" -> Color(0xFFFEE2E2)
    "ENTERTAINMENT" -> Color(0xFFEDE9FE)
    "HEALTH" -> Color(0xFFCCFBF1)
    "SALARY" -> Color(0xFFDCFCE7)
    "BONUS" -> Color(0xFFD1FAE5)
    else -> Color(0xFFF1F5F9)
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
