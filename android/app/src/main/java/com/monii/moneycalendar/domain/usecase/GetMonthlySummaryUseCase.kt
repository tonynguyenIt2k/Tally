package com.monii.moneycalendar.domain.usecase

import com.monii.moneycalendar.domain.model.DaySpendingSummary
import com.monii.moneycalendar.domain.model.MonthlySummary
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.domain.repository.BillRepository
import com.monii.moneycalendar.domain.repository.SettingsRepository
import com.monii.moneycalendar.domain.repository.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * SRP: Encapsulates monthly aggregation rules independently from ViewModel & UI.
 * DIP: Depends solely on domain repository interfaces injected via Hilt.
 */
class GetMonthlySummaryUseCase @Inject constructor(
    private val transactionRepository: TransactionRepository,
    private val billRepository: BillRepository,
    private val settingsRepository: SettingsRepository
) {
    operator fun invoke(month: YearMonth): Flow<MonthlySummary> {
        return combine(
            transactionRepository.observeByMonth(month),
            billRepository.observeBills(),
            settingsRepository.observeSettings()
        ) { transactions, bills, settings ->
            val totalIncome = transactions
                .filter { it.type == TransactionType.INCOME }
                .sumOf { it.amountVnd }

            val totalExpense = transactions
                .filter { it.type == TransactionType.EXPENSE }
                .sumOf { it.amountVnd }

            val usagePercent = if (settings.monthlyLimitVnd > 0) {
                ((totalExpense.toDouble() / settings.monthlyLimitVnd) * 100.0).roundToInt()
            } else {
                0
            }

            val dayMap = mutableMapOf<LocalDate, DaySpendingSummary>()
            transactions.forEach { tx ->
                val current = dayMap[tx.date] ?: DaySpendingSummary(
                    date = tx.date,
                    expenseVnd = 0L,
                    incomeVnd = 0L
                )
                dayMap[tx.date] = current.copy(
                    expenseVnd = current.expenseVnd + if (tx.type == TransactionType.EXPENSE) tx.amountVnd else 0L,
                    incomeVnd = current.incomeVnd + if (tx.type == TransactionType.INCOME) tx.amountVnd else 0L,
                    photoUri = current.photoUri ?: tx.photoUri,
                    hasBill = current.hasBill || tx.isBillPayment
                )
            }

            bills
                .filter { YearMonth.from(it.dueDate) == month }
                .forEach { bill ->
                    val current = dayMap[bill.dueDate] ?: DaySpendingSummary(
                        date = bill.dueDate,
                        expenseVnd = 0L,
                        incomeVnd = 0L
                    )
                    dayMap[bill.dueDate] = current.copy(hasBill = true)
                }

            MonthlySummary(
                month = month,
                totalIncomeVnd = totalIncome,
                totalExpenseVnd = totalExpense,
                availableBalanceVnd = totalIncome - totalExpense,
                monthlyLimitVnd = settings.monthlyLimitVnd,
                budgetUsagePercent = usagePercent,
                photoCount = transactions.count { !it.photoUri.isNullOrBlank() },
                dailyMap = dayMap
            )
        }
    }
}
