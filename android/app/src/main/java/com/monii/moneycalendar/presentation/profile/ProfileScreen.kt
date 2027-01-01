package com.monii.moneycalendar.presentation.profile

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.BuildConfig
import com.monii.moneycalendar.data.service.BankAutoTrackPrefs
import com.monii.moneycalendar.data.service.BankQuickConfirmNotifier
import com.monii.moneycalendar.domain.model.VipConstants
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.AppLanguage
import com.monii.moneycalendar.util.AppUpdateChecker
import com.monii.moneycalendar.util.AppUpdateInfo
import com.monii.moneycalendar.util.PhotoStorageManager
import com.monii.moneycalendar.util.UpdateAvailableDialog
import com.monii.moneycalendar.util.UpdateCheckResult
import com.monii.moneycalendar.util.formatVnd
import com.monii.moneycalendar.util.tr
import com.monii.moneycalendar.widget.TallyWidgetUpdater
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    isDarkTheme: Boolean,
    themeMode: AppThemeMode = if (isDarkTheme) AppThemeMode.DARK else AppThemeMode.LIGHT,
    appLanguage: AppLanguage = AppLanguage.VI,
    onSelectLanguage: (AppLanguage) -> Unit = {},
    onToggleTheme: () -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit = { onToggleTheme() },
    onReplayTour: () -> Unit,
    onResetSeeded: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var name by remember(state.settings.userName) { mutableStateOf(state.settings.userName) }
    var limit by remember(state.settings.monthlyLimitVnd) { mutableStateOf(state.settings.monthlyLimitVnd.toString()) }
    var low by remember(state.settings.lowThresholdVnd) { mutableStateOf(state.settings.lowThresholdVnd.toString()) }
    var high by remember(state.settings.highThresholdVnd) { mutableStateOf(state.settings.highThresholdVnd.toString()) }
    var savedFlash by remember { mutableStateOf(false) }

    // Bank notification auto-tracking state (refreshed when returning from Android Settings)
    var notifAccessGranted by remember { mutableStateOf(BankAutoTrackPrefs.isNotificationAccessGranted(context)) }
    var autoTrackEnabled by remember { mutableStateOf(BankAutoTrackPrefs.isEnabled(context)) }
    var quickConfirmEnabled by remember { mutableStateOf(BankAutoTrackPrefs.isQuickConfirmEnabled(context)) }
    var postNotifGranted by remember { mutableStateOf(BankQuickConfirmNotifier.hasPostNotificationPermission(context)) }
    var autoDetectedCount by remember { mutableIntStateOf(BankAutoTrackPrefs.getDetectedCount(context)) }
    var autoLastSummary by remember { mutableStateOf(BankAutoTrackPrefs.getLastSummary(context)) }

    val postNotifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        postNotifGranted = granted
        if (granted) {
            quickConfirmEnabled = true
            BankAutoTrackPrefs.setQuickConfirmEnabled(context, true)
        }
    }

    // Manual update checker state
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateStatusText by remember { mutableStateOf<String?>(null) }
    var foundUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var widgetPinStatus by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifAccessGranted = BankAutoTrackPrefs.isNotificationAccessGranted(context)
                quickConfirmEnabled = BankAutoTrackPrefs.isQuickConfirmEnabled(context)
                postNotifGranted = BankQuickConfirmNotifier.hasPostNotificationPermission(context)
                autoDetectedCount = BankAutoTrackPrefs.getDetectedCount(context)
                autoLastSummary = BankAutoTrackPrefs.getLastSummary(context)
                viewModel.refreshStorageAndMemory()
                viewModel.refreshVipState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(savedFlash) {
        if (savedFlash) {
            delay(1_800L)
            savedFlash = false
        }
    }

    foundUpdate?.let { info ->
        UpdateAvailableDialog(
            info = info,
            isDarkTheme = isDarkTheme,
            onDismissLater = {
                AppUpdateChecker.dismissTag(context, info.latestTag)
                foundUpdate = null
            },
            onDownload = {
                AppUpdateChecker.openDownload(context, info.downloadUrl)
                foundUpdate = null
            }
        )
    }

    val palette = currentMoniiPalette(themeMode)
    val cardBorder = palette.cardBorder
    val entitlement = VipConstants.evaluateEntitlement(state.subscription)
    val hasFullVip = state.isAdmin || entitlement.hasAccess
    val isCloudVerified = !state.isGuestMode && state.emailVerified

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // User Summary Gradient Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(palette.heroStart, palette.heroDeep)))
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (themeMode.isPink) Color(0xFFECDCE1) else Color(0xFFE9F3E9)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.userName.take(2).uppercase(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = palette.heroDeep
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(state.userName, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (state.userEmail.isNotBlank()) state.userEmail else tr("Chế độ Offline (Dữ liệu mẫu)", "Offline mode (Sample data)"),
                        fontSize = 10.5.sp,
                        color = palette.heroSubText.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = tr("Hạn mức: ${formatVnd(state.settings.monthlyLimitVnd)} / tháng", "Budget: ${formatVnd(state.settings.monthlyLimitVnd)} / mo"),
                        fontSize = 10.5.sp,
                        color = palette.heroSubText
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.15f))
                        .clickable(onClick = onToggleTheme),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when (themeMode) {
                            AppThemeMode.LIGHT -> Icons.Rounded.FavoriteBorder
                            AppThemeMode.PINK -> Icons.Rounded.DarkMode
                            AppThemeMode.DARK -> Icons.Rounded.LightMode
                        },
                        contentDescription = "Đổi giao diện",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (!state.isAdmin) {
            // VIP Plans (89k/month, 299k lifetime), VietQR Checkout, 3-Day Free Trial & Promo Code Card
            VipAndPromoCard(
                subscription = state.subscription,
                billingConfig = state.billingConfig,
                myOrders = state.myOrders,
                themeMode = themeMode,
                isCloudVerified = isCloudVerified,
                isAdmin = false,
                isBusy = state.isVipBusy,
                statusMessage = state.vipMessage,
                errorMessage = state.vipError,
                onCreateOrder = { tier -> viewModel.createPaymentOrder(tier) },
                onCheckPaymentStatus = { viewModel.checkPaymentStatus() },
                onRedeemCode = { code -> viewModel.redeemPromoCode(code) }
            )
        } else {
            val adminNotice = state.vipMessage?.takeIf { it.isNotBlank() }
            val adminErr = state.vipError?.takeIf { it.isNotBlank() }
            if (adminNotice != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (themeMode.isDark) Color(0xFF1D3326) else Color(0xFFDCFCE7),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = adminNotice,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (themeMode.isDark) Color(0xFF86EFAC) else Color(0xFF166534),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
            if (adminErr != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (themeMode.isDark) Color(0xFF3A1E22) else Color(0xFFFEE2E2),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = adminErr,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (themeMode.isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                    )
                }
            }
        }

        if (state.isAdmin) {
            var adminTab by remember { mutableIntStateOf(0) } // 0=User, 1=Đơn CK, 2=Mã
            val pendingOrdersCount = remember(state.adminOrders) {
                state.adminOrders.count { it.status == "PENDING" }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(palette.subtleBg)
                    .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    Triple(0, "User (${state.adminUsers.size})", Icons.Rounded.ManageAccounts),
                    Triple(1, if (pendingOrdersCount > 0) tr("Đơn CK ($pendingOrdersCount)", "Orders ($pendingOrdersCount)") else tr("Đơn CK", "Orders"), Icons.Rounded.AccountBalance),
                    Triple(2, tr("Mã (${state.adminPromoCodes.size})", "Codes (${state.adminPromoCodes.size})"), Icons.Rounded.ConfirmationNumber)
                ).forEach { (idx, label, icon) ->
                    val active = adminTab == idx
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) palette.primary else Color.Transparent)
                            .clickable { adminTab = idx }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (active) Color.White else palette.primarySoftText,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else palette.primarySoftText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            when (adminTab) {
                0 -> AdminUsersManagerCard(
                    users = state.adminUsers,
                    currentAdminUid = state.firebaseUid,
                    themeMode = themeMode,
                    isLoading = state.isUsersLoading,
                    isBusy = state.isVipBusy,
                    onRefresh = { viewModel.refreshAdminUsers() },
                    onSetUserLock = { targetUid, existingSub, isLocked, reason ->
                        viewModel.setUserLock(targetUid, existingSub, isLocked, reason)
                    },
                    onGrantVip = { targetUid, existingSub, days ->
                        viewModel.grantUserVip(targetUid, existingSub, days)
                    },
                    onGrantLifetime = { targetUid, existingSub ->
                        viewModel.grantUserLifetime(targetUid, existingSub)
                    },
                    onRevokeVip = { targetUid, existingSub ->
                        viewModel.revokeUserVip(targetUid, existingSub)
                    }
                )
                1 -> AdminBillingManagerCard(
                    billingConfig = state.billingConfig,
                    orders = state.adminOrders,
                    themeMode = themeMode,
                    isOrdersLoading = state.isOrdersLoading,
                    isBusy = state.isVipBusy,
                    onSaveBankConfig = { cfg -> viewModel.saveBillingConfig(cfg) },
                    onRefreshOrders = { viewModel.refreshAdminOrders() },
                    onApproveOrder = { ord -> viewModel.approveOrder(ord) },
                    onRejectOrder = { ordId, reason -> viewModel.rejectOrder(ordId, reason) }
                )
                else -> AdminPromoManagerCard(
                    promoCodes = state.adminPromoCodes,
                    themeMode = themeMode,
                    isBusy = state.isVipBusy,
                    onCreatePromoCode = { code, dDays, mUses, vDays, note ->
                        viewModel.createPromoCode(code, dDays, mUses, vDays, note)
                    },
                    onToggleActive = { code, active -> viewModel.togglePromoActive(code, active) },
                    onDeleteCode = { code -> viewModel.deletePromoCode(code) }
                )
            }
        }

        // Theme Mode Picker Card (Sáng / Hồng / Tối)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Giao diện màu sắc", "Color theme"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple(AppThemeMode.LIGHT, Color(0xFF2E4C3B), Color(0xFFE7F1E8)),
                        Triple(AppThemeMode.PINK, Color(0xFF4E2C36), Color(0xFFEADDE1)),
                        Triple(AppThemeMode.DARK, Color(0xFF8ED19C), Color(0xFF1A2420))
                    ).forEach { (mode, dotColor, chipBg) ->
                        val selected = themeMode == mode
                        val modeLabel = when (mode) {
                            AppThemeMode.LIGHT -> tr("Sáng", "Light")
                            AppThemeMode.PINK -> tr("Hồng", "Pink")
                            AppThemeMode.DARK -> tr("Tối", "Dark")
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) chipBg else palette.subtleBg)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) dotColor else cardBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectThemeMode(mode) }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = modeLabel,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (selected) {
                                    if (mode == AppThemeMode.DARK) Color(0xFFE7F2EB) else dotColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        }

        // Language Picker Card (Tiếng Việt / English)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Language,
                        contentDescription = null,
                        tint = palette.primarySoftText,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = tr("Ngôn ngữ", "Language"),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AppLanguage.entries.forEach { langItem ->
                        val selected = appLanguage == langItem
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) palette.primarySoftBg else palette.subtleBg)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) palette.primary else cardBorder,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clickable { onSelectLanguage(langItem) }
                                .padding(vertical = 10.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = langItem.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (selected) palette.primarySoftText else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Budget & Threshold Settings Form Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("Cài đặt hạn mức & màu lịch", "Budget & color thresholds"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr("Tên hiển thị", "Display name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = limit,
                    onValueChange = { limit = it.filter { c -> c.isDigit() } },
                    label = { Text(tr("Hạn mức chi tiêu tháng (VND)", "Monthly budget (VND)")) },
                    supportingText = {
                        val parsed = limit.toLongOrNull()
                        Text(
                            text = if (parsed != null && parsed >= 100_000L) {
                                "= ${formatVnd(parsed)} / ${tr("tháng", "mo")}"
                            } else {
                                tr("Tối thiểu 100.000 ₫ (VD: 2000000 = 2 triệu)", "Min 100,000 ₫ (e.g. 2000000)")
                            },
                            fontSize = 11.sp
                        )
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = low,
                        onValueChange = { low = it.filter { c -> c.isDigit() } },
                        label = { Text(tr("Ngưỡng thấp (<)", "Low (<)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = high,
                        onValueChange = { high = it.filter { c -> c.isDigit() } },
                        label = { Text(tr("Ngưỡng cao (>)", "High (>)")) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        val parsedLimit = limit.toLongOrNull() ?: state.settings.monthlyLimitVnd
                        val parsedLow = low.toLongOrNull() ?: state.settings.lowThresholdVnd
                        val parsedHigh = high.toLongOrNull() ?: state.settings.highThresholdVnd
                        viewModel.saveSettings(
                            name = name,
                            limitVnd = parsedLimit,
                            lowVnd = parsedLow,
                            highVnd = parsedHigh
                        )
                        savedFlash = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(if (savedFlash) Icons.Rounded.CheckCircle else Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (savedFlash) tr("Đã lưu cài đặt", "Settings saved") else tr("Lưu thay đổi", "Save changes"), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }

                if (!state.statusMessage.isNullOrBlank()) {
                    Text(
                        text = state.statusMessage ?: "",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.primarySoftText
                    )
                }
            }
        }

        // Automatic Bank Transfer Notification Tracking Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("Tự động ghi chuyển khoản", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFBF2DA))
                                    .padding(horizontal = 6.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "VIP",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFF8E6212)
                                )
                            }
                        }
                        Text(
                            text = when {
                                !hasFullVip -> "Cần gói VIP (hoặc dùng thử 3 ngày)"
                                !notifAccessGranted -> "Chưa cấp quyền đọc thông báo"
                                autoTrackEnabled -> "Đang hoạt động · Đã tự ghi $autoDetectedCount giao dịch"
                                else -> "Đang tắt tạm thời"
                            },
                            fontSize = 11.sp,
                            color = when {
                                !hasFullVip -> if (isDarkTheme) AmberWarningDark else AmberWarning
                                !notifAccessGranted -> if (isDarkTheme) AmberWarningDark else AmberWarning
                                autoTrackEnabled -> palette.primarySoftText
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Switch(
                        checked = hasFullVip && autoTrackEnabled && notifAccessGranted,
                        enabled = hasFullVip,
                        onCheckedChange = { checked ->
                            if (!hasFullVip) return@Switch
                            if (!notifAccessGranted) {
                                runCatching {
                                    context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                                }
                            } else {
                                autoTrackEnabled = checked
                                BankAutoTrackPrefs.setEnabled(context, checked)
                            }
                        }
                    )
                }

                Text(
                    text = "Tự đọc thông báo biến động số dư từ VCB, MB, Techcombank, BIDV, ACB, TPBank, VPBank, MoMo, ZaloPay... rồi xếp loại Đổ xăng, Ăn vặt, Cà phê, Mua sắm, Hóa đơn hoặc Khác.",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (autoLastSummary.isNotBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.primarySoftBg)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Gần nhất: $autoLastSummary",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primarySoftText
                        )
                    }
                }

                if (!notifAccessGranted) {
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Cấp quyền đọc thông báo", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = cardBorder.copy(alpha = 0.7f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Thông báo xác nhận 1 chạm", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        Text(
                            text = if (quickConfirmEnabled && postNotifGranted) {
                                "Gợi ý chọn nhanh danh mục ngay trên thanh thông báo khi chưa rõ mục đích chi."
                            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !postNotifGranted) {
                                "Bật để cấp quyền gửi thông báo xác nhận nhanh trên Android 13+."
                            } else {
                                "Đang tắt gợi ý xác nhận nhanh."
                            },
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = quickConfirmEnabled && postNotifGranted,
                        onCheckedChange = { checked ->
                            if (checked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !postNotifGranted) {
                                postNotifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                quickConfirmEnabled = checked
                                BankAutoTrackPrefs.setQuickConfirmEnabled(context, checked)
                            }
                        }
                    )
                }
            }
        }

        // WebP Photo Storage & Self-Learning Location Memory Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Bộ nhớ ảnh & Tự học vị trí", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.primarySoftBg)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "WebP · Trên máy",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.primarySoftText
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${state.photoStats.photoCount} ảnh · ${PhotoStorageManager.formatBytesVi(state.photoStats.totalBytes)}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (state.photoStats.legacyJpgCount > 0) {
                            "Có ${state.photoStats.legacyJpgCount} ảnh cũ định dạng lớn — chạm bên dưới để nén sang WebP 720px."
                        } else {
                            "Tự nén WebP 720px (~45 KB/ảnh) sắc nét và tự xóa file thừa khi bạn xóa giao dịch."
                        },
                        fontSize = 11.sp,
                        lineHeight = 15.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                ProfileActionPill(
                    label = if (state.isOptimizingPhotos) "Đang nén WebP & dọn ảnh thừa..."
                    else "Nén WebP & dọn ảnh thừa",
                    icon = Icons.Rounded.CleaningServices,
                    bg = palette.primarySoftBg,
                    fg = palette.primarySoftText,
                    onClick = { viewModel.optimizeAndCleanupPhotos() }
                )

                if (!state.photoOptimizeSummary.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.primarySoftBg)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = state.photoOptimizeSummary ?: "",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = palette.primarySoftText
                        )
                    }
                }

                HorizontalDivider(color = cardBorder.copy(alpha = 0.7f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Đã học: ${state.memoryStats.recipientRuleCount} người nhận · ${state.memoryStats.locationRuleCount} địa điểm",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Mỗi lần bạn sửa giao dịch hoặc chạm nhanh trên thông báo, Tally tự ghi nhớ cho lần sau.",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.memoryStats.totalRules > 0) {
                        TextButton(onClick = { viewModel.clearLearnedMemory() }) {
                            Text("Đặt lại", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Home Screen Widgets Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Widget màn hình chính", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(palette.primarySoftBg)
                            .padding(horizontal = 9.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "2 kiểu",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.primarySoftText
                        )
                    }
                }

                Text(
                    text = "Theo dõi chi tiêu hôm nay, tiến độ hạn mức tháng và mở nhanh Ghi chi / Chụp hóa đơn / Giọng nói ngay ngoài màn hình chính.",
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ProfileActionPill(
                    label = "Ghim widget Chi tiêu hôm nay (4×2)",
                    icon = Icons.Rounded.Widgets,
                    bg = palette.primarySoftBg,
                    fg = palette.primarySoftText,
                    onClick = {
                        val ok = TallyWidgetUpdater.requestPinSummaryWidget(context)
                        widgetPinStatus = if (ok) {
                            "Xác nhận thêm widget 4×2 trên màn hình chính."
                        } else {
                            "Màn hình chính chưa hỗ trợ ghim tự động — hãy nhấn giữ nền trống > Widget > Tally."
                        }
                    }
                )

                ProfileActionPill(
                    label = "Ghim widget Ghi nhanh gọn (2×2)",
                    icon = Icons.Rounded.AddBox,
                    bg = palette.subtleBg,
                    fg = palette.headerTitle,
                    onClick = {
                        val ok = TallyWidgetUpdater.requestPinQuickWidget(context)
                        widgetPinStatus = if (ok) {
                            "Xác nhận thêm widget 2×2 trên màn hình chính."
                        } else {
                            "Màn hình chính chưa hỗ trợ ghim tự động — hãy nhấn giữ nền trống > Widget > Tally."
                        }
                    }
                )

                if (!widgetPinStatus.isNullOrBlank()) {
                    Text(
                        text = widgetPinStatus ?: "",
                        fontSize = 11.sp,
                        lineHeight = 15.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        // Data & Sync Actions Card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (state.isGuestMode || state.userEmail.isBlank()) "Lưu cục bộ (Offline · Room DB)" else "Firebase Auth & Room DB",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (state.isGuestMode || state.userEmail.isBlank()) "Offline" else "Đã kết nối",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                ProfileActionPill(
                    label = if (checkingUpdate) "Đang kiểm tra bản cập nhật..."
                    else "Kiểm tra cập nhật (v${BuildConfig.VERSION_NAME})",
                    icon = Icons.Rounded.SystemUpdate,
                    bg = palette.primarySoftBg,
                    fg = palette.primarySoftText,
                    onClick = {
                        if (!checkingUpdate) {
                            checkingUpdate = true
                            updateStatusText = null
                            scope.launch {
                                when (val res = AppUpdateChecker.checkForUpdate()) {
                                    is UpdateCheckResult.UpdateAvailable -> {
                                        foundUpdate = res.info
                                        updateStatusText = "Đã có bản mới: ${res.info.latestTag}"
                                    }
                                    is UpdateCheckResult.UpToDate -> {
                                        updateStatusText = "Bạn đang dùng bản mới nhất (v${res.currentVersion})."
                                    }
                                    UpdateCheckResult.NotConfigured -> {
                                        updateStatusText = "Bản APK này chưa gắn repo GitHub để kiểm tra cập nhật."
                                    }
                                    is UpdateCheckResult.Error -> {
                                        updateStatusText = res.message
                                    }
                                }
                                checkingUpdate = false
                            }
                        }
                    }
                )

                if (!updateStatusText.isNullOrBlank()) {
                    Text(
                        text = updateStatusText ?: "",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }

                ProfileActionPill(
                    label = tr("Xem lại hướng dẫn sử dụng", "Replay app guide"),
                    icon = Icons.Rounded.HelpOutline,
                    bg = if (isDarkTheme) Color(0xFF222D28) else Color(0xFFF6F8F7),
                    fg = if (isDarkTheme) Color(0xFFD5E4DB) else Color(0xFF31443A),
                    onClick = onReplayTour
                )

                ProfileActionPill(
                    label = tr("Khôi phục dữ liệu mẫu tháng 12/2026", "Restore Dec 2026 sample data"),
                    icon = Icons.Rounded.RestartAlt,
                    bg = if (isDarkTheme) Color(0xFF352124) else Color(0xFFFDF4F4),
                    fg = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                    onClick = {
                        viewModel.loadSampleData()
                        onResetSeeded()
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, palette.headerBorder, RoundedCornerShape(14.dp))
                        .clickable(onClick = onSignOut)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = tr("Đăng xuất & quay lại giới thiệu", "Sign out & view intro"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDarkTheme) Color(0xFFB4C8BC) else Color(0xFF4C5F55)
                    )
                    Icon(Icons.Rounded.Logout, contentDescription = null, tint = if (isDarkTheme) Color(0xFFB4C8BC) else Color(0xFF4C5F55), modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ProfileActionPill(
    label: String,
    icon: ImageVector,
    bg: Color,
    fg: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = fg)
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
    }
}
