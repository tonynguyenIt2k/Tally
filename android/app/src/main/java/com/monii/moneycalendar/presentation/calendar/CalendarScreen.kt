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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.domain.model.DaySpendingSummary
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.categoryEmoji
import com.monii.moneycalendar.util.formatCompactVnd
import com.monii.moneycalendar.util.formatFullDate
import com.monii.moneycalendar.util.formatMonthLabel
import com.monii.moneycalendar.util.formatShortDate
import com.monii.moneycalendar.util.formatSignedVnd
import com.monii.moneycalendar.util.formatVnd
import java.time.LocalDate

private val WEEKDAYS_VI = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

@Composable
fun CalendarScreen(
    isDarkTheme: Boolean,
    hideAmounts: Boolean,
    onToggleTheme: () -> Unit,
    onToggleHideAmounts: () -> Unit,
    viewModel: CalendarViewModel = hiltViewModel(),
    extrasViewModel: CalendarExtrasViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extras by extrasViewModel.extrasState.collectAsStateWithLifecycle()
    val summary = state.summary
    val settings = extras.settings

    LaunchedEffect(state.currentMonth) {
        extrasViewModel.setMonth(state.currentMonth)
    }

    var sheetMode by remember { mutableStateOf<QuickAddMode?>(null) }
    var deleteCandidate by remember { mutableStateOf<Transaction?>(null) }

    val selectedDayTransactions = remember(extras.transactions, state.selectedDate) {
        extras.transactions.filter { it.date == state.selectedDate }
    }
    val selectedDayExpense = remember(selectedDayTransactions) {
        selectedDayTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountVnd }
    }
    val selectedDayIncome = remember(selectedDayTransactions) {
        selectedDayTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amountVnd }
    }

    val usagePct = summary?.budgetUsagePercent ?: 0
    val totalExpense = summary?.totalExpenseVnd ?: 0L
    val totalIncome = summary?.totalIncomeVnd ?: 0L
    val available = summary?.availableBalanceVnd ?: 0L
    val monthlyLimit = summary?.monthlyLimitVnd ?: settings.monthlyLimitVnd

    val statusText = when {
        totalExpense == 0L && totalIncome == 0L -> "Chưa có giao dịch tháng này"
        usagePct >= 100 -> "Đã vượt hạn mức (${usagePct}%). Hãy cân nhắc chi tiêu"
        usagePct >= 80 -> "Sắp chạm hạn mức · Đã dùng ${usagePct}%"
        else -> "Đã dùng ${usagePct}% hạn mức · Còn ${formatVnd((monthlyLimit - totalExpense).coerceAtLeast(0L), hideAmounts)}"
    }

    val expenseAccent = if (isDarkTheme) ExpenseRedDark else ExpenseRed
    val incomeAccent = if (isDarkTheme) IncomeGreenDark else IncomeGreen
    val cardBorder = if (isDarkTheme) DarkCardBorder else LightCardBorder

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Top header bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tally",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1
                )
                Text(
                    text = "Money Calendar",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }

            IconButton(
                onClick = onToggleTheme,
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, cardBorder, CircleShape)
            ) {
                Icon(
                    imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                    contentDescription = "Chuyển giao diện",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(19.dp)
                )
            }

            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, cardBorder, CircleShape)
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.shiftMonth(-1) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "Tháng trước", modifier = Modifier.size(18.dp))
                }
                Text(
                    text = formatMonthLabel(state.currentMonth),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                IconButton(onClick = { viewModel.shiftMonth(1) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Tháng sau", modifier = Modifier.size(18.dp))
                }
            }
        }

        // Hero Balance Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(
                    Brush.linearGradient(
                        if (isDarkTheme) listOf(Color(0xFF284838), Color(0xFF1A2F24))
                        else listOf(Color(0xFF355946), ForestHeroDark)
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "KHẢ DỤNG THÁNG",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEAF5ED),
                        letterSpacing = 0.6.sp,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                    IconButton(
                        onClick = onToggleHideAmounts,
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = if (hideAmounts) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = "Ẩn/hiện số tiền",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }

                Text(
                    text = formatVnd(available, hideAmounts),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    letterSpacing = (-0.5).sp
                )

                // Budget progress bar
                val progress = (usagePct / 100f).coerceIn(0f, 1f)
                val barColor = when {
                    usagePct >= 100 -> Color(0xFFFCA5A5)
                    usagePct >= 80 -> Color(0xFFFCD34D)
                    else -> Color(0xFF9DE3B3)
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.18f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(progress)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .background(barColor)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Hạn mức: ${formatVnd(monthlyLimit, hideAmounts)}",
                            fontSize = 11.sp,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Text(
                            text = "${usagePct}%",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = barColor
                        )
                    }
                }

                Text(
                    text = statusText,
                    fontSize = 12.sp,
                    color = Color(0xFFF0F7F2),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF13221A).copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        // Calendar Card (non-overlapping grid!)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    SummaryMiniCard(
                        label = "CHI",
                        value = formatSignedVnd(totalExpense, isIncome = false, hideAmount = hideAmounts),
                        accent = expenseAccent,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryMiniCard(
                        label = "THU",
                        value = formatSignedVnd(totalIncome, isIncome = true, hideAmount = hideAmounts),
                        accent = incomeAccent,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(modifier = Modifier.fillMaxWidth()) {
                    WEEKDAYS_VI.forEach { day ->
                        Text(
                            text = day,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                val firstDay = state.currentMonth.atDay(1)
                val leadingBlanks = (firstDay.dayOfWeek.value + 6) % 7
                val days: List<LocalDate?> = List(leadingBlanks) { null } +
                    (1..state.currentMonth.lengthOfMonth()).map { state.currentMonth.atDay(it) }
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
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(0.95f))
                                } else {
                                    DayCell(
                                        date = date,
                                        info = summary?.dailyMap?.get(date),
                                        isSelected = date == state.selectedDate,
                                        isDarkTheme = isDarkTheme,
                                        lowThreshold = settings.lowThresholdVnd,
                                        highThreshold = settings.highThresholdVnd,
                                        hideAmounts = hideAmounts,
                                        onClick = { viewModel.selectDate(date) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Heatmap legend
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LegendDot(color = if (isDarkTheme) HeatLowDark else SageContainer, label = "< ${formatCompactVnd(settings.lowThresholdVnd)}")
                    LegendDot(color = if (isDarkTheme) HeatMedDark else PeachMedium, label = "Vừa")
                    LegendDot(color = if (isDarkTheme) HeatHighDark else RoseHigh, label = "> ${formatCompactVnd(settings.highThresholdVnd)}")
                    Spacer(modifier = Modifier.weight(1f))
                    LegendDot(color = if (isDarkTheme) AmberWarningDark else AmberWarning, label = "Hóa đơn")
                }
            }
        }

        // Dedicated Quick-Add Action Row (NEVER overlaps the calendar!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = { sheetMode = QuickAddMode.MANUAL },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                modifier = Modifier.weight(1.3f)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Ghi mới", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            }
            QuickActionTile(
                icon = Icons.Rounded.CameraAlt,
                label = "Chụp HĐ",
                onClick = { sheetMode = QuickAddMode.CAMERA },
                borderColor = cardBorder,
                modifier = Modifier.weight(1f)
            )
            QuickActionTile(
                icon = Icons.Rounded.Mic,
                label = "Giọng nói",
                onClick = { sheetMode = QuickAddMode.VOICE },
                borderColor = cardBorder,
                modifier = Modifier.weight(1f)
            )
        }

        // Selected Day Transactions Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Ngày ${formatShortDate(state.selectedDate)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = formatFullDate(state.selectedDate),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (selectedDayIncome > 0L) {
                            Text(
                                text = formatSignedVnd(selectedDayIncome, true, hideAmounts),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = incomeAccent
                            )
                        }
                        if (selectedDayExpense > 0L) {
                            Text(
                                text = formatSignedVnd(selectedDayExpense, false, hideAmounts),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = expenseAccent
                            )
                        }
                    }
                }

                if (selectedDayTransactions.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(vertical = 18.dp, horizontal = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Chưa có giao dịch nào trong ngày này",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { sheetMode = QuickAddMode.MANUAL }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Thêm giao dịch", fontWeight = FontWeight.Bold)
                            }
                            if (extras.transactions.isEmpty()) {
                                TextButton(onClick = { extrasViewModel.seedSampleData() }) {
                                    Text("Nạp dữ liệu mẫu", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedDayTransactions.forEach { tx ->
                            TransactionRowItem(
                                tx = tx,
                                hideAmounts = hideAmounts,
                                incomeColor = incomeAccent,
                                expenseColor = expenseAccent,
                                onDelete = { deleteCandidate = tx }
                            )
                        }
                    }
                }
            }
        }

        // Bottom spacer so content never sits behind floating bottom bar
        Spacer(modifier = Modifier.height(6.dp))
    }

    sheetMode?.let { mode ->
        TransactionEditorSheet(
            initialDate = state.selectedDate,
            initialMode = mode,
            onDismiss = { sheetMode = null },
            onSave = { tx ->
                viewModel.addTransaction(tx)
                if (tx.date != state.selectedDate) {
                    viewModel.selectDate(tx.date)
                }
                sheetMode = null
            }
        )
    }

    deleteCandidate?.let { tx ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Xóa giao dịch?", fontWeight = FontWeight.Bold) },
            text = { Text("Bạn muốn xóa \"${tx.title}\" (${formatVnd(tx.amountVnd)})?") },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Hủy") } },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteTransaction(tx.id)
                        deleteCandidate = null
                    }
                ) {
                    Text("Xóa", color = expenseAccent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun SummaryMiniCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(text = label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = accent, letterSpacing = 0.5.sp)
        Spacer(modifier = Modifier.height(3.dp))
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    info: DaySpendingSummary?,
    isSelected: Boolean,
    isDarkTheme: Boolean,
    lowThreshold: Long,
    highThreshold: Long,
    hideAmounts: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val expense = info?.expenseVnd ?: 0L
    val income = info?.incomeVnd ?: 0L
    val bgColor = when {
        expense == 0L -> MaterialTheme.colorScheme.surfaceVariant
        expense < lowThreshold -> if (isDarkTheme) HeatLowDark else SageContainer
        expense <= highThreshold -> if (isDarkTheme) HeatMedDark else PeachMedium
        else -> if (isDarkTheme) HeatHighDark else RoseHigh
    }
    val textColor = when {
        isDarkTheme -> Color(0xFFEBF4EE)
        else -> Color(0xFF1A2D23)
    }
    val amountColor = when {
        expense > highThreshold -> if (isDarkTheme) Color(0xFFFFB4C4) else Color(0xFF9F1239)
        expense >= lowThreshold -> if (isDarkTheme) Color(0xFFFCD9A8) else Color(0xFF9A3412)
        else -> if (isDarkTheme) Color(0xFF9AE6B4) else ForestPrimary
    }

    Box(
        modifier = modifier
            .aspectRatio(0.95f)
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = if (isSelected) MaterialTheme.colorScheme.primary
                else if (isDarkTheme) Color.White.copy(alpha = 0.06f)
                else Color.Black.copy(alpha = 0.03f),
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 3.dp, vertical = 4.dp)
    ) {
        Text(
            text = date.dayOfMonth.toString(),
            fontSize = 11.sp,
            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.align(
                if (expense > 0L || income > 0L) Alignment.TopStart else Alignment.Center
            )
        )

        if (info?.hasBill == true) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(if (isDarkTheme) AmberWarningDark else AmberWarning)
            )
        }

        if (expense > 0L && !hideAmounts) {
            Text(
                text = formatCompactVnd(expense),
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                color = amountColor,
                maxLines = 1,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        } else if (income > 0L && !hideAmounts) {
            Text(
                text = "+${formatCompactVnd(income)}",
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = if (isDarkTheme) IncomeGreenDark else IncomeGreen,
                maxLines = 1,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    borderColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun TransactionRowItem(
    tx: Transaction,
    hideAmounts: Boolean,
    incomeColor: Color,
    expenseColor: Color,
    onDelete: () -> Unit
) {
    val isIncome = tx.type == TransactionType.INCOME
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Text(categoryEmoji(tx.category), fontSize = 18.sp)
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tx.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subtitle = buildString {
                append(tx.category.labelVi)
                if (!tx.note.isNullOrBlank()) append(" · ${tx.note}")
                if (!tx.photoUri.isNullOrBlank()) append(" · 📎")
            }
            Text(
                text = subtitle,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Text(
            text = formatSignedVnd(tx.amountVnd, isIncome, hideAmounts),
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (isIncome) incomeColor else expenseColor
        )

        IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
            Icon(
                Icons.Rounded.DeleteOutline,
                contentDescription = "Xóa",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
