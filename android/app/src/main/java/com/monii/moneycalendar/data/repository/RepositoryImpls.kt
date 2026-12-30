package com.monii.moneycalendar.data.repository

import com.monii.moneycalendar.data.local.BillDao
import com.monii.moneycalendar.data.local.TransactionDao
import com.monii.moneycalendar.data.mapper.toDomain
import com.monii.moneycalendar.data.mapper.toDto
import com.monii.moneycalendar.data.mapper.toEntity
import com.monii.moneycalendar.data.remote.MoniiApiService
import com.monii.moneycalendar.di.IoDispatcher
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.repository.BillRepository
import com.monii.moneycalendar.domain.repository.SettingsRepository
import com.monii.moneycalendar.domain.repository.TransactionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.YearMonth
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TransactionRepositoryImpl @Inject constructor(
    private val dao: TransactionDao,
    private val api: MoniiApiService,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : TransactionRepository {

    override fun observeByMonth(month: YearMonth): Flow<List<Transaction>> {
        val prefix = month.toString() // yyyy-MM
        return dao.observeByMonth(prefix).map { list -> list.map { it.toDomain() } }
    }

    override suspend fun addTransaction(transaction: Transaction) = withContext(ioDispatcher) {
        // Offline-first: persist locally immediately; mark unsynced for background upload.
        dao.upsert(transaction.toEntity(synced = false))
    }

    override suspend fun deleteTransaction(id: String) {
        withContext(ioDispatcher) {
            dao.deleteById(id)
            runCatching { api.deleteTransaction(id) }
        }
    }

    override suspend fun syncPendingTransactions(): Result<Int> = withContext(ioDispatcher) {
        runCatching {
            val pending = dao.getPendingSync()
            if (pending.isEmpty()) return@runCatching 0
            api.uploadTransactions(pending.map { it.toDto() })
            dao.markSynced(pending.map { it.id })
            pending.size
        }
    }
}

@Singleton
class BillRepositoryImpl @Inject constructor(
    private val billDao: BillDao,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) : BillRepository {

    override fun observeBills(): Flow<List<Bill>> {
        return billDao.observeAll().map { entities -> entities.map { it.toDomain() } }
    }

    override suspend fun addBill(bill: Bill) = withContext(ioDispatcher) {
        billDao.upsert(bill.toEntity())
    }

    override suspend fun toggleBillPaid(billId: String) = withContext(ioDispatcher) {
        val current = billDao.findById(billId) ?: return@withContext
        billDao.upsert(current.copy(isPaid = !current.isPaid))
    }

    override suspend fun deleteBill(billId: String) = withContext(ioDispatcher) {
        billDao.deleteById(billId)
    }
}

@Singleton
class SettingsRepositoryImpl @Inject constructor() : SettingsRepository {
    private val state = MutableStateFlow(BudgetSettings())

    override fun observeSettings(): Flow<BudgetSettings> = state.asStateFlow()

    override suspend fun updateSettings(settings: BudgetSettings) {
        state.value = settings
    }
}
