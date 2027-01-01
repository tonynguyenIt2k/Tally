package com.monii.moneycalendar.presentation.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.DaySpendingSummary
import com.monii.moneycalendar.presentation.components.MealPhotoArtwork
import com.monii.moneycalendar.presentation.components.MoniiMascot
import com.monii.moneycalendar.presentation.profile.SponsoredAdBannerCard
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.LocalAppLanguage
import com.monii.moneycalendar.util.displayLabel
import com.monii.moneycalendar.util.formatCompactVnd
import com.monii.moneycalendar.util.formatFullDateByLang
import com.monii.moneycalendar.util.formatVnd
import com.monii.moneycalendar.util.tr
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

private val WEEKDAYS_VI = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
private val WEEKDAYS_EN = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")

enum class BalanceMode {
    AVAILABLE,
    REMAINING_BUDGET,
    NET_SAVING
}

@Composable
fun CalendarScreen(
    currentMonth: YearMonth,
    selectedDate: LocalDate,
    isDarkTheme: Boolean,
    onSelectDate: (LocalDate) -> Unit,
    onOpenDayDetail: (LocalDate) -> Unit,
    onOpenGallery: () -> Unit,
    onOpenBillsTab: () -> Unit,
    hasVipAccess: Boolean = true,
    onOpenVip: () -> Unit = {},
    viewModel: CalendarViewModel = hiltViewModel(),
    extrasViewModel: CalendarExtrasViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extras by extrasViewModel.extrasState.collectAsStateWithLifecycle()

    LaunchedEffect(currentMonth) {
        extrasViewModel.setMonth(currentMonth)
        if (state.currentMonth != currentMonth) {
            val diff = (currentMonth.year - state.currentMonth.year) * 12L +
                (currentMonth.monthValue - state.currentMonth.monthValue)
            viewModel.shiftMonth(diff)
        }
    }

    LaunchedEffect(selectedDate) {
        if (state.selectedDate != selectedDate) {
            viewModel.selectDate(selectedDate)
        }
    }

    var balanceMode by remember { mutableStateOf(BalanceMode.AVAILABLE) }
    val cycleBalance = {
        balanceMode = when (balanceMode) {
            BalanceMode.AVAILABLE -> BalanceMode.REMAINING_BUDGET
            BalanceMode.REMAINING_BUDGET -> BalanceMode.NET_SAVING
            BalanceMode.NET_SAVING -> BalanceMode.AVAILABLE
        }
    }

    val summary = state.summary
    val settings = extras.settings
    val totalIncome = summary?.totalIncomeVnd ?: 0L
    val totalExpense = summary?.totalExpenseVnd ?: 0L
    val availableBalance = totalIncome - totalExpense
    val remainingBudget = settings.monthlyLimitVnd - totalExpense
    val usagePct = summary?.budgetUsagePercent ?: 0
    val photoCount = summary?.photoCount ?: 0

    val (balanceLabel, balanceValue) = when (balanceMode) {
        BalanceMode.REMAINING_BUDGET -> tr("HẠN MỨC CÒN LẠI", "REMAINING BUDGET") to remainingBudget
        BalanceMode.NET_SAVING -> tr("TIẾT KIỆM THÁNG", "NET SAVINGS") to maxOf(0L, availableBalance)
        BalanceMode.AVAILABLE -> tr("KHẢ DỤNG THÁNG", "MONTHLY AVAILABLE") to availableBalance
    }

    val insightText = when {
        totalExpense == 0L -> tr("Chưa có chi tiêu trong tháng này. Bắt đầu ghi ngay!", "No expenses this month yet. Start logging!")
        usagePct <= 40 -> tr("Chi tiêu ở mức vừa phải. Đã dùng hết ${usagePct}% hạn mức...", "Moderate spending. ${usagePct}% of budget used...")
        usagePct <= 75 -> tr("Cân đối tốt! Đã dùng ${usagePct}% hạn mức tháng này.", "Well balanced! ${usagePct}% of budget used.")
        usagePct <= 100 -> tr("Sắp chạm hạn mức! Đã dùng ${usagePct}% ngân sách.", "Near limit! ${usagePct}% of budget used.")
        else -> tr("Đã vượt hạn mức (${usagePct}%). Hãy rà soát các khoản lớn.", "Over budget (${usagePct}%). Review large expenses.")
    }

    val upcomingBills = remember(extras.bills) {
        extras.bills.filter { !it.isPaid }.sortedBy { it.dueDate }.take(3)
    }

    val palette = currentMoniiPalette()
    val cardBg = MaterialTheme.colorScheme.surface
    val cardBorder = palette.cardBorder
    val subtleBg = palette.subtleBg
    val subtleBorder = palette.subtleBorder
    val expenseColor = if (isDarkTheme) ExpenseRedDark else ExpenseRed
    val incomeColor = if (isDarkTheme) IncomeGreenDark else IncomeGreen

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Balance Card with MoniiMascot
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = if (isDarkTheme) 4.dp else 12.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = palette.heroDeep.copy(alpha = 0.35f),
                    spotColor = palette.heroDeep.copy(alpha = 0.35f)
                )
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(palette.heroStart, palette.heroMid, palette.heroDeep)
                    )
                )
        ) {
            // Subtle radial glow top-right
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 24.dp, y = (-24).dp)
                    .size(140.dp)
                    .clip(CircleShape)
                    .background(palette.heroGlow.copy(alpha = 0.25f))
            )

            // Mascot overlapping bottom-right inside card
            MoniiMascot(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = (-2).dp)
                    .size(width = 122.dp, height = 116.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 96.dp)) {
                        // Label pill button
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.15f))
                                .clickable(onClick = cycleBalance)
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = Color(0xFFEBF4EE), modifier = Modifier.size(12.dp))
                            Text(
                                text = balanceLabel,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFEBF4EE),
                                letterSpacing = 0.5.sp,
                                maxLines = 1
                            )
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color(0xFFEBF4EE).copy(alpha = 0.85f), modifier = Modifier.size(12.dp))
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        val formattedNum = formatVnd(abs(balanceValue)).removeSuffix(" ₫")
                        val prefix = if (balanceValue < 0) "-" else ""
                        Text(
                            text = buildAnnotatedString {
                                withStyle(SpanStyle(fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)) {
                                    append("$prefix$formattedNum ")
                                }
                                withStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFFE6F1E9), textDecoration = TextDecoration.Underline)) {
                                    append("₫")
                                }
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.15f))
                            .clickable(onClick = cycleBalance),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = "Đổi số dư", tint = Color(0xFFE6F1E9), modifier = Modifier.size(17.dp))
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Translucent Insight pill bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .clip(CircleShape)
                        .background(palette.heroPillDark.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.1f), CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = Color(0xFFF6D66E), modifier = Modifier.size(14.dp))
                    Text(
                        text = insightText,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFFEEF5F0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Section header: LỊCH TÀI CHÍNH + 5 Ảnh button
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = FlameCoral, modifier = Modifier.size(17.dp))
                Text(
                    text = tr("LỊCH TÀI CHÍNH", "MONEY CALENDAR"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(palette.headerChipBg)
                    .border(1.dp, palette.headerBorder, CircleShape)
                    .clickable(onClick = onOpenGallery)
                    .padding(horizontal = 12.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = palette.primarySoftText, modifier = Modifier.size(14.dp))
                Text(
                    text = "$photoCount ${tr("Ảnh", "Photos")}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primarySoftText
                )
            }
        }

        // Main Calendar Card
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = cardBg,
            shadowElevation = if (isDarkTheme) 0.dp else 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cardBorder, RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // CHI / THU boxes
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryMiniBox(
                        label = tr("CHI", "OUT"),
                        amount = "${if (totalExpense > 0) "-" else ""}${formatVnd(totalExpense)}",
                        isExpense = true,
                        accent = expenseColor,
                        bg = subtleBg,
                        border = subtleBorder,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMiniBox(
                        label = tr("THU", "IN"),
                        amount = "${if (totalIncome > 0) "+" else ""}${formatVnd(totalIncome)}",
                        isExpense = false,
                        accent = incomeColor,
                        bg = subtleBg,
                        border = subtleBorder,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Weekday headers
                val weekdays = if (LocalAppLanguage.current.isEn) WEEKDAYS_EN else WEEKDAYS_VI
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdays.forEach { day ->
                        Text(
                            text = day,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFF8CA296) else Color(0xFF7C8B83)
                        )
                    }
                }

                // 7-column grid (matching exact cells & circular photos!)
                val firstDay = currentMonth.atDay(1)
                val leadingBlanks = (firstDay.dayOfWeek.value + 6) % 7
                val days: List<LocalDate?> = List(leadingBlanks) { null } +
                    (1..currentMonth.lengthOfMonth()).map { currentMonth.atDay(it) }
                val weeks = days.chunked(7)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    weeks.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            for (col in 0 until 7) {
                                val date = week.getOrNull(col)
                                if (date == null) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(0.97f))
                                } else {
                                    CalendarDayCell(
                                        date = date,
                                        info = summary?.dailyMap?.get(date),
                                        isSelected = date == selectedDate,
                                        isDarkTheme = isDarkTheme,
                                        lowThreshold = settings.lowThresholdVnd,
                                        highThreshold = settings.highThresholdVnd,
                                        onClick = {
                                            onSelectDate(date)
                                            onOpenDayDetail(date)
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Legend Row
                HorizontalDivider(color = palette.divider)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr("Mức chi tiêu: ", "Spend level: "), fontSize = 10.5.sp, fontWeight = FontWeight.Medium, color = if (isDarkTheme) Color(0xFF96ABA0) else Color(0xFF6B7A72))
                    Spacer(modifier = Modifier.width(4.dp))
                    LegendPill(
                        dot = Color(0xFF3A7D52),
                        bg = if (isDarkTheme) Color(0xFF284233) else Color(0xFFDCEBD9),
                        fg = if (isDarkTheme) Color(0xFFA8DFBA) else Color(0xFF28543A),
                        text = "<${formatCompactVnd(settings.lowThresholdVnd)}"
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    LegendPill(
                        dot = Color(0xFFD97706),
                        bg = if (isDarkTheme) Color(0xFF4F3523) else Color(0xFFFFE6CF),
                        fg = if (isDarkTheme) Color(0xFFFCD34D) else Color(0xFFB45309),
                        text = "${formatCompactVnd(settings.lowThresholdVnd)}–${formatCompactVnd(settings.highThresholdVnd)}"
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    LegendPill(
                        dot = Color(0xFFE11D48),
                        bg = if (isDarkTheme) Color(0xFF522734) else Color(0xFFFFDDE4),
                        fg = if (isDarkTheme) Color(0xFFFDA4AF) else Color(0xFFBE123C),
                        text = ">${formatCompactVnd(settings.highThresholdVnd)}"
                    )
                }
            }
        }

        // Upcoming Bills Section
        Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.EventAvailable, contentDescription = null, tint = BillBlue, modifier = Modifier.size(17.dp))
                    Text(
                        text = tr("HÓA ĐƠN SẮP ĐẾN HẠN", "UPCOMING BILLS"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.9.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = tr("Xem tất cả", "See all"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = palette.primarySoftText,
                    modifier = Modifier.clickable(onClick = onOpenBillsTab)
                )
            }

            if (upcomingBills.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = cardBg,
                    modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                ) {
                    Text(
                        text = tr("Tuyệt vời! Bạn đã thanh toán hết hóa đơn tháng này.", "All caught up! No unpaid bills this month."),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(18.dp)
                    )
                }
            } else {
                upcomingBills.forEach { bill ->
                    UpcomingBillRow(
                        bill = bill,
                        isDarkTheme = isDarkTheme,
                        cardBorder = cardBorder,
                        onMarkPaid = { extrasViewModel.toggleBillPaid(bill) }
                    )
                }
            }
        }

        if (!hasVipAccess) {
            SponsoredAdBannerCard(
                themeMode = LocalAppThemeMode.current,
                onUpgradeClick = onOpenVip
            )
        }
    }
}

@Composable
private fun SummaryMiniBox(
    label: String,
    amount: String,
    isExpense: Boolean,
    accent: Color,
    bg: Color,
    border: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(1.dp, border, RoundedCornerShape(18.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(
                imageVector = if (isExpense) Icons.Rounded.NorthEast else Icons.Rounded.SouthWest,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = amount,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CalendarDayCell(
    date: LocalDate,
    info: DaySpendingSummary?,
    isSelected: Boolean,
    isDarkTheme: Boolean,
    lowThreshold: Long,
    highThreshold: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val expense = info?.expenseVnd ?: 0L
    val hasPhoto = !info?.photoUri.isNullOrBlank()
    val isLow = expense > 0L && expense < lowThreshold
    val isMid = expense >= lowThreshold && expense <= highThreshold
    val isHigh = expense > highThreshold
    val compact = if (expense > 0L) formatCompactVnd(expense) else ""

    val palette = currentMoniiPalette()
    val cellBg = when {
        hasPhoto -> Color.Transparent
        isLow -> if (isDarkTheme) HeatLowDark else HeatLowLight
        isMid -> if (isDarkTheme) HeatMidDark else HeatMidLight
        isHigh -> if (isDarkTheme) HeatHighDark else HeatHighLight
        else -> palette.emptyCellBg
    }
    val dayTextColor = when {
        hasPhoto -> Color.White
        isLow -> if (isDarkTheme) HeatLowTextDark else HeatLowTextLight
        isMid -> if (isDarkTheme) HeatMidTextDark else HeatMidTextLight
        isHigh -> if (isDarkTheme) HeatHighTextDark else HeatHighTextLight
        else -> palette.emptyCellText
    }
    val badgeTextColor = when {
        hasPhoto -> Color(0xFF1E3B2B)
        isHigh -> if (isDarkTheme) HeatHighBadgeDark else HeatHighBadgeLight
        isMid -> if (isDarkTheme) HeatMidBadgeDark else HeatMidBadgeLight
        else -> if (isDarkTheme) HeatLowBadgeDark else HeatLowBadgeLight
    }
    val shape = if (hasPhoto) CircleShape else RoundedCornerShape(13.dp)
    val ringColor = palette.selectedRing

    Box(
        modifier = modifier
            .aspectRatio(0.97f)
            .then(
                if (isSelected) Modifier
                    .border(2.5.dp, ringColor, shape)
                    .padding(2.dp)
                else Modifier
            )
            .clip(shape)
            .background(cellBg)
            .clickable(onClick = onClick)
    ) {
        if (hasPhoto) {
            MealPhotoArtwork(
                photoUri = info?.photoUri,
                contentDescription = "Ảnh ngày ${date.dayOfMonth}",
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.55f))
                        )
                    )
            )
            Text(
                text = date.dayOfMonth.toString(),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 6.dp, bottom = 4.dp)
            )
            if (compact.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 3.dp, end = 2.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.95f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(compact, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1E3B2B), maxLines = 1)
                }
            }
        } else if (expense > 0L) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 3.dp, end = 3.dp, start = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (info?.hasBill == true) {
                    Box(
                        modifier = Modifier
                            .size(13.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (isDarkTheme) BillChipBgDark else BillChipBgLight),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Description,
                            contentDescription = "Hóa đơn",
                            tint = if (isDarkTheme) BillChipIconDark else BillChipIconLight,
                            modifier = Modifier.size(9.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isDarkTheme) Color(0xFF131C18).copy(alpha = 0.9f) else Color.White.copy(alpha = 0.95f))
                        .padding(horizontal = 4.dp, vertical = 1.dp)
                ) {
                    Text(compact, fontSize = 8.sp, fontWeight = FontWeight.ExtraBold, color = badgeTextColor, maxLines = 1)
                }
            }
            Text(
                text = date.dayOfMonth.toString(),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = dayTextColor,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 5.dp, bottom = 4.dp)
            )
        } else {
            Text(
                text = date.dayOfMonth.toString(),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = dayTextColor,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }
}

@Composable
private fun LegendPill(dot: Color, bg: Color, fg: Color, text: String) {
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(modifier = Modifier.size(5.dp).clip(CircleShape).background(dot))
        Text(text, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
    }
}

@Composable
private fun UpcomingBillRow(
    bill: Bill,
    isDarkTheme: Boolean,
    cardBorder: Color,
    onMarkPaid: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(20.dp))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(bill.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val lang = LocalAppLanguage.current
                Text(
                    text = "${tr("Hạn", "Due")} ${formatFullDateByLang(bill.dueDate, lang)} · ${bill.category.displayLabel(lang)}",
                    fontSize = 11.sp,
                    color = if (isDarkTheme) Color(0xFF94AA9E) else Color(0xFF73847B),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(formatVnd(bill.amountVnd), fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                val palette = currentMoniiPalette()
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .border(1.dp, palette.headerBorder, CircleShape)
                        .clickable(onClick = onMarkPaid),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Check,
                        contentDescription = "Đánh dấu đã trả",
                        tint = palette.primarySoftText,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
