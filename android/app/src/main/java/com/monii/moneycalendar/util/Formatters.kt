package com.monii.moneycalendar.util

import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import java.text.NumberFormat
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val VI_LOCALE: Locale = Locale.forLanguageTag("vi-VN")
private val DATE_SHORT_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
private val DATE_FULL_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

fun formatVnd(amount: Long, hideAmount: Boolean = false): String {
    if (hideAmount) return "•••••• ₫"
    val nf = NumberFormat.getNumberInstance(VI_LOCALE)
    return "${nf.format(amount)} ₫"
}

fun formatSignedVnd(amount: Long, isIncome: Boolean, hideAmount: Boolean = false): String {
    if (hideAmount) return if (isIncome) "+••••" else "-••••"
    val prefix = if (isIncome) "+" else "-"
    return "$prefix${formatVnd(amount)}"
}

fun formatCompactVnd(amount: Long): String = when {
    amount >= 1_000_000_000L -> {
        val b = amount / 1_000_000_000.0
        if (b % 1.0 == 0.0) "${b.toInt()}B" else String.format(Locale.US, "%.1fB", b)
    }
    amount >= 1_000_000L -> {
        val m = amount / 1_000_000.0
        if (m % 1.0 == 0.0) "${m.toInt()}M" else String.format(Locale.US, "%.1fM", m)
    }
    amount >= 1_000L -> "${amount / 1_000L}k"
    else -> amount.toString()
}

fun formatShortDate(date: LocalDate): String = date.format(DATE_SHORT_FMT)

fun formatFullDate(date: LocalDate): String = date.format(DATE_FULL_FMT)

fun formatMonthLabel(month: YearMonth): String = "Thg ${month.monthValue}, ${month.year}"

data class ParsedVoiceTransaction(
    val title: String,
    val amountVnd: Long,
    val type: TransactionType,
    val category: TransactionCategory
)

/**
 * Parses natural Vietnamese quick-entry text such as:
 * "Cà phê 35k", "Ăn trưa 55 nghìn", "Nhận lương 20 triệu", "Đổ xăng 120.000".
 */
fun parseVietnameseTransaction(raw: String): ParsedVoiceTransaction? {
    val text = raw.trim()
    if (text.isBlank()) return null
    val lower = text.lowercase(VI_LOCALE)

    val regex = Regex("""(\d+(?:[.,]\d+)?)\s*(tỷ|ty|triệu|trieu|tr|củ|cu|nghìn|nghin|ngàn|ngan|k|đ|d|vnd)?""", RegexOption.IGNORE_CASE)
    val matches = regex.findAll(text).toList()
    val chosen = matches.lastOrNull() ?: return null

    val numStr = chosen.groupValues[1]
    val unit = chosen.groupValues[2].lowercase(VI_LOCALE)

    val multiplier = when (unit) {
        "tỷ", "ty" -> 1_000_000_000.0
        "triệu", "trieu", "tr", "củ", "cu" -> 1_000_000.0
        "nghìn", "nghin", "ngàn", "ngan", "k" -> 1_000.0
        else -> 1.0
    }

    val parsedNumber = if (multiplier == 1.0 && (numStr.contains('.') || numStr.contains(','))) {
        numStr.replace(".", "").replace(",", "").toDoubleOrNull() ?: return null
    } else {
        numStr.replace(",", ".").toDoubleOrNull() ?: return null
    }

    val amountVnd = (parsedNumber * multiplier).toLong().coerceAtLeast(0L)
    if (amountVnd <= 0L) return null

    val cleanedTitle = text
        .replaceRange(chosen.range, "")
        .replace(Regex("""\s+"""), " ")
        .trim()
        .trim('-', ',', '.', ':')
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(VI_LOCALE) else it.toString() }

    val isIncome = listOf("lương", "luong", "thưởng", "thuong", "thu ", "nhận", "nhan", "hoàn tiền", "hoan tien", "bán", "ban ")
        .any { lower.contains(it) }

    val category = when {
        isIncome && (lower.contains("thưởng") || lower.contains("phụ cấp")) -> TransactionCategory.BONUS
        isIncome -> TransactionCategory.SALARY
        else -> LocationExpenseResolver.inferCategoryFromText(lower) ?: when {
            listOf("cà phê", "ca phe", "cafe", "coffee", "trà", "tra sua", "nước ngọt", "sinh tố", "trà sữa").any { lower.contains(it) } -> TransactionCategory.DRINK
            listOf("phở", "pho", "bún", "bun", "cơm", "ăn", "bánh", "kimbap", "lẩu", "pizza", "gà", "sáng", "trưa", "tối", "nem", "nướng", "nuong").any { lower.contains(it) } -> TransactionCategory.FOOD
            listOf("xăng", "xang", "grab", "taxi", "xe", "bus", "gửi xe", "đi lại", "ve tau", "vé").any { lower.contains(it) } -> TransactionCategory.TRANSPORT
            listOf("điện", "dien", "tiền nước", "internet", "wifi", "thuê nhà", "thue nha", "phòng trọ", "chung cư").any { lower.contains(it) } -> TransactionCategory.HOUSING
            listOf("mua", "áo", "ao", "quần", "giày", "shopee", "lazada", "tiki", "siêu thị", "sieu thi", "loa", "tai nghe", "điện thoại", "phụ kiện", "chuột", "bàn phím").any { lower.contains(it) } -> TransactionCategory.SHOPPING
            listOf("thuốc", "thuoc", "khám", "kham", "bệnh viện", "gym", "nha khoa").any { lower.contains(it) } -> TransactionCategory.HEALTH
            listOf("phim", "phim ảnh", "game", "netflix", "du lịch", "du lich", "karaoke", "bida").any { lower.contains(it) } -> TransactionCategory.ENTERTAINMENT
            else -> TransactionCategory.OTHER
        }
    }

    return ParsedVoiceTransaction(
        title = cleanedTitle.ifBlank { category.labelVi },
        amountVnd = amountVnd,
        type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
        category = category
    )
}

fun categoryEmoji(category: TransactionCategory): String = when (category) {
    TransactionCategory.FOOD -> "🍜"
    TransactionCategory.DRINK -> "☕"
    TransactionCategory.TRANSPORT -> "🛵"
    TransactionCategory.SHOPPING -> "🛍️"
    TransactionCategory.HOUSING -> "🏠"
    TransactionCategory.ENTERTAINMENT -> "🎬"
    TransactionCategory.HEALTH -> "💊"
    TransactionCategory.SALARY -> "💰"
    TransactionCategory.BONUS -> "🎁"
    TransactionCategory.OTHER -> "📌"
}
