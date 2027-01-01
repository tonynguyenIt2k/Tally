package com.monii.moneycalendar.data.local

import android.content.Context
import android.content.SharedPreferences
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.model.SubscriptionInfo
import com.monii.moneycalendar.domain.model.SubscriptionSource
import com.monii.moneycalendar.domain.model.SubscriptionTier
import com.monii.moneycalendar.domain.model.VipConstants
import com.monii.moneycalendar.presentation.theme.AppThemeMode
import com.monii.moneycalendar.util.AppLanguage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

data class AppUserState(
    val hasCompletedOnboarding: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isGuestMode: Boolean = false,
    val hasCompletedTour: Boolean = false,
    val isDarkTheme: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val hideAmounts: Boolean = false,
    val userName: String = "Minh Anh",
    val userEmail: String = "",
    val firebaseUid: String = "",
    val authProvider: String = "", // "google", "password", "guest"
    val emailVerified: Boolean = false,
    val hasSeededSample: Boolean = false,
    val vipTier: SubscriptionTier = SubscriptionTier.FREE,
    val vipUntilMs: Long = 0L,
    val trialEndsAtMs: Long = 0L,
    val vipSource: SubscriptionSource = SubscriptionSource.TRIAL,
    val lastPromoCode: String? = null,
    val isLocked: Boolean = false,
    val lockReason: String? = null,
    val lockedUntilMs: Long = 0L,
    val isPermanentLock: Boolean = false,
    val lastDeviceId: String? = null,
    val trialEligible: Boolean = true,
    val isAdmin: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.VI
) {
    val subscription: SubscriptionInfo
        get() = SubscriptionInfo(
            uid = firebaseUid,
            tier = vipTier,
            vipUntilMs = vipUntilMs,
            trialEndsAtMs = trialEndsAtMs,
            source = vipSource,
            lastPromoCode = lastPromoCode,
            isLocked = isLocked,
            lockReason = lockReason,
            lockedUntilMs = lockedUntilMs,
            isPermanentLock = isPermanentLock,
            lastDeviceId = lastDeviceId,
            trialEligible = trialEligible
        )
}

@Singleton
class AppPreferences @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("tally_prefs", Context.MODE_PRIVATE)

    private val _userState = MutableStateFlow(readUserState())
    val userState: StateFlow<AppUserState> = _userState.asStateFlow()

    private val _settings = MutableStateFlow(readBudgetSettings())
    val settings: StateFlow<BudgetSettings> = _settings.asStateFlow()

    private fun safeBool(key: String, default: Boolean): Boolean =
        runCatching { prefs.getBoolean(key, default) }.getOrDefault(default)

    private fun safeLong(key: String, default: Long): Long =
        runCatching { prefs.getLong(key, default) }.getOrDefault(default)

    private fun safeString(key: String, default: String): String =
        runCatching { prefs.getString(key, default) ?: default }.getOrDefault(default)

    private fun ensureLocalTrialStartMs(): Long {
        val saved = safeLong(KEY_LOCAL_TRIAL_STARTED_AT, 0L)
        if (saved > 0L) return saved
        val now = System.currentTimeMillis()
        prefs.edit().putLong(KEY_LOCAL_TRIAL_STARTED_AT, now).apply()
        return now
    }

    private fun readUserState(): AppUserState {
        val legacyDark = safeBool(KEY_DARK_THEME, false)
        val rawTheme = runCatching { prefs.getString(KEY_THEME_MODE, null) }.getOrNull()
        val mode = AppThemeMode.fromKey(rawTheme, fallbackDark = legacyDark)
        val localTrialEnd = ensureLocalTrialStartMs() + VipConstants.TRIAL_DURATION_DAYS * VipConstants.DAY_MS
        val storedTrialEnd = safeLong(KEY_VIP_TRIAL_ENDS_AT, 0L)
        return AppUserState(
            hasCompletedOnboarding = safeBool(KEY_ONBOARDING, false),
            isLoggedIn = safeBool(KEY_LOGGED_IN, false),
            isGuestMode = safeBool(KEY_GUEST_MODE, false),
            hasCompletedTour = safeBool(KEY_TOUR_DONE, false),
            isDarkTheme = mode.isDark,
            themeMode = mode,
            hideAmounts = safeBool(KEY_HIDE_AMOUNTS, false),
            userName = safeString(KEY_USER_NAME, "Minh Anh"),
            userEmail = safeString(KEY_USER_EMAIL, ""),
            firebaseUid = safeString(KEY_FIREBASE_UID, ""),
            authProvider = safeString(KEY_AUTH_PROVIDER, ""),
            emailVerified = safeBool(KEY_EMAIL_VERIFIED, false),
            hasSeededSample = safeBool(KEY_SEEDED_SAMPLE, false),
            vipTier = SubscriptionTier.fromKey(runCatching { prefs.getString(KEY_VIP_TIER, null) }.getOrNull()),
            vipUntilMs = safeLong(KEY_VIP_UNTIL_MS, 0L),
            trialEndsAtMs = if (storedTrialEnd > 0L) storedTrialEnd else localTrialEnd,
            vipSource = SubscriptionSource.fromKey(runCatching { prefs.getString(KEY_VIP_SOURCE, null) }.getOrNull()),
            lastPromoCode = runCatching { prefs.getString(KEY_VIP_LAST_PROMO, null) }.getOrNull()?.takeIf { it.isNotBlank() },
            isLocked = safeBool(KEY_VIP_IS_LOCKED, false),
            lockReason = runCatching { prefs.getString(KEY_VIP_LOCK_REASON, null) }.getOrNull()?.takeIf { it.isNotBlank() },
            lockedUntilMs = safeLong(KEY_VIP_LOCKED_UNTIL_MS, 0L),
            isPermanentLock = safeBool(KEY_VIP_IS_PERMANENT_LOCK, false),
            lastDeviceId = runCatching { prefs.getString(KEY_VIP_LAST_DEVICE_ID, null) }.getOrNull()?.takeIf { it.isNotBlank() },
            trialEligible = safeBool(KEY_VIP_TRIAL_ELIGIBLE, true),
            isAdmin = safeBool(KEY_IS_ADMIN, false),
            appLanguage = AppLanguage.fromCode(runCatching { prefs.getString(KEY_APP_LANGUAGE, null) }.getOrNull())
        )
    }

    private fun readBudgetSettings() = BudgetSettings(
        userName = safeString(KEY_USER_NAME, "Minh Anh"),
        monthlyLimitVnd = safeLong(KEY_MONTHLY_LIMIT, 20_000_000L),
        lowThresholdVnd = safeLong(KEY_LOW_THRESHOLD, 100_000L),
        highThresholdVnd = safeLong(KEY_HIGH_THRESHOLD, 500_000L)
    )

    fun setOnboardingCompleted() {
        prefs.edit().putBoolean(KEY_ONBOARDING, true).apply()
        _userState.value = readUserState()
    }

    fun setLoggedIn(
        name: String,
        email: String,
        isGuest: Boolean,
        firebaseUid: String = "",
        authProvider: String = if (isGuest) "guest" else "password",
        emailVerified: Boolean = false
    ) {
        val safeName = name.trim().ifBlank { "Minh Anh" }
        prefs.edit()
            .putBoolean(KEY_ONBOARDING, true)
            .putBoolean(KEY_LOGGED_IN, true)
            .putBoolean(KEY_GUEST_MODE, isGuest)
            .putString(KEY_USER_NAME, safeName)
            .putString(KEY_USER_EMAIL, email.trim())
            .putString(KEY_FIREBASE_UID, firebaseUid.trim())
            .putString(KEY_AUTH_PROVIDER, authProvider.trim())
            .putBoolean(KEY_EMAIL_VERIFIED, emailVerified)
            .apply {
                if (!isGuest) putBoolean(KEY_SEEDED_SAMPLE, false)
            }
            .apply()
        _userState.value = readUserState()
        _settings.value = readBudgetSettings()
    }

    fun updateEmailVerified(verified: Boolean) {
        prefs.edit().putBoolean(KEY_EMAIL_VERIFIED, verified).apply()
        _userState.value = readUserState()
    }

    fun logout() {
        // Note: intentionally preserve KEY_LOCAL_TRIAL_STARTED_AT so logging out cannot reset the 3-day trial.
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, false)
            .putBoolean(KEY_GUEST_MODE, false)
            .putString(KEY_FIREBASE_UID, "")
            .putString(KEY_AUTH_PROVIDER, "")
            .putBoolean(KEY_EMAIL_VERIFIED, false)
            .putBoolean(KEY_SEEDED_SAMPLE, false)
            .putBoolean(KEY_SETTINGS_DIRTY, false)
            .putString(KEY_VIP_TIER, SubscriptionTier.FREE.storageKey)
            .putLong(KEY_VIP_UNTIL_MS, 0L)
            .putLong(KEY_VIP_TRIAL_ENDS_AT, 0L)
            .putString(KEY_VIP_SOURCE, SubscriptionSource.TRIAL.storageKey)
            .putString(KEY_VIP_LAST_PROMO, "")
            .putBoolean(KEY_VIP_IS_LOCKED, false)
            .putString(KEY_VIP_LOCK_REASON, "")
            .putLong(KEY_VIP_LOCKED_UNTIL_MS, 0L)
            .putBoolean(KEY_VIP_IS_PERMANENT_LOCK, false)
            .putString(KEY_VIP_LAST_DEVICE_ID, "")
            .putBoolean(KEY_VIP_TRIAL_ELIGIBLE, true)
            .putBoolean(KEY_IS_ADMIN, false)
            .apply()
        _userState.value = readUserState()
    }

    fun updateSubscription(sub: SubscriptionInfo) {
        prefs.edit()
            .putString(KEY_VIP_TIER, sub.tier.storageKey)
            .putLong(KEY_VIP_UNTIL_MS, sub.vipUntilMs)
            .putLong(KEY_VIP_TRIAL_ENDS_AT, sub.trialEndsAtMs)
            .putString(KEY_VIP_SOURCE, sub.source.storageKey)
            .putString(KEY_VIP_LAST_PROMO, sub.lastPromoCode.orEmpty())
            .putBoolean(KEY_VIP_IS_LOCKED, sub.isLocked)
            .putString(KEY_VIP_LOCK_REASON, sub.lockReason.orEmpty())
            .putLong(KEY_VIP_LOCKED_UNTIL_MS, sub.lockedUntilMs)
            .putBoolean(KEY_VIP_IS_PERMANENT_LOCK, sub.isPermanentLock)
            .putString(KEY_VIP_LAST_DEVICE_ID, sub.lastDeviceId.orEmpty())
            .putBoolean(KEY_VIP_TRIAL_ELIGIBLE, sub.trialEligible)
            .apply()
        _userState.value = readUserState()
    }

    fun setAppLanguage(lang: AppLanguage) {
        prefs.edit().putString(KEY_APP_LANGUAGE, lang.code).apply()
        _userState.value = readUserState()
    }

    fun updateIsAdmin(isAdmin: Boolean) {
        prefs.edit().putBoolean(KEY_IS_ADMIN, isAdmin).apply()
        _userState.value = readUserState()
    }

    fun hasVipOrTrialAccess(): Boolean {
        return _userState.value.isAdmin || VipConstants.evaluateEntitlement(_userState.value.subscription).hasAccess
    }

    fun setTourCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_TOUR_DONE, completed).apply()
        _userState.value = readUserState()
    }

    fun setDarkTheme(dark: Boolean) {
        setThemeMode(if (dark) AppThemeMode.DARK else AppThemeMode.LIGHT)
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.edit()
            .putString(KEY_THEME_MODE, mode.storageKey)
            .putBoolean(KEY_DARK_THEME, mode.isDark)
            .apply()
        _userState.value = readUserState()
    }

    fun setHideAmounts(hide: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_AMOUNTS, hide).apply()
        _userState.value = readUserState()
    }

    fun markSampleSeeded() {
        prefs.edit().putBoolean(KEY_SEEDED_SAMPLE, true).apply()
        _userState.value = readUserState()
    }

    fun isSettingsDirty(): Boolean = safeBool(KEY_SETTINGS_DIRTY, false)

    fun markSettingsDirty(dirty: Boolean) {
        prefs.edit().putBoolean(KEY_SETTINGS_DIRTY, dirty).apply()
    }

    fun updateBudgetSettings(settings: BudgetSettings, markDirty: Boolean = true) {
        val safeName = settings.userName.trim().ifBlank { "Minh Anh" }
        val safeLow = settings.lowThresholdVnd.coerceAtLeast(10_000L)
        val safeHigh = settings.highThresholdVnd.coerceAtLeast(safeLow + 10_000L)
        prefs.edit()
            .putString(KEY_USER_NAME, safeName)
            .putLong(KEY_MONTHLY_LIMIT, settings.monthlyLimitVnd.coerceAtLeast(100_000L))
            .putLong(KEY_LOW_THRESHOLD, safeLow)
            .putLong(KEY_HIGH_THRESHOLD, safeHigh)
            .putBoolean(KEY_SETTINGS_DIRTY, markDirty)
            .apply {
                if (markDirty) putLong(KEY_SETTINGS_UPDATED_AT, System.currentTimeMillis())
            }
            .apply()
        _userState.value = readUserState()
        _settings.value = readBudgetSettings()
    }

    companion object {
        private const val KEY_ONBOARDING = "has_completed_onboarding"
        private const val KEY_LOGGED_IN = "is_logged_in"
        private const val KEY_GUEST_MODE = "is_guest_mode"
        private const val KEY_TOUR_DONE = "has_completed_tour"
        private const val KEY_DARK_THEME = "is_dark_theme"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_HIDE_AMOUNTS = "hide_amounts"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_FIREBASE_UID = "firebase_uid"
        private const val KEY_AUTH_PROVIDER = "auth_provider"
        private const val KEY_EMAIL_VERIFIED = "email_verified"
        private const val KEY_MONTHLY_LIMIT = "monthly_limit_vnd"
        private const val KEY_LOW_THRESHOLD = "low_threshold_vnd"
        private const val KEY_HIGH_THRESHOLD = "high_threshold_vnd"
        private const val KEY_SEEDED_SAMPLE = "has_seeded_sample"
        private const val KEY_SETTINGS_DIRTY = "settings_dirty_for_cloud"
        private const val KEY_SETTINGS_UPDATED_AT = "settings_updated_at"
        private const val KEY_LOCAL_TRIAL_STARTED_AT = "local_trial_started_at_ms"
        private const val KEY_VIP_TIER = "vip_tier"
        private const val KEY_VIP_UNTIL_MS = "vip_until_ms"
        private const val KEY_VIP_TRIAL_ENDS_AT = "vip_trial_ends_at_ms"
        private const val KEY_VIP_SOURCE = "vip_source"
        private const val KEY_VIP_LAST_PROMO = "vip_last_promo"
        private const val KEY_VIP_IS_LOCKED = "vip_is_locked"
        private const val KEY_VIP_LOCK_REASON = "vip_lock_reason"
        private const val KEY_VIP_LOCKED_UNTIL_MS = "vip_locked_until_ms"
        private const val KEY_VIP_IS_PERMANENT_LOCK = "vip_is_permanent_lock"
        private const val KEY_VIP_LAST_DEVICE_ID = "vip_last_device_id"
        private const val KEY_VIP_TRIAL_ELIGIBLE = "vip_trial_eligible"
        private const val KEY_IS_ADMIN = "is_admin_manager"
        private const val KEY_APP_LANGUAGE = "app_language"
    }
}
