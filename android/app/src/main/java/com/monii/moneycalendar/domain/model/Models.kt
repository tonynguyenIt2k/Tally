package com.monii.moneycalendar.domain.model

import java.time.LocalDate
import java.time.YearMonth

enum class TransactionType {
    EXPENSE,
    INCOME
}

enum class TransactionCategory(val labelVi: String) {
    FOOD("Ăn uống"),
    DRINK("Cà phê & Nước"),
    TRANSPORT("Di chuyển"),
    SHOPPING("Mua sắm"),
    HOUSING("Nhà cửa & Hóa đơn"),
    ENTERTAINMENT("Giải trí"),
    HEALTH("Sức khỏe"),
    SALARY("Lương"),
    BONUS("Thưởng & Phụ cấp"),
    OTHER("Khác")
}

data class Transaction(
    val id: String,
    val title: String,
    val amountVnd: Long,
    val type: TransactionType,
    val category: TransactionCategory,
    val date: LocalDate,
    val note: String? = null,
    val photoUri: String? = null,
    val isBillPayment: Boolean = false,
    val isSynced: Boolean = false
)

data class Bill(
    val id: String,
    val title: String,
    val amountVnd: Long,
    val dueDate: LocalDate,
    val category: TransactionCategory,
    val recurringMonthly: Boolean,
    val isPaid: Boolean,
    val note: String? = null
)

data class DaySpendingSummary(
    val date: LocalDate,
    val expenseVnd: Long,
    val incomeVnd: Long,
    val photoUri: String? = null,
    val hasBill: Boolean = false
)

data class MonthlySummary(
    val month: YearMonth,
    val totalIncomeVnd: Long,
    val totalExpenseVnd: Long,
    val availableBalanceVnd: Long,
    val monthlyLimitVnd: Long,
    val budgetUsagePercent: Int,
    val photoCount: Int,
    val dailyMap: Map<LocalDate, DaySpendingSummary>
)

data class BudgetSettings(
    val userName: String = "Minh Anh",
    val monthlyLimitVnd: Long = 20_000_000L,
    val lowThresholdVnd: Long = 100_000L,
    val highThresholdVnd: Long = 500_000L
)
