package com.monii.moneycalendar.presentation.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monii.moneycalendar.data.local.SampleDataSeeder
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.model.Transaction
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
import kotlinx.coroutines.launch
import java.time.YearMonth
import javax.inject.Inject

data class CalendarExtrasState(
    val transactions: List<Transaction> = emptyList(),
    val settings: BudgetSettings = BudgetSettings()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarExtrasViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val settingsRepository: SettingsRepository,
    private val seeder: SampleDataSeeder
) : ViewModel() {

    private val activeMonth = MutableStateFlow(YearMonth.of(2026, 12))

    val extrasState: StateFlow<CalendarExtrasState> = combine(
        activeMonth.flatMapLatest { transactionRepository.observeByMonth(it) },
        settingsRepository.observeSettings()
    ) { txs, settings ->
        CalendarExtrasState(transactions = txs, settings = settings)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CalendarExtrasState()
    )

    fun setMonth(month: YearMonth) {
        if (activeMonth.value != month) {
            activeMonth.value = month
        }
    }

    fun seedSampleData() {
        viewModelScope.launch {
            seeder.seedForce()
        }
    }
}
