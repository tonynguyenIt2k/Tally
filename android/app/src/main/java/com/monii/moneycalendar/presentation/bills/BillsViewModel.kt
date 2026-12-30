package com.monii.moneycalendar.presentation.bills

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.domain.repository.BillRepository
import com.monii.moneycalendar.domain.usecase.AddBillUseCase
import com.monii.moneycalendar.domain.usecase.AddTransactionUseCase
import com.monii.moneycalendar.domain.usecase.ToggleBillPaidUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class BillsUiState(
    val bills: List<Bill> = emptyList(),
    val totalUnpaidVnd: Long = 0L,
    val totalPaidVnd: Long = 0L,
    val unpaidCount: Int = 0
)

@HiltViewModel
class BillsViewModel @Inject constructor(
    private val billRepository: BillRepository,
    private val addBillUseCase: AddBillUseCase,
    private val toggleBillPaidUseCase: ToggleBillPaidUseCase,
    private val addTransactionUseCase: AddTransactionUseCase
) : ViewModel() {

    val uiState: StateFlow<BillsUiState> = billRepository.observeBills()
        .map { bills ->
            val unpaid = bills.filter { !it.isPaid }
            val paid = bills.filter { it.isPaid }
            BillsUiState(
                bills = bills,
                totalUnpaidVnd = unpaid.sumOf { it.amountVnd },
                totalPaidVnd = paid.sumOf { it.amountVnd },
                unpaidCount = unpaid.size
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = BillsUiState()
        )

    fun addBill(bill: Bill) {
        viewModelScope.launch {
            addBillUseCase(bill)
        }
    }

    fun togglePaid(bill: Bill, logAsTransaction: Boolean) {
        viewModelScope.launch {
            val markingPaid = !bill.isPaid
            toggleBillPaidUseCase(bill.id)
            if (markingPaid && logAsTransaction) {
                addTransactionUseCase(
                    Transaction(
                        id = "billtx-${UUID.randomUUID()}",
                        title = "TT hóa đơn: ${bill.title}",
                        amountVnd = bill.amountVnd,
                        type = TransactionType.EXPENSE,
                        category = bill.category,
                        date = bill.dueDate,
                        note = bill.note ?: "Thanh toán từ mục Hóa đơn",
                        isBillPayment = true
                    )
                )
            }
        }
    }

    fun deleteBill(billId: String) {
        viewModelScope.launch {
            billRepository.deleteBill(billId)
        }
    }
}
