package com.monii.moneycalendar.presentation.navigation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.presentation.bills.BillsScreen
import com.monii.moneycalendar.presentation.calendar.CalendarExtrasViewModel
import com.monii.moneycalendar.presentation.calendar.CalendarScreen
import com.monii.moneycalendar.presentation.calendar.CalendarViewModel
import com.monii.moneycalendar.presentation.components.*
import com.monii.moneycalendar.presentation.onboarding.GuidedTourOverlay
import com.monii.moneycalendar.presentation.onboarding.LoginScreen
import com.monii.moneycalendar.presentation.onboarding.OnboardingScreen
import com.monii.moneycalendar.presentation.onboarding.TOUR_STEPS_LIST
import com.monii.moneycalendar.data.remote.TallyFirebase
import com.monii.moneycalendar.presentation.profile.AdminConsoleScreen
import com.monii.moneycalendar.presentation.profile.ProfileScreen
import com.monii.moneycalendar.presentation.profile.PromoRedeemDialog
import com.monii.moneycalendar.presentation.session.SessionUiState
import com.monii.moneycalendar.presentation.session.SessionViewModel
import com.monii.moneycalendar.presentation.stats.StatsScreen
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.AppLanguage
import com.monii.moneycalendar.util.AppUpdateChecker
import com.monii.moneycalendar.util.AppUpdateInfo
import com.monii.moneycalendar.util.LocalAppLanguage
import com.monii.moneycalendar.util.PhotoStorageManager
import com.monii.moneycalendar.util.SmartExpenseMemory
import com.monii.moneycalendar.util.TransactionLocationStore
import com.monii.moneycalendar.util.UpdateAvailableDialog
import com.monii.moneycalendar.util.UpdateCheckResult
import com.monii.moneycalendar.util.formatMonthLabelByLang
import com.monii.moneycalendar.util.trLang
import com.monii.moneycalendar.widget.TallyWidgetConstants
import com.monii.moneycalendar.widget.TallyWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val LOCK_DATE_TIME_FMT = DateTimeFormatter.ofPattern("HH:mm dd/MM/yyyy")

private fun formatUnlockTime(ms: Long): String {
    if (ms <= 0L) return ""
    return runCatching {
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(LOCK_DATE_TIME_FMT)
    }.getOrDefault("")
}

enum class MoniiRoute(val route: String, val labelVi: String, val labelEn: String, val icon: ImageVector) {
    Calendar("calendar", "Lịch", "Calendar", Icons.Rounded.DateRange),
    Bills("bills", "Hóa đơn", "Bills", Icons.Rounded.Description),
    Stats("stats", "Thống kê", "Stats", Icons.Rounded.PieChart),
    Admin("admin", "Quản lý", "Admin", Icons.Rounded.AdminPanelSettings),
    Profile("profile", "Cá nhân", "Profile", Icons.Rounded.Person);

    fun label(lang: AppLanguage): String = if (lang.isEn) labelEn else labelVi

    companion object {
        val bottomTabs: List<MoniiRoute>
            get() = listOf(Calendar, Bills, Stats, Profile)

        fun bottomTabsFor(isAdmin: Boolean): List<MoniiRoute> =
            if (isAdmin) listOf(Calendar, Bills, Stats, Admin, Profile)
            else listOf(Calendar, Bills, Stats, Profile)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun MoniiNavGraph(
    session: SessionUiState,
    sessionViewModel: SessionViewModel,
    initialOpenDate: LocalDate? = null,
    onConsumedOpenDate: () -> Unit = {},
    initialWidgetAction: String? = null,
    onConsumedWidgetAction: () -> Unit = {},
    initialRedeemCode: String? = null,
    onConsumedRedeemCode: () -> Unit = {},
    calendarViewModel: CalendarViewModel = hiltViewModel(),
    extrasViewModel: CalendarExtrasViewModel = hiltViewModel()
) {
    val isDark = session.isDarkTheme
    val palette = currentMoniiPalette(session.themeMode)
    val lang = session.appLanguage

    CompositionLocalProvider(LocalAppLanguage provides lang) {

    if (!session.hasCompletedOnboarding) {
        OnboardingScreen(onFinish = { sessionViewModel.finishOnboarding() })
        return@CompositionLocalProvider
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    if (!session.isLoggedIn) {
        LoginScreen(
            isDarkTheme = isDark,
            busyAction = session.authBusyAction,
            errorMessage = session.authError,
            noticeMessage = session.authNotice,
            onBackToIntro = { sessionViewModel.backToIntro() },
            onClearMessages = { sessionViewModel.clearAuthMessages() },
            onGoogleSignIn = {
                val activity = context.findActivity()
                if (activity != null) {
                    sessionViewModel.signInWithGoogle(activity)
                } else {
                    sessionViewModel.reportAuthError("Không tìm thấy cửa sổ Activity để mở đăng nhập Google.")
                }
            },
            onEmailSignIn = { email, password ->
                sessionViewModel.signInWithEmail(email, password)
            },
            onEmailSignUp = { name, email, password, limit ->
                sessionViewModel.signUpWithEmail(name, email, password, limit)
            },
            onPasswordReset = { email ->
                sessionViewModel.sendPasswordReset(email)
            },
            onGuestMode = {
                sessionViewModel.signInLocal(name = "Minh Anh", email = "", isGuest = true)
            }
        )
        return@CompositionLocalProvider
    }

    if (session.isAccountLocked) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, Color(0xFFDC2626).copy(alpha = 0.35f), RoundedCornerShape(28.dp))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color(0xFF3B1D20) else Color(0xFFFEE2E2)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    val isPerm = session.accountIsPermanentLock
                    val unlockStr = if (!isPerm && session.accountLockedUntilMs > System.currentTimeMillis()) {
                        formatUnlockTime(session.accountLockedUntilMs)
                    } else ""
                    Text(
                        text = if (isPerm) {
                            trLang(lang, "Tài khoản đã bị khóa vĩnh viễn", "Account permanently locked")
                        } else {
                            trLang(lang, "Tài khoản đã bị tạm khóa 3 ngày", "Account temporarily locked (3 days)")
                        },
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = buildString {
                            if (!session.accountLockReason.isNullOrBlank()) {
                                append(trLang(lang, "Lý do: ", "Reason: "))
                                append(session.accountLockReason)
                            } else {
                                append(
                                    if (isPerm) {
                                        trLang(
                                            lang,
                                            "Tài khoản của bạn đã bị khóa vĩnh viễn do vi phạm chính sách thiết bị hoặc quản trị viên khóa.",
                                            "This account has been permanently locked due to repeat device policy violations or an admin action."
                                        )
                                    } else {
                                        trLang(
                                            lang,
                                            "Tài khoản của bạn hiện đang bị tạm khóa. Vui lòng liên hệ quản trị viên hoặc chờ hết thời gian khóa.",
                                            "Your account is currently suspended. Please wait until the suspension expires or contact support."
                                        )
                                    }
                                )
                            }
                            if (unlockStr.isNotBlank()) {
                                append("\n\n")
                                append(trLang(lang, "Dự kiến mở khóa lúc: $unlockStr", "Unlocks at: $unlockStr"))
                            }
                        },
                        fontSize = 12.5.sp,
                        lineHeight = 18.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { sessionViewModel.refreshSubscriptionStatus() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(trLang(lang, "Kiểm tra lại trạng thái", "Check status again"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { sessionViewModel.signOut() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(trLang(lang, "Đăng xuất", "Sign out"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return@CompositionLocalProvider
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentDest = backStack?.destination
    val extras by extrasViewModel.extrasState.collectAsStateWithLifecycle()

    LaunchedEffect(session.currentMonth) {
        extrasViewModel.setMonth(session.currentMonth)
    }

    // Bottom sheets state (matching MoniiApp.tsx)
    var detailDate by remember { mutableStateOf<LocalDate?>(null) }
    var addSheetState by remember { mutableStateOf<Triple<LocalDate, Boolean, String?>?>(null) }
    var editingTx by remember { mutableStateOf<Transaction?>(null) }
    var isStatsMapActive by remember { mutableStateOf(false) }
    var showLocketCam by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var showGallerySheet by remember { mutableStateOf(false) }
    var pendingUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var deepLinkRedeemCode by remember { mutableStateOf<String?>(null) }
    var deepLinkBusy by remember { mutableStateOf(false) }
    var deepLinkSuccess by remember { mutableStateOf<String?>(null) }
    var deepLinkError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialRedeemCode) {
        if (!initialRedeemCode.isNullOrBlank()) {
            deepLinkRedeemCode = initialRedeemCode
            deepLinkSuccess = null
            deepLinkError = null
            onConsumedRedeemCode()
        }
    }

    val saveWithLocationEnrichment: (Transaction) -> Unit = { tx ->
        calendarViewModel.addTransaction(tx)
        sessionViewModel.pushTransactionToCloud(tx)
        sessionViewModel.selectDate(tx.date)
        TallyWidgetUpdater.refreshAll(context)
        scope.launch(Dispatchers.IO) {
            val (meta, resolved) = TransactionLocationStore.captureAndResolve(context, tx.id)
            val learned = if (tx.type == TransactionType.EXPENSE && tx.category == TransactionCategory.OTHER) {
                SmartExpenseMemory.lookup(
                    context = context,
                    recipientKey = SmartExpenseMemory.normalizeRecipientKey(tx.title),
                    lat = meta.latitude,
                    lng = meta.longitude
                )
            } else {
                null
            }
            if (resolved != null || learned != null) {
                val shouldUpgradeCat = tx.type == TransactionType.EXPENSE &&
                    tx.category == TransactionCategory.OTHER &&
                    (learned != null || resolved?.isHighConfidenceVenue == true)
                val nextCategory = when {
                    !shouldUpgradeCat -> tx.category
                    learned != null -> learned.category
                    else -> resolved?.inferredCategory ?: tx.category
                }
                val isGenericTitle = tx.title.equals("Khác", ignoreCase = true) ||
                    tx.title.equals("Chuyển khoản khác", ignoreCase = true)
                val nextTitle = when {
                    isGenericTitle && !learned?.preferredTitle.isNullOrBlank() -> learned!!.preferredTitle!!
                    isGenericTitle && !resolved?.placeName.isNullOrBlank() -> resolved!!.placeName!!
                    isGenericTitle && shouldUpgradeCat -> nextCategory.labelVi
                    else -> tx.title
                }
                val venue = listOfNotNull(
                    resolved?.placeName?.takeIf { it.isNotBlank() },
                    resolved?.exactAddress?.takeIf { addr ->
                        addr.isNotBlank() && (resolved.placeName.isNullOrBlank() || !addr.contains(resolved.placeName, ignoreCase = true))
                    }
                ).joinToString(" · ").takeIf { it.isNotBlank() } ?: resolved?.bestLabel
                val nextNote = if (!venue.isNullOrBlank() &&
                    !(tx.note?.contains(venue, ignoreCase = true) == true)
                ) {
                    if (tx.note.isNullOrBlank()) venue else "${tx.note} · $venue"
                } else {
                    tx.note
                }
                val enriched = tx.copy(
                    title = nextTitle.take(60),
                    category = nextCategory,
                    note = nextNote
                )
                if (enriched != tx) {
                    calendarViewModel.addTransaction(enriched)
                    sessionViewModel.pushTransactionToCloud(enriched)
                }
            }
        }
    }

    val deleteTxCompletely: (String) -> Unit = { id ->
        val oldPhotoUri = extras.transactions.firstOrNull { it.id == id }?.photoUri
        calendarViewModel.deleteTransaction(id)
        sessionViewModel.deleteTransactionFromCloud(id)
        TransactionLocationStore.deleteMeta(context, id)
        TallyWidgetUpdater.refreshAll(context)
        if (!oldPhotoUri.isNullOrBlank()) {
            scope.launch(Dispatchers.IO) {
                PhotoStorageManager.deleteIfManagedPhoto(context, oldPhotoUri)
            }
        }
    }

    LaunchedEffect(Unit) {
        val result = AppUpdateChecker.checkForUpdate()
        if (result is UpdateCheckResult.UpdateAvailable &&
            !AppUpdateChecker.isDismissed(context, result.info.latestTag)
        ) {
            pendingUpdate = result.info
        }
    }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(MoniiRoute.Calendar.route) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(initialOpenDate) {
        if (initialOpenDate != null) {
            sessionViewModel.selectDate(initialOpenDate)
            navigateToTab(MoniiRoute.Calendar.route)
            detailDate = initialOpenDate
            onConsumedOpenDate()
        }
    }

    LaunchedEffect(initialWidgetAction) {
        if (initialWidgetAction != null) {
            val today = LocalDate.now()
            sessionViewModel.selectDate(today)
            navigateToTab(MoniiRoute.Calendar.route)
            when (initialWidgetAction) {
                TallyWidgetConstants.ACTION_ADD_TX -> addSheetState = Triple(today, false, null)
                TallyWidgetConstants.ACTION_OPEN_CAM -> showLocketCam = true
                TallyWidgetConstants.ACTION_OPEN_VOICE -> showVoiceSheet = true
                TallyWidgetConstants.ACTION_OPEN_TODAY -> detailDate = today
            }
            onConsumedWidgetAction()
        }
    }

    val headerBorder = palette.headerBorder

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            // Shared App Top Header (exact match to MoniiApp.tsx)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                MoniiLogo(isDarkTheme = isDark)

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Theme switcher button (Light -> Pink -> Dark)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(palette.headerChipBg)
                            .border(1.dp, headerBorder, CircleShape)
                            .clickable { sessionViewModel.cycleThemeMode() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (session.themeMode) {
                                AppThemeMode.LIGHT -> Icons.Rounded.FavoriteBorder
                                AppThemeMode.PINK -> Icons.Rounded.DarkMode
                                AppThemeMode.DARK -> Icons.Rounded.LightMode
                            },
                            contentDescription = "Chuyển giao diện Sáng / Hồng / Tối",
                            tint = palette.headerIconTint,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    // Month switcher pill with themed circular arrows
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.headerChipBg)
                            .border(1.dp, headerBorder, CircleShape)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(palette.arrowPillBg)
                                .clickable { sessionViewModel.shiftMonth(-1) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Tháng trước", tint = palette.arrowPillFg, modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = formatMonthLabelByLang(session.currentMonth, lang),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.headerTitle,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(palette.arrowPillBg)
                                .clickable { sessionViewModel.shiftMonth(1) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Tháng sau", tint = palette.arrowPillFg, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Tab Screens
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                NavHost(navController = navController, startDestination = MoniiRoute.Calendar.route) {
                    composable(MoniiRoute.Calendar.route) {
                        CalendarScreen(
                            currentMonth = session.currentMonth,
                            selectedDate = session.selectedDate,
                            isDarkTheme = isDark,
                            onSelectDate = { sessionViewModel.selectDate(it) },
                            onOpenDayDetail = { detailDate = it },
                            onOpenGallery = { showGallerySheet = true },
                            onOpenBillsTab = { navigateToTab(MoniiRoute.Bills.route) },
                            hasVipAccess = session.hasVipAccess,
                            onOpenVip = { navigateToTab(MoniiRoute.Profile.route) },
                            viewModel = calendarViewModel,
                            extrasViewModel = extrasViewModel
                        )
                    }
                    composable(MoniiRoute.Bills.route) {
                        BillsScreen(
                            defaultDate = session.selectedDate,
                            isDarkTheme = isDark
                        )
                    }
                    composable(MoniiRoute.Stats.route) {
                        StatsScreen(
                            currentMonth = session.currentMonth,
                            isDarkTheme = isDark,
                            onMapTabVisibilityChanged = { isStatsMapActive = it },
                            onEditTransaction = { tx -> editingTx = tx },
                            onDeleteTransaction = deleteTxCompletely
                        )
                    }
                    composable(MoniiRoute.Admin.route) {
                        if (session.isAdmin) {
                            AdminConsoleScreen(themeMode = session.themeMode)
                        } else {
                            LaunchedEffect(Unit) {
                                navigateToTab(MoniiRoute.Calendar.route)
                            }
                        }
                    }
                    composable(MoniiRoute.Profile.route) {
                        ProfileScreen(
                            isDarkTheme = isDark,
                            themeMode = session.themeMode,
                            appLanguage = lang,
                            onSelectLanguage = { next -> sessionViewModel.setAppLanguage(next) },
                            onToggleTheme = { sessionViewModel.cycleThemeMode() },
                            onSelectThemeMode = { mode -> sessionViewModel.setThemeMode(mode) },
                            onReplayTour = {
                                navigateToTab(TOUR_STEPS_LIST[0].route)
                                sessionViewModel.replayTour()
                            },
                            onResetSeeded = {
                                sessionViewModel.resetToDecember2026()
                                navigateToTab(MoniiRoute.Calendar.route)
                            },
                            onSignOut = { sessionViewModel.signOut() }
                        )
                    }
                }
            }
        }

        // Floating Dual Quick-Add Buttons (Camera & Mic) — hidden on Stats Map, Admin, and Profile tabs to avoid overlapping controls
        val onStatsRoute = currentDest?.hierarchy?.any { it.route == MoniiRoute.Stats.route } == true
        val onAdminRoute = currentDest?.hierarchy?.any { it.route == MoniiRoute.Admin.route } == true
        val onProfileRoute = currentDest?.hierarchy?.any { it.route == MoniiRoute.Profile.route } == true
        if (!(onStatsRoute && isStatsMapActive) && !onProfileRoute && !onAdminRoute) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 14.dp, bottom = 84.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(8.dp, CircleShape)
                        .clip(CircleShape)
                        .background(palette.fabBg)
                        .border(3.dp, palette.fabBorder.copy(alpha = 0.85f), CircleShape)
                        .clickable { showLocketCam = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Chụp ảnh hóa đơn", tint = Color.White, modifier = Modifier.size(20.dp))
                }

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .shadow(8.dp, CircleShape)
                        .clip(CircleShape)
                        .background(palette.fabBg)
                        .border(3.dp, palette.fabBorder.copy(alpha = 0.85f), CircleShape)
                        .clickable { showVoiceSheet = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Ghi nhanh bằng giọng nói", tint = Color.White, modifier = Modifier.size(20.dp))
                }
            }
        }

        // Floating Pill Bottom Navigation Bar (exact match to MoniiApp.tsx)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(62.dp)
                    .shadow(
                        elevation = if (isDark) 4.dp else 10.dp,
                        shape = CircleShape,
                        ambientColor = palette.heroDeep.copy(alpha = 0.25f),
                        spotColor = palette.heroDeep.copy(alpha = 0.25f)
                    )
                    .clip(CircleShape)
                    .background(palette.navBg.copy(alpha = 0.96f))
                    .border(1.dp, palette.headerBorder, CircleShape)
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val visibleTabs = MoniiRoute.bottomTabsFor(session.isAdmin)
                visibleTabs.forEach { tab ->
                    val selected = currentDest?.hierarchy?.any { it.route == tab.route } == true
                    val activeBg = palette.navActiveBg
                    val activeFg = palette.navActiveFg
                    val inactiveFg = palette.navInactiveFg

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(CircleShape)
                            .background(if (selected) activeBg else Color.Transparent)
                            .clickable { navigateToTab(tab.route) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(tab.icon, contentDescription = tab.label(lang), tint = if (selected) activeFg else inactiveFg, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label(lang),
                            fontSize = if (session.isAdmin) 9.5.sp else 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) activeFg else inactiveFg,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // Bottom Sheets
        detailDate?.let { date ->
            val dayTxs = extras.transactions.filter { it.date == date }
            DayDetailSheet(
                date = date,
                transactions = dayTxs,
                isDarkTheme = isDark,
                onDismiss = { detailDate = null },
                onDeleteTx = deleteTxCompletely,
                onEditTx = { tx ->
                    detailDate = null
                    editingTx = tx
                },
                onAddForDay = { targetDate ->
                    detailDate = null
                    addSheetState = Triple(targetDate, false, null)
                }
            )
        }

        editingTx?.let { target ->
            AddTransactionSheet(
                defaultDate = target.date,
                openPhotoMode = false,
                isDarkTheme = isDark,
                editingTransaction = target,
                onDismiss = { editingTx = null },
                onSave = { updated ->
                    calendarViewModel.addTransaction(updated)
                    sessionViewModel.pushTransactionToCloud(updated)
                    sessionViewModel.selectDate(updated.date)
                    TallyWidgetUpdater.refreshAll(context)
                    editingTx = null

                    scope.launch(Dispatchers.IO) {
                        // Auto-delete old managed receipt photo if removed or replaced
                        if (!target.photoUri.isNullOrBlank() && target.photoUri != updated.photoUri) {
                            PhotoStorageManager.deleteIfManagedPhoto(context, target.photoUri)
                        }
                        // Teach on-device self-learning memory whenever the user edits an expense
                        if (updated.type == TransactionType.EXPENSE) {
                            val meta = TransactionLocationStore.getMeta(context, updated.id)
                            SmartExpenseMemory.learnFromUserFeedback(
                                context = context,
                                recipientKey = meta?.recipientKey
                                    ?: SmartExpenseMemory.normalizeRecipientKey(target.title),
                                lat = meta?.latitude,
                                lng = meta?.longitude,
                                category = updated.category,
                                title = updated.title,
                                placeLabel = meta?.displayPlace
                            )
                        }
                    }
                }
            )
        }

        addSheetState?.let { (date, photoMode, initialPhoto) ->
            AddTransactionSheet(
                defaultDate = date,
                openPhotoMode = photoMode,
                isDarkTheme = isDark,
                initialPhotoUri = initialPhoto,
                onDismiss = { addSheetState = null },
                onSave = { tx ->
                    saveWithLocationEnrichment(tx)
                    addSheetState = null
                }
            )
        }

        if (showLocketCam) {
            LocketCamScreen(
                selectedDate = session.selectedDate,
                onDismiss = { showLocketCam = false },
                onPhotoSelected = { uri ->
                    showLocketCam = false
                    addSheetState = Triple(session.selectedDate, true, uri)
                },
                onQuickSaveTransaction = { tx ->
                    saveWithLocationEnrichment(tx)
                    showLocketCam = false
                }
            )
        }

        if (showVoiceSheet) {
            VoiceEntrySheet(
                defaultDate = session.selectedDate,
                isDarkTheme = isDark,
                onDismiss = { showVoiceSheet = false },
                onSave = { tx ->
                    saveWithLocationEnrichment(tx)
                    showVoiceSheet = false
                }
            )
        }

        if (showGallerySheet) {
            PhotoGallerySheet(
                monthLabel = formatMonthLabelByLang(session.currentMonth, lang),
                transactions = extras.transactions,
                isDarkTheme = isDark,
                onDismiss = { showGallerySheet = false },
                onSelectDate = { date ->
                    showGallerySheet = false
                    sessionViewModel.selectDate(date)
                    detailDate = date
                }
            )
        }

        // 5-Step Guided Tour Overlay
        session.activeTourStep?.let { idx ->
            GuidedTourOverlay(
                stepIndex = idx,
                isDarkTheme = isDark,
                onPrev = {
                    val prev = (idx - 1).coerceAtLeast(0)
                    sessionViewModel.setTourStep(prev)
                    navigateToTab(TOUR_STEPS_LIST[prev].route)
                },
                onNext = {
                    val next = (idx + 1).coerceAtMost(TOUR_STEPS_LIST.lastIndex)
                    sessionViewModel.setTourStep(next)
                    navigateToTab(TOUR_STEPS_LIST[next].route)
                },
                onClose = {
                    sessionViewModel.closeTour()
                    navigateToTab(MoniiRoute.Calendar.route)
                }
            )
        }

        pendingUpdate?.let { info ->
            UpdateAvailableDialog(
                info = info,
                isDarkTheme = isDark,
                onDismissLater = {
                    AppUpdateChecker.dismissTag(context, info.latestTag)
                    pendingUpdate = null
                },
                onDownload = {
                    AppUpdateChecker.openDownload(context, info.downloadUrl)
                    pendingUpdate = null
                }
            )
        }

        deepLinkRedeemCode?.let { code ->
            PromoRedeemDialog(
                code = code,
                isCloudVerified = !session.isGuestMode && session.emailVerified,
                isBusy = deepLinkBusy,
                successMessage = deepLinkSuccess,
                errorMessage = deepLinkError,
                onConfirmRedeem = {
                    if (!deepLinkBusy) {
                        deepLinkBusy = true
                        deepLinkError = null
                        scope.launch {
                            val res = kotlinx.coroutines.withContext(Dispatchers.IO) {
                                TallyFirebase.redeemPromoCode(context, code)
                            }
                            deepLinkBusy = false
                            res.onSuccess { (_, msg) ->
                                deepLinkSuccess = msg
                                sessionViewModel.refreshSubscriptionStatus()
                            }.onFailure { err ->
                                deepLinkError = err.message ?: trLang(lang, "Không thể quy đổi mã này.", "Could not redeem this code.")
                            }
                        }
                    }
                },
                onDismiss = {
                    deepLinkRedeemCode = null
                    deepLinkSuccess = null
                    deepLinkError = null
                }
            )
        }
    }
    }
}
