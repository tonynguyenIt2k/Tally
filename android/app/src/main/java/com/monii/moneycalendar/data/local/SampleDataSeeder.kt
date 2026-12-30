package com.monii.moneycalendar.data.local

import com.monii.moneycalendar.data.mapper.toEntity
import com.monii.moneycalendar.di.IoDispatcher
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SampleDataSeeder @Inject constructor(
    private val transactionDao: TransactionDao,
    private val billDao: BillDao,
    private val prefs: AppPreferences,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {
    suspend fun seedIfEmpty() = withContext(ioDispatcher) {
        if (transactionDao.countAll() == 0) {
            seedForce()
        }
    }

    suspend fun seedForce() = withContext(ioDispatcher) {
        val sampleTransactions = listOf(
            Transaction("sample-tx-1", "Lương tháng 12", 20_000_000L, TransactionType.INCOME, TransactionCategory.SALARY, LocalDate.of(2026, 12, 1), note = "Lương chính"),
            Transaction("sample-tx-2", "Cà phê sáng", 35_000L, TransactionType.EXPENSE, TransactionCategory.DRINK, LocalDate.of(2026, 12, 2)),
            Transaction("sample-tx-3", "Kimbap & trà đào", 75_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 3), note = "Ăn trưa cùng team"),
            Transaction("sample-tx-4", "Đổ xăng", 120_000L, TransactionType.EXPENSE, TransactionCategory.TRANSPORT, LocalDate.of(2026, 12, 5)),
            Transaction("sample-tx-5", "Mua sắm siêu thị", 480_000L, TransactionType.EXPENSE, TransactionCategory.SHOPPING, LocalDate.of(2026, 12, 7), note = "Thực phẩm cả tuần"),
            Transaction("sample-tx-6", "Phở bò & trà đá", 55_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 10)),
            Transaction("sample-tx-7", "Xem phim cuối tuần", 240_000L, TransactionType.EXPENSE, TransactionCategory.ENTERTAINMENT, LocalDate.of(2026, 12, 13)),
            Transaction("sample-tx-8", "Thưởng dự án", 2_500_000L, TransactionType.INCOME, TransactionCategory.BONUS, LocalDate.of(2026, 12, 15)),
            Transaction("sample-tx-9", "Tiền thuê nhà", 4_000_000L, TransactionType.EXPENSE, TransactionCategory.HOUSING, LocalDate.of(2026, 12, 20), isBillPayment = true),
            Transaction("sample-tx-10", "Tiền điện & nước", 620_000L, TransactionType.EXPENSE, TransactionCategory.HOUSING, LocalDate.of(2026, 12, 22), isBillPayment = true),
            Transaction("sample-tx-11", "Khám nha khoa", 350_000L, TransactionType.EXPENSE, TransactionCategory.HEALTH, LocalDate.of(2026, 12, 24)),
            Transaction("sample-tx-12", "Tiệc tối Noel", 680_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 25)),
            Transaction("sample-tx-13", "Grab đi làm", 65_000L, TransactionType.EXPENSE, TransactionCategory.TRANSPORT, LocalDate.of(2026, 12, 27)),
            Transaction("sample-tx-14", "Cà phê gặp bạn", 95_000L, TransactionType.EXPENSE, TransactionCategory.DRINK, LocalDate.of(2026, 12, 29))
        )

        val sampleBills = listOf(
            Bill("sample-bill-1", "Tiền thuê nhà", 4_000_000L, LocalDate.of(2026, 12, 20), TransactionCategory.HOUSING, recurringMonthly = true, isPaid = true, note = "Chuyển khoản chủ nhà"),
            Bill("sample-bill-2", "Điện & Nước", 620_000L, LocalDate.of(2026, 12, 22), TransactionCategory.HOUSING, recurringMonthly = true, isPaid = true),
            Bill("sample-bill-3", "Internet Wi-Fi", 250_000L, LocalDate.of(2026, 12, 31), TransactionCategory.HOUSING, recurringMonthly = true, isPaid = false, note = "Gói 300Mbps"),
            Bill("sample-bill-4", "Thẻ tập Gym", 450_000L, LocalDate.of(2027, 1, 5), TransactionCategory.HEALTH, recurringMonthly = true, isPaid = false)
        )

        transactionDao.upsertAll(sampleTransactions.map { it.toEntity(synced = true) })
        billDao.upsertAll(sampleBills.map { it.toEntity() })
        prefs.markSampleSeeded()
    }

    suspend fun clearAll() = withContext(ioDispatcher) {
        transactionDao.deleteAll()
        billDao.deleteAll()
    }
}
