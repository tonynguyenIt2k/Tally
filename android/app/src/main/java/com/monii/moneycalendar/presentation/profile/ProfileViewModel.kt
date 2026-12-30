package com.monii.moneycalendar.presentation.profile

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
import javax.inject.Inject

data class ProfileUiState(
    val userName: String = "Minh Anh",
    val userEmail: String = "",
    val isGuestMode: Boolean = false,
    val settings: BudgetSettings = BudgetSettings(),
    val statusMessage: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val prefs: AppPreferences,
    private val settingsRepository: SettingsRepository,
    private val seeder: SampleDataSeeder
) : ViewModel() {

    private val messageFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<ProfileUiState> = combine(
        prefs.userState,
        settingsRepository.observeSettings(),
        messageFlow
    ) { user, settings, msg ->
        ProfileUiState(
            userName = user.userName,
            userEmail = user.userEmail,
            isGuestMode = user.isGuestMode,
            settings = settings,
            statusMessage = msg
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState()
    )

    fun saveSettings(name: String, limitVnd: Long, lowVnd: Long, highVnd: Long) {
        viewModelScope.launch {
            settingsRepository.updateSettings(
                BudgetSettings(
                    userName = name.trim().ifBlank { "Minh Anh" },
                    monthlyLimitVnd = limitVnd.coerceAtLeast(100_000L),
                    lowThresholdVnd = lowVnd.coerceAtLeast(10_000L),
                    highThresholdVnd = highVnd.coerceAtLeast(lowVnd + 10_000L)
                )
            )
            messageFlow.value = "Đã lưu cấu hình ngân sách."
        }
    }

    fun loadSampleData() {
        viewModelScope.launch {
            seeder.seedForce()
            messageFlow.value = "Đã nạp dữ liệu mẫu tháng 12/2026."
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            seeder.clearAll()
            messageFlow.value = "Đã xóa toàn bộ giao dịch và hóa đơn."
        }
    }

    fun clearMessage() {
        messageFlow.value = null
    }
}
