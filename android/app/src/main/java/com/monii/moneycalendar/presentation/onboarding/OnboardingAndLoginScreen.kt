package com.monii.moneycalendar.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monii.moneycalendar.presentation.theme.ForestHeroDark
import com.monii.moneycalendar.presentation.theme.ForestPrimary
import kotlinx.coroutines.launch

data class OnboardingSlide(
    val eyebrow: String,
    val title: String,
    val body: String,
    val icon: ImageVector,
    val highlights: List<String>
)

private val SLIDES = listOf(
    OnboardingSlide(
        eyebrow = "01 · LỊCH DÒNG TIỀN",
        title = "Nhìn rõ chi tiêu mỗi ngày trên lịch tháng",
        body = "Mỗi ngày tự động đổi màu theo mức chi tiêu để bạn biết ngay khi nào cần tiết kiệm.",
        icon = Icons.Rounded.CalendarMonth,
        highlights = listOf("Xanh dịu: chi nhẹ", "Cam đào: mức vừa", "Hồng nhạt: vượt ngưỡng")
    ),
    OnboardingSlide(
        eyebrow = "02 · GHI NHANH",
        title = "Chụp hóa đơn hoặc nói tiếng Việt",
        body = "Nói \"Cà phê 35k\" hoặc chụp hóa đơn, Tally sẽ tự điền số tiền và phân loại danh mục.",
        icon = Icons.Rounded.Mic,
        highlights = listOf("Nhận diện giọng nói tiếng Việt", "Đính kèm ảnh hóa đơn", "Phím tắt số tiền nhanh")
    ),
    OnboardingSlide(
        eyebrow = "03 · KIỂM SOÁT HÓA ĐƠN",
        title = "Nhắc lịch định kỳ & lưu trữ an toàn",
        body = "Theo dõi tiền nhà, điện, nước, Internet và xem thống kê ngay cả khi không có mạng.",
        icon = Icons.Rounded.PieChart,
        highlights = listOf("Hoạt động offline 100%", "Biểu đồ tròn & cột", "Tự ghi chi khi đánh dấu trả")
    )
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { SLIDES.size })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(ForestPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                }
                Text("Tally", fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.primary)
            }
            TextButton(onClick = onFinish) {
                Text("Bỏ qua", fontWeight = FontWeight.Bold)
            }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            val slide = SLIDES[page]
            Column(
                modifier = Modifier.fillMaxSize().padding(vertical = 24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.Start
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .clip(RoundedCornerShape(28.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF355946), ForestHeroDark)))
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(slide.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                        }
                        Text(
                            text = slide.eyebrow,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            color = Color(0xFFA7F3D0)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(28.dp))
                Text(slide.title, fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
                Spacer(modifier = Modifier.height(12.dp))
                Text(slide.body, fontSize = 14.sp, lineHeight = 21.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(20.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    slide.highlights.forEach { item ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Text(item, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(SLIDES.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .height(7.dp)
                            .width(if (active) 28.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
                    )
                }
            }
            Button(
                onClick = {
                    if (pagerState.currentPage < SLIDES.lastIndex) {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    } else onFinish()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) {
                Text(
                    text = if (pagerState.currentPage == SLIDES.lastIndex) "Bắt đầu ngay" else "Tiếp tục",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun LoginScreen(
    onAuthenticated: (name: String, email: String) -> Unit,
    onGuestMode: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(ForestPrimary),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
        Spacer(modifier = Modifier.height(18.dp))
        Text("Chào mừng đến Tally", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Tạo hồ sơ cục bộ để lưu trữ offline an toàn trên điện thoại, hoặc khám phá ngay với dữ liệu mẫu.",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(22.dp))

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
        ) {
            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên hiển thị") },
                    placeholder = { Text("VD: Minh Anh") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Mật khẩu (≥ 6 ký tự)") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Ẩn/hiện mật khẩu"
                            )
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        val displayName = name.trim().ifBlank { email.substringBefore("@").ifBlank { "Minh Anh" } }
                        onAuthenticated(displayName, email.trim())
                    },
                    enabled = email.contains("@") && password.length >= 6,
                    shape = RoundedCornerShape(15.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text("Vào ứng dụng Tally", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        OutlinedButton(
            onClick = onGuestMode,
            shape = RoundedCornerShape(15.dp),
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) {
            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text("Khám phá ngay với dữ liệu mẫu", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun GuidedTourDialog(
    step: Int,
    totalSteps: Int,
    onNext: () -> Unit,
    onSkip: () -> Unit
) {
    val (title, description, icon) = when (step) {
        1 -> Triple("Lịch màu nhiệt", "Mỗi ô ngày đổi màu theo số tiền bạn chi. Chạm vào bất kỳ ngày nào để xem chi tiết giao dịch.", Icons.Rounded.CalendarMonth)
        2 -> Triple("Ghi nhanh 1 chạm", "Dùng hàng nút ngay dưới lịch: Ghi mới, Chụp hóa đơn hoặc Giọng nói tiếng Việt (VD: \"Cà phê 35k\").", Icons.Rounded.Mic)
        3 -> Triple("Hóa đơn & Thống kê", "Quản lý hóa đơn định kỳ ở tab Hóa đơn và xem biểu đồ tròn chi tiêu ở tab Thống kê.", Icons.Rounded.PieChart)
        else -> Triple("Cài đặt cá nhân", "Chỉnh hạn mức tháng, ngưỡng đổi màu, chế độ tối hoặc nạp/xóa dữ liệu tại tab Cá nhân.", Icons.Rounded.Person)
    }

    AlertDialog(
        onDismissRequest = onSkip,
        icon = {
            Box(
                modifier = Modifier.size(44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        },
        title = { Text("Hướng dẫn ($step/$totalSteps) · $title", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp) },
        text = { Text(description, style = MaterialTheme.typography.bodyLarge) },
        dismissButton = { TextButton(onClick = onSkip) { Text("Bỏ qua") } },
        confirmButton = {
            Button(onClick = onNext, shape = RoundedCornerShape(12.dp)) {
                Text(if (step == totalSteps) "Hoàn tất" else "Tiếp theo", fontWeight = FontWeight.Bold)
            }
        }
    )
}
