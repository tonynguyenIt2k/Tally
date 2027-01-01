package com.monii.moneycalendar.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import com.monii.moneycalendar.domain.model.TransactionCategory
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

enum class AppLanguage(val code: String, val label: String) {
    VI("vi", "Tiếng Việt"),
    EN("en", "English");

    val isEn: Boolean get() = this == EN

    companion object {
        fun fromCode(raw: String?): AppLanguage = when (raw?.lowercase()) {
            "en" -> EN
            else -> VI
        }
    }
}

val LocalAppLanguage = compositionLocalOf { AppLanguage.VI }

@Composable
fun tr(vi: String, en: String): String {
    return if (LocalAppLanguage.current.isEn) en else vi
}

fun trLang(lang: AppLanguage, vi: String, en: String): String {
    return if (lang.isEn) en else vi
}

private val EN_MONTH_SHORT = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

fun formatMonthLabelByLang(ym: YearMonth, lang: AppLanguage): String {
    return if (lang.isEn) {
        "${EN_MONTH_SHORT.getOrElse(ym.monthValue - 1) { "Jan" }} ${ym.year}"
    } else {
        "Thg ${ym.monthValue}, ${ym.year}"
    }
}

fun formatFullDateByLang(date: LocalDate, lang: AppLanguage): String {
    return if (lang.isEn) {
        "${EN_MONTH_SHORT.getOrElse(date.monthValue - 1) { "Jan" }} ${date.dayOfMonth}, ${date.year}"
    } else {
        "%02d/%02d/%04d".format(date.dayOfMonth, date.monthValue, date.year)
    }
}

fun dayOfWeekByLang(day: DayOfWeek, lang: AppLanguage): String = if (lang.isEn) {
    when (day) {
        DayOfWeek.MONDAY -> "Monday"
        DayOfWeek.TUESDAY -> "Tuesday"
        DayOfWeek.WEDNESDAY -> "Wednesday"
        DayOfWeek.THURSDAY -> "Thursday"
        DayOfWeek.FRIDAY -> "Friday"
        DayOfWeek.SATURDAY -> "Saturday"
        DayOfWeek.SUNDAY -> "Sunday"
    }
} else {
    when (day) {
        DayOfWeek.MONDAY -> "Thứ Hai"
        DayOfWeek.TUESDAY -> "Thứ Ba"
        DayOfWeek.WEDNESDAY -> "Thứ Tư"
        DayOfWeek.THURSDAY -> "Thứ Năm"
        DayOfWeek.FRIDAY -> "Thứ Sáu"
        DayOfWeek.SATURDAY -> "Thứ Bảy"
        DayOfWeek.SUNDAY -> "Chủ Nhật"
    }
}

fun TransactionCategory.displayLabel(lang: AppLanguage): String = if (lang.isEn) {
    when (this) {
        TransactionCategory.FOOD -> "Food & Dining"
        TransactionCategory.DRINK -> "Coffee & Drinks"
        TransactionCategory.TRANSPORT -> "Transport"
        TransactionCategory.SHOPPING -> "Shopping"
        TransactionCategory.HOUSING -> "Housing & Bills"
        TransactionCategory.ENTERTAINMENT -> "Entertainment"
        TransactionCategory.HEALTH -> "Health"
        TransactionCategory.SALARY -> "Salary"
        TransactionCategory.BONUS -> "Bonus"
        TransactionCategory.OTHER -> "Other"
    }
} else {
    labelVi
}

@Composable
fun TransactionCategory.localizedLabel(): String = displayLabel(LocalAppLanguage.current)
