package com.monii.moneycalendar.domain.repository

import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.model.Transaction
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

interface TransactionRepository {
    fun observeByMonth(month: YearMonth): Flow<List<Transaction>>
    suspend fun addTransaction(transaction: Transaction)
    suspend fun deleteTransaction(id: String)
    suspend fun syncPendingTransactions(): Result<Int>
}

interface BillRepository {
    fun observeBills(): Flow<List<Bill>>
    suspend fun addBill(bill: Bill)
    suspend fun toggleBillPaid(billId: String)
    suspend fun deleteBill(billId: String)
}

interface SettingsRepository {
    fun observeSettings(): Flow<BudgetSettings>
    suspend fun updateSettings(settings: BudgetSettings)
}
