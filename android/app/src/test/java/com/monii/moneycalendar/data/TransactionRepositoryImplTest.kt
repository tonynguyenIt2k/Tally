package com.monii.moneycalendar.data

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
    fun `addTransaction saves locally with isSynced false`() = runTest(dispatcher) {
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
    fun `syncPendingTransactions uploads via Retrofit and marks synced in Room`() = runTest(dispatcher) {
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
