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

/**
 * Exact December 2026 seed data matching src/data/seedData.ts:
 *  - Income:  +20.000.000 ₫
 *  - Expense: -6.125.000 ₫
 *  - Available: 13.875.000 ₫ (31% of 20.000.000 ₫ monthly limit)
 *  - Photos: 5 meal entries (days 3, 4, 5, 15, 19)
 *  - Bill highlight: day 20 (4M rent)
 */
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
            Transaction("tx-inc-1", "Lương tháng 12", 20_000_000L, TransactionType.INCOME, TransactionCategory.SALARY, LocalDate.of(2026, 12, 1), note = "Chuyển khoản lương cố định"),
            Transaction("tx-01", "Bánh mì ốp la", 25_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 1)),
            Transaction("tx-02", "Cơm trưa văn phòng", 50_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 2)),
            Transaction("tx-03", "Kimbap cuộn cá ngừ", 50_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 3), note = "Bữa trưa cùng đồng nghiệp", photoUri = "preset:kimbap"),
            Transaction("tx-04", "Mì cay & trà tắc", 27_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 4), note = "Quán quen gần công ty", photoUri = "preset:noodle"),
            Transaction("tx-05", "Phở bò tái nạm", 30_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 5), note = "Ăn sáng cuối tuần", photoUri = "preset:pho"),
            Transaction("tx-06", "Cà phê muối", 30_000L, TransactionType.EXPENSE, TransactionCategory.DRINK, LocalDate.of(2026, 12, 6)),
            Transaction("tx-07", "Xăng xe máy", 75_000L, TransactionType.EXPENSE, TransactionCategory.TRANSPORT, LocalDate.of(2026, 12, 7)),
            Transaction("tx-08", "Trà đá & bánh bao", 20_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 8)),
            Transaction("tx-09", "Đi siêu thị mini", 100_000L, TransactionType.EXPENSE, TransactionCategory.SHOPPING, LocalDate.of(2026, 12, 9)),
            Transaction("tx-10", "Mua áo khoác mùa đông", 500_000L, TransactionType.EXPENSE, TransactionCategory.SHOPPING, LocalDate.of(2026, 12, 10), note = "Đặt online freeship"),
            Transaction("tx-11", "Gửi xe & nước suối", 20_000L, TransactionType.EXPENSE, TransactionCategory.TRANSPORT, LocalDate.of(2026, 12, 11)),
            Transaction("tx-12", "Ăn tối lẩu mini", 100_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 12)),
            Transaction("tx-13", "Xôi mặn sáng", 25_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 13)),
            Transaction("tx-14", "Sinh tố bơ", 30_000L, TransactionType.EXPENSE, TransactionCategory.DRINK, LocalDate.of(2026, 12, 14)),
            Transaction("tx-15", "Cơm tấm sườn bì chả", 56_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 15), note = "Thêm ốp la trứng đào", photoUri = "preset:comtam"),
            Transaction("tx-16", "Trà sữa ô long", 60_000L, TransactionType.EXPENSE, TransactionCategory.DRINK, LocalDate.of(2026, 12, 16)),
            Transaction("tx-17", "Sách kỹ năng Kotlin", 100_000L, TransactionType.EXPENSE, TransactionCategory.ENTERTAINMENT, LocalDate.of(2026, 12, 17)),
            Transaction("tx-18", "Khám răng định kỳ", 160_000L, TransactionType.EXPENSE, TransactionCategory.HEALTH, LocalDate.of(2026, 12, 18)),
            Transaction("tx-19", "Cơm cuộn rong biển", 50_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 19), note = "Tự làm mang theo", photoUri = "preset:bento"),
            Transaction("tx-20", "Tiền thuê nhà tháng 12", 4_000_000L, TransactionType.EXPENSE, TransactionCategory.HOUSING, LocalDate.of(2026, 12, 20), note = "Chuyển khoản chủ nhà", isBillPayment = true),
            Transaction("tx-21", "Cơm gà xối mỡ", 63_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 21)),
            Transaction("tx-22", "Phở cuốn & trà đào", 58_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 22)),
            Transaction("tx-23", "Grab đi làm trời mưa", 69_000L, TransactionType.EXPENSE, TransactionCategory.TRANSPORT, LocalDate.of(2026, 12, 23)),
            Transaction("tx-24", "Quà Noel bạn thân", 125_000L, TransactionType.EXPENSE, TransactionCategory.ENTERTAINMENT, LocalDate.of(2026, 12, 24)),
            Transaction("tx-25", "Gửi xe máy", 5_000L, TransactionType.EXPENSE, TransactionCategory.TRANSPORT, LocalDate.of(2026, 12, 25)),
            Transaction("tx-26", "Bún thịt nướng", 50_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 26)),
            Transaction("tx-27", "Mua trái cây tươi", 89_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 27)),
            Transaction("tx-28", "Đổ xăng & rửa xe", 100_000L, TransactionType.EXPENSE, TransactionCategory.TRANSPORT, LocalDate.of(2026, 12, 28)),
            Transaction("tx-29", "Cơm trưa & cà phê sữa", 58_000L, TransactionType.EXPENSE, TransactionCategory.FOOD, LocalDate.of(2026, 12, 29), note = "Ghi nhanh buổi trưa")
        )

        val sampleBills = listOf(
            Bill("bill-rent", "Tiền thuê nhà tháng 12", 4_000_000L, LocalDate.of(2026, 12, 20), TransactionCategory.HOUSING, recurringMonthly = true, isPaid = true, note = "Phòng 402 · Thanh toán ngày 20 hàng tháng"),
            Bill("bill-internet", "Internet cáp quang FPT", 250_000L, LocalDate.of(2026, 12, 30), TransactionCategory.HOUSING, recurringMonthly = true, isPaid = false, note = "Tự động gia hạn cuối tháng"),
            Bill("bill-electric", "Tiền điện & nước sinh hoạt", 480_000L, LocalDate.of(2026, 12, 31), TransactionCategory.HOUSING, recurringMonthly = true, isPaid = false, note = "Chỉ số công tơ gửi qua Zalo"),
            Bill("bill-cloud", "Gói lưu trữ đám mây 200GB", 69_000L, LocalDate.of(2027, 1, 5), TransactionCategory.ENTERTAINMENT, recurringMonthly = true, isPaid = false, note = "Sao lưu ảnh hóa đơn tự động")
        )

        transactionDao.deleteAll()
        billDao.deleteAll()
        transactionDao.upsertAll(sampleTransactions.map { it.toEntity(synced = true) })
        billDao.upsertAll(sampleBills.map { it.toEntity() })
        prefs.markSampleSeeded()
    }

    suspend fun clearAll() = withContext(ioDispatcher) {
        transactionDao.deleteAll()
        billDao.deleteAll()
    }
}
