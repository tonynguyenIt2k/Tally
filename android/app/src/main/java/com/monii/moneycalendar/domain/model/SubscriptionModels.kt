package com.monii.moneycalendar.domain.model

enum class SubscriptionTier(val storageKey: String) {
    FREE("FREE"),
    VIP_MONTHLY("VIP_MONTHLY"),
    VIP_YEARLY("VIP_YEARLY"),
    VIP_LIFETIME("VIP_LIFETIME");

    companion object {
        fun fromKey(raw: String?): SubscriptionTier = when (raw?.uppercase()) {
            "VIP_MONTHLY" -> VIP_MONTHLY
            "VIP_YEARLY" -> VIP_YEARLY
            "VIP_LIFETIME" -> VIP_LIFETIME
            else -> FREE
        }
    }
}

enum class SubscriptionSource(val storageKey: String) {
    TRIAL("TRIAL"),
    PROMO("PROMO"),
    ADMIN("ADMIN"),
    BANK_TRANSFER("BANK_TRANSFER");

    companion object {
        fun fromKey(raw: String?): SubscriptionSource = when (raw?.uppercase()) {
            "PROMO" -> PROMO
            "ADMIN" -> ADMIN
            "BANK_TRANSFER" -> BANK_TRANSFER
            else -> TRIAL
        }
    }
}

enum class EntitlementStatus {
    VIP,
    TRIAL,
    EXPIRED
}

data class SubscriptionInfo(
    val uid: String = "",
    val tier: SubscriptionTier = SubscriptionTier.FREE,
    val vipUntilMs: Long = 0L,
    val trialEndsAtMs: Long = 0L,
    val source: SubscriptionSource = SubscriptionSource.TRIAL,
    val lastPromoCode: String? = null,
    val isLocked: Boolean = false,
    val lockReason: String? = null,
    val lockedUntilMs: Long = 0L,
    val isPermanentLock: Boolean = false,
    val lastDeviceId: String? = null,
    val trialEligible: Boolean = true
)

data class AdminManagedUser(
    val uid: String,
    val userName: String,
    val email: String,
    val monthlyLimitVnd: Long = 0L,
    val createdAtMs: Long = 0L,
    val subscription: SubscriptionInfo? = null
)

data class EntitlementSnapshot(
    val status: EntitlementStatus,
    val hasAccess: Boolean,
    val isLifetime: Boolean = false,
    val daysLeft: Int,
    val hoursLeft: Int,
    val expiresAtMs: Long
)

data class PromoCodeInfo(
    val code: String,
    val planTier: SubscriptionTier = SubscriptionTier.VIP_YEARLY,
    val durationDays: Int = 365,
    val maxUses: Int = 1,
    val usedCount: Int = 0,
    val active: Boolean = true,
    val expiresAtMs: Long = 0L,
    val note: String? = null,
    val createdBy: String = ""
)

data class BillingConfig(
    val bankCode: String = "MB",
    val bankName: String = "MB Bank",
    val accountNumber: String = "",
    val accountName: String = "",
    val transferPrefix: String = "TALLY",
    val autoApproveEnabled: Boolean = true
) {
    val isConfigured: Boolean
        get() = bankCode.isNotBlank() && accountNumber.length >= 6 && accountName.isNotBlank()
}

data class PaymentOrderInfo(
    val orderId: String,
    val uid: String,
    val userName: String,
    val userEmail: String,
    val planTier: SubscriptionTier, // VIP_MONTHLY or VIP_LIFETIME
    val amountVnd: Long,
    val durationDays: Int, // 30 or 0
    val transferCode: String,
    val status: String, // PENDING | PAID | REJECTED
    val bankRefNote: String? = null,
    val approvedBy: String? = null,
    val createdAtMs: Long = 0L
)

object VipConstants {
    const val VIP_MONTHLY_PRICE_VND = 89_000L
    const val VIP_YEARLY_PRICE_VND = 89_000L
    const val VIP_LIFETIME_PRICE_VND = 299_000L
    const val VIP_LIFETIME_SENTINEL_MS = 4_102_444_799_000L // 2099-12-31T23:59:59Z
    const val TRIAL_DURATION_DAYS = 3L
    const val DAY_MS = 24L * 60L * 60L * 1000L
    const val HOUR_MS = 60L * 60L * 1000L
    const val ADMIN_EMAIL = "hungboa5075@gmail.com"
    const val PUBLIC_APP_URL = "https://ais-pre-iubv3ar442azkytudgnehm-928098287051.asia-southeast1.run.app"
    private val PROMO_CODE_REGEX = Regex("^[A-Z0-9_-]{4,32}$")

    val VIETQR_BANKS: List<Pair<String, String>> = listOf(
        "MB" to "MB Bank",
        "VCB" to "Vietcombank",
        "TCB" to "Techcombank",
        "BIDV" to "BIDV",
        "ICB" to "VietinBank",
        "ACB" to "ACB",
        "TPB" to "TPBank",
        "VPB" to "VPBank",
        "STB" to "Sacombank",
        "VBA" to "Agribank",
        "MSB" to "MSB",
        "OCB" to "OCB",
        "VIB" to "VIB",
        "HDB" to "HDBank",
        "SHB" to "SHB",
        "CAKE" to "Cake",
        "TIMO" to "Timo"
    )

    fun normalizePromoCode(raw: String): String {
        return raw.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "").take(32)
    }

    fun isValidPromoCodeFormat(code: String): Boolean {
        return PROMO_CODE_REGEX.matches(code)
    }

    fun buildPromoQrPayload(code: String): String {
        val normalized = normalizePromoCode(code)
        val encoded = java.net.URLEncoder.encode(normalized, "UTF-8")
        return "$PUBLIC_APP_URL/?redeem=$encoded"
    }

    fun extractPromoCodeFromQr(raw: String): String? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 512) return null

        // 1. tally://promo/CODE
        val schemeMatch = Regex("^tally://promo/([A-Za-z0-9_-]{4,32})(?:[/?#]|$)", RegexOption.IGNORE_CASE)
            .find(trimmed)
        if (schemeMatch != null) {
            val code = normalizePromoCode(schemeMatch.groupValues[1])
            return if (isValidPromoCodeFormat(code)) code else null
        }

        // 2. HTTP/HTTPS URL with ?promo=CODE, ?code=CODE, or /promo/CODE (never opened)
        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            return runCatching {
                val uri = java.net.URI(trimmed)
                val query = uri.query.orEmpty()
                val param = query.split("&").firstNotNullOfOrNull { pair ->
                    val idx = pair.indexOf('=')
                    if (idx <= 0) null
                    else {
                        val k = pair.substring(0, idx).lowercase()
                        val v = java.net.URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                        if (k == "promo" || k == "code" || k == "redeem") v else null
                    }
                }
                if (param != null) {
                    val code = normalizePromoCode(param)
                    if (isValidPromoCodeFormat(code)) return@runCatching code
                }
                val pathMatch = Regex("/promo/([A-Za-z0-9_-]{4,32})(?:/|$)", RegexOption.IGNORE_CASE)
                    .find(uri.path.orEmpty())
                if (pathMatch != null) {
                    val code = normalizePromoCode(pathMatch.groupValues[1])
                    if (isValidPromoCodeFormat(code)) return@runCatching code
                }
                null
            }.getOrNull()
        }

        // 3. Plain raw promo code (strict format)
        if (Regex("^[A-Za-z0-9_-]{4,32}$").matches(trimmed)) {
            val code = normalizePromoCode(trimmed)
            return if (isValidPromoCodeFormat(code)) code else null
        }

        return null
    }

    fun buildVietQrUrl(config: BillingConfig, amountVnd: Long, transferCode: String): String {
        val bank = java.net.URLEncoder.encode(config.bankCode.trim().uppercase(), "UTF-8")
        val acc = java.net.URLEncoder.encode(config.accountNumber.trim(), "UTF-8")
        val info = java.net.URLEncoder.encode(transferCode.trim().uppercase(), "UTF-8")
        val name = java.net.URLEncoder.encode(config.accountName.trim(), "UTF-8")
        return "https://img.vietqr.io/image/$bank-$acc-compact2.png?amount=$amountVnd&addInfo=$info&accountName=$name"
    }

    fun isCurrentlyLocked(
        sub: SubscriptionInfo?,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (sub == null || !sub.isLocked) return false
        if (sub.isPermanentLock) return true
        if (sub.lockedUntilMs > 0L && sub.lockedUntilMs <= nowMs) return false
        return true
    }

    fun evaluateEntitlement(
        sub: SubscriptionInfo,
        nowMs: Long = System.currentTimeMillis()
    ): EntitlementSnapshot {
        if (isCurrentlyLocked(sub, nowMs)) {
            return EntitlementSnapshot(
                status = EntitlementStatus.EXPIRED,
                hasAccess = false,
                isLifetime = false,
                daysLeft = 0,
                hoursLeft = 0,
                expiresAtMs = 0L
            )
        }
        if (sub.tier == SubscriptionTier.VIP_LIFETIME) {
            return EntitlementSnapshot(
                status = EntitlementStatus.VIP,
                hasAccess = true,
                isLifetime = true,
                daysLeft = 9999,
                hoursLeft = 9999,
                expiresAtMs = VIP_LIFETIME_SENTINEL_MS
            )
        }
        if ((sub.tier == SubscriptionTier.VIP_YEARLY || sub.tier == SubscriptionTier.VIP_MONTHLY) && sub.vipUntilMs > nowMs) {
            val diff = sub.vipUntilMs - nowMs
            return EntitlementSnapshot(
                status = EntitlementStatus.VIP,
                hasAccess = true,
                isLifetime = false,
                daysLeft = ((diff + DAY_MS - 1L) / DAY_MS).toInt().coerceAtLeast(1),
                hoursLeft = ((diff + HOUR_MS - 1L) / HOUR_MS).toInt().coerceAtLeast(1),
                expiresAtMs = sub.vipUntilMs
            )
        }
        if (sub.trialEndsAtMs > nowMs) {
            val diff = sub.trialEndsAtMs - nowMs
            return EntitlementSnapshot(
                status = EntitlementStatus.TRIAL,
                hasAccess = true,
                isLifetime = false,
                daysLeft = ((diff + DAY_MS - 1L) / DAY_MS).toInt().coerceAtLeast(1),
                hoursLeft = ((diff + HOUR_MS - 1L) / HOUR_MS).toInt().coerceAtLeast(1),
                expiresAtMs = sub.trialEndsAtMs
            )
        }
        return EntitlementSnapshot(
            status = EntitlementStatus.EXPIRED,
            hasAccess = false,
            isLifetime = false,
            daysLeft = 0,
            hoursLeft = 0,
            expiresAtMs = 0L
        )
    }
}
