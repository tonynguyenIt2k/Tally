package com.monii.moneycalendar.presentation.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.domain.repository.TransactionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth
import javax.inject.Inject
import kotlin.math.roundToInt

data class CategoryBreakdown(
    val category: TransactionCategory,
    val amountVnd: Long,
    val percent: Int
)

data class DayExpenseStat(
    val dayOfMonth: Int,
    val amountVnd: Long
)

data class StatsUiState(
    val totalExpenseVnd: Long = 0L,
    val totalIncomeVnd: Long = 0L,
    val avgPerActiveDayVnd: Long = 0L,
    val savingPercent: Int = 0,
    val categories: List<CategoryBreakdown> = emptyList(),
    val topDays: List<DayExpenseStat> = emptyList(),
    val maxDayVnd: Long = 1L,
    val transactions: List<Transaction> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatsViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository
) : ViewModel() {

    private val currentMonth = MutableStateFlow(YearMonth.of(2026, 12))

    val uiState: StateFlow<StatsUiState> = currentMonth
        .flatMapLatest { transactionRepository.observeByMonth(it) }
        .map { txs ->
            val expenses = txs.filter { it.type == TransactionType.EXPENSE }
            val totalExpense = expenses.sumOf { it.amountVnd }
            val totalIncome = txs.filter { it.type == TransactionType.INCOME }.sumOf { it.amountVnd }

            val dayTotals = expenses.groupBy { it.date.dayOfMonth }.mapValues { (_, list) -> list.sumOf { it.amountVnd } }
            val avgPerDay = if (expenses.isNotEmpty()) totalExpense / maxOf(1, dayTotals.size) else 0L
            val savingPct = if (totalIncome > 0L) {
                (((totalIncome - totalExpense).toDouble() / totalIncome) * 100.0).roundToInt().coerceAtLeast(0)
            } else 0

            val categories = expenses
                .groupBy { it.category }
                .map { (cat, list) ->
                    val sum = list.sumOf { it.amountVnd }
                    val pct = if (totalExpense > 0L) ((sum.toDouble() / totalExpense) * 100.0).roundToInt() else 0
                    CategoryBreakdown(category = cat, amountVnd = sum, percent = pct)
                }
                .sortedByDescending { it.amountVnd }

            val topDays = dayTotals.entries
                .map { DayExpenseStat(it.key, it.value) }
                .sortedByDescending { it.amountVnd }
                .take(5)

            StatsUiState(
                totalExpenseVnd = totalExpense,
                totalIncomeVnd = totalIncome,
                avgPerActiveDayVnd = avgPerDay,
                savingPercent = savingPct,
                categories = categories,
                topDays = topDays,
                maxDayVnd = topDays.firstOrNull()?.amountVnd?.coerceAtLeast(1L) ?: 1L,
                transactions = txs
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatsUiState()
        )

    fun setMonth(month: YearMonth) {
        if (currentMonth.value != month) {
            currentMonth.value = month
        }
    }
}
