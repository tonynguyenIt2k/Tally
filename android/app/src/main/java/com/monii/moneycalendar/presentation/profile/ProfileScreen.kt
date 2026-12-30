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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.formatVnd
import kotlinx.coroutines.delay

@Composable
fun ProfileScreen(
    isDarkTheme: Boolean,
    onToggleTheme: () -> Unit,
    onReplayTour: () -> Unit,
    onResetSeeded: () -> Unit,
    onSignOut: () -> Unit,
    viewModel: ProfileViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var name by remember(state.settings.userName) { mutableStateOf(state.settings.userName) }
    var limit by remember(state.settings.monthlyLimitVnd) { mutableStateOf(state.settings.monthlyLimitVnd.toString()) }
    var low by remember(state.settings.lowThresholdVnd) { mutableStateOf(state.settings.lowThresholdVnd.toString()) }
    var high by remember(state.settings.highThresholdVnd) { mutableStateOf(state.settings.highThresholdVnd.toString()) }
    var savedFlash by remember { mutableStateOf(false) }

    LaunchedEffect(savedFlash) {
        if (savedFlash) {
            delay(1_800L)
            savedFlash = false
        }
    }

    val cardBorder = if (isDarkTheme) CardBorderDark else CardBorderLight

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
                .background(Brush.linearGradient(listOf(ForestHeroStart, ForestDeep)))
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
                        .background(Color(0xFFE9F3E9)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.userName.take(2).uppercase(),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ForestDeep
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(state.userName, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = if (state.userEmail.isNotBlank()) state.userEmail else "Chế độ Offline (Dữ liệu mẫu)",
                        fontSize = 10.5.sp,
                        color = Color(0xFFB8D2C0),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Hạn mức: ${formatVnd(state.settings.monthlyLimitVnd)} / tháng",
                        fontSize = 10.5.sp,
                        color = Color(0xFFCDE0D2)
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
                        imageVector = if (isDarkTheme) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                        contentDescription = "Đổi giao diện",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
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
                Text("Cài đặt hạn mức & màu lịch", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên hiển thị") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = limit,
                    onValueChange = { limit = it.filter { c -> c.isDigit() } },
                    label = { Text("Hạn mức chi tiêu tháng (VND)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = low,
                        onValueChange = { low = it.filter { c -> c.isDigit() } },
                        label = { Text("Ngưỡng thấp (<)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = high,
                        onValueChange = { high = it.filter { c -> c.isDigit() } },
                        label = { Text("Ngưỡng cao (>)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        viewModel.saveSettings(
                            name = name,
                            limitVnd = limit.toLongOrNull() ?: state.settings.monthlyLimitVnd,
                            lowVnd = low.toLongOrNull() ?: state.settings.lowThresholdVnd,
                            highVnd = high.toLongOrNull() ?: state.settings.highThresholdVnd
                        )
                        savedFlash = true
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ForestPrimary, contentColor = Color.White),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(if (savedFlash) Icons.Rounded.CheckCircle else Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (savedFlash) "Đã lưu cài đặt" else "Lưu thay đổi", fontSize = 13.sp, fontWeight = FontWeight.Bold)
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
                    label = "Xem lại hướng dẫn sử dụng",
                    icon = Icons.Rounded.HelpOutline,
                    bg = if (isDarkTheme) Color(0xFF222D28) else Color(0xFFF6F8F7),
                    fg = if (isDarkTheme) Color(0xFFD5E4DB) else Color(0xFF31443A),
                    onClick = onReplayTour
                )

                ProfileActionPill(
                    label = "Khôi phục dữ liệu mẫu tháng 12/2026",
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
                        .border(1.dp, if (isDarkTheme) Color(0xFF2E3F36) else Color(0xFFDCE5DC), RoundedCornerShape(14.dp))
                        .clickable(onClick = onSignOut)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Đăng xuất & quay lại giới thiệu",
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
