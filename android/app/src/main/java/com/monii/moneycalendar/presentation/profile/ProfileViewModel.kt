package com.monii.moneycalendar.presentation.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monii.moneycalendar.data.local.AppPreferences
import com.monii.moneycalendar.data.local.SampleDataSeeder
import com.monii.moneycalendar.data.local.TransactionDao
import com.monii.moneycalendar.data.remote.TallyFirebase
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.repository.SettingsRepository
import com.monii.moneycalendar.util.PhotoStorageManager
import com.monii.moneycalendar.util.PhotoStorageStats
import com.monii.moneycalendar.util.SmartExpenseMemory
import com.monii.moneycalendar.util.SmartMemoryStats
import com.monii.moneycalendar.widget.TallyWidgetUpdater
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

private data class StorageMemoryState(
    val photoStats: PhotoStorageStats = PhotoStorageStats(),
    val memoryStats: SmartMemoryStats = SmartMemoryStats(),
    val isOptimizingPhotos: Boolean = false,
    val photoOptimizeSummary: String? = null
)

data class ProfileUiState(
    val userName: String = "Minh Anh",
    val userEmail: String = "",
    val isGuestMode: Boolean = false,
    val settings: BudgetSettings = BudgetSettings(),
    val statusMessage: String? = null,
    val photoStats: PhotoStorageStats = PhotoStorageStats(),
    val memoryStats: SmartMemoryStats = SmartMemoryStats(),
    val isOptimizingPhotos: Boolean = false,
    val photoOptimizeSummary: String? = null
)

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val prefs: AppPreferences,
    private val settingsRepository: SettingsRepository,
    private val transactionDao: TransactionDao,
    private val seeder: SampleDataSeeder
) : ViewModel() {

    private val messageFlow = MutableStateFlow<String?>(null)
    private val storageMemoryFlow = MutableStateFlow(StorageMemoryState())

    init {
        refreshStorageAndMemory()
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        prefs.userState,
        settingsRepository.observeSettings(),
        messageFlow,
        storageMemoryFlow
    ) { user, settings, msg, storage ->
        ProfileUiState(
            userName = user.userName,
            userEmail = user.userEmail,
            isGuestMode = user.isGuestMode,
            settings = settings,
            statusMessage = msg,
            photoStats = storage.photoStats,
            memoryStats = storage.memoryStats,
            isOptimizingPhotos = storage.isOptimizingPhotos,
            photoOptimizeSummary = storage.photoOptimizeSummary
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ProfileUiState()
    )

    fun refreshStorageAndMemory() {
        viewModelScope.launch {
            val (photos, memory) = withContext(Dispatchers.IO) {
                PhotoStorageManager.getStorageStats(appContext) to
                    SmartExpenseMemory.getMemoryStats(appContext)
            }
            storageMemoryFlow.value = storageMemoryFlow.value.copy(
                photoStats = photos,
                memoryStats = memory
            )
        }
    }

    fun optimizeAndCleanupPhotos() {
        if (storageMemoryFlow.value.isOptimizingPhotos) return
        viewModelScope.launch {
            storageMemoryFlow.value = storageMemoryFlow.value.copy(
                isOptimizingPhotos = true,
                photoOptimizeSummary = null
            )
            val result = withContext(Dispatchers.IO) {
                val activeUris = transactionDao.getAllPhotoUris().toSet()
                PhotoStorageManager.optimizeAndCleanup(
                    context = appContext,
                    activePhotoUris = activeUris,
                    onPhotoUriMigrated = { oldUri, newUri ->
                        transactionDao.updatePhotoUri(oldUri, newUri)
                    }
                )
            }
            val summary = buildString {
                if (result.orphansRemoved == 0 && result.legacyConverted == 0) {
                    append("Bộ nhớ ảnh đã gọn nhẹ (${result.statsAfter.photoCount} ảnh · ${PhotoStorageManager.formatBytesVi(result.statsAfter.totalBytes)}).")
                } else {
                    val parts = buildList {
                        if (result.orphansRemoved > 0) add("dọn ${result.orphansRemoved} ảnh thừa")
                        if (result.legacyConverted > 0) add("nén ${result.legacyConverted} ảnh sang WebP")
                    }
                    append("Đã ${parts.joinToString(", ")}")
                    if (result.bytesFreed > 0L) {
                        append(" · Tiết kiệm ${PhotoStorageManager.formatBytesVi(result.bytesFreed)}")
                    }
                }
            }
            storageMemoryFlow.value = storageMemoryFlow.value.copy(
                photoStats = result.statsAfter,
                isOptimizingPhotos = false,
                photoOptimizeSummary = summary
            )
        }
    }

    fun clearLearnedMemory() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                SmartExpenseMemory.clearAll(appContext)
            }
            storageMemoryFlow.value = storageMemoryFlow.value.copy(
                memoryStats = SmartMemoryStats(),
                photoOptimizeSummary = "Đã đặt lại bộ nhớ tự học người nhận & địa điểm."
            )
        }
    }

    fun saveSettings(name: String, limitVnd: Long, lowVnd: Long, highVnd: Long) {
        viewModelScope.launch {
            val safeLow = lowVnd.coerceAtLeast(10_000L)
            val updated = BudgetSettings(
                userName = name.trim().ifBlank { "Minh Anh" },
                monthlyLimitVnd = limitVnd.coerceAtLeast(100_000L),
                lowThresholdVnd = safeLow,
                highThresholdVnd = highVnd.coerceAtLeast(safeLow + 10_000L)
            )
            prefs.updateBudgetSettings(updated, markDirty = true)
            TallyWidgetUpdater.refreshAll(appContext)
            val uid = prefs.userState.value.firebaseUid
            val synced = if (uid.isNotBlank()) {
                withContext(Dispatchers.IO) {
                    TallyFirebase.updateRemoteProfileSettings(appContext, uid, updated).getOrDefault(false)
                }
            } else {
                false
            }
            if (synced) {
                prefs.markSettingsDirty(false)
                messageFlow.value = "Đã lưu & đồng bộ cấu hình ngân sách."
            } else {
                messageFlow.value = "Đã lưu cấu hình ngân sách trên máy."
            }
        }
    }

    fun loadSampleData() {
        viewModelScope.launch {
            seeder.seedForce()
            refreshStorageAndMemory()
            TallyWidgetUpdater.refreshAll(appContext)
            messageFlow.value = "Đã nạp dữ liệu mẫu tháng 12/2026."
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            seeder.clearAll()
            withContext(Dispatchers.IO) {
                PhotoStorageManager.optimizeAndCleanup(appContext, emptySet()) { _, _ -> }
            }
            refreshStorageAndMemory()
            TallyWidgetUpdater.refreshAll(appContext)
            messageFlow.value = "Đã xóa toàn bộ giao dịch và hóa đơn."
        }
    }

    fun clearMessage() {
        messageFlow.value = null
    }
}
