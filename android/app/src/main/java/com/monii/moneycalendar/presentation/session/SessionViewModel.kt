package com.monii.moneycalendar.presentation.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monii.moneycalendar.data.local.AppPreferences
import com.monii.moneycalendar.data.local.SampleDataSeeder
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.repository.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class SessionUiState(
    val hasCompletedOnboarding: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isGuestMode: Boolean = false,
    val isDarkTheme: Boolean = false,
    val userName: String = "Minh Anh",
    val userEmail: String = "",
    val currentMonth: YearMonth = YearMonth.of(2026, 12),
    val selectedDate: LocalDate = LocalDate.of(2026, 12, 29),
    val activeTourStep: Int? = null // 0..4 matching GuidedTour.tsx
)

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val prefs: AppPreferences,
    private val settingsRepository: SettingsRepository,
    private val seeder: SampleDataSeeder
) : ViewModel() {

    private val tourStepFlow = MutableStateFlow<Int?>(null)
    private val currentMonthFlow = MutableStateFlow(YearMonth.of(2026, 12))
    private val selectedDateFlow = MutableStateFlow(LocalDate.of(2026, 12, 29))

    init {
        // Auto-seed exact December 2026 preview data once if local DB is empty
        viewModelScope.launch {
            if (!prefs.userState.value.hasSeededSample) {
                seeder.seedIfEmpty()
            }
        }
    }

    val uiState: StateFlow<SessionUiState> = combine(
        prefs.userState,
        tourStepFlow,
        currentMonthFlow,
        selectedDateFlow
    ) { user, tourStep, month, date ->
        SessionUiState(
            hasCompletedOnboarding = user.hasCompletedOnboarding,
            isLoggedIn = user.isLoggedIn,
            isGuestMode = user.isGuestMode,
            isDarkTheme = user.isDarkTheme,
            userName = user.userName,
            userEmail = user.userEmail,
            currentMonth = month,
            selectedDate = date,
            activeTourStep = tourStep
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SessionUiState(
            hasCompletedOnboarding = prefs.userState.value.hasCompletedOnboarding,
            isLoggedIn = prefs.userState.value.isLoggedIn,
            isGuestMode = prefs.userState.value.isGuestMode,
            isDarkTheme = prefs.userState.value.isDarkTheme,
            userName = prefs.userState.value.userName,
            userEmail = prefs.userState.value.userEmail
        )
    )

    fun shiftMonth(delta: Long) {
        val next = currentMonthFlow.value.plusMonths(delta)
        currentMonthFlow.value = next
        selectedDateFlow.value = next.atDay(1)
    }

    fun selectDate(date: LocalDate) {
        currentMonthFlow.value = YearMonth.from(date)
        selectedDateFlow.value = date
    }

    fun resetToDecember2026() {
        currentMonthFlow.value = YearMonth.of(2026, 12)
        selectedDateFlow.value = LocalDate.of(2026, 12, 29)
    }

    fun finishOnboarding() {
        prefs.setOnboardingCompleted()
    }

    fun signInLocal(name: String, email: String, isGuest: Boolean, monthlyLimit: Long? = null) {
        viewModelScope.launch {
            seeder.seedIfEmpty()
            prefs.setLoggedIn(name = name, email = email, isGuest = isGuest)
            if (monthlyLimit != null) {
                val cur = prefs.settings.value
                settingsRepository.updateSettings(
                    BudgetSettings(
                        userName = name.trim().ifBlank { "Minh Anh" },
                        monthlyLimitVnd = monthlyLimit,
                        lowThresholdVnd = cur.lowThresholdVnd,
                        highThresholdVnd = cur.highThresholdVnd
                    )
                )
            }
            if (!prefs.userState.value.hasCompletedTour) {
                tourStepFlow.value = 0
            }
        }
    }

    fun signOut() {
        tourStepFlow.value = null
        prefs.logout()
    }

    fun toggleDarkTheme() {
        prefs.setDarkTheme(!prefs.userState.value.isDarkTheme)
    }

    fun replayTour() {
        tourStepFlow.value = 0
    }

    fun setTourStep(index: Int) {
        tourStepFlow.value = index.coerceIn(0, TOTAL_TOUR_STEPS - 1)
    }

    fun closeTour() {
        tourStepFlow.value = null
        prefs.setTourCompleted(true)
    }

    companion object {
        const val TOTAL_TOUR_STEPS = 5
    }
}
