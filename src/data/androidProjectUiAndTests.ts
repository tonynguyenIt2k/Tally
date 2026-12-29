import type { AndroidSourceFile } from './androidProjectCore';

export const ANDROID_UI_AND_TEST_FILES: AndroidSourceFile[] = [
  {
    path: 'app/src/main/java/com/monii/moneycalendar/presentation/theme/MoniiTheme.kt',
    layer: 'Presentation',
    language: 'kotlin',
    summary: 'Material Design 3 color tokens and typography matching MONii sage & forest green palette.',
    content: `package com.monii.moneycalendar.presentation.theme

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
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/presentation/calendar/CalendarViewModel.kt',
    layer: 'Presentation',
    language: 'kotlin',
    summary: 'HiltViewModel managing reactive monthly StateFlow, month navigation, quick-add, and sync.',
    content: `package com.monii.moneycalendar.presentation.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monii.moneycalendar.domain.model.MonthlySummary
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.usecase.AddTransactionUseCase
import com.monii.moneycalendar.domain.usecase.DeleteTransactionUseCase
import com.monii.moneycalendar.domain.usecase.GetMonthlySummaryUseCase
import com.monii.moneycalendar.domain.usecase.SyncTransactionsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class CalendarUiState(
    val currentMonth: YearMonth = YearMonth.of(2026, 12),
    val selectedDate: LocalDate = LocalDate.of(2026, 12, 29),
    val summary: MonthlySummary? = null,
    val isSyncing: Boolean = false,
    val syncMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarViewModel @Inject constructor(
    private val getMonthlySummaryUseCase: GetMonthlySummaryUseCase,
    private val addTransactionUseCase: AddTransactionUseCase,
    private val deleteTransactionUseCase: DeleteTransactionUseCase,
    private val syncTransactionsUseCase: SyncTransactionsUseCase
) : ViewModel() {

    private val currentMonth = MutableStateFlow(YearMonth.of(2026, 12))
    private val selectedDate = MutableStateFlow(LocalDate.of(2026, 12, 29))
    private val syncStatus = MutableStateFlow<Pair<Boolean, String?>>(false to null)

    val uiState: StateFlow<CalendarUiState> = combine(
        currentMonth,
        selectedDate,
        currentMonth.flatMapLatest { getMonthlySummaryUseCase(it) },
        syncStatus
    ) { month, date, summary, (isSyncing, msg) ->
        CalendarUiState(
            currentMonth = month,
            selectedDate = date,
            summary = summary,
            isSyncing = isSyncing,
            syncMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarUiState()
    )

    fun shiftMonth(offsetMonths: Long) {
        val next = currentMonth.value.plusMonths(offsetMonths)
        currentMonth.value = next
        selectedDate.value = next.atDay(1)
    }

    fun selectDate(date: LocalDate) {
        selectedDate.value = date
    }

    fun addTransaction(tx: Transaction) {
        viewModelScope.launch {
            addTransactionUseCase(tx)
        }
    }

    fun deleteTransaction(id: String) {
        viewModelScope.launch {
            deleteTransactionUseCase(id)
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            syncStatus.value = true to null
            val result = syncTransactionsUseCase()
            syncStatus.value = result.fold(
                onSuccess = { count -> false to "Đã đồng bộ $count giao dịch" },
                onFailure = { err -> false to (err.message ?: "Đồng bộ thất bại") }
            )
        }
    }
}
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/presentation/calendar/CalendarScreen.kt',
    layer: 'Presentation',
    language: 'kotlin',
    summary: 'Jetpack Compose Material 3 screen mirroring the MONii hero card, CHI/THU boxes, and heatmap grid.',
    content: `package com.monii.moneycalendar.presentation.calendar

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
                            text = "Thg \${state.currentMonth.monthValue}, \${state.currentMonth.year}",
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
                        text = "Chi tiêu ở mức vừa phải. Đã dùng hết \${summary?.budgetUsagePercent ?: 0}% hạn mức...",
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
                            value = "-\${formatVnd(summary?.totalExpenseVnd ?: 0L)}",
                            color = ExpenseRed,
                            modifier = Modifier.weight(1f)
                        )
                        SummaryBox(
                            label = "THU",
                            value = "+\${formatVnd(summary?.totalIncomeVnd ?: 0L)}",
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
    return "\${nf.format(amount)} ₫"
}

private fun formatCompactVnd(amount: Long): String = when {
    amount >= 1_000_000L -> "\${amount / 1_000_000L}M"
    amount >= 1_000L -> "\${amount / 1_000L}k"
    else -> amount.toString()
}
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/presentation/navigation/MoniiNavGraph.kt',
    layer: 'Presentation',
    language: 'kotlin',
    summary: 'Navigation Compose host with floating pill bottom bar (Lịch, Hóa đơn, Thống kê, Cá nhân).',
    content: `package com.monii.moneycalendar.presentation.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.monii.moneycalendar.presentation.calendar.CalendarScreen

sealed class MoniiRoute(val route: String, val label: String, val icon: ImageVector) {
    data object Calendar : MoniiRoute("calendar", "Lịch", Icons.Rounded.CalendarMonth)
    data object Bills : MoniiRoute("bills", "Hóa đơn", Icons.Rounded.Description)
    data object Stats : MoniiRoute("stats", "Thống kê", Icons.Rounded.PieChart)
    data object Profile : MoniiRoute("profile", "Cá nhân", Icons.Rounded.Person)

    companion object {
        val bottomTabs = listOf(Calendar, Bills, Stats, Profile)
    }
}

@Composable
fun MoniiNavGraph(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentDest = backStack?.destination

    Scaffold(
        bottomBar = {
            Surface(
                shape = CircleShape,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp).clip(CircleShape)
            ) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    MoniiRoute.bottomTabs.forEach { tab ->
                        val selected = currentDest?.hierarchy?.any { it.route == tab.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(MoniiRoute.Calendar.route) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            NavHost(navController = navController, startDestination = MoniiRoute.Calendar.route) {
                composable(MoniiRoute.Calendar.route) {
                    CalendarScreen(
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = onToggleTheme,
                        onOpenCameraQuickAdd = { /* Launch CameraX receipt sheet */ },
                        onOpenVoiceQuickAdd = { /* Launch SpeechRecognizer sheet */ }
                    )
                }
                composable(MoniiRoute.Bills.route) {
                    Text("Màn hình Hóa đơn", modifier = Modifier.padding(24.dp))
                }
                composable(MoniiRoute.Stats.route) {
                    Text("Màn hình Thống kê", modifier = Modifier.padding(24.dp))
                }
                composable(MoniiRoute.Profile.route) {
                    Text("Màn hình Cá nhân", modifier = Modifier.padding(24.dp))
                }
            }
        }
    }
}
`,
  },
  {
    path: 'app/src/test/java/com/monii/moneycalendar/domain/GetMonthlySummaryUseCaseTest.kt',
    layer: 'Tests',
    language: 'kotlin',
    summary: 'MockK unit test verifying exact December 2026 cashflow math, 31% budget usage, photo count, and bill marker.',
    content: `package com.monii.moneycalendar.domain

import com.monii.moneycalendar.domain.model.*
import com.monii.moneycalendar.domain.repository.BillRepository
import com.monii.moneycalendar.domain.repository.SettingsRepository
import com.monii.moneycalendar.domain.repository.TransactionRepository
import com.monii.moneycalendar.domain.usecase.GetMonthlySummaryUseCase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class GetMonthlySummaryUseCaseTest {

    private val transactionRepo: TransactionRepository = mockk()
    private val billRepo: BillRepository = mockk()
    private val settingsRepo: SettingsRepository = mockk()

    private val useCase = GetMonthlySummaryUseCase(
        transactionRepository = transactionRepo,
        billRepository = billRepo,
        settingsRepository = settingsRepo
    )

    @Test
    fun \`computes available balance and 31 percent budget usage for December 2026\`() = runTest {
        val dec2026 = YearMonth.of(2026, 12)
        val txs = listOf(
            Transaction("1", "Lương", 20_000_000L, TransactionType.INCOME, TransactionCategory.SALARY, LocalDate.of(2026, 12, 1)),
            Transaction("2", "Kimbap", 50_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 3), photoUri = "file://kimbap.jpg"),
            Transaction("3", "Thuê nhà", 4_000_000L, TransactionType.EXPENSE, TransactionCategory.HOUSING, LocalDate.of(2026, 12, 20), isBillPayment = true),
            Transaction("4", "Chi tiêu khác", 2_075_000L, TransactionType.EXPENSE, TransactionCategory.OTHER, LocalDate.of(2026, 12, 29))
        )
        val bills = listOf(
            Bill("b1", "Tiền nhà", 4_000_000L, LocalDate.of(2026, 12, 20), TransactionCategory.HOUSING, true, true)
        )

        every { transactionRepo.observeByMonth(dec2026) } returns flowOf(txs)
        every { billRepo.observeBills() } returns flowOf(bills)
        every { settingsRepo.observeSettings() } returns flowOf(BudgetSettings(monthlyLimitVnd = 20_000_000L))

        val result = useCase(dec2026).first()

        assertEquals(20_000_000L, result.totalIncomeVnd)
        assertEquals(6_125_000L, result.totalExpenseVnd)
        assertEquals(13_875_000L, result.availableBalanceVnd)
        assertEquals(31, result.budgetUsagePercent)
        assertEquals(1, result.photoCount)
        assertTrue(result.dailyMap[LocalDate.of(2026, 12, 20)]?.hasBill == true)
    }
}
`,
  },
  {
    path: 'app/src/test/java/com/monii/moneycalendar/data/TransactionRepositoryImplTest.kt',
    layer: 'Tests',
    language: 'kotlin',
    summary: 'MockK unit test verifying offline-first Room insert and Retrofit batch sync marking rows synced.',
    content: `package com.monii.moneycalendar.data

import com.monii.moneycalendar.data.local.TransactionDao
import com.monii.moneycalendar.data.local.TransactionEntity
import com.monii.moneycalendar.data.remote.MoniiApiService
import com.monii.moneycalendar.data.repository.TransactionRepositoryImpl
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TransactionRepositoryImplTest {

    private val dao: TransactionDao = mockk(relaxed = true)
    private val api: MoniiApiService = mockk()
    private val dispatcher = StandardTestDispatcher()

    private val repository = TransactionRepositoryImpl(dao, api, dispatcher)

    @Test
    fun \`addTransaction saves locally with isSynced false\`() = runTest(dispatcher) {
        val tx = Transaction(
            id = "tx-1",
            title = "Phở bò",
            amountVnd = 45_000L,
            type = TransactionType.EXPENSE,
            category = TransactionCategory.FOOD,
            date = LocalDate.of(2026, 12, 5)
        )

        repository.addTransaction(tx)

        coVerify(exactly = 1) {
            dao.upsert(match { it.id == "tx-1" && !it.isSynced && it.amountVnd == 45_000L })
        }
    }

    @Test
    fun \`syncPendingTransactions uploads via Retrofit and marks synced in Room\`() = runTest(dispatcher) {
        val pending = listOf(
            TransactionEntity("tx-1", "Cà phê", 30_000L, "EXPENSE", "DRINK", "2026-12-06", null, null, false, false)
        )
        coEvery { dao.getPendingSync() } returns pending
        coEvery { api.uploadTransactions(any()) } returns emptyList()

        val result = repository.syncPendingTransactions()

        assertTrue(result.isSuccess)
        assertEquals(1, result.getOrNull())
        coVerify(exactly = 1) { api.uploadTransactions(match { it.size == 1 && it[0].id == "tx-1" }) }
        coVerify(exactly = 1) { dao.markSynced(listOf("tx-1")) }
    }
}
`,
  },
  {
    path: 'app/src/test/java/com/monii/moneycalendar/presentation/CalendarViewModelTest.kt',
    layer: 'Tests',
    language: 'kotlin',
    summary: 'MockK + Turbine ViewModel test covering month switching, StateFlow updates, and sync feedback.',
    content: `package com.monii.moneycalendar.presentation

import app.cash.turbine.test
import com.monii.moneycalendar.domain.model.MonthlySummary
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.repository.TransactionRepository
import com.monii.moneycalendar.domain.usecase.AddTransactionUseCase
import com.monii.moneycalendar.domain.usecase.DeleteTransactionUseCase
import com.monii.moneycalendar.domain.usecase.GetMonthlySummaryUseCase
import com.monii.moneycalendar.domain.usecase.SyncTransactionsUseCase
import com.monii.moneycalendar.presentation.calendar.CalendarViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val getSummary: GetMonthlySummaryUseCase = mockk()
    private val addTx: AddTransactionUseCase = mockk(relaxed = true)
    private val deleteTx: DeleteTransactionUseCase = mockk(relaxed = true)

    // Avoid mocking inline class kotlin.Result<T> with MockK on Kotlin 2.0
    private val fakeSyncRepo = object : TransactionRepository {
        override fun observeByMonth(month: YearMonth): Flow<List<Transaction>> = emptyFlow()
        override suspend fun addTransaction(transaction: Transaction) = Unit
        override suspend fun deleteTransaction(id: String) = Unit
        override suspend fun syncPendingTransactions(): Result<Int> = Result.success(3)
    }
    private val syncTx = SyncTransactionsUseCase(fakeSyncRepo)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun \`shiftMonth updates currentMonth and syncNow emits Vietnamese message\`() = runTest(testDispatcher) {
        val sampleSummary = MonthlySummary(
            month = YearMonth.of(2026, 12),
            totalIncomeVnd = 20_000_000L,
            totalExpenseVnd = 6_125_000L,
            availableBalanceVnd = 13_875_000L,
            monthlyLimitVnd = 20_000_000L,
            budgetUsagePercent = 31,
            photoCount = 5,
            dailyMap = emptyMap()
        )
        every { getSummary(any()) } returns flowOf(sampleSummary)

        val vm = CalendarViewModel(getSummary, addTx, deleteTx, syncTx)

        vm.uiState.test {
            expectMostRecentItem()

            vm.syncNow()
            val afterSync = expectMostRecentItem()
            assertEquals("Đã đồng bộ 3 giao dịch", afterSync.syncMessage)

            vm.shiftMonth(1)
            val nextMonthState = expectMostRecentItem()
            assertEquals(YearMonth.of(2027, 1), nextMonthState.currentMonth)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
`,
  },
  {
    path: 'README.md',
    layer: 'Gradle',
    language: 'markdown',
    summary: 'Project overview covering Clean Architecture, SOLID principles, and running unit tests in Android Studio.',
    content: `# Tally — Money Calendar (Native Android Kotlin)

Ứng dụng lịch tài chính cá nhân chuyên nghiệp xây dựng bằng **Kotlin**, **Jetpack Compose**, **Material Design 3**, **MVVM + Clean Architecture**, **Hilt**, **Room**, **Coroutines/Flow**, **Retrofit**, **Navigation Compose**, tuân thủ **SOLID** và viết unit test bằng **MockK**.

## Cấu trúc thư mục
- \`domain/\`: Entities thuần Kotlin, Repository interfaces, UseCases (\`GetMonthlySummaryUseCase\`, \`AddTransactionUseCase\`, ...).
- \`data/\`: Room database (\`TransactionEntity\`, \`BillEntity\`, DAOs), Retrofit API (\`MoniiApiService\`), Mappers, Repository implementations (offline-first).
- \`di/\`: Hilt modules (\`DispatcherModule\`, \`DatabaseModule\`, \`NetworkModule\`, \`RepositoryModule\`).
- \`presentation/\`: Material 3 Theme, Navigation Compose, \`CalendarViewModel\`, \`CalendarScreen\`.
- \`test/\`: Unit tests với **MockK**, **kotlinx-coroutines-test**, và **Turbine**.

## Nguyên tắc SOLID
- **S (Single Responsibility)**: Mỗi UseCase, Mapper, DAO và Screen chỉ đảm nhận đúng 1 trách nhiệm.
- **O (Open/Closed)**: Thêm loại giao dịch hoặc bộ lọc mới không làm vỡ logic tính toán cốt lõi.
- **L (Liskov Substitution)**: Repository implementation có thể thay thế hoàn toàn bằng Mock/Fake trong test.
- **I (Interface Segregation)**: Tách riêng \`TransactionRepository\`, \`BillRepository\`, \`SettingsRepository\`.
- **D (Dependency Inversion)**: Domain chỉ phụ thuộc interface; Data implement và Hilt inject ở runtime.

## Chạy project
1. Mở thư mục này trong **Android Studio Ladybug (2024.2+)**.
2. Sync Gradle (Version Catalog ở \`gradle/libs.versions.toml\`).
3. Chạy unit test: \`./gradlew testDebugUnitTest\`.

## Tự động phát hành phiên bản mới (GitHub Actions)
- Mỗi lần push lên nhánh \`main\`, workflow \`.github/workflows/android-auto-release.yml\` tự động:
  1. Chạy MockK unit tests (\`./gradlew testDebugUnitTest\`).
  2. Tự tăng phiên bản trong \`version.properties\` theo Conventional Commits (\`fix:\` tăng patch, \`feat:\` tăng minor, \`BREAKING CHANGE:\` tăng major).
  3. Build APK (ký release nếu có secrets, hoặc debug APK nếu chưa cấu hình).
  4. Tạo Git tag \`vX.Y.Z\`, cập nhật \`version.properties\` (kèm \`[skip ci]\` để tránh lặp vô hạn) và phát hành **GitHub Release** đính kèm file APK + changelog.
- Bật quyền ghi trong GitHub: **Settings → Actions → General → Workflow permissions → Read and write permissions**.
- Để ký APK Release chính thức, thêm 4 secrets: \`ANDROID_KEYSTORE_BASE64\`, \`ANDROID_KEYSTORE_PASSWORD\`, \`ANDROID_KEY_ALIAS\`, \`ANDROID_KEY_PASSWORD\`.
`,
  },
  {
    path: 'app/src/main/java/com/monii/moneycalendar/presentation/onboarding/OnboardingAndLoginScreen.kt',
    layer: 'Presentation',
    language: 'kotlin',
    summary: 'HorizontalPager onboarding intro, local email/guest login screen, and first-run guided tour overlay in Compose.',
    content: `package com.monii.moneycalendar.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monii.moneycalendar.presentation.theme.ForestPrimary
import kotlinx.coroutines.launch

data class OnboardingSlide(val eyebrow: String, val title: String, val body: String)

private val SLIDES = listOf(
    OnboardingSlide("01 · Money Calendar", "Nhìn rõ dòng tiền mỗi ngày", "Tô màu nhiệt theo hạn mức chi tiêu ngay trên lịch tháng."),
    OnboardingSlide("02 · Quick Capture", "Chụp ảnh hoặc nói tiếng Việt", "Tự tách số tiền và phân loại khi ghi nhanh bằng giọng nói."),
    OnboardingSlide("03 · Offline-First", "Kiểm soát hóa đơn nhẹ nhàng", "Nhắc lịch định kỳ và lưu trữ Room an toàn khi ngoại tuyến.")
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { SLIDES.size })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Tally", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = ForestPrimary)
            TextButton(onClick = onFinish) { Text("Bỏ qua") }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            val slide = SLIDES[page]
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 24.dp)) {
                Text(slide.eyebrow, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ForestPrimary)
                Text(slide.title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text(slide.body, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(SLIDES.size) { idx ->
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (pagerState.currentPage == idx) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (pagerState.currentPage == idx) ForestPrimary else Color.LightGray)
                    )
                }
            }
            Button(
                onClick = {
                    if (pagerState.currentPage < SLIDES.lastIndex) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else onFinish()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(if (pagerState.currentPage == SLIDES.lastIndex) "Bắt đầu ngay" else "Tiếp tục", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun LoginScreen(onAuthenticated: (name: String, email: String) -> Unit, onGuestMode: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
    ) {
        Text("Chào mừng đến Tally", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text("Đăng nhập hoặc tiếp tục với dữ liệu mẫu offline.", fontSize = 13.sp)

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Mật khẩu") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { onAuthenticated(email.substringBefore("@").ifBlank { "Minh Anh" }, email) },
            enabled = email.contains("@") && password.length >= 6,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Đăng nhập vào Tally", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = onGuestMode,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Khám phá ngay với dữ liệu mẫu", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun GuidedTourDialog(step: Int, totalSteps: Int, title: String, description: String, onNext: () -> Unit, onSkip: () -> Unit) {
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text("Hướng dẫn (\$step/\$totalSteps) · \$title", fontWeight = FontWeight.ExtraBold) },
        text = { Text(description) },
        dismissButton = { TextButton(onClick = onSkip) { Text("Bỏ qua") } },
        confirmButton = {
            Button(onClick = onNext) {
                Text(if (step == totalSteps) "Hoàn tất" else "Tiếp theo")
            }
        }
    )
}
`,
  },
];
