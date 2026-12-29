package com.monii.moneycalendar.domain.usecase

import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.repository.BillRepository
import com.monii.moneycalendar.domain.repository.TransactionRepository
import javax.inject.Inject

class AddTransactionUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    suspend operator fun invoke(transaction: Transaction) {
        require(transaction.amountVnd > 0) { "Amount must be greater than zero" }
        require(transaction.title.isNotBlank()) { "Title cannot be empty" }
        repository.addTransaction(transaction)
    }
}

class DeleteTransactionUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    suspend operator fun invoke(id: String) = repository.deleteTransaction(id)
}

class SyncTransactionsUseCase @Inject constructor(
    private val repository: TransactionRepository
) {
    suspend operator fun invoke(): Result<Int> = repository.syncPendingTransactions()
}

class ToggleBillPaidUseCase @Inject constructor(
    private val billRepository: BillRepository
) {
    suspend operator fun invoke(billId: String) = billRepository.toggleBillPaid(billId)
}

class AddBillUseCase @Inject constructor(
    private val billRepository: BillRepository
) {
    suspend operator fun invoke(bill: Bill) {
        require(bill.amountVnd > 0) { "Bill amount must be positive" }
        billRepository.addBill(bill)
    }
}
