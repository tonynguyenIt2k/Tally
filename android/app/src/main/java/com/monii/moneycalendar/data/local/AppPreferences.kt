package com.monii.moneycalendar.data.local

import android.content.Context
import android.content.SharedPreferences
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.presentation.theme.AppThemeMode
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
    val hasSeededSample: Boolean = false
)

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

    private fun readUserState(): AppUserState {
        val legacyDark = safeBool(KEY_DARK_THEME, false)
        val rawTheme = runCatching { prefs.getString(KEY_THEME_MODE, null) }.getOrNull()
        val mode = AppThemeMode.fromKey(rawTheme, fallbackDark = legacyDark)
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
            hasSeededSample = safeBool(KEY_SEEDED_SAMPLE, false)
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
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, false)
            .putBoolean(KEY_GUEST_MODE, false)
            .putString(KEY_FIREBASE_UID, "")
            .putString(KEY_AUTH_PROVIDER, "")
            .putBoolean(KEY_EMAIL_VERIFIED, false)
            .putBoolean(KEY_SEEDED_SAMPLE, false)
            .putBoolean(KEY_SETTINGS_DIRTY, false)
            .apply()
        _userState.value = readUserState()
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
    }
}
