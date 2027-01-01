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

enum class AppThemeMode(val storageKey: String, val labelVi: String) {
    LIGHT("light", "Sáng"),
    PINK("pink", "Hồng"),
    DARK("dark", "Tối");

    val isDark: Boolean get() = this == DARK
    val isPink: Boolean get() = this == PINK

    fun next(): AppThemeMode = when (this) {
        LIGHT -> PINK
        PINK -> DARK
        DARK -> LIGHT
    }

    companion object {
        fun fromKey(raw: String?, fallbackDark: Boolean = false): AppThemeMode = when (raw?.lowercase()) {
            "pink" -> PINK
            "dark" -> DARK
            "light" -> LIGHT
            else -> if (fallbackDark) DARK else LIGHT
        }
    }
}

// Calm Dusty Rosewood / Pink palette — matched to Forest Green saturation & depth
val PinkPrimary = Color(0xFF4E2C36)
val PinkDeep = Color(0xFF3C2129)
val PinkMid = Color(0xFF4A2A33)
val PinkHeroStart = Color(0xFF57313D)
val PinkHeroGlow = Color(0xFF8E5768)
val PinkNavActiveLight = Color(0xFFE3D1D6)
val PinkNavActiveTextLight = Color(0xFF3D1C26)
val PinkBackgroundLight = Color(0xFFFAF7F8)
val PinkCardBorderLight = Color(0xFFF2EDEE)
val PinkHeaderBorderLight = Color(0xFFF0E5E8)
val PinkSurfaceSubtleLight = Color(0xFFF9F7F8)
val PinkCellEmptyLight = Color(0xFFF7F2F3)
val PinkCellEmptyTextLight = Color(0xFF6C575D)
val PinkArrowPillLight = Color(0xFFECDCE1)
val PinkArrowPillIconLight = Color(0xFF4C2933)
val PinkSoftChipBg = Color(0xFFF6EEF0)
val PinkAccentText = Color(0xFF562634)
val PinkMutedText = Color(0xFF7D626A)

val DarkCardBorder = CardBorderDark
val LightCardBorder = CardBorderLight

val LocalIsDarkTheme = compositionLocalOf { false }
val LocalAppThemeMode = compositionLocalOf { AppThemeMode.LIGHT }

data class MoniiAccentPalette(
    val isDark: Boolean,
    val isPink: Boolean,
    val heroStart: Color,
    val heroMid: Color,
    val heroDeep: Color,
    val heroGlow: Color,
    val heroPillDark: Color,
    val heroSubText: Color,
    val primary: Color,
    val primarySoftBg: Color,
    val primarySoftText: Color,
    val cardBorder: Color,
    val headerBorder: Color,
    val subtleBg: Color,
    val subtleBorder: Color,
    val emptyCellBg: Color,
    val emptyCellText: Color,
    val navActiveBg: Color,
    val navActiveFg: Color,
    val navInactiveFg: Color,
    val navBg: Color,
    val arrowPillBg: Color,
    val arrowPillFg: Color,
    val fabBg: Color,
    val fabBorder: Color,
    val headerChipBg: Color,
    val headerIconTint: Color,
    val headerTitle: Color,
    val headerSubtitle: Color,
    val selectedRing: Color,
    val divider: Color,
    val iconTopStart: Color,
    val iconTopEnd: Color,
    val iconBarAccent: Color,
    val iconPeg: Color
)

@Composable
fun currentMoniiPalette(
    mode: AppThemeMode = LocalAppThemeMode.current
): MoniiAccentPalette = when (mode) {
    AppThemeMode.DARK -> MoniiAccentPalette(
        isDark = true,
        isPink = false,
        heroStart = ForestHeroStart,
        heroMid = ForestMid,
        heroDeep = ForestDeep,
        heroGlow = Color(0xFF5C896E),
        heroPillDark = Color(0xFF1C2F25),
        heroSubText = Color(0xFFCDE0D2),
        primary = ForestPrimary,
        primarySoftBg = Color(0xFF1F3026),
        primarySoftText = Color(0xFF9EE0AC),
        cardBorder = CardBorderDark,
        headerBorder = HeaderBorderDark,
        subtleBg = SurfaceSubtleDark,
        subtleBorder = HeaderBorderDark,
        emptyCellBg = CellEmptyDark,
        emptyCellText = CellEmptyTextDark,
        navActiveBg = ForestNavActiveDark,
        navActiveFg = ForestNavActiveTextDark,
        navInactiveFg = Color(0xFF8CA296),
        navBg = Color(0xFF19231F),
        arrowPillBg = ArrowPillDark,
        arrowPillFg = ArrowPillIconDark,
        fabBg = Color(0xFF365443),
        fabBorder = SageBackgroundDark,
        headerChipBg = Color(0xFF1D2823),
        headerIconTint = Color(0xFFE2EFE6),
        headerTitle = Color(0xFFE5F2EA),
        headerSubtitle = Color(0xFF96ACA0),
        selectedRing = Color(0xFF9ED1B0),
        divider = Color(0xFF26342D),
        iconTopStart = Color(0xFF1F2E27),
        iconTopEnd = Color(0xFF111815),
        iconBarAccent = Color(0xFF8ED19C),
        iconPeg = Color(0xFFC9DFC7)
    )
    AppThemeMode.PINK -> MoniiAccentPalette(
        isDark = false,
        isPink = true,
        heroStart = PinkHeroStart,
        heroMid = PinkMid,
        heroDeep = PinkDeep,
        heroGlow = PinkHeroGlow,
        heroPillDark = Color(0xFF311A21),
        heroSubText = Color(0xFFE1CCD2),
        primary = PinkPrimary,
        primarySoftBg = PinkSoftChipBg,
        primarySoftText = PinkAccentText,
        cardBorder = PinkCardBorderLight,
        headerBorder = PinkHeaderBorderLight,
        subtleBg = PinkSurfaceSubtleLight,
        subtleBorder = PinkCardBorderLight,
        emptyCellBg = PinkCellEmptyLight,
        emptyCellText = PinkCellEmptyTextLight,
        navActiveBg = PinkNavActiveLight,
        navActiveFg = PinkNavActiveTextLight,
        navInactiveFg = PinkMutedText,
        navBg = Color.White,
        arrowPillBg = PinkArrowPillLight,
        arrowPillFg = PinkArrowPillIconLight,
        fabBg = Color(0xFF57313D),
        fabBorder = PinkBackgroundLight,
        headerChipBg = Color.White,
        headerIconTint = PinkAccentText,
        headerTitle = Color(0xFF3D1C26),
        headerSubtitle = PinkMutedText,
        selectedRing = PinkPrimary,
        divider = Color(0xFFF4F0F1),
        iconTopStart = Color(0xFF5F3240),
        iconTopEnd = Color(0xFF3B1D26),
        iconBarAccent = Color(0xFFD38CA1),
        iconPeg = Color(0xFFECD8DE)
    )
    AppThemeMode.LIGHT -> MoniiAccentPalette(
        isDark = false,
        isPink = false,
        heroStart = ForestHeroStart,
        heroMid = ForestMid,
        heroDeep = ForestDeep,
        heroGlow = Color(0xFF5C896E),
        heroPillDark = Color(0xFF1C2F25),
        heroSubText = Color(0xFFCDE0D2),
        primary = ForestPrimary,
        primarySoftBg = Color(0xFFEEF6EE),
        primarySoftText = ForestPrimary,
        cardBorder = CardBorderLight,
        headerBorder = HeaderBorderLight,
        subtleBg = SurfaceSubtleLight,
        subtleBorder = CardBorderLight,
        emptyCellBg = CellEmptyLight,
        emptyCellText = CellEmptyTextLight,
        navActiveBg = ForestNavActiveLight,
        navActiveFg = ForestNavActiveTextLight,
        navInactiveFg = Color(0xFF66766E),
        navBg = Color.White,
        arrowPillBg = ArrowPillLight,
        arrowPillFg = ArrowPillIconLight,
        fabBg = Color(0xFF365443),
        fabBorder = SageBackgroundLight,
        headerChipBg = Color.White,
        headerIconTint = Color(0xFF2B4337),
        headerTitle = Color(0xFF213A2D),
        headerSubtitle = Color(0xFF6F8278),
        selectedRing = Color(0xFF2C4A3B),
        divider = Color(0xFFF0F4F0),
        iconTopStart = Color(0xFF355C47),
        iconTopEnd = Color(0xFF1F392C),
        iconBarAccent = Color(0xFF8ED19C),
        iconPeg = Color(0xFFDCEBD9)
    )
}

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

private val PinkColors = lightColorScheme(
    primary = PinkPrimary,
    onPrimary = Color.White,
    primaryContainer = PinkNavActiveLight,
    onPrimaryContainer = PinkNavActiveTextLight,
    secondary = PinkMid,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECD8DE),
    onSecondaryContainer = Color(0xFF562634),
    background = PinkBackgroundLight,
    onBackground = Color(0xFF311B22),
    surface = CardLight,
    onSurface = Color(0xFF311B22),
    surfaceVariant = PinkSurfaceSubtleLight,
    onSurfaceVariant = PinkMutedText,
    outline = Color(0xFFE6DBDE),
    outlineVariant = PinkCardBorderLight,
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
    themeMode: AppThemeMode = if (darkTheme) AppThemeMode.DARK else AppThemeMode.LIGHT,
    content: @Composable () -> Unit
) {
    val scheme = when (themeMode) {
        AppThemeMode.DARK -> DarkColors
        AppThemeMode.PINK -> PinkColors
        AppThemeMode.LIGHT -> LightColors
    }
    CompositionLocalProvider(
        LocalIsDarkTheme provides themeMode.isDark,
        LocalAppThemeMode provides themeMode
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = MoniiTypography,
            content = content
        )
    }
}
