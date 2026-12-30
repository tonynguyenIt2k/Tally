package com.monii.moneycalendar.presentation.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.domain.repository.SettingsRepository
import com.monii.moneycalendar.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import javax.inject.Inject
import kotlin.math.roundToInt

data class CategoryBreakdown(
    val category: TransactionCategory,
    val amountVnd: Long,
    val percent: Int
)

data class StatsUiState(
    val currentMonth: YearMonth = YearMonth.of(2026, 12),
    val totalIncomeVnd: Long = 0L,
    val totalExpenseVnd: Long = 0L,
    val netBalanceVnd: Long = 0L,
    val monthlyLimitVnd: Long = 20_000_000L,
    val budgetUsagePercent: Int = 0,
    val categories: List<CategoryBreakdown> = emptyList(),
    val dailyExpenses: Map<Int, Long> = emptyMap(),
    val topExpenses: List<Transaction> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val currentMonth = MutableStateFlow(YearMonth.of(2026, 12))

    val uiState: StateFlow<StatsUiState> = combine(
        currentMonth,
        currentMonth.flatMapLatest { transactionRepository.observeByMonth(it) },
        settingsRepository.observeSettings()
    ) { month, txs, settings ->
        val expenses = txs.filter { it.type == TransactionType.EXPENSE }
        val totalIncome = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountVnd }
        val totalExpense = expenses.sumOf { it.amountVnd }
        val usagePct = if (settings.monthlyLimitVnd > 0L) {
            ((totalExpense.toDouble() / settings.monthlyLimitVnd) * 100.0).roundToInt()
        } else 0

        val categoryBreakdown = expenses
            .groupBy { it.category }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amountVnd }
                val pct = if (totalExpense > 0L) ((sum.toDouble() / totalExpense) * 100.0).roundToInt() else 0
                CategoryBreakdown(category = cat, amountVnd = sum, percent = pct)
            }
            .sortedByDescending { it.amountVnd }

        val dailyMap = expenses
            .groupBy { it.date.dayOfMonth }
            .mapValues { (_, list) -> list.sumOf { it.amountVnd } }

        StatsUiState(
            currentMonth = month,
            totalIncomeVnd = totalIncome,
            totalExpenseVnd = totalExpense,
            netBalanceVnd = totalIncome - totalExpense,
            monthlyLimitVnd = settings.monthlyLimitVnd,
            budgetUsagePercent = usagePct,
            categories = categoryBreakdown,
            dailyExpenses = dailyMap,
            topExpenses = expenses.sortedByDescending { it.amountVnd }.take(5)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState()
    )

    fun shiftMonth(offset: Long) {
        currentMonth.value = currentMonth.value.plusMonths(offset)
    }
}
