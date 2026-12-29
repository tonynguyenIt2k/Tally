package com.monii.moneycalendar.presentation.calendar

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
