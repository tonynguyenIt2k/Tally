package com.monii.moneycalendar.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monii.moneycalendar.domain.model.AdminManagedUser
import com.monii.moneycalendar.domain.model.BillingConfig
import com.monii.moneycalendar.domain.model.EntitlementStatus
import com.monii.moneycalendar.domain.model.PaymentOrderInfo
import com.monii.moneycalendar.domain.model.SubscriptionInfo
import com.monii.moneycalendar.domain.model.SubscriptionSource
import com.monii.moneycalendar.domain.model.SubscriptionTier
import com.monii.moneycalendar.domain.model.VipConstants
import com.monii.moneycalendar.presentation.theme.AppThemeMode
import com.monii.moneycalendar.presentation.theme.currentMoniiPalette
import com.monii.moneycalendar.util.AppLanguage
import com.monii.moneycalendar.util.LocalAppLanguage
import com.monii.moneycalendar.util.formatVnd
import com.monii.moneycalendar.util.tr
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ADMIN_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy")

private fun formatAdminDateVi(ms: Long): String {
    if (ms <= 0L) return "—"
    return runCatching {
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(ADMIN_DATE_FMT)
    }.getOrDefault("—")
}

private fun sourceLabel(source: SubscriptionSource, lang: AppLanguage): String = if (lang.isEn) {
    when (source) {
        SubscriptionSource.BANK_TRANSFER -> "Bank transfer"
        SubscriptionSource.PROMO -> "Promo code"
        SubscriptionSource.ADMIN -> "Admin grant"
        SubscriptionSource.TRIAL -> "Trial"
    }
} else {
    when (source) {
        SubscriptionSource.BANK_TRANSFER -> "Chuyển khoản"
        SubscriptionSource.PROMO -> "Mã KM"
        SubscriptionSource.ADMIN -> "Quản lý cấp"
        SubscriptionSource.TRIAL -> "Dùng thử"
    }
}

private enum class UserFilter(val labelVi: String, val labelEn: String) {
    ALL("Tất cả", "All"),
    VIP("VIP", "VIP"),
    TRIAL("Dùng thử", "Trial"),
    EXPIRED("Hết hạn", "Expired"),
    LOCKED("Đã khóa", "Locked");

    fun label(lang: AppLanguage): String = if (lang.isEn) labelEn else labelVi
}

@Composable
fun AdminUsersManagerCard(
    users: List<AdminManagedUser>,
    currentAdminUid: String,
    themeMode: AppThemeMode,
    isLoading: Boolean,
    isBusy: Boolean,
    onRefresh: () -> Unit,
    onSetUserLock: (targetUid: String, existingSub: SubscriptionInfo?, isLocked: Boolean, reason: String?) -> Unit,
    onGrantVip: (targetUid: String, existingSub: SubscriptionInfo?, durationDays: Int) -> Unit,
    onGrantLifetime: (targetUid: String, existingSub: SubscriptionInfo?) -> Unit,
    onRevokeVip: (targetUid: String, existingSub: SubscriptionInfo?) -> Unit
) {
    val palette = currentMoniiPalette(themeMode)
    val lang = LocalAppLanguage.current
    var search by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf(UserFilter.ALL) }
    var lockDialogTarget by remember { mutableStateOf<AdminManagedUser?>(null) }
    var lockReasonInput by remember { mutableStateOf("") }

    val stats = remember(users, currentAdminUid) {
        var vip = 0
        var trial = 0
        var locked = 0
        users.forEach { u ->
            val sub = u.subscription
            if (u.uid == currentAdminUid) {
                vip++
            } else if (VipConstants.isCurrentlyLocked(sub)) {
                locked++
            } else if (sub != null) {
                val ent = VipConstants.evaluateEntitlement(sub)
                when (ent.status) {
                    EntitlementStatus.VIP -> vip++
                    EntitlementStatus.TRIAL -> trial++
                    EntitlementStatus.EXPIRED -> Unit
                }
            }
        }
        Triple(vip, trial, locked)
    }

    val filtered = remember(users, search, activeFilter, currentAdminUid) {
        val q = search.trim().lowercase()
        users.filter { u ->
            val sub = u.subscription
            val isSelf = u.uid == currentAdminUid
            val isLocked = !isSelf && VipConstants.isCurrentlyLocked(sub)
            val ent = sub?.let { VipConstants.evaluateEntitlement(it) }
            val matchesFilter = when (activeFilter) {
                UserFilter.ALL -> true
                UserFilter.LOCKED -> isLocked
                UserFilter.VIP -> isSelf || (!isLocked && ent?.status == EntitlementStatus.VIP)
                UserFilter.TRIAL -> !isSelf && !isLocked && ent?.status == EntitlementStatus.TRIAL
                UserFilter.EXPIRED -> !isSelf && !isLocked && (ent == null || ent.status == EntitlementStatus.EXPIRED)
            }
            val matchesQuery = q.isEmpty() ||
                u.userName.lowercase().contains(q) ||
                u.email.lowercase().contains(q) ||
                u.uid.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    lockDialogTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { lockDialogTarget = null },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = Color(0xFFB91C1C)
                )
            },
            title = {
                Text(
                    text = "Khóa tài khoản ${target.userName}?",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Người dùng sẽ bị chặn ghi dữ liệu và hiển thị màn hình thông báo tạm khóa trên cả Web và Android.",
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                    OutlinedTextField(
                        value = lockReasonInput,
                        onValueChange = { lockReasonInput = it.take(160) },
                        label = { Text("Lý do khóa (tùy chọn)") },
                        placeholder = { Text("VD: Vi phạm quy định / Nợ thanh toán") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetUserLock(
                            target.uid,
                            target.subscription,
                            true,
                            lockReasonInput.trim().takeIf { it.isNotBlank() }
                        )
                        lockDialogTarget = null
                        lockReasonInput = ""
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFB91C1C),
                        contentColor = Color.White
                    )
                ) {
                    Text("Khóa tài khoản", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { lockDialogTarget = null }) {
                    Text("Hủy")
                }
            }
        )
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.headerBorder, RoundedCornerShape(24.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ManageAccounts,
                        contentDescription = null,
                        tint = palette.primarySoftText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = tr("Quản lý người dùng", "User management"),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !isLoading && !isBusy,
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = tr("Tải lại danh sách", "Reload list"),
                        tint = palette.primarySoftText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Stats summary row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AdminStatTile(tr("Tổng", "Total"), users.size.toString(), palette.subtleBg, MaterialTheme.colorScheme.onSurface, Modifier.weight(1f))
                AdminStatTile(
                    "VIP",
                    stats.first.toString(),
                    if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFBF2DA),
                    if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFF8E6212),
                    Modifier.weight(1f)
                )
                AdminStatTile(
                    tr("Dùng thử", "Trial"),
                    stats.second.toString(),
                    palette.primarySoftBg,
                    palette.primarySoftText,
                    Modifier.weight(1f)
                )
                AdminStatTile(
                    tr("Đã khóa", "Locked"),
                    stats.third.toString(),
                    if (themeMode.isDark) Color(0xFF3B1D20) else Color(0xFFFEE2E2),
                    if (themeMode.isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                    Modifier.weight(1f)
                )
            }

            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(tr("Tìm tên, email hoặc UID...", "Search name, email or UID..."), fontSize = 12.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UserFilter.entries.forEach { f ->
                    val selected = activeFilter == f
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) palette.primary else palette.primarySoftBg)
                            .clickable { activeFilter = f }
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = f.label(lang),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else palette.primarySoftText
                        )
                    }
                }
            }

            when {
                isLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 18.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp, color = palette.primary)
                    }
                }
                filtered.isEmpty() -> {
                    Text(
                        text = if (users.isEmpty()) "Chưa có người dùng nào." else "Không tìm thấy người dùng khớp bộ lọc.",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filtered.forEach { user ->
                            val sub = user.subscription
                            val isLocked = VipConstants.isCurrentlyLocked(sub)
                            val isSelf = user.uid == currentAdminUid
                            val ent = sub?.let { VipConstants.evaluateEntitlement(it) }

                            val lockBadgeText = when {
                                sub?.isPermanentLock == true -> tr("Khóa vĩnh viễn", "Perm locked")
                                sub != null && sub.lockedUntilMs > System.currentTimeMillis() -> tr("Khóa 3 ngày", "3-day lock")
                                else -> tr("Đã khóa", "Locked")
                            }

                            val (planBg, planFg, planLabel) = when {
                                isSelf -> Triple(
                                    if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFBF2DA),
                                    if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFF8E6212),
                                    tr("Quản lý", "Admin")
                                )
                                isLocked -> Triple(
                                    if (themeMode.isDark) Color(0xFF3B1D20) else Color(0xFFFEE2E2),
                                    if (themeMode.isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                                    lockBadgeText
                                )
                                ent?.isLifetime == true -> Triple(
                                    if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFBF2DA),
                                    if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFF8E6212),
                                    tr("Vĩnh viễn", "Lifetime")
                                )
                                ent?.status == EntitlementStatus.VIP -> Triple(
                                    if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFBF2DA),
                                    if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFF8E6212),
                                    "VIP · ${ent.daysLeft}d"
                                )
                                ent?.status == EntitlementStatus.TRIAL -> Triple(
                                    palette.primarySoftBg,
                                    palette.primarySoftText,
                                    "${tr("Thử", "Trial")} · ${ent.daysLeft}d"
                                )
                                else -> Triple(
                                    palette.emptyCellBg,
                                    palette.emptyCellText,
                                    tr("Hết hạn", "Expired")
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(palette.subtleBg)
                                    .border(
                                        1.dp,
                                        if (isLocked) Color(0xFFDC2626).copy(alpha = 0.4f) else palette.cardBorder,
                                        RoundedCornerShape(16.dp)
                                    )
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(
                                            text = if (isSelf) "${user.userName} (${tr("Bạn", "You")})" else user.userName,
                                            fontSize = 12.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (user.email.isNotBlank()) {
                                            Text(
                                                text = user.email,
                                                fontSize = 10.5.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = "UID: ${user.uid.take(10)}...",
                                            fontSize = 9.5.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(planBg)
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = planLabel,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = planFg,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }

                                val metaParts = buildList {
                                    if (isSelf) {
                                        add(tr("Toàn quyền quản trị · Miễn phí trọn đời", "Full admin · Free forever"))
                                    } else if (sub != null) {
                                        add("${tr("Nguồn", "Source")}: ${sourceLabel(sub.source, lang)}")
                                        if (ent?.isLifetime == true) {
                                            add(tr("Hạn: Trọn đời", "Expires: Never"))
                                        } else if (ent != null && ent.expiresAtMs > 0L) {
                                            add("${tr("Hạn", "Exp")}: ${formatAdminDateVi(ent.expiresAtMs)}")
                                        }
                                        if (!sub.lastPromoCode.isNullOrBlank()) {
                                            add("${tr("Mã", "Code")}: ${sub.lastPromoCode}")
                                        }
                                        if (!sub.trialEligible) {
                                            add(tr("Không ưu đãi mới", "No trial"))
                                        }
                                    } else {
                                        add(tr("Chưa khởi tạo gói", "No plan yet"))
                                    }
                                }
                                Text(
                                    text = metaParts.joinToString(" · "),
                                    fontSize = 10.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (isLocked && sub != null) {
                                    val unlockHint = if (!sub.isPermanentLock && sub.lockedUntilMs > System.currentTimeMillis()) {
                                        " (${tr("Mở lúc", "Until")} ${formatAdminDateVi(sub.lockedUntilMs)})"
                                    } else ""
                                    val lockLine = if (!sub.lockReason.isNullOrBlank()) {
                                        "${tr("Lý do khóa", "Lock reason")}: ${sub.lockReason}$unlockHint"
                                    } else {
                                        "$lockBadgeText$unlockHint"
                                    }
                                    Text(
                                        text = lockLine,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (themeMode.isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                                    )
                                }

                                // Quick admin action pills
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MiniActionChip("+30d", palette.primarySoftBg, palette.primarySoftText, !isBusy) {
                                        onGrantVip(user.uid, sub, 30)
                                    }
                                    MiniActionChip("+90d", palette.primarySoftBg, palette.primarySoftText, !isBusy) {
                                        onGrantVip(user.uid, sub, 90)
                                    }
                                    MiniActionChip(
                                        tr("Vĩnh viễn", "Lifetime"),
                                        if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFBF2DA),
                                        if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFF8E6212),
                                        !isBusy
                                    ) {
                                        onGrantLifetime(user.uid, sub)
                                    }
                                    if (!isSelf) {
                                        MiniActionChip(
                                            tr("Hạ Free", "Set Free"),
                                            palette.emptyCellBg,
                                            palette.emptyCellText,
                                            !isBusy
                                        ) {
                                            onRevokeVip(user.uid, sub)
                                        }
                                        if (isLocked) {
                                            MiniActionChip(
                                                tr("Mở khóa", "Unlock"),
                                                if (themeMode.isDark) Color(0xFF143524) else Color(0xFFDCFCE7),
                                                if (themeMode.isDark) Color(0xFF86EFAC) else Color(0xFF166534),
                                                !isBusy
                                            ) {
                                                onSetUserLock(user.uid, sub, false, null)
                                            }
                                        } else {
                                            MiniActionChip(
                                                tr("Khóa", "Lock"),
                                                if (themeMode.isDark) Color(0xFF3B1D20) else Color(0xFFFEE2E2),
                                                if (themeMode.isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                                                !isBusy
                                            ) {
                                                lockReasonInput = ""
                                                lockDialogTarget = user
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStatTile(
    label: String,
    value: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(vertical = 8.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = fg)
        Text(label, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = fg.copy(alpha = 0.85f), maxLines = 1)
    }
}

@Composable
private fun MiniActionChip(
    label: String,
    bg: Color,
    fg: Color,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (enabled) bg else bg.copy(alpha = 0.45f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp)
    ) {
        Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = fg, maxLines = 1)
    }
}

@Composable
fun AdminBillingManagerCard(
    billingConfig: BillingConfig?,
    orders: List<PaymentOrderInfo>,
    themeMode: AppThemeMode,
    isOrdersLoading: Boolean,
    isBusy: Boolean,
    onSaveBankConfig: (BillingConfig) -> Unit,
    onRefreshOrders: () -> Unit,
    onApproveOrder: (PaymentOrderInfo) -> Unit,
    onRejectOrder: (orderId: String, reason: String?) -> Unit
) {
    val palette = currentMoniiPalette(themeMode)
    var bankCode by remember(billingConfig) { mutableStateOf(billingConfig?.bankCode?.ifBlank { "MB" } ?: "MB") }
    var accountNumber by remember(billingConfig) { mutableStateOf(billingConfig?.accountNumber.orEmpty()) }
    var accountName by remember(billingConfig) { mutableStateOf(billingConfig?.accountName.orEmpty()) }
    var transferPrefix by remember(billingConfig) { mutableStateOf(billingConfig?.transferPrefix?.ifBlank { "TALLY" } ?: "TALLY") }
    var autoApprove by remember(billingConfig) { mutableStateOf(billingConfig?.autoApproveEnabled ?: true) }
    var bankMenuExpanded by remember { mutableStateOf(false) }

    val selectedBankName = remember(bankCode) {
        VipConstants.VIETQR_BANKS.firstOrNull { it.first == bankCode }?.second ?: bankCode
    }
    val pendingCount = remember(orders) { orders.count { it.status == "PENDING" } }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.headerBorder, RoundedCornerShape(24.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalance,
                    contentDescription = null,
                    tint = palette.primarySoftText,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Ngân hàng nhận & Duyệt đơn CK",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Bank selector dropdown
            Box(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = "$selectedBankName ($bankCode)",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Ngân hàng nhận VietQR") },
                    trailingIcon = {
                        Icon(
                            imageVector = if (bankMenuExpanded) Icons.Rounded.ArrowDropUp else Icons.Rounded.ArrowDropDown,
                            contentDescription = null
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { bankMenuExpanded = true }
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .clickable { bankMenuExpanded = true }
                )
                DropdownMenu(
                    expanded = bankMenuExpanded,
                    onDismissRequest = { bankMenuExpanded = false }
                ) {
                    VipConstants.VIETQR_BANKS.forEach { (code, name) ->
                        DropdownMenuItem(
                            text = { Text("$name ($code)", fontSize = 13.sp) },
                            onClick = {
                                bankCode = code
                                bankMenuExpanded = false
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = accountNumber,
                onValueChange = { accountNumber = it.filter { c -> c.isLetterOrDigit() }.take(32) },
                label = { Text("Số tài khoản") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = accountName,
                onValueChange = { accountName = it.uppercase().take(80) },
                label = { Text("Tên chủ tài khoản (IN HOA, không dấu)") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = transferPrefix,
                onValueChange = { transferPrefix = it.uppercase().filter { c -> c.isLetterOrDigit() }.take(12) },
                label = { Text("Tiền tố nội dung chuyển khoản") },
                placeholder = { Text("TALLY") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.subtleBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text("Tự động duyệt khi nhận tiền", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Bật quyền đọc thông báo trên máy quản lý này để tự khớp mã CK và kích hoạt VIP.",
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(checked = autoApprove, onCheckedChange = { autoApprove = it })
            }

            Button(
                onClick = {
                    onSaveBankConfig(
                        BillingConfig(
                            bankCode = bankCode,
                            bankName = selectedBankName,
                            accountNumber = accountNumber.trim(),
                            accountName = accountName.trim().uppercase(),
                            transferPrefix = transferPrefix.trim().uppercase().ifBlank { "TALLY" },
                            autoApproveEnabled = autoApprove
                        )
                    )
                },
                enabled = !isBusy && accountNumber.trim().length >= 6 && accountName.trim().length >= 2,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isBusy) "Đang lưu..." else "Lưu tài khoản nhận tiền", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }

            HorizontalDivider(color = palette.cardBorder)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Đơn chuyển khoản (${orders.size}${if (pendingCount > 0) " · $pendingCount chờ" else ""})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                IconButton(
                    onClick = onRefreshOrders,
                    enabled = !isOrdersLoading && !isBusy,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Làm mới đơn",
                        tint = palette.primarySoftText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            when {
                isOrdersLoading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp, color = palette.primary)
                    }
                }
                orders.isEmpty() -> {
                    Text(
                        text = "Chưa có đơn chuyển khoản nào.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        orders.forEach { order ->
                            val isPending = order.status == "PENDING"
                            val isPaid = order.status == "PAID"
                            val isAuto = order.approvedBy == "AUTO_BANK_NOTIF"
                            val (statusBg, statusFg, statusText) = when {
                                isPaid && isAuto -> Triple(
                                    if (themeMode.isDark) Color(0xFF143524) else Color(0xFFDCFCE7),
                                    if (themeMode.isDark) Color(0xFF86EFAC) else Color(0xFF166534),
                                    "Tự duyệt"
                                )
                                isPaid -> Triple(
                                    if (themeMode.isDark) Color(0xFF143524) else Color(0xFFDCFCE7),
                                    if (themeMode.isDark) Color(0xFF86EFAC) else Color(0xFF166534),
                                    "Đã duyệt"
                                )
                                isPending -> Triple(
                                    if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFEF3C7),
                                    if (themeMode.isDark) Color(0xFFFCD34D) else Color(0xFF92400E),
                                    "Chờ CK"
                                )
                                else -> Triple(
                                    if (themeMode.isDark) Color(0xFF3B1D20) else Color(0xFFFEE2E2),
                                    if (themeMode.isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B),
                                    "Từ chối"
                                )
                            }
                            val planName = if (order.planTier == SubscriptionTier.VIP_LIFETIME) "Vĩnh viễn" else "1 tháng"

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.subtleBg)
                                    .border(1.dp, palette.cardBorder, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${order.transferCode} · $planName",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(statusBg)
                                            .padding(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Text(statusText, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = statusFg)
                                    }
                                }
                                Text(
                                    text = "${order.userName} (${order.userEmail.ifBlank { order.uid.take(8) }})",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${formatVnd(order.amountVnd)} · ${formatAdminDateVi(order.createdAtMs)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.primarySoftText
                                )
                                if (!order.bankRefNote.isNullOrBlank()) {
                                    Text(
                                        text = order.bankRefNote,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isPending) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onApproveOrder(order) },
                                            enabled = !isBusy,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = palette.primary,
                                                contentColor = Color.White
                                            ),
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(34.dp)
                                        ) {
                                            Text("Duyệt & Kích hoạt VIP", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                        OutlinedButton(
                                            onClick = { onRejectOrder(order.orderId, "Không thấy giao dịch tương ứng") },
                                            enabled = !isBusy,
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier.height(34.dp)
                                        ) {
                                            Text("Từ chối", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB91C1C))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
