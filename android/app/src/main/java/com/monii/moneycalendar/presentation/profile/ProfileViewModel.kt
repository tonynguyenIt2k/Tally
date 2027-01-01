package com.monii.moneycalendar.presentation.profile

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monii.moneycalendar.data.local.AppPreferences
import com.monii.moneycalendar.data.local.SampleDataSeeder
import com.monii.moneycalendar.data.local.TransactionDao
import com.monii.moneycalendar.data.remote.TallyFirebase
import com.monii.moneycalendar.domain.model.AdminManagedUser
import com.monii.moneycalendar.domain.model.BillingConfig
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.model.PaymentOrderInfo
import com.monii.moneycalendar.domain.model.PromoCodeInfo
import com.monii.moneycalendar.domain.model.SubscriptionInfo
import com.monii.moneycalendar.domain.model.SubscriptionTier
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

private data class VipUiState(
    val billingConfig: BillingConfig? = null,
    val myOrders: List<PaymentOrderInfo> = emptyList(),
    val adminPromoCodes: List<PromoCodeInfo> = emptyList(),
    val adminUsers: List<AdminManagedUser> = emptyList(),
    val adminOrders: List<PaymentOrderInfo> = emptyList(),
    val isUsersLoading: Boolean = false,
    val isOrdersLoading: Boolean = false,
    val isBusy: Boolean = false,
    val message: String? = null,
    val error: String? = null
)

data class ProfileUiState(
    val userName: String = "Minh Anh",
    val userEmail: String = "",
    val firebaseUid: String = "",
    val isGuestMode: Boolean = false,
    val emailVerified: Boolean = false,
    val subscription: SubscriptionInfo = SubscriptionInfo(),
    val isAdmin: Boolean = false,
    val billingConfig: BillingConfig? = null,
    val myOrders: List<PaymentOrderInfo> = emptyList(),
    val adminPromoCodes: List<PromoCodeInfo> = emptyList(),
    val adminUsers: List<AdminManagedUser> = emptyList(),
    val adminOrders: List<PaymentOrderInfo> = emptyList(),
    val isUsersLoading: Boolean = false,
    val isOrdersLoading: Boolean = false,
    val isVipBusy: Boolean = false,
    val vipMessage: String? = null,
    val vipError: String? = null,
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
    private val vipFlow = MutableStateFlow(VipUiState())

    init {
        refreshStorageAndMemory()
        refreshVipState()
    }

    val uiState: StateFlow<ProfileUiState> = combine(
        prefs.userState,
        settingsRepository.observeSettings(),
        messageFlow,
        storageMemoryFlow,
        vipFlow
    ) { user, settings, msg, storage, vip ->
        ProfileUiState(
            userName = user.userName,
            userEmail = user.userEmail,
            firebaseUid = user.firebaseUid,
            isGuestMode = user.isGuestMode,
            emailVerified = user.emailVerified,
            subscription = user.subscription,
            isAdmin = user.isAdmin,
            billingConfig = vip.billingConfig,
            myOrders = vip.myOrders,
            adminPromoCodes = vip.adminPromoCodes,
            adminUsers = vip.adminUsers,
            adminOrders = vip.adminOrders,
            isUsersLoading = vip.isUsersLoading,
            isOrdersLoading = vip.isOrdersLoading,
            isVipBusy = vip.isBusy,
            vipMessage = vip.message,
            vipError = vip.error,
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

    fun refreshVipState() {
        viewModelScope.launch {
            val profile = withContext(Dispatchers.IO) { TallyFirebase.currentUser(appContext) } ?: return@launch
            val sub = withContext(Dispatchers.IO) {
                TallyFirebase.ensureRemoteSubscription(appContext, profile).getOrNull()
            }
            if (sub != null) {
                prefs.updateSubscription(sub)
            }
            val config = withContext(Dispatchers.IO) {
                TallyFirebase.fetchBillingConfig(appContext).getOrNull()
            }
            val myOrders = withContext(Dispatchers.IO) {
                TallyFirebase.listMyPaymentOrders(appContext, profile.uid).getOrDefault(emptyList())
            }
            val adminFlag = withContext(Dispatchers.IO) { TallyFirebase.checkIsAdmin(appContext, profile) }
            prefs.updateIsAdmin(adminFlag)
            if (adminFlag) {
                vipFlow.value = vipFlow.value.copy(
                    billingConfig = config,
                    myOrders = myOrders,
                    isUsersLoading = true,
                    isOrdersLoading = true
                )
                val codesRes = withContext(Dispatchers.IO) {
                    TallyFirebase.listAdminPromoCodes(appContext, profile.uid)
                }
                val usersRes = withContext(Dispatchers.IO) {
                    TallyFirebase.listAdminManagedUsers(appContext)
                }
                val allOrdersRes = withContext(Dispatchers.IO) {
                    TallyFirebase.listAllPaymentOrders(appContext)
                }
                val adminLoadError = usersRes.exceptionOrNull()?.let { "Lỗi tải danh sách user: ${it.message ?: "không rõ"}" }
                    ?: allOrdersRes.exceptionOrNull()?.let { "Lỗi tải đơn chuyển khoản: ${it.message ?: "không rõ"}" }
                    ?: codesRes.exceptionOrNull()?.let { "Lỗi tải mã khuyến mại: ${it.message ?: "không rõ"}" }
                vipFlow.value = vipFlow.value.copy(
                    billingConfig = config,
                    myOrders = myOrders,
                    adminPromoCodes = codesRes.getOrDefault(emptyList()),
                    adminUsers = usersRes.getOrDefault(emptyList()),
                    adminOrders = allOrdersRes.getOrDefault(emptyList()),
                    isUsersLoading = false,
                    isOrdersLoading = false,
                    error = adminLoadError
                )
            } else {
                vipFlow.value = vipFlow.value.copy(
                    billingConfig = config,
                    myOrders = myOrders,
                    adminPromoCodes = emptyList(),
                    adminUsers = emptyList(),
                    adminOrders = emptyList(),
                    isUsersLoading = false,
                    isOrdersLoading = false
                )
            }
        }
    }

    fun createPaymentOrder(planTier: SubscriptionTier) {
        if (vipFlow.value.isBusy) return
        val config = vipFlow.value.billingConfig ?: run {
            vipFlow.value = vipFlow.value.copy(error = "Quản lý chưa cấu hình tài khoản ngân hàng.")
            return
        }
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isBusy = true, message = null, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.createPaymentOrder(appContext, prefs.userState.value.userName, planTier, config)
            }
            result.onSuccess { created ->
                val updatedList = listOf(created) + vipFlow.value.myOrders.filterNot { it.orderId == created.orderId }
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    myOrders = updatedList,
                    message = "Đã tạo mã CK ${created.transferCode}. Vui lòng quét QR để thanh toán."
                )
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    error = err.message ?: "Không thể tạo đơn chuyển khoản."
                )
            }
        }
    }

    fun checkPaymentStatus() {
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isBusy = true, message = null, error = null)
            val profile = withContext(Dispatchers.IO) { TallyFirebase.currentUser(appContext) }
            if (profile == null) {
                vipFlow.value = vipFlow.value.copy(isBusy = false)
                return@launch
            }
            val sub = withContext(Dispatchers.IO) {
                TallyFirebase.ensureRemoteSubscription(appContext, profile).getOrNull()
            }
            if (sub != null) prefs.updateSubscription(sub)
            val orders = withContext(Dispatchers.IO) {
                TallyFirebase.listMyPaymentOrders(appContext, profile.uid).getOrDefault(emptyList())
            }
            val paidNow = orders.any { it.status == "PAID" }
            vipFlow.value = vipFlow.value.copy(
                isBusy = false,
                myOrders = orders,
                message = if (paidNow) "Thanh toán đã được duyệt! Gói VIP đã kích hoạt." else "Đang chờ xác nhận chuyển khoản..."
            )
        }
    }

    fun saveBillingConfig(config: BillingConfig) {
        val uid = prefs.userState.value.firebaseUid
        if (uid.isBlank() || !prefs.userState.value.isAdmin || vipFlow.value.isBusy) return
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isBusy = true, message = null, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.saveBillingConfig(appContext, uid, config)
            }
            result.onSuccess { saved ->
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    billingConfig = saved,
                    message = "Đã lưu tài khoản ngân hàng nhận tiền."
                )
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    error = err.message ?: "Không thể lưu cấu hình ngân hàng."
                )
            }
        }
    }

    fun refreshAdminOrders() {
        if (!prefs.userState.value.isAdmin) return
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isOrdersLoading = true, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.listAllPaymentOrders(appContext)
            }
            result.onSuccess { allOrders ->
                vipFlow.value = vipFlow.value.copy(adminOrders = allOrders, isOrdersLoading = false)
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isOrdersLoading = false,
                    error = "Lỗi tải đơn chuyển khoản: ${err.message ?: "không rõ"}"
                )
            }
        }
    }

    fun approveOrder(order: PaymentOrderInfo) {
        val adminUid = prefs.userState.value.firebaseUid
        if (adminUid.isBlank() || !prefs.userState.value.isAdmin || vipFlow.value.isBusy) return
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isBusy = true, message = null, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.adminApprovePaymentOrder(
                    context = appContext,
                    approvedBy = adminUid,
                    order = order,
                    bankRefNote = "Duyệt thủ công bởi quản lý"
                )
            }
            result.onSuccess {
                val allOrders = withContext(Dispatchers.IO) {
                    TallyFirebase.listAllPaymentOrders(appContext).getOrDefault(emptyList())
                }
                val users = withContext(Dispatchers.IO) {
                    TallyFirebase.listAdminManagedUsers(appContext).getOrDefault(emptyList())
                }
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    adminOrders = allOrders,
                    adminUsers = users,
                    message = "Đã duyệt đơn ${order.transferCode} & kích hoạt VIP."
                )
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    error = err.message ?: "Không thể duyệt đơn."
                )
            }
        }
    }

    fun rejectOrder(orderId: String, reason: String?) {
        val adminUid = prefs.userState.value.firebaseUid
        if (adminUid.isBlank() || !prefs.userState.value.isAdmin || vipFlow.value.isBusy) return
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isBusy = true, message = null, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.adminRejectPaymentOrder(appContext, adminUid, orderId, reason)
            }
            result.onSuccess {
                val allOrders = withContext(Dispatchers.IO) {
                    TallyFirebase.listAllPaymentOrders(appContext).getOrDefault(emptyList())
                }
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    adminOrders = allOrders,
                    message = "Đã từ chối đơn chuyển khoản."
                )
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    error = err.message ?: "Không thể từ chối đơn."
                )
            }
        }
    }

    fun refreshAdminUsers() {
        if (!prefs.userState.value.isAdmin) return
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isUsersLoading = true, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.listAdminManagedUsers(appContext)
            }
            result.onSuccess { users ->
                vipFlow.value = vipFlow.value.copy(adminUsers = users, isUsersLoading = false)
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isUsersLoading = false,
                    error = "Lỗi tải danh sách user: ${err.message ?: "không rõ"}"
                )
            }
        }
    }

    fun setUserLock(
        targetUid: String,
        existingSub: SubscriptionInfo?,
        isLocked: Boolean,
        reason: String?
    ) {
        if (!prefs.userState.value.isAdmin || vipFlow.value.isBusy) return
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isBusy = true, message = null, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.adminSetUserLock(appContext, targetUid, existingSub, isLocked, reason)
            }
            result.onSuccess { updatedSub ->
                val updatedUsers = vipFlow.value.adminUsers.map { u ->
                    if (u.uid == targetUid) u.copy(subscription = updatedSub) else u
                }
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    adminUsers = updatedUsers,
                    message = if (isLocked) "Đã khóa tài khoản." else "Đã mở khóa tài khoản."
                )
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    error = err.message ?: "Không thể cập nhật trạng thái khóa."
                )
            }
        }
    }

    fun grantUserVip(targetUid: String, existingSub: SubscriptionInfo?, durationDays: Int) {
        if (!prefs.userState.value.isAdmin || vipFlow.value.isBusy) return
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isBusy = true, message = null, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.adminGrantUserVip(appContext, targetUid, existingSub, durationDays)
            }
            result.onSuccess { updatedSub ->
                val updatedUsers = vipFlow.value.adminUsers.map { u ->
                    if (u.uid == targetUid) u.copy(subscription = updatedSub) else u
                }
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    adminUsers = updatedUsers,
                    message = "Đã cộng thêm $durationDays ngày VIP."
                )
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    error = err.message ?: "Không thể cấp VIP."
                )
            }
        }
    }

    fun grantUserLifetime(targetUid: String, existingSub: SubscriptionInfo?) {
        if (!prefs.userState.value.isAdmin || vipFlow.value.isBusy) return
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isBusy = true, message = null, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.adminGrantUserLifetime(appContext, targetUid, existingSub)
            }
            result.onSuccess { updatedSub ->
                val updatedUsers = vipFlow.value.adminUsers.map { u ->
                    if (u.uid == targetUid) u.copy(subscription = updatedSub) else u
                }
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    adminUsers = updatedUsers,
                    message = "Đã nâng cấp gói VIP Vĩnh viễn."
                )
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    error = err.message ?: "Không thể nâng cấp vĩnh viễn."
                )
            }
        }
    }

    fun revokeUserVip(targetUid: String, existingSub: SubscriptionInfo?) {
        if (!prefs.userState.value.isAdmin || vipFlow.value.isBusy) return
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isBusy = true, message = null, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.adminRevokeUserVip(appContext, targetUid, existingSub)
            }
            result.onSuccess { updatedSub ->
                val updatedUsers = vipFlow.value.adminUsers.map { u ->
                    if (u.uid == targetUid) u.copy(subscription = updatedSub) else u
                }
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    adminUsers = updatedUsers,
                    message = "Đã hạ tài khoản về gói Miễn phí."
                )
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    error = err.message ?: "Không thể hạ gói."
                )
            }
        }
    }

    fun redeemPromoCode(rawCode: String) {
        if (vipFlow.value.isBusy) return
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isBusy = true, message = null, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.redeemPromoCode(appContext, rawCode)
            }
            result.onSuccess { (updatedSub, msg) ->
                prefs.updateSubscription(updatedSub)
                vipFlow.value = vipFlow.value.copy(isBusy = false, message = msg, error = null)
                if (prefs.userState.value.isAdmin) {
                    refreshVipState()
                }
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    error = err.message ?: "Không thể kích hoạt mã khuyến mại."
                )
            }
        }
    }

    fun createPromoCode(code: String, durationDays: Int, maxUses: Int, validDays: Int, note: String?) {
        val uid = prefs.userState.value.firebaseUid
        if (uid.isBlank() || !prefs.userState.value.isAdmin) return
        viewModelScope.launch {
            vipFlow.value = vipFlow.value.copy(isBusy = true, message = null, error = null)
            val result = withContext(Dispatchers.IO) {
                TallyFirebase.createAdminPromoCode(appContext, uid, code, durationDays, maxUses, validDays, note)
            }
            result.onSuccess { created ->
                val codes = withContext(Dispatchers.IO) {
                    TallyFirebase.listAdminPromoCodes(appContext, uid).getOrDefault(emptyList())
                }
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    adminPromoCodes = codes,
                    message = "Đã tạo mã ${created.code}."
                )
            }.onFailure { err ->
                vipFlow.value = vipFlow.value.copy(
                    isBusy = false,
                    error = err.message ?: "Không thể tạo mã khuyến mại."
                )
            }
        }
    }

    fun togglePromoActive(code: String, active: Boolean) {
        val uid = prefs.userState.value.firebaseUid
        if (uid.isBlank() || !prefs.userState.value.isAdmin) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                TallyFirebase.toggleAdminPromoActive(appContext, code, active)
            }
            val codes = withContext(Dispatchers.IO) {
                TallyFirebase.listAdminPromoCodes(appContext, uid).getOrDefault(emptyList())
            }
            vipFlow.value = vipFlow.value.copy(adminPromoCodes = codes)
        }
    }

    fun deletePromoCode(code: String) {
        val uid = prefs.userState.value.firebaseUid
        if (uid.isBlank() || !prefs.userState.value.isAdmin) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                TallyFirebase.deleteAdminPromoCode(appContext, code)
            }
            val codes = withContext(Dispatchers.IO) {
                TallyFirebase.listAdminPromoCodes(appContext, uid).getOrDefault(emptyList())
            }
            vipFlow.value = vipFlow.value.copy(adminPromoCodes = codes)
        }
    }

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
