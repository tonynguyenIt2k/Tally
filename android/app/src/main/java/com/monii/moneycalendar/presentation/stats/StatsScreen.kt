package com.monii.moneycalendar.presentation.stats

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.presentation.components.SwipeableTransactionRow
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.AppLanguage
import com.monii.moneycalendar.util.LocalAppLanguage
import com.monii.moneycalendar.util.TransactionLocationStore
import com.monii.moneycalendar.util.dayOfWeekByLang
import com.monii.moneycalendar.util.displayLabel
import com.monii.moneycalendar.util.formatCompactVnd
import com.monii.moneycalendar.util.formatVnd
import com.monii.moneycalendar.util.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

private enum class StatsSubTab(val labelVi: String, val labelEn: String) {
    CATEGORY("Danh mục", "Categories"),
    CALENDAR("Lịch", "Calendar"),
    MAP("Bản đồ", "Map");

    fun label(lang: AppLanguage): String = if (lang.isEn) labelEn else labelVi
}

@Composable
fun StatsScreen(
    currentMonth: YearMonth,
    isDarkTheme: Boolean,
    viewModel: StatsViewModel = hiltViewModel(),
    onMapTabVisibilityChanged: (Boolean) -> Unit = {},
    onEditTransaction: (Transaction) -> Unit = {},
    onDeleteTransaction: (String) -> Unit = {}
) {
    LaunchedEffect(currentMonth) {
        viewModel.setMonth(currentMonth)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var activeSubTab by remember { mutableStateOf(StatsSubTab.CATEGORY) }
    var selectedCategory by remember { mutableStateOf<TransactionCategory?>(null) }
    var metaVersion by remember { mutableIntStateOf(0) }

    LaunchedEffect(activeSubTab) {
        onMapTabVisibilityChanged(activeSubTab == StatsSubTab.MAP)
    }
    DisposableEffect(Unit) {
        onDispose { onMapTabVisibilityChanged(false) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 3-Segment Switcher: Danh mục | Lịch | Bản đồ
        val palette = currentMoniiPalette()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(CircleShape)
                .background(palette.emptyCellBg)
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val lang = LocalAppLanguage.current
            StatsSubTab.entries.forEach { tab ->
                val active = activeSubTab == tab
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(
                            if (active) (if (isDarkTheme) Color(0xFF2D4337) else Color.White)
                            else Color.Transparent
                        )
                        .clickable { activeSubTab = tab }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = tab.label(lang),
                        fontSize = 12.5.sp,
                        fontWeight = if (active) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Strictly clipped content area so map tiles never bleed over the segment tabs
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
        ) {
            when (activeSubTab) {
                StatsSubTab.CATEGORY -> StatsCategoryTab(
                    currentMonth = currentMonth,
                    state = state,
                    isDarkTheme = isDarkTheme
                )
                StatsSubTab.CALENDAR -> StatsHeatmapCalendarTab(
                    currentMonth = currentMonth,
                    transactions = state.transactions,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    metaVersion = metaVersion,
                    onMetaUpdated = { metaVersion++ },
                    isDarkTheme = isDarkTheme,
                    onEditTransaction = onEditTransaction,
                    onDeleteTransaction = onDeleteTransaction
                )
                StatsSubTab.MAP -> StatsMapTab(
                    transactions = state.transactions,
                    selectedCategory = selectedCategory,
                    onSelectCategory = { selectedCategory = it },
                    metaVersion = metaVersion,
                    onMetaUpdated = { metaVersion++ },
                    isDarkTheme = isDarkTheme
                )
            }
        }
    }
}

@Composable
private fun StatsCategoryTab(
    currentMonth: YearMonth,
    state: StatsUiState,
    isDarkTheme: Boolean
) {
    val cardBorder = if (isDarkTheme) CardBorderDark else CardBorderLight
    val expenseColor = if (isDarkTheme) ExpenseRedDark else ExpenseRed
    val incomeColor = if (isDarkTheme) IncomeGreenDark else IncomeGreen

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 6.dp, bottom = 116.dp),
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
                        Text(tr("Tổng chi tiêu", "Total expense"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isDarkTheme) Color(0xFF94AA9E) else Color(0xFF6A7B72))
                    }
                    Text(formatVnd(state.totalExpenseVnd), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = expenseColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(tr("TB ${formatCompactVnd(state.avgPerActiveDayVnd)} / ngày có chi", "Avg ${formatCompactVnd(state.avgPerActiveDayVnd)} / active day"), fontSize = 10.5.sp, color = if (isDarkTheme) Color(0xFF8CA296) else Color(0xFF788A81))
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
                        Text(tr("Tổng thu nhập", "Total income"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isDarkTheme) Color(0xFF94AA9E) else Color(0xFF6A7B72))
                    }
                    Text(formatVnd(state.totalIncomeVnd), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = incomeColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(tr("Tiết kiệm ${state.savingPercent}%", "Saved ${state.savingPercent}%"), fontSize = 10.5.sp, color = if (isDarkTheme) Color(0xFF8CA296) else Color(0xFF788A81))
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
                Text(tr("Cơ cấu chi theo danh mục", "Spending by category"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)

                if (state.categories.isEmpty()) {
                    Text(
                        text = tr("Chưa có dữ liệu chi tiêu tháng này.", "No spending data for this month."),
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
                                Text(tr("Tổng chi", "Spent"), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (isDarkTheme) Color(0xFF94AA9E) else Color(0xFF7A8C83))
                                Text(formatCompactVnd(state.totalExpenseVnd), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                            }
                        }

                        val catLang = LocalAppLanguage.current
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
                                            text = cat.category.displayLabel(catLang),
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
                Text(tr("Top ngày chi tiêu cao nhất", "Top spending days"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)

                if (state.topDays.isEmpty()) {
                    Text(tr("Không có dữ liệu.", "No data."), fontSize = 12.sp, color = Color(0xFF7A8C83))
                } else {
                    state.topDays.forEach { item ->
                        val ratio = (item.amountVnd.toFloat() / state.maxDayVnd.toFloat()).coerceIn(0.08f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(
                                    text = "${tr("Ngày", "Day")} ${item.dayOfMonth}/${currentMonth.monthValue}",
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

@Composable
private fun StatsHeatmapCalendarTab(
    currentMonth: YearMonth,
    transactions: List<Transaction>,
    selectedCategory: TransactionCategory?,
    onSelectCategory: (TransactionCategory?) -> Unit,
    metaVersion: Int,
    onMetaUpdated: () -> Unit,
    isDarkTheme: Boolean,
    onEditTransaction: (Transaction) -> Unit,
    onDeleteTransaction: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCategoryMenu by remember { mutableStateOf(false) }

    val filteredExpenses = remember(transactions, selectedCategory) {
        transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE &&
                (selectedCategory == null || tx.category == selectedCategory)
        }
    }
    val filteredTotal = remember(filteredExpenses) { filteredExpenses.sumOf { it.amountVnd } }
    val dayTotals = remember(filteredExpenses) {
        filteredExpenses.groupBy { it.date.dayOfMonth }.mapValues { (_, list) -> list.sumOf { it.amountVnd } }
    }
    val maxDayAmount = remember(dayTotals) { (dayTotals.values.maxOrNull() ?: 1L).coerceAtLeast(1L) }

    var selectedDay by remember(currentMonth, filteredExpenses) {
        mutableIntStateOf(
            dayTotals.keys.maxOrNull() ?: currentMonth.lengthOfMonth().coerceAtMost(LocalDate.now().dayOfMonth)
        )
    }

    val selectedDate = remember(currentMonth, selectedDay) {
        currentMonth.atDay(selectedDay.coerceIn(1, currentMonth.lengthOfMonth()))
    }
    val selectedDayTxs = remember(filteredExpenses, selectedDate) {
        filteredExpenses.filter { it.date == selectedDate }.sortedByDescending { it.amountVnd }
    }
    val selectedDayTotal = remember(selectedDayTxs) { selectedDayTxs.sumOf { it.amountVnd } }
    val metaMap = remember(metaVersion, transactions) { TransactionLocationStore.getAllMeta(context) }

    var pendingPinTxId by remember { mutableStateOf<String?>(null) }
    val locPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        val txId = pendingPinTxId
        pendingPinTxId = null
        if (granted && txId != null) {
            scope.launch {
                withContext(Dispatchers.IO) {
                    TransactionLocationStore.captureAndResolve(context, txId)
                }
                onMetaUpdated()
            }
        }
    }

    val cardBorder = if (isDarkTheme) CardBorderDark else CardBorderLight

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 6.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Category Filter Pill + Filtered Monthly Total
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .border(1.dp, cardBorder, CircleShape)
                        .clickable { showCategoryMenu = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val filterLang = LocalAppLanguage.current
                        Text(
                            text = selectedCategory?.displayLabel(filterLang) ?: tr("Tất cả danh mục", "All categories"),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
                DropdownMenu(
                    expanded = showCategoryMenu,
                    onDismissRequest = { showCategoryMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(tr("Tất cả danh mục", "All categories"), fontWeight = FontWeight.SemiBold) },
                        onClick = {
                            onSelectCategory(null)
                            showCategoryMenu = false
                        }
                    )
                    val menuLang = LocalAppLanguage.current
                    listOf(
                        TransactionCategory.FOOD,
                        TransactionCategory.DRINK,
                        TransactionCategory.TRANSPORT,
                        TransactionCategory.SHOPPING,
                        TransactionCategory.HOUSING,
                        TransactionCategory.ENTERTAINMENT,
                        TransactionCategory.HEALTH,
                        TransactionCategory.OTHER
                    ).forEach { cat ->
                        DropdownMenuItem(
                            text = { Text(cat.displayLabel(menuLang)) },
                            onClick = {
                                onSelectCategory(cat)
                                showCategoryMenu = false
                            }
                        )
                    }
                }
            }

            Text(
                text = formatVnd(filteredTotal),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Intensity Heatmap Calendar Grid
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    val heatDays = if (LocalAppLanguage.current.isEn) {
                        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                    } else {
                        listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
                    }
                    heatDays.forEach { d ->
                        Text(
                            text = d,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                val firstDayOffset = (currentMonth.atDay(1).dayOfWeek.value - 1) // Mon=0..Sun=6
                val daysInMonth = currentMonth.lengthOfMonth()
                val totalCells = firstDayOffset + daysInMonth
                val weeks = (totalCells + 6) / 7

                for (week in 0 until weeks) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        for (dow in 0 until 7) {
                            val cellIdx = week * 7 + dow
                            val dayNum = cellIdx - firstDayOffset + 1
                            if (dayNum in 1..daysInMonth) {
                                val amount = dayTotals[dayNum] ?: 0L
                                val isSelected = dayNum == selectedDay
                                val ratio = if (amount > 0L) (amount.toFloat() / maxDayAmount.toFloat()).coerceIn(0.12f, 1f) else 0f
                                val bg = heatmapTileColor(ratio, isSelected, isDarkTheme)
                                val fgPrimary = when {
                                    isSelected && !isDarkTheme -> Color.White
                                    isSelected && isDarkTheme -> Color(0xFF132219)
                                    isDarkTheme -> Color(0xFFE4F0E9)
                                    else -> Color(0xFF1B2430)
                                }
                                val fgSecondary = when {
                                    isSelected && !isDarkTheme -> Color.White.copy(alpha = 0.8f)
                                    isSelected && isDarkTheme -> Color(0xFF1E3728)
                                    isDarkTheme -> Color(0xFF9DB5A7)
                                    else -> Color(0xFF5D6A7B)
                                }

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.92f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(bg)
                                        .clickable { selectedDay = dayNum }
                                        .padding(vertical = 4.dp, horizontal = 2.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = "$dayNum",
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = fgSecondary
                                    )
                                    if (amount > 0L) {
                                        Text(
                                            text = formatHeatmapAmount(amount),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = fgPrimary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }

        // Selected Day Timeline Header
        val statsLang = LocalAppLanguage.current
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${dayOfWeekByLang(selectedDate.dayOfWeek, statsLang)}, ${selectedDate.dayOfMonth}/${selectedDate.monthValue}",
                fontSize = 14.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = formatVnd(selectedDayTotal),
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Selected Day Transaction List
        if (selectedDayTxs.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(18.dp))
            ) {
                Text(
                    text = tr("Không có khoản chi nào trong ngày này.", "No expenses on this day."),
                    fontSize = 12.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(20.dp),
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Text(
                text = tr("Vuốt phải để sửa · Vuốt trái để xoá", "Swipe right to edit · Swipe left to delete"),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                selectedDayTxs.forEach { tx ->
                    val meta = metaMap[tx.id]
                    val hasGps = meta?.latitude != null && meta.longitude != null
                    val subtitleParts = buildList {
                        meta?.timeText?.takeIf { it.isNotBlank() }?.let { add(it) }
                        val placeOrNote = meta?.displayPlace?.takeIf { it.isNotBlank() }
                            ?: tx.note?.takeIf { it.isNotBlank() }
                            ?: tx.category.displayLabel(statsLang)
                        add(placeOrNote)
                    }
                    SwipeableTransactionRow(
                        keyId = tx.id,
                        isDarkTheme = isDarkTheme,
                        onEdit = { onEditTransaction(tx) },
                        onDelete = { onDeleteTransaction(tx.id) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(categorySoftBg(tx.category.name)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = categoryVectorIcon(tx.category),
                                    contentDescription = null,
                                    tint = if (isDarkTheme) Color(0xFF1D2823) else Color(0xFF1E2924),
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.title,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitleParts.joinToString(" · "),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (!TransactionLocationStore.hasLocationPermission(context)) {
                                        pendingPinTxId = tx.id
                                        locPermLauncher.launch(
                                            arrayOf(
                                                Manifest.permission.ACCESS_FINE_LOCATION,
                                                Manifest.permission.ACCESS_COARSE_LOCATION
                                            )
                                        )
                                    } else {
                                        scope.launch {
                                            withContext(Dispatchers.IO) {
                                                TransactionLocationStore.captureAndResolve(context, tx.id)
                                            }
                                            onMetaUpdated()
                                        }
                                    }
                                },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = if (hasGps) Icons.Rounded.LocationOn else Icons.Rounded.AddLocationAlt,
                                    contentDescription = "Gắn vị trí GPS",
                                    tint = if (hasGps) Color(0xFF5B6AE6) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }

                            Text(
                                text = formatVnd(tx.amountVnd),
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun heatmapTileColor(ratio: Float, isSelected: Boolean, isDark: Boolean): Color {
    if (isSelected) return if (isDark) Color(0xFF9EE0AC) else Color(0xFF1D2430)
    if (ratio <= 0f) return if (isDark) Color(0xFF1B2521) else Color(0xFFF4F6F9)
    return if (isDark) {
        when {
            ratio < 0.25f -> Color(0xFF23322D)
            ratio < 0.5f -> Color(0xFF2D463D)
            ratio < 0.75f -> Color(0xFF395D4F)
            else -> Color(0xFF477863)
        }
    } else {
        when {
            ratio < 0.22f -> Color(0xFFF0F2FA)
            ratio < 0.45f -> Color(0xFFDFE3FA)
            ratio < 0.72f -> Color(0xFFC5CCF6)
            else -> Color(0xFFACB5F2)
        }
    }
}

private fun formatHeatmapAmount(amount: Long): String {
    return when {
        amount >= 1_000_000L -> String.format("%.2ftr", amount / 1_000_000.0).replace('.', ',').replace(",00", "")
        amount >= 1_000L -> {
            val k = amount / 1_000.0
            if (k >= 100 || k % 1.0 < 0.05) "${k.toInt()}k"
            else String.format("%.1fk", k).replace('.', ',')
        }
        else -> "$amount"
    }
}


private fun categoryVectorIcon(category: TransactionCategory): ImageVector = when (category) {
    TransactionCategory.FOOD -> Icons.Rounded.Restaurant
    TransactionCategory.DRINK -> Icons.Rounded.LocalCafe
    TransactionCategory.TRANSPORT -> Icons.Rounded.LocalGasStation
    TransactionCategory.SHOPPING -> Icons.Rounded.ShoppingBag
    TransactionCategory.HOUSING -> Icons.Rounded.Home
    TransactionCategory.ENTERTAINMENT -> Icons.Rounded.TheaterComedy
    TransactionCategory.HEALTH -> Icons.Rounded.Favorite
    TransactionCategory.SALARY -> Icons.Rounded.AccountBalanceWallet
    TransactionCategory.BONUS -> Icons.Rounded.CardGiftcard
    TransactionCategory.OTHER -> Icons.Rounded.ReceiptLong
}
