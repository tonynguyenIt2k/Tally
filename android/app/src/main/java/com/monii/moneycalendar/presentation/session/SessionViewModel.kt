package com.monii.moneycalendar.presentation.session

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.monii.moneycalendar.data.local.AppPreferences
import com.monii.moneycalendar.data.local.BillDao
import com.monii.moneycalendar.data.local.SampleDataSeeder
import com.monii.moneycalendar.data.local.TransactionDao
import com.monii.moneycalendar.data.mapper.toEntity
import com.monii.moneycalendar.data.remote.FirebaseUserProfile
import com.monii.moneycalendar.data.remote.TallyFirebase
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.BudgetSettings
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.VipConstants
import com.monii.moneycalendar.domain.repository.SettingsRepository
import com.monii.moneycalendar.presentation.theme.AppThemeMode
import com.monii.moneycalendar.util.AppIconManager
import com.monii.moneycalendar.util.AppLanguage
import com.monii.moneycalendar.util.PhotoStorageManager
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
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class SessionUiState(
    val hasCompletedOnboarding: Boolean = false,
    val isLoggedIn: Boolean = false,
    val isGuestMode: Boolean = false,
    val isDarkTheme: Boolean = false,
    val themeMode: AppThemeMode = AppThemeMode.LIGHT,
    val userName: String = "Minh Anh",
    val userEmail: String = "",
    val firebaseUid: String = "",
    val authProvider: String = "",
    val emailVerified: Boolean = false,
    val authBusyAction: String? = null, // "GOOGLE" | "EMAIL" | "RESET" | null
    val authError: String? = null,
    val authNotice: String? = null,
    val currentMonth: YearMonth = YearMonth.now(),
    val selectedDate: LocalDate = LocalDate.now(),
    val activeTourStep: Int? = null, // 0..4 matching GuidedTour.tsx
    val hasVipAccess: Boolean = true,
    val isAccountLocked: Boolean = false,
    val accountLockReason: String? = null,
    val accountIsPermanentLock: Boolean = false,
    val accountLockedUntilMs: Long = 0L,
    val isAdmin: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.VI
)

private data class AuthTransientState(
    val busyAction: String? = null,
    val error: String? = null,
    val notice: String? = null
)

@HiltViewModel
class SessionViewModel @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val prefs: AppPreferences,
    private val settingsRepository: SettingsRepository,
    private val transactionDao: TransactionDao,
    private val billDao: BillDao,
    private val seeder: SampleDataSeeder
) : ViewModel() {

    private val tourStepFlow = MutableStateFlow<Int?>(null)
    private val currentMonthFlow = MutableStateFlow(YearMonth.now())
    private val selectedDateFlow = MutableStateFlow(LocalDate.now())
    private val authTransientFlow = MutableStateFlow(AuthTransientState())
    private val introOverrideFlow = MutableStateFlow(false)

    init {
        AppIconManager.applyThemeIcon(appContext, prefs.userState.value.themeMode)
        viewModelScope.launch {
            // Only restore an active FirebaseAuth session if present on device.
            // Never auto-seed sample data on launch so new accounts start completely empty.
            runCatching {
                val existing = TallyFirebase.currentUser(appContext)
                if (existing != null) {
                    val prevUser = prefs.userState.value
                    val isDifferentUser = prevUser.isGuestMode || (prevUser.firebaseUid.isNotBlank() && prevUser.firebaseUid != existing.uid)
                    if (isDifferentUser) {
                        seeder.clearAll()
                    }
                    prefs.setLoggedIn(
                        name = existing.name,
                        email = existing.email,
                        isGuest = false,
                        firebaseUid = existing.uid,
                        authProvider = existing.provider,
                        emailVerified = existing.emailVerified
                    )
                    syncFromCloud(existing, replaceLocalOnEmpty = isDifferentUser)
                }
            }
        }
    }

    val uiState: StateFlow<SessionUiState> = combine(
        prefs.userState,
        tourStepFlow,
        currentMonthFlow,
        selectedDateFlow,
        authTransientFlow,
        introOverrideFlow
    ) { values ->
        val user = values[0] as com.monii.moneycalendar.data.local.AppUserState
        val tourStep = values[1] as Int?
        val month = values[2] as YearMonth
        val date = values[3] as LocalDate
        val auth = values[4] as AuthTransientState
        val forceIntro = values[5] as Boolean

        SessionUiState(
            hasCompletedOnboarding = user.hasCompletedOnboarding && !forceIntro,
            isLoggedIn = user.isLoggedIn,
            isGuestMode = user.isGuestMode,
            isDarkTheme = user.isDarkTheme,
            themeMode = user.themeMode,
            userName = user.userName,
            userEmail = user.userEmail,
            firebaseUid = user.firebaseUid,
            authProvider = user.authProvider,
            emailVerified = user.emailVerified,
            authBusyAction = auth.busyAction,
            authError = auth.error,
            authNotice = auth.notice,
            currentMonth = month,
            selectedDate = date,
            activeTourStep = tourStep,
            hasVipAccess = user.isAdmin || VipConstants.evaluateEntitlement(user.subscription).hasAccess,
            isAccountLocked = !user.isAdmin && VipConstants.isCurrentlyLocked(user.subscription),
            accountLockReason = user.subscription.lockReason,
            accountIsPermanentLock = user.subscription.isPermanentLock,
            accountLockedUntilMs = user.subscription.lockedUntilMs,
            isAdmin = user.isAdmin,
            appLanguage = user.appLanguage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = SessionUiState(
            hasCompletedOnboarding = prefs.userState.value.hasCompletedOnboarding,
            isLoggedIn = prefs.userState.value.isLoggedIn,
            isGuestMode = prefs.userState.value.isGuestMode,
            isDarkTheme = prefs.userState.value.isDarkTheme,
            themeMode = prefs.userState.value.themeMode,
            userName = prefs.userState.value.userName,
            userEmail = prefs.userState.value.userEmail,
            firebaseUid = prefs.userState.value.firebaseUid,
            authProvider = prefs.userState.value.authProvider,
            emailVerified = prefs.userState.value.emailVerified,
            hasVipAccess = prefs.hasVipOrTrialAccess(),
            isAccountLocked = !prefs.userState.value.isAdmin && VipConstants.isCurrentlyLocked(prefs.userState.value.subscription),
            accountLockReason = prefs.userState.value.subscription.lockReason,
            accountIsPermanentLock = prefs.userState.value.subscription.isPermanentLock,
            accountLockedUntilMs = prefs.userState.value.subscription.lockedUntilMs,
            isAdmin = prefs.userState.value.isAdmin,
            appLanguage = prefs.userState.value.appLanguage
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
        introOverrideFlow.value = false
        prefs.setOnboardingCompleted()
    }

    fun backToIntro() {
        authTransientFlow.value = AuthTransientState()
        introOverrideFlow.value = true
    }

    fun clearAuthMessages() {
        authTransientFlow.value = authTransientFlow.value.copy(error = null, notice = null)
    }

    fun reportAuthError(message: String) {
        authTransientFlow.value = AuthTransientState(error = message)
    }

    fun signInWithGoogle(activity: Activity) {
        viewModelScope.launch {
            authTransientFlow.value = AuthTransientState(busyAction = "GOOGLE")
            val result = TallyFirebase.signInWithGoogle(activity)
            result.onSuccess { profile ->
                completeFirebaseLogin(profile, monthlyLimit = null)
                authTransientFlow.value = AuthTransientState()
            }.onFailure { err ->
                authTransientFlow.value = AuthTransientState(error = TallyFirebase.mapAuthErrorVi(err))
            }
        }
    }

    fun signInWithEmail(email: String, password: String) {
        viewModelScope.launch {
            authTransientFlow.value = AuthTransientState(busyAction = "EMAIL")
            val result = TallyFirebase.signInWithEmail(appContext, email, password)
            result.onSuccess { profile ->
                completeFirebaseLogin(profile, monthlyLimit = null)
                authTransientFlow.value = AuthTransientState()
            }.onFailure { err ->
                authTransientFlow.value = AuthTransientState(error = TallyFirebase.mapAuthErrorVi(err))
            }
        }
    }

    fun signUpWithEmail(name: String, email: String, password: String, monthlyLimit: Long?) {
        viewModelScope.launch {
            authTransientFlow.value = AuthTransientState(busyAction = "EMAIL")
            val result = TallyFirebase.signUpWithEmail(appContext, name, email, password)
            result.onSuccess { profile ->
                completeFirebaseLogin(profile, monthlyLimit = monthlyLimit)
                authTransientFlow.value = AuthTransientState(
                    notice = "Đã tạo tài khoản và gửi email xác nhận."
                )
            }.onFailure { err ->
                authTransientFlow.value = AuthTransientState(error = TallyFirebase.mapAuthErrorVi(err))
            }
        }
    }

    fun sendPasswordReset(email: String) {
        viewModelScope.launch {
            authTransientFlow.value = AuthTransientState(busyAction = "RESET")
            val result = TallyFirebase.sendPasswordReset(appContext, email)
            result.onSuccess {
                authTransientFlow.value = AuthTransientState(
                    notice = "Đã gửi email đặt lại mật khẩu. Vui lòng kiểm tra hộp thư (cả mục Spam)."
                )
            }.onFailure { err ->
                authTransientFlow.value = AuthTransientState(error = TallyFirebase.mapAuthErrorVi(err))
            }
        }
    }

    fun signInLocal(name: String, email: String, isGuest: Boolean, monthlyLimit: Long? = null) {
        viewModelScope.launch {
            runCatching { seeder.seedIfEmpty() }
            if (isGuest) {
                resetToDecember2026()
            }
            introOverrideFlow.value = false
            prefs.setLoggedIn(
                name = name,
                email = email,
                isGuest = isGuest,
                firebaseUid = "",
                authProvider = "guest",
                emailVerified = false
            )
            if (monthlyLimit != null) {
                val cur = prefs.settings.value
                prefs.updateBudgetSettings(
                    BudgetSettings(
                        userName = name.trim().ifBlank { "Minh Anh" },
                        monthlyLimitVnd = monthlyLimit,
                        lowThresholdVnd = cur.lowThresholdVnd,
                        highThresholdVnd = cur.highThresholdVnd
                    ),
                    markDirty = true
                )
            }
            if (!prefs.userState.value.hasCompletedTour) {
                tourStepFlow.value = 0
            }
        }
    }

    private suspend fun completeFirebaseLogin(profile: FirebaseUserProfile, monthlyLimit: Long?) {
        val prevUser = prefs.userState.value
        val switchedAccount = prevUser.isGuestMode || prevUser.firebaseUid != profile.uid || prevUser.hasSeededSample
        if (switchedAccount) {
            // Clear any leftover guest/sample or previous user data so a new account starts empty.
            runCatching { seeder.clearAll() }
        }
        val today = LocalDate.now()
        currentMonthFlow.value = YearMonth.from(today)
        selectedDateFlow.value = today
        introOverrideFlow.value = false
        val cur = prefs.settings.value
        val hasExplicitLimit = monthlyLimit != null
        val desiredSettings = BudgetSettings(
            userName = profile.name,
            monthlyLimitVnd = monthlyLimit ?: if (switchedAccount) 20_000_000L else cur.monthlyLimitVnd,
            lowThresholdVnd = cur.lowThresholdVnd,
            highThresholdVnd = cur.highThresholdVnd
        )
        prefs.setLoggedIn(
            name = profile.name,
            email = profile.email,
            isGuest = false,
            firebaseUid = profile.uid,
            authProvider = profile.provider,
            emailVerified = profile.emailVerified
        )
        val keepDirty = if (hasExplicitLimit) true else (!switchedAccount && prefs.isSettingsDirty())
        prefs.updateBudgetSettings(desiredSettings, markDirty = keepDirty)
        if (!prefs.userState.value.hasCompletedTour) {
            tourStepFlow.value = 0
        }
        syncFromCloud(profile, replaceLocalOnEmpty = switchedAccount)
    }

    private suspend fun syncFromCloud(
        profile: FirebaseUserProfile,
        replaceLocalOnEmpty: Boolean = false
    ) {
        runCatching {
            val localDirty = prefs.isSettingsDirty()
            val localSettings = prefs.settings.value
            val remoteResult = TallyFirebase.ensureRemoteProfile(
                appContext,
                profile,
                localSettings,
                preferLocal = localDirty
            )
            if (localDirty) {
                if (remoteResult.isSuccess && profile.emailVerified) {
                    prefs.markSettingsDirty(false)
                }
            } else {
                val remoteSettings = remoteResult.getOrNull()
                if (remoteSettings != null) {
                    prefs.updateBudgetSettings(remoteSettings, markDirty = false)
                }
            }
            val remoteTxs = TallyFirebase.fetchRemoteTransactions(appContext, profile.uid).getOrNull()
            if (remoteTxs != null) {
                if (remoteTxs.isNotEmpty()) {
                    transactionDao.upsertAll(remoteTxs.map { it.toEntity(synced = true) })
                } else if (replaceLocalOnEmpty) {
                    transactionDao.deleteAll()
                }
            }
            val remoteBills = TallyFirebase.fetchRemoteBills(appContext, profile.uid).getOrNull()
            if (remoteBills != null) {
                if (remoteBills.isNotEmpty()) {
                    billDao.upsertAll(remoteBills.map { it.toEntity() })
                } else if (replaceLocalOnEmpty) {
                    billDao.deleteAll()
                }
            }
            val remoteSub = TallyFirebase.ensureRemoteSubscription(appContext, profile).getOrNull()
            if (remoteSub != null) {
                prefs.updateSubscription(remoteSub)
            }
            val isAdmin = TallyFirebase.checkIsAdmin(appContext, profile)
            prefs.updateIsAdmin(isAdmin)
        }
    }

    fun pushTransactionToCloud(tx: Transaction) {
        val uid = prefs.userState.value.firebaseUid
        if (uid.isBlank()) return
        viewModelScope.launch {
            runCatching { TallyFirebase.pushTransaction(appContext, uid, tx) }
        }
    }

    fun deleteTransactionFromCloud(txId: String) {
        val uid = prefs.userState.value.firebaseUid
        if (uid.isBlank()) return
        viewModelScope.launch {
            runCatching { TallyFirebase.deleteRemoteTransaction(appContext, uid, txId) }
        }
    }

    fun pushBillToCloud(bill: Bill) {
        val uid = prefs.userState.value.firebaseUid
        if (uid.isBlank()) return
        viewModelScope.launch {
            runCatching { TallyFirebase.pushBill(appContext, uid, bill) }
        }
    }

    fun refreshSubscriptionStatus() {
        viewModelScope.launch {
            runCatching {
                val profile = withContext(Dispatchers.IO) { TallyFirebase.currentUser(appContext) } ?: return@launch
                val remoteSub = withContext(Dispatchers.IO) {
                    TallyFirebase.ensureRemoteSubscription(appContext, profile).getOrNull()
                }
                if (remoteSub != null) {
                    prefs.updateSubscription(remoteSub)
                }
            }
        }
    }

    fun signOut() {
        tourStepFlow.value = null
        authTransientFlow.value = AuthTransientState()
        introOverrideFlow.value = false
        viewModelScope.launch {
            TallyFirebase.signOut(appContext)
            runCatching { seeder.clearAll() }
            runCatching {
                withContext(Dispatchers.IO) {
                    PhotoStorageManager.optimizeAndCleanup(appContext, emptySet()) { _, _ -> }
                }
            }
            prefs.logout()
            TallyWidgetUpdater.refreshAll(appContext)
        }
    }

    fun toggleDarkTheme() {
        cycleThemeMode()
    }

    fun cycleThemeMode() {
        setThemeMode(prefs.userState.value.themeMode.next())
    }

    fun setThemeMode(mode: AppThemeMode) {
        prefs.setThemeMode(mode)
        AppIconManager.applyThemeIcon(appContext, mode)
    }

    fun setAppLanguage(lang: AppLanguage) {
        prefs.setAppLanguage(lang)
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
