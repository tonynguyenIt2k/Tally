package com.monii.moneycalendar.presentation.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.domain.model.DaySpendingSummary
import com.monii.moneycalendar.presentation.theme.*
import java.text.NumberFormat
import java.time.LocalDate
import java.util.Locale

private val WEEKDAYS_VI = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

@Composable
fun CalendarScreen(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onOpenCameraQuickAdd: () -> Unit,
    onOpenVoiceQuickAdd: () -> Unit,
    viewModel: CalendarViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val summary = state.summary

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top bar: Tally brand + Dark mode + Month switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tally",
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Money Calendar",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleTheme,
                        modifier = Modifier.size(38.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
                    ) {
                        Icon(
                            imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                            contentDescription = "Chuyển giao diện"
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { viewModel.shiftMonth(-1) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Tháng trước")
                        }
                        Text(
                            text = "Thg ${state.currentMonth.monthValue}, ${state.currentMonth.year}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(onClick = { viewModel.shiftMonth(1) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Tháng sau")
                        }
                    }
                }
            }

            // Hero Forest Green Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF345443), ForestHeroDark)))
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "KHẢ DỰNG THÁNG",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFEAF3EC),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                    Text(
                        text = formatVnd(summary?.availableBalanceVnd ?: 0L),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = "Chi tiêu ở mức vừa phải. Đã dùng hết ${summary?.budgetUsagePercent ?: 0}% hạn mức...",
                        fontSize = 11.sp,
                        color = Color(0xFFEEF5F0),
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color(0xFF1C2F25).copy(alpha = 0.72f))
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Calendar Card
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        SummaryBox(
                            label = "CHI",
                            value = "-${formatVnd(summary?.totalExpenseVnd ?: 0L)}",
                            color = ExpenseRed,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryBox(
                            label = "THU",
                            value = "+${formatVnd(summary?.totalIncomeVnd ?: 0L)}",
                            color = IncomeGreen,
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
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f)
                            )
                        }
                    }

                    val firstDay = state.currentMonth.atDay(1)
                    val leadingBlanks = (firstDay.dayOfWeek.value + 6) % 7
                    val days: List<LocalDate?> = List(leadingBlanks) { null } +
                        (1..state.currentMonth.lengthOfMonth()).map { state.currentMonth.atDay(it) }

                    LazyVerticalGrid(
                        columns = GridCells.Fixed(7),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.heightIn(max = 310.dp)
                    ) {
                        items(days) { date ->
                            if (date == null) {
                                Spacer(modifier = Modifier.aspectRatio(1f))
                            } else {
                                DayCell(
                                    date = date,
                                    info = summary?.dailyMap?.get(date),
                                    isSelected = date == state.selectedDate,
                                    onClick = { viewModel.selectDate(date) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Dual Floating Action Buttons (Camera & Mic)
        Column(
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FloatingActionButton(
                onClick = onOpenCameraQuickAdd,
                shape = CircleShape,
                containerColor = ForestPrimary,
                contentColor = Color.White,
                modifier = Modifier.size(50.dp)
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = "Chụp hóa đơn")
            }
            FloatingActionButton(
                onClick = onOpenVoiceQuickAdd,
                shape = CircleShape,
                containerColor = ForestPrimary,
                contentColor = Color.White,
                modifier = Modifier.size(50.dp)
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Ghi bằng giọng nói")
            }
        }
    }
}

@Composable
private fun SummaryBox(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(12.dp)
    ) {
        Text(text = label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
        Spacer(modifier = Modifier.height(4.dp))
        Text(text = value, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = color)
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    info: DaySpendingSummary?,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val expense = info?.expenseVnd ?: 0L
    val bgColor = when {
        expense == 0L -> MaterialTheme.colorScheme.surfaceVariant
        expense < 100_000L -> SageContainer
        expense <= 500_000L -> PeachMedium
        else -> RoseHigh
    }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(13.dp))
            .background(bgColor)
            .then(
                if (isSelected) Modifier.border(2.5.dp, ForestPrimary, RoundedCornerShape(13.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(4.dp)
    ) {
        if (expense > 0L) {
            Text(
                text = formatCompactVnd(expense),
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold,
                color = ForestPrimary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.92f))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            )
        }
        Text(
            text = date.dayOfMonth.toString(),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(if (expense > 0L) Alignment.BottomStart else Alignment.Center)
        )
    }
}

private fun formatVnd(amount: Long): String {
    val nf = NumberFormat.getNumberInstance(Locale("vi", "VN"))
    return "${nf.format(amount)} ₫"
}

private fun formatCompactVnd(amount: Long): String = when {
    amount >= 1_000_000L -> "${amount / 1_000_000L}M"
    amount >= 1_000L -> "${amount / 1_000L}k"
    else -> amount.toString()
}
