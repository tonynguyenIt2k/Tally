package com.monii.moneycalendar.presentation.profile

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.formatVnd

@Composable
fun ProfileScreen(
    isDarkTheme: Boolean,
    hideAmounts: Boolean,
    onToggleTheme: () -> Unit,
    onToggleHideAmounts: () -> Unit,
    onReplayTour: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val cardBorder = if (isDarkTheme) DarkCardBorder else LightCardBorder
    val expenseAccent = if (isDarkTheme) ExpenseRedDark else ExpenseRed

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Cá nhân & Cài đặt", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)

        // User card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(
                    Brush.linearGradient(
                        if (isDarkTheme) listOf(Color(0xFF284838), Color(0xFF1A2F24))
                        else listOf(Color(0xFF355946), ForestHeroDark)
                    )
                )
                .padding(18.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.userName.take(1).uppercase(),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(state.userName, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    Text(
                        text = if (state.userEmail.isNotBlank()) state.userEmail else "Chế độ dùng thử offline",
                        fontSize = 12.sp,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                    Text(
                        text = if (state.isGuestMode) "Khách · Lưu trên thiết bị" else "Hồ sơ cục bộ · Room DB",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFA7F3D0),
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }

        if (!state.statusMessage.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(state.statusMessage ?: "", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    IconButton(onClick = { viewModel.clearMessage() }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Budget Summary
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Ngân sách & Ngưỡng màu", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = { showBudgetDialog = true }) {
                        Text("Chỉnh sửa", fontWeight = FontWeight.Bold)
                    }
                }
                InfoRow("Hạn mức tháng", formatVnd(state.settings.monthlyLimitVnd, hideAmounts))
                InfoRow("Ngưỡng chi thấp (xanh)", formatVnd(state.settings.lowThresholdVnd, hideAmounts))
                InfoRow("Ngưỡng chi cao (hồng)", formatVnd(state.settings.highThresholdVnd, hideAmounts))
            }
        }

        // Preferences
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                ToggleSettingRow(
                    icon = if (isDarkTheme) Icons.Rounded.DarkMode else Icons.Rounded.LightMode,
                    title = "Giao diện tối",
                    subtitle = if (isDarkTheme) "Đang bật chế độ tối dịu mắt" else "Đang dùng giao diện sáng Sage",
                    checked = isDarkTheme,
                    onCheckedChange = { onToggleTheme() }
                )
                HorizontalDivider(color = cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                ToggleSettingRow(
                    icon = if (hideAmounts) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    title = "Ẩn số tiền",
                    subtitle = "Che số dư khi dùng nơi công cộng",
                    checked = hideAmounts,
                    onCheckedChange = { onToggleHideAmounts() }
                )
            }
        }

        // Actions
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                ActionSettingRow(
                    icon = Icons.Rounded.AutoAwesome,
                    title = "Nạp dữ liệu mẫu tháng 12/2026",
                    subtitle = "Thêm 14 giao dịch và 4 hóa đơn minh họa",
                    onClick = { viewModel.loadSampleData() }
                )
                HorizontalDivider(color = cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                ActionSettingRow(
                    icon = Icons.Rounded.HelpOutline,
                    title = "Xem lại hướng dẫn sử dụng",
                    subtitle = "Mở tour 4 bước giới thiệu các tính năng",
                    onClick = onReplayTour
                )
                HorizontalDivider(color = cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                ActionSettingRow(
                    icon = Icons.Rounded.DeleteSweep,
                    title = "Xóa toàn bộ dữ liệu",
                    subtitle = "Xóa sạch giao dịch và hóa đơn trên máy",
                    tint = expenseAccent,
                    onClick = { showClearConfirm = true }
                )
                HorizontalDivider(color = cardBorder, modifier = Modifier.padding(horizontal = 16.dp))
                ActionSettingRow(
                    icon = Icons.Rounded.Logout,
                    title = "Đăng xuất",
                    subtitle = "Quay lại màn hình đăng nhập",
                    tint = expenseAccent,
                    onClick = onSignOut
                )
            }
        }

        Text(
            text = "Tally Money Calendar · Offline-First Room DB",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp)
        )
    }

    if (showBudgetDialog) {
        BudgetEditDialog(
            initialName = state.userName,
            initialLimit = state.settings.monthlyLimitVnd,
            initialLow = state.settings.lowThresholdVnd,
            initialHigh = state.settings.highThresholdVnd,
            onDismiss = { showBudgetDialog = false },
            onSave = { name, limit, low, high ->
                viewModel.saveSettings(name, limit, low, high)
                showBudgetDialog = false
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Xóa toàn bộ dữ liệu?", fontWeight = FontWeight.Bold) },
            text = { Text("Thao tác này sẽ xóa tất cả giao dịch và hóa đơn đang lưu trên thiết bị.") },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text("Hủy") } },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.clearAllData()
                        showClearConfirm = false
                    }
                ) {
                    Text("Xóa sạch", color = expenseAccent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun ToggleSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ActionSettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (tint == MaterialTheme.colorScheme.primary) MaterialTheme.colorScheme.onSurface else tint)
            Text(subtitle, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun BudgetEditDialog(
    initialName: String,
    initialLimit: Long,
    initialLow: Long,
    initialHigh: Long,
    onDismiss: () -> Unit,
    onSave: (String, Long, Long, Long) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var limit by remember { mutableStateOf(initialLimit.toString()) }
    var low by remember { mutableStateOf(initialLow.toString()) }
    var high by remember { mutableStateOf(initialHigh.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cấu hình ngân sách", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Tên hiển thị") }, singleLine = true)
                OutlinedTextField(
                    value = limit,
                    onValueChange = { limit = it.filter { c -> c.isDigit() } },
                    label = { Text("Hạn mức tháng (₫)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = low,
                    onValueChange = { low = it.filter { c -> c.isDigit() } },
                    label = { Text("Ngưỡng thấp (₫)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(
                    value = high,
                    onValueChange = { high = it.filter { c -> c.isDigit() } },
                    label = { Text("Ngưỡng cao (₫)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Hủy") } },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        limit.toLongOrNull() ?: initialLimit,
                        low.toLongOrNull() ?: initialLow,
                        high.toLongOrNull() ?: initialHigh
                    )
                }
            ) {
                Text("Lưu")
            }
        }
    )
}
