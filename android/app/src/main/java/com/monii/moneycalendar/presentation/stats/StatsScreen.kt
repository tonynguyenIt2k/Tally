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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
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
import com.monii.moneycalendar.util.categoryEmoji
import com.monii.moneycalendar.util.formatCompactVnd
import com.monii.moneycalendar.util.formatMonthLabel
import com.monii.moneycalendar.util.formatShortDate
import com.monii.moneycalendar.util.formatVnd

@Composable
fun StatsScreen(
    isDarkTheme: Boolean,
    hideAmounts: Boolean,
    viewModel: StatsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val cardBorder = if (isDarkTheme) DarkCardBorder else LightCardBorder
    val expenseAccent = if (isDarkTheme) ExpenseRedDark else ExpenseRed
    val incomeAccent = if (isDarkTheme) IncomeGreenDark else IncomeGreen

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + month switcher
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Thống kê", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                Text("Phân tích dòng tiền tháng", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                Text(formatMonthLabel(state.currentMonth), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                IconButton(onClick = { viewModel.shiftMonth(1) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "Tháng sau", modifier = Modifier.size(18.dp))
                }
            }
        }

        // Net balance hero
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        if (isDarkTheme) listOf(Color(0xFF284838), Color(0xFF1A2F24))
                        else listOf(Color(0xFF355946), ForestHeroDark)
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("CHÊNH LỆCH THU - CHI", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD6EDE0), letterSpacing = 0.6.sp)
                Text(formatVnd(state.netBalanceVnd, hideAmounts), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(10.dp)
                    ) {
                        Text("Thu nhập", fontSize = 11.sp, color = Color(0xFFA7F3D0))
                        Text(formatVnd(state.totalIncomeVnd, hideAmounts), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(10.dp)
                    ) {
                        Text("Chi tiêu (${state.budgetUsagePercent}%)", fontSize = 11.sp, color = Color(0xFFFECACA))
                        Text(formatVnd(state.totalExpenseVnd, hideAmounts), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        if (state.categories.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(22.dp))
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.PieChart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                    Text("Chưa có dữ liệu chi tiêu tháng này", style = MaterialTheme.typography.titleMedium)
                    Text("Thêm giao dịch ở tab Lịch hoặc nạp dữ liệu mẫu ở tab Cá nhân.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            // Donut Chart Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Tỷ trọng chi tiêu theo danh mục", style = MaterialTheme.typography.titleMedium)

                    Box(
                        modifier = Modifier.fillMaxWidth().height(180.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val total = state.totalExpenseVnd.coerceAtLeast(1L).toFloat()
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Canvas(modifier = Modifier.size(160.dp)) {
                            val strokeWidth = 28.dp.toPx()
                            drawArc(
                                color = trackColor,
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = strokeWidth)
                            )
                            var startAngle = -90f
                            state.categories.forEach { item ->
                                val sweep = (item.amountVnd / total) * 360f
                                drawArc(
                                    color = categoryColor(item.category.name),
                                    startAngle = startAngle,
                                    sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                                )
                                startAngle += sweep
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Tổng chi", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = if (hideAmounts) "••••" else formatCompactVnd(state.totalExpenseVnd),
                                fontSize = 20.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        state.categories.forEach { item ->
                            val color = categoryColor(item.category.name)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
                                        Text("${categoryEmoji(item.category)} ${item.category.labelVi}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                    Text(
                                        text = "${formatVnd(item.amountVnd, hideAmounts)} (${item.percent}%)",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Box(
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((item.percent / 100f).coerceIn(0.02f, 1f))
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Daily Bar Chart Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Biểu đồ chi tiêu theo ngày", style = MaterialTheme.typography.titleMedium)
                    val daysInMonth = state.currentMonth.lengthOfMonth()
                    val maxVal = (state.dailyExpenses.values.maxOrNull() ?: 1L).coerceAtLeast(1L).toFloat()
                    val barColor = if (isDarkTheme) Color(0xFF83C59B) else ForestPrimary
                    val emptyBarColor = MaterialTheme.colorScheme.surfaceVariant

                    Canvas(modifier = Modifier.fillMaxWidth().height(120.dp)) {
                        val gap = 2.dp.toPx()
                        val barWidth = ((size.width - gap * (daysInMonth - 1)) / daysInMonth).coerceAtLeast(2f)
                        for (day in 1..daysInMonth) {
                            val amount = state.dailyExpenses[day] ?: 0L
                            val x = (day - 1) * (barWidth + gap)
                            val ratio = (amount / maxVal).coerceIn(0f, 1f)
                            val h = if (amount > 0L) (size.height * ratio).coerceAtLeast(6.dp.toPx()) else 4.dp.toPx()
                            drawRoundRect(
                                color = if (amount > 0L) barColor else emptyBarColor,
                                topLeft = Offset(x, size.height - h),
                                size = Size(barWidth, h),
                                cornerRadius = CornerRadius(4f, 4f)
                            )
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Ngày 1", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Đỉnh: ${formatVnd(maxVal.toLong(), hideAmounts)}", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = incomeAccent)
                        Text("Ngày $daysInMonth", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            // Top 5 Expenses
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Khoản chi lớn nhất", style = MaterialTheme.typography.titleMedium)
                    state.topExpenses.forEach { tx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(categoryEmoji(tx.category), fontSize = 18.sp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tx.title, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${formatShortDate(tx.date)} · ${tx.category.labelVi}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text("-${formatVnd(tx.amountVnd, hideAmounts)}", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = expenseAccent)
                        }
                    }
                }
            }
        }
    }
}
