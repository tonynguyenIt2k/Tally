package com.monii.moneycalendar.util

import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import java.text.Normalizer
import java.util.Locale

data class ParsedBankTransaction(
    val title: String,
    val amountVnd: Long,
    val type: TransactionType,
    val category: TransactionCategory,
    val sourceLabel: String,
    val recipientKey: String? = null,
    val isStrongKeywordMatch: Boolean = false
)

/**
 * Pure-Kotlin parser for Vietnamese bank & e-wallet transfer notifications.
 *
 * Extracts the transaction amount (ignoring balance segments like "SD:", "Số dư:"),
 * determines expense vs income, and classifies into smart categories such as:
 * - TRANSPORT (đổ xăng, petrolimex, grab, gửi xe...)
 * - DRINK (trà sữa, cà phê, Highlands, Phúc Long...)
 * - FOOD (ăn vặt, bánh tráng, cơm, bún, phở, đồ ăn...)
 * - HOUSING (điện, nước, internet, tiền nhà...)
 * - SHOPPING (shopee, siêu thị, winmart, circle k...)
 * - HEALTH (thuốc, bệnh viện, nha khoa...)
 * - ENTERTAINMENT (phim, CGV, netflix, spotify...)
 * - OTHER (chuyển khoản chung / không rõ nội dung)
 */
object BankNotificationParser {

    val SUPPORTED_PACKAGES: Map<String, String> = mapOf(
        "com.VCB" to "Vietcombank",
        "com.mbmobile" to "MB Bank",
        "vn.com.techcombank.bb.app" to "Techcombank",
        "com.vnpay.bidv" to "BIDV",
        "com.vietinbank.ipay" to "VietinBank",
        "com.vnpay.Agribank3g" to "Agribank",
        "mobile.acb.com.vn" to "ACB",
        "com.tpb.mb.gprsandroid" to "TPBank",
        "com.vnpay.vpbankonline" to "VPBank",
        "com.vpbank.neodigi" to "VPBank NEO",
        "com.sacombank.ewallet" to "Sacombank",
        "com.vnpay.hdbank" to "HDBank",
        "com.ocb.omni" to "OCB",
        "com.vn.vib.mobileapp" to "VIB",
        "vn.com.msb.smartBanking" to "MSB",
        "io.lifestyle.plus" to "Timo",
        "xyz.be.cake" to "Cake",
        "com.mservice.momotransfer" to "MoMo",
        "vn.com.vng.zalopay" to "ZaloPay",
        "com.beeasy.airpay" to "ShopeePay",
        "com.vnpay.consumer" to "VNPay"
    )

    private val IGNORED_PACKAGES = setOf(
        "com.tally.moneycalendar",
        "com.monii.moneycalendar",
        "com.facebook.orca",
        "com.zing.zalo",
        "org.telegram.messenger",
        "com.whatsapp",
        "com.android.mms",
        "com.google.android.apps.messaging"
    )

    private val BANK_FALLBACK_KEYWORDS = listOf(
        "bien dong so du",
        "so du:",
        "sd:",
        "gd:",
        "giao dich",
        "tai khoan",
        "chuyen khoan",
        "chuyen tien",
        "thanh toan thanh cong"
    )

    private val SIGNED_AMOUNT_REGEX = Regex(
        """([+-])\s*(\d{1,3}(?:[.,]\d{3})+|\d{4,12})\s*(?:vnd|vnđ|đ|d\b)?""",
        RegexOption.IGNORE_CASE
    )

    private val UNSIGNED_VND_REGEX = Regex(
        """(\d{1,3}(?:[.,]\d{3})+|\d{4,12})\s*(?:vnd|vnđ|đ)""",
        RegexOption.IGNORE_CASE
    )

    private val BALANCE_SEGMENT_REGEX = Regex(
        """(?:so du|số dư|sd|balance)\s*[:\-]?\s*[+-]?\s*[\d.,]+\s*(?:vnd|vnđ|đ|d\b)?""",
        RegexOption.IGNORE_CASE
    )

    private val DESCRIPTION_HINT_REGEX = Regex(
        """(?:noi dung|nội dung|nd|ref|content|dien giai|diễn giải|tai|tại|den|đến|tu|từ)\s*[:\-]\s*([^\n|;.]+)""",
        RegexOption.IGNORE_CASE
    )

    fun parse(
        packageName: String,
        notifTitle: String,
        notifText: String
    ): ParsedBankTransaction? {
        if (packageName in IGNORED_PACKAGES) return null

        val combined = listOf(notifTitle.trim(), notifText.trim())
            .filter { it.isNotBlank() }
            .joinToString(" | ")
        if (combined.length < 8) return null

        val combinedFolded = foldVi(combined)
        val knownBankName = SUPPORTED_PACKAGES[packageName]
        val isFallbackBank = knownBankName == null &&
            BANK_FALLBACK_KEYWORDS.count { combinedFolded.contains(it) } >= 2
        if (knownBankName == null && !isFallbackBank) return null

        // Skip OTP / promo / login notifications
        if (combinedFolded.contains("ma otp") ||
            combinedFolded.contains("khong chia se") ||
            combinedFolded.contains("dang nhap") ||
            combinedFolded.contains("khuyen mai") ||
            combinedFolded.contains("voucher") ||
            combinedFolded.contains("hoan tien len den")
        ) {
            return null
        }

        // Strip balance info (e.g. "SD: 12,500,000 VND") before extracting the delta amount
        val withoutBalance = BALANCE_SEGMENT_REGEX.replace(combined, " ")

        val signedMatch = SIGNED_AMOUNT_REGEX.find(withoutBalance)
        val amountVnd: Long
        val explicitSign: String?
        if (signedMatch != null) {
            explicitSign = signedMatch.groupValues[1]
            amountVnd = parseDigits(signedMatch.groupValues[2])
        } else {
            val unsignedMatch = UNSIGNED_VND_REGEX.find(withoutBalance) ?: return null
            explicitSign = null
            amountVnd = parseDigits(unsignedMatch.groupValues[1])
        }

        if (amountVnd < 1_000L || amountVnd > 500_000_000L) return null

        val type = when {
            explicitSign == "-" -> TransactionType.EXPENSE
            explicitSign == "+" -> TransactionType.INCOME
            isIncomeHint(combinedFolded) && !isExpenseHint(combinedFolded) -> TransactionType.INCOME
            isExpenseHint(combinedFolded) -> TransactionType.EXPENSE
            else -> TransactionType.EXPENSE
        }

        val detailRaw = DESCRIPTION_HINT_REGEX.find(withoutBalance)?.groupValues?.getOrNull(1)?.trim()
            ?: notifText.trim()
        val (category, smartTitle) = classify(combinedFolded, detailRaw, type)
        val recipientKey = extractRecipientKey(detailRaw, smartTitle)
        val strongMatch = category != TransactionCategory.OTHER

        return ParsedBankTransaction(
            title = smartTitle.take(60),
            amountVnd = amountVnd,
            type = type,
            category = category,
            sourceLabel = knownBankName ?: "Ngân hàng",
            recipientKey = recipientKey,
            isStrongKeywordMatch = strongMatch
        )
    }

    private fun extractRecipientKey(detailRaw: String, smartTitle: String): String? {
        // Common Vietnamese transfer format: "NGUYEN VAN DAI chuyen tien..." or "TOI QUAN PHO..."
        val beforeTransferVerb = detailRaw
            .split(Regex("""\b(?:chuyen khoan|chuyen tien|thanh toan|gui tien|ck|ct)\b""", RegexOption.IGNORE_CASE))
            .firstOrNull()
            ?.trim()
        return SmartExpenseMemory.normalizeRecipientKey(beforeTransferVerb)
            ?: SmartExpenseMemory.normalizeRecipientKey(detailRaw)
            ?: SmartExpenseMemory.normalizeRecipientKey(smartTitle)
    }

    private fun parseDigits(raw: String): Long {
        return raw.replace(".", "").replace(",", "").toLongOrNull() ?: 0L
    }

    private fun isExpenseHint(folded: String): Boolean {
        return listOf(
            "thanh toan", "chuyen tien", "chuyen khoan", "da chuyen",
            "tru tien", "rut tien", "mua hang", "tra tien", "quet ma", "vietqr"
        ).any { folded.contains(it) }
    }

    private fun isIncomeHint(folded: String): Boolean {
        return listOf(
            "nhan duoc", "chuyen den", "cong tien", "hoan tien",
            "tien luong", "nhan luong", "thuong", "nap tien vao vi"
        ).any { folded.contains(it) }
    }

    private fun classify(
        folded: String,
        detailRaw: String,
        type: TransactionType
    ): Pair<TransactionCategory, String> {
        if (type == TransactionType.INCOME) {
            return when {
                containsAny(folded, "luong", "salary", "payroll") ->
                    TransactionCategory.SALARY to "Tiền lương"
                containsAny(folded, "thuong", "bonus", "li xi") ->
                    TransactionCategory.BONUS to "Thưởng"
                containsAny(folded, "hoan tien", "cashback") ->
                    TransactionCategory.OTHER to "Hoàn tiền"
                else -> TransactionCategory.OTHER to cleanTitle(detailRaw, "Nhận chuyển khoản")
            }
        }

        return when {
            containsAny(folded, "do xang", "tien xang", "xang dau", "petrolimex", "pvoil", "shell") ->
                TransactionCategory.TRANSPORT to "Đổ xăng"
            containsAny(folded, "grab", "xanh sm", "be bike", "be car", "taxi", "mai linh", "gui xe", "giu xe", "ve xe", "ve tau") ->
                TransactionCategory.TRANSPORT to cleanTitle(detailRaw, "Di chuyển")
            containsAny(folded, "tra sua", "ca phe", "coffee", "cafe", "highlands", "phuc long", "starbucks", "katinat", "ding tea", "tocotoco", "mixue", "sinh to", "nuoc ep", "tra chanh", "tra dao") ->
                TransactionCategory.DRINK to cleanTitle(detailRaw, "Cà phê & Đồ uống")
            containsAny(folded, "an vat", "banh trang", "xien ban", "tra da", "kem", "che ", "oc ", "snack", "an dem") ->
                TransactionCategory.FOOD to "Ăn vặt"
            containsAny(folded, "an sang", "an trua", "an toi", "com ", "bun ", "pho ", "hu tieu", "mi ", "banh mi", "nem ", "lau ", "nuong", "nha hang", "quan an", "kfc", "lotteria", "jollibee", "pizza", "sushi", "shopeefood", "grabfood", "befood") ->
                TransactionCategory.FOOD to cleanTitle(detailRaw, "Ăn uống")
            containsAny(folded, "tien nha", "thue nha", "chung cu", "dien luc", "evn", "tien dien", "tien nuoc", "internet", "fpt telecom", "vnpt", "viettel", "cuoc dien thoai", "hoa don") ->
                TransactionCategory.HOUSING to cleanTitle(detailRaw, "Hóa đơn sinh hoạt")
            containsAny(folded, "shopee", "lazada", "tiki", "tiktok shop", "winmart", "bach hoa xanh", "coopmart", "big c", "go!", "circle k", "gs25", "familymart", "7-eleven", "sieu thi", "tap hoa", "mua sam", "dien may", "the gioi di dong", "cellphones", "loa ", "tai nghe") ->
                TransactionCategory.SHOPPING to cleanTitle(detailRaw, "Mua sắm")
            containsAny(folded, "long chau", "pharmacity", "an khang", "nha thuoc", "benh vien", "phong kham", "nha khoa", "kham benh", "thuoc") ->
                TransactionCategory.HEALTH to cleanTitle(detailRaw, "Sức khỏe")
            containsAny(folded, "cgv", "lotte cinema", "galaxy", "bhd", "netflix", "spotify", "karaoke", "game", "steam") ->
                TransactionCategory.ENTERTAINMENT to cleanTitle(detailRaw, "Giải trí")
            else ->
                TransactionCategory.OTHER to cleanTitle(detailRaw, "Chuyển khoản khác")
        }
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean {
        return keywords.any { text.contains(it) }
    }

    private fun cleanTitle(raw: String, fallback: String): String {
        val cleaned = raw
            .replace(Regex("""\b\d{6,}\b"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim(' ', '-', ':', '|', '.', ',')
        return if (cleaned.length in 3..45 && !cleaned.equals("gd", ignoreCase = true)) {
            cleaned.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        } else {
            fallback
        }
    }

    private fun foldVi(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return normalized
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd')
            .replace('Đ', 'D')
            .lowercase(Locale.ROOT)
    }
}
