package com.monii.moneycalendar.presentation.stats

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.formatCompactVnd
import com.monii.moneycalendar.util.formatVnd
import java.time.YearMonth

@Composable
fun StatsScreen(
    currentMonth: YearMonth,
    isDarkTheme: Boolean,
    viewModel: StatsViewModel = hiltViewModel()
) {
    LaunchedEffect(currentMonth) {
        viewModel.setMonth(currentMonth)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cardBorder = if (isDarkTheme) CardBorderDark else CardBorderLight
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
        // KPI Duo
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.weight(1f).border(1.dp, cardBorder, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.TrendingDown, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(15.dp))
                        Text("Tổng chi tiêu", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isDarkTheme) Color(0xFF94AA9E) else Color(0xFF6A7B72))
                    }
                    Text(formatVnd(state.totalExpenseVnd), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = expenseColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("TB ${formatCompactVnd(state.avgPerActiveDayVnd)} / ngày có chi", fontSize = 10.5.sp, color = if (isDarkTheme) Color(0xFF8CA296) else Color(0xFF788A81))
                }
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.weight(1f).border(1.dp, cardBorder, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = IncomeGreen, modifier = Modifier.size(15.dp))
                        Text("Tổng thu nhập", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isDarkTheme) Color(0xFF94AA9E) else Color(0xFF6A7B72))
                    }
                    Text(formatVnd(state.totalIncomeVnd), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = incomeColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("Tiết kiệm ${state.savingPercent}%", fontSize = 10.5.sp, color = if (isDarkTheme) Color(0xFF8CA296) else Color(0xFF788A81))
                }
            }
        }

        // Category Donut Breakdown Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Cơ cấu chi theo danh mục", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)

                if (state.categories.isEmpty()) {
                    Text(
                        text = "Chưa có dữ liệu chi tiêu tháng này.",
                        fontSize = 12.sp,
                        color = Color(0xFF7A8C83),
                        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp)
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(modifier = Modifier.size(132.dp), contentAlignment = Alignment.Center) {
                            val total = state.totalExpenseVnd.coerceAtLeast(1L).toFloat()
                            val trackColor = if (isDarkTheme) Color(0xFF25332C) else Color(0xFFEEF3EE)
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 18.dp.toPx()
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth)
                                )
                                var startAngle = -90f
                                state.categories.forEach { cat ->
                                    val sweep = (cat.amountVnd / total) * 360f
                                    drawArc(
                                        color = categoryColor(cat.category.name),
                                        startAngle = startAngle,
                                        sweepAngle = sweep.coerceAtLeast(1f),
                                        useCenter = false,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                    )
                                    startAngle += sweep
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Tổng chi", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (isDarkTheme) Color(0xFF94AA9E) else Color(0xFF7A8C83))
                                Text(formatCompactVnd(state.totalExpenseVnd), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            state.categories.take(5).forEach { cat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f).padding(end = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(categoryColor(cat.category.name)))
                                        Text(
                                            text = cat.category.labelVi,
                                            fontSize = 12.sp,
                                            color = if (isDarkTheme) Color(0xFFD9E7DF) else Color(0xFF31443A),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text("${cat.percent}%", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Top Spending Days
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Top ngày chi tiêu cao nhất", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)

                if (state.topDays.isEmpty()) {
                    Text("Không có dữ liệu.", fontSize = 12.sp, color = Color(0xFF7A8C83))
                } else {
                    state.topDays.forEach { item ->
                        val ratio = (item.amountVnd.toFloat() / state.maxDayVnd.toFloat()).coerceIn(0.08f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "Ngày ${item.dayOfMonth}/${currentMonth.monthValue}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkTheme) Color(0xFFD9E7DF) else Color(0xFF31443A)
                                )
                                Text(
                                    text = formatVnd(item.amountVnd),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(if (isDarkTheme) Color(0xFF25332C) else Color(0xFFEDF3EE))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(ratio)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(if (isDarkTheme) Color(0xFF6AB084) else Color(0xFF3A6B4E))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
