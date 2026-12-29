package com.monii.moneycalendar.presentation

import app.cash.turbine.test
import com.monii.moneycalendar.domain.model.MonthlySummary
import com.monii.moneycalendar.domain.usecase.AddTransactionUseCase
import com.monii.moneycalendar.domain.usecase.DeleteTransactionUseCase
import com.monii.moneycalendar.domain.usecase.GetMonthlySummaryUseCase
import com.monii.moneycalendar.domain.usecase.SyncTransactionsUseCase
import com.monii.moneycalendar.presentation.calendar.CalendarViewModel
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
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

    private val testDispatcher = StandardTestDispatcher()
    private val getSummary: GetMonthlySummaryUseCase = mockk()
    private val addTx: AddTransactionUseCase = mockk(relaxed = true)
    private val deleteTx: DeleteTransactionUseCase = mockk(relaxed = true)
    private val syncTx: SyncTransactionsUseCase = mockk()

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
        coEvery { syncTx() } returns Result.success(3)

        val vm = CalendarViewModel(getSummary, addTx, deleteTx, syncTx)

        vm.uiState.test {
            awaitItem() // initial
            vm.syncNow()
            testDispatcher.scheduler.advanceUntilIdle()
            val afterSync = expectMostRecentItem()
            assertEquals("Đã đồng bộ 3 giao dịch", afterSync.syncMessage)

            vm.shiftMonth(1)
            testDispatcher.scheduler.advanceUntilIdle()
            val nextMonthState = expectMostRecentItem()
            assertEquals(YearMonth.of(2027, 1), nextMonthState.currentMonth)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
