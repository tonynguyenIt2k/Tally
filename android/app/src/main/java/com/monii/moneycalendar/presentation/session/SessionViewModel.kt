package com.monii.moneycalendar.presentation.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monii.moneycalendar.data.local.AppPreferences
import com.monii.moneycalendar.data.local.SampleDataSeeder
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SessionUiState(
    val hasCompletedOnboarding: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isGuestMode: Boolean = false,
    val isDarkTheme: Boolean = false,
    val hideAmounts: Boolean = false,
    val userName: String = "Minh Anh",
    val userEmail: String = "",
    val activeTourStep: Int? = null // 1..4 when visible
)

@HiltViewModel
class SessionViewModel @Inject constructor(
    private val prefs: AppPreferences,
    private val seeder: SampleDataSeeder
) : ViewModel() {

    private val tourStepFlow = MutableStateFlow<Int?>(null)

    val uiState: StateFlow<SessionUiState> = combine(
        prefs.userState,
        tourStepFlow
    ) { user, tourStep ->
        SessionUiState(
            hasCompletedOnboarding = user.hasCompletedOnboarding,
            isLoggedIn = user.isLoggedIn,
            isGuestMode = user.isGuestMode,
            isDarkTheme = user.isDarkTheme,
            hideAmounts = user.hideAmounts,
            userName = user.userName,
            userEmail = user.userEmail,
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
            hideAmounts = prefs.userState.value.hideAmounts,
            userName = prefs.userState.value.userName,
            userEmail = prefs.userState.value.userEmail
        )
    )

    fun finishOnboarding() {
        prefs.setOnboardingCompleted()
    }

    fun signInLocal(name: String, email: String, isGuest: Boolean) {
        viewModelScope.launch {
            if (isGuest) {
                seeder.seedIfEmpty()
            }
            prefs.setLoggedIn(name = name, email = email, isGuest = isGuest)
            if (!prefs.userState.value.hasCompletedTour) {
                tourStepFlow.value = 1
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

    fun toggleHideAmounts() {
        prefs.setHideAmounts(!prefs.userState.value.hideAmounts)
    }

    fun replayTour() {
        tourStepFlow.value = 1
    }

    fun advanceTour() {
        val current = tourStepFlow.value ?: return
        if (current >= TOTAL_TOUR_STEPS) {
            tourStepFlow.value = null
            prefs.setTourCompleted(true)
        } else {
            tourStepFlow.value = current + 1
        }
    }

    fun skipTour() {
        tourStepFlow.value = null
        prefs.setTourCompleted(true)
    }

    companion object {
        const val TOTAL_TOUR_STEPS = 4
    }
}
