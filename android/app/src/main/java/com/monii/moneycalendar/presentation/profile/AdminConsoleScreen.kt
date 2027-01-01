package com.monii.moneycalendar.presentation.profile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.presentation.theme.AppThemeMode
import com.monii.moneycalendar.presentation.theme.currentMoniiPalette
import com.monii.moneycalendar.util.tr

@Composable
fun AdminConsoleScreen(
    themeMode: AppThemeMode,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = currentMoniiPalette(themeMode)
    val cardBorder = palette.cardBorder

    var adminTab by remember { mutableIntStateOf(0) } // 0=User, 1=Đơn CK, 2=Mã
    val pendingOrdersCount = remember(state.adminOrders) {
        state.adminOrders.count { it.status == "PENDING" }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshVipState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Admin Header Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.AdminPanelSettings,
                contentDescription = null,
                tint = palette.primarySoftText,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = tr("Trang quản lý", "Admin Console"),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Segmented Admin Tabs (User / Đơn CK / Mã)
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
                Triple(0, tr("User (${state.adminUsers.size})", "Users (${state.adminUsers.size})"), Icons.Rounded.ManageAccounts),
                Triple(
                    1,
                    if (pendingOrdersCount > 0) tr("Đơn CK ($pendingOrdersCount)", "Orders ($pendingOrdersCount)")
                    else tr("Đơn CK", "Orders"),
                    Icons.Rounded.AccountBalance
                ),
                Triple(2, tr("Mã (${state.adminPromoCodes.size})", "Codes (${state.adminPromoCodes.size})"), Icons.Rounded.ConfirmationNumber)
            ).forEach { (idx, label, icon) ->
                val active = adminTab == idx
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) palette.primary else Color.Transparent)
                        .clickable { adminTab = idx }
                        .padding(vertical = 9.dp, horizontal = 4.dp),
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

        // Transient feedback banners only when an admin action succeeds/fails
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
}
