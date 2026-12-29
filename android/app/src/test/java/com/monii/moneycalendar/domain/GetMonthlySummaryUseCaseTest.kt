package com.monii.moneycalendar.domain

import com.monii.moneycalendar.domain.model.*
import com.monii.moneycalendar.domain.repository.BillRepository
import com.monii.moneycalendar.domain.repository.SettingsRepository
import com.monii.moneycalendar.domain.repository.TransactionRepository
import com.monii.moneycalendar.domain.usecase.GetMonthlySummaryUseCase
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class GetMonthlySummaryUseCaseTest {

    private val transactionRepo: TransactionRepository = mockk()
    private val billRepo: BillRepository = mockk()
    private val settingsRepo: SettingsRepository = mockk()

    private val useCase = GetMonthlySummaryUseCase(
        transactionRepository = transactionRepo,
        billRepository = billRepo,
        settingsRepository = settingsRepo
    )

    @Test
    fun `computes available balance and 31 percent budget usage for December 2026`() = runTest {
        val dec2026 = YearMonth.of(2026, 12)
        val txs = listOf(
            Transaction("1", "Lương", 20_000_000L, TransactionType.INCOME, TransactionCategory.SALARY, LocalDate.of(2026, 12, 1)),
            Transaction("2", "Kimbap", 50_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 3), photoUri = "file://kimbap.jpg"),
            Transaction("3", "Thuê nhà", 4_000_000L, TransactionType.EXPENSE, TransactionCategory.HOUSING, LocalDate.of(2026, 12, 20), isBillPayment = true),
            Transaction("4", "Chi tiêu khác", 2_075_000L, TransactionType.EXPENSE, TransactionCategory.OTHER, LocalDate.of(2026, 12, 29))
        )
        val bills = listOf(
            Bill("b1", "Tiền nhà", 4_000_000L, LocalDate.of(2026, 12, 20), TransactionCategory.HOUSING, true, true)
        )

        every { transactionRepo.observeByMonth(dec2026) } returns flowOf(txs)
        every { billRepo.observeBills() } returns flowOf(bills)
        every { settingsRepo.observeSettings() } returns flowOf(BudgetSettings(monthlyLimitVnd = 20_000_000L))

        val result = useCase(dec2026).first()

        assertEquals(20_000_000L, result.totalIncomeVnd)
        assertEquals(6_125_000L, result.totalExpenseVnd)
        assertEquals(13_875_000L, result.availableBalanceVnd)
        assertEquals(31, result.budgetUsagePercent)
        assertEquals(1, result.photoCount)
        assertTrue(result.dailyMap[LocalDate.of(2026, 12, 20)]?.hasBill == true)
    }
}
