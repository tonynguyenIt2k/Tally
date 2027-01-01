package com.monii.moneycalendar.domain.model

enum class SubscriptionTier(val storageKey: String) {
    FREE("FREE"),
    VIP_YEARLY("VIP_YEARLY");

    companion object {
        fun fromKey(raw: String?): SubscriptionTier = when (raw?.uppercase()) {
            "VIP_YEARLY" -> VIP_YEARLY
            else -> FREE
        }
    }
}

enum class SubscriptionSource(val storageKey: String) {
    TRIAL("TRIAL"),
    PROMO("PROMO"),
    ADMIN("ADMIN");

    companion object {
        fun fromKey(raw: String?): SubscriptionSource = when (raw?.uppercase()) {
            "PROMO" -> PROMO
            "ADMIN" -> ADMIN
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
    val lastPromoCode: String? = null
)

data class EntitlementSnapshot(
    val status: EntitlementStatus,
    val hasAccess: Boolean,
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

object VipConstants {
    const val VIP_YEARLY_PRICE_VND = 89_000L
    const val TRIAL_DURATION_DAYS = 3L
    const val DAY_MS = 24L * 60L * 60L * 1000L
    const val HOUR_MS = 60L * 60L * 1000L
    const val ADMIN_EMAIL = "teahonglove2608@gmail.com"
    private val PROMO_CODE_REGEX = Regex("^[A-Z0-9_-]{4,32}$")

    fun normalizePromoCode(raw: String): String {
        return raw.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "").take(32)
    }

    fun isValidPromoCodeFormat(code: String): Boolean {
        return PROMO_CODE_REGEX.matches(code)
    }

    fun evaluateEntitlement(
        sub: SubscriptionInfo,
        nowMs: Long = System.currentTimeMillis()
    ): EntitlementSnapshot {
        if (sub.tier == SubscriptionTier.VIP_YEARLY && sub.vipUntilMs > nowMs) {
            val diff = sub.vipUntilMs - nowMs
            return EntitlementSnapshot(
                status = EntitlementStatus.VIP,
                hasAccess = true,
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
                daysLeft = ((diff + DAY_MS - 1L) / DAY_MS).toInt().coerceAtLeast(1),
                hoursLeft = ((diff + HOUR_MS - 1L) / HOUR_MS).toInt().coerceAtLeast(1),
                expiresAtMs = sub.trialEndsAtMs
            )
        }
        return EntitlementSnapshot(
            status = EntitlementStatus.EXPIRED,
            hasAccess = false,
            daysLeft = 0,
            hoursLeft = 0,
            expiresAtMs = 0L
        )
    }
}
