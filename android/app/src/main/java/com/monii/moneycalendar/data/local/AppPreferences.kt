package com.monii.moneycalendar.data.local

import android.content.Context
import android.content.SharedPreferences
import com.monii.moneycalendar.domain.model.BudgetSettings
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
    val hideAmounts: Boolean = false,
    val userName: String = "Minh Anh",
    val userEmail: String = "",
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

    private fun readUserState() = AppUserState(
        hasCompletedOnboarding = prefs.getBoolean(KEY_ONBOARDING, false),
        isLoggedIn = prefs.getBoolean(KEY_LOGGED_IN, false),
        isGuestMode = prefs.getBoolean(KEY_GUEST_MODE, false),
        hasCompletedTour = prefs.getBoolean(KEY_TOUR_DONE, false),
        isDarkTheme = prefs.getBoolean(KEY_DARK_THEME, false),
        hideAmounts = prefs.getBoolean(KEY_HIDE_AMOUNTS, false),
        userName = prefs.getString(KEY_USER_NAME, "Minh Anh") ?: "Minh Anh",
        userEmail = prefs.getString(KEY_USER_EMAIL, "") ?: "",
        hasSeededSample = prefs.getBoolean(KEY_SEEDED_SAMPLE, false)
    )

    private fun readBudgetSettings() = BudgetSettings(
        userName = prefs.getString(KEY_USER_NAME, "Minh Anh") ?: "Minh Anh",
        monthlyLimitVnd = prefs.getLong(KEY_MONTHLY_LIMIT, 20_000_000L),
        lowThresholdVnd = prefs.getLong(KEY_LOW_THRESHOLD, 100_000L),
        highThresholdVnd = prefs.getLong(KEY_HIGH_THRESHOLD, 500_000L)
    )

    fun setOnboardingCompleted() {
        prefs.edit().putBoolean(KEY_ONBOARDING, true).apply()
        _userState.value = readUserState()
    }

    fun setLoggedIn(name: String, email: String, isGuest: Boolean) {
        val safeName = name.trim().ifBlank { "Minh Anh" }
        prefs.edit()
            .putBoolean(KEY_ONBOARDING, true)
            .putBoolean(KEY_LOGGED_IN, true)
            .putBoolean(KEY_GUEST_MODE, isGuest)
            .putString(KEY_USER_NAME, safeName)
            .putString(KEY_USER_EMAIL, email.trim())
            .apply()
        _userState.value = readUserState()
        _settings.value = readBudgetSettings()
    }

    fun logout() {
        prefs.edit()
            .putBoolean(KEY_LOGGED_IN, false)
            .putBoolean(KEY_GUEST_MODE, false)
            .apply()
        _userState.value = readUserState()
    }

    fun setTourCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_TOUR_DONE, completed).apply()
        _userState.value = readUserState()
    }

    fun setDarkTheme(dark: Boolean) {
        prefs.edit().putBoolean(KEY_DARK_THEME, dark).apply()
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

    fun updateBudgetSettings(settings: BudgetSettings) {
        val safeName = settings.userName.trim().ifBlank { "Minh Anh" }
        prefs.edit()
            .putString(KEY_USER_NAME, safeName)
            .putLong(KEY_MONTHLY_LIMIT, settings.monthlyLimitVnd.coerceAtLeast(100_000L))
            .putLong(KEY_LOW_THRESHOLD, settings.lowThresholdVnd.coerceAtLeast(10_000L))
            .putLong(KEY_HIGH_THRESHOLD, settings.highThresholdVnd.coerceAtLeast(settings.lowThresholdVnd + 10_000L))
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
        private const val KEY_HIDE_AMOUNTS = "hide_amounts"
        private const val KEY_USER_NAME = "user_name"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_MONTHLY_LIMIT = "monthly_limit_vnd"
        private const val KEY_LOW_THRESHOLD = "low_threshold_vnd"
        private const val KEY_HIGH_THRESHOLD = "high_threshold_vnd"
        private const val KEY_SEEDED_SAMPLE = "has_seeded_sample"
    }
}
