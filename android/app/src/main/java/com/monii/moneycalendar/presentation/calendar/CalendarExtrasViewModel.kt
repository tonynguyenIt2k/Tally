package com.monii.moneycalendar.presentation.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monii.moneycalendar.data.local.SampleDataSeeder
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.domain.repository.BillRepository
import com.monii.moneycalendar.domain.repository.SettingsRepository
import com.monii.moneycalendar.domain.repository.TransactionRepository
import com.monii.moneycalendar.domain.usecase.AddTransactionUseCase
import com.monii.moneycalendar.domain.usecase.ToggleBillPaidUseCase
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
import java.util.UUID
import javax.inject.Inject

data class CalendarExtrasState(
    val transactions: List<Transaction> = emptyList(),
    val bills: List<Bill> = emptyList(),
    val settings: BudgetSettings = BudgetSettings()
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class CalendarExtrasViewModel @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val billRepository: BillRepository,
    private val settingsRepository: SettingsRepository,
    private val toggleBillPaidUseCase: ToggleBillPaidUseCase,
    private val addTransactionUseCase: AddTransactionUseCase,
    private val seeder: SampleDataSeeder
) : ViewModel() {

    private val activeMonth = MutableStateFlow(YearMonth.of(2026, 12))

    val extrasState: StateFlow<CalendarExtrasState> = combine(
        activeMonth.flatMapLatest { transactionRepository.observeByMonth(it) },
        billRepository.observeBills(),
        settingsRepository.observeSettings()
    ) { txs, bills, settings ->
        CalendarExtrasState(transactions = txs, bills = bills, settings = settings)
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

    fun toggleBillPaid(bill: Bill) {
        viewModelScope.launch {
            val markingPaid = !bill.isPaid
            toggleBillPaidUseCase(bill.id)
            if (markingPaid) {
                addTransactionUseCase(
                    Transaction(
                        id = "tx-bill-${UUID.randomUUID()}",
                        title = bill.title,
                        amountVnd = bill.amountVnd,
                        type = TransactionType.EXPENSE,
                        category = bill.category,
                        date = bill.dueDate,
                        note = "Thanh toán hóa đơn",
                        isBillPayment = true
                    )
                )
            }
        }
    }

    fun seedSampleData() {
        viewModelScope.launch {
            seeder.seedForce()
        }
    }
}
