package com.monii.moneycalendar.presentation

import app.cash.turbine.test
import com.monii.moneycalendar.domain.model.MonthlySummary
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.repository.TransactionRepository
import com.monii.moneycalendar.domain.usecase.AddTransactionUseCase
import com.monii.moneycalendar.domain.usecase.DeleteTransactionUseCase
import com.monii.moneycalendar.domain.usecase.GetMonthlySummaryUseCase
import com.monii.moneycalendar.domain.usecase.SyncTransactionsUseCase
import com.monii.moneycalendar.presentation.calendar.CalendarViewModel
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class CalendarViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()
    private val getSummary: GetMonthlySummaryUseCase = mockk()
    private val addTx: AddTransactionUseCase = mockk(relaxed = true)
    private val deleteTx: DeleteTransactionUseCase = mockk(relaxed = true)

    // Avoid mocking inline class kotlin.Result<T> with MockK on Kotlin 2.0
    private val fakeSyncRepo = object : TransactionRepository {
        override fun observeByMonth(month: YearMonth): Flow<List<Transaction>> = emptyFlow()
        override suspend fun addTransaction(transaction: Transaction) = Unit
        override suspend fun deleteTransaction(id: String) = Unit
        override suspend fun syncPendingTransactions(): Result<Int> = Result.success(3)
    }
    private val syncTx = SyncTransactionsUseCase(fakeSyncRepo)

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `shiftMonth updates currentMonth and syncNow emits Vietnamese message`() = runTest(testDispatcher) {
        val sampleSummary = MonthlySummary(
            month = YearMonth.of(2026, 12),
            totalIncomeVnd = 20_000_000L,
            totalExpenseVnd = 6_125_000L,
            availableBalanceVnd = 13_875_000L,
            monthlyLimitVnd = 20_000_000L,
            budgetUsagePercent = 31,
            photoCount = 5,
            dailyMap = emptyMap()
        )
        every { getSummary(any()) } returns flowOf(sampleSummary)

        val vm = CalendarViewModel(getSummary, addTx, deleteTx, syncTx)

        vm.uiState.test {
            expectMostRecentItem()

            vm.syncNow()
            val afterSync = expectMostRecentItem()
            assertEquals("Đã đồng bộ 3 giao dịch", afterSync.syncMessage)

            vm.shiftMonth(1)
            val nextMonthState = expectMostRecentItem()
            assertEquals(YearMonth.of(2027, 1), nextMonthState.currentMonth)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
