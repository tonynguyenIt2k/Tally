package com.monii.moneycalendar.presentation.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monii.moneycalendar.presentation.theme.ForestPrimary
import kotlinx.coroutines.launch

data class OnboardingSlide(val eyebrow: String, val title: String, val body: String)

private val SLIDES = listOf(
    OnboardingSlide("01 · Money Calendar", "Nhìn rõ dòng tiền mỗi ngày", "Tô màu nhiệt theo hạn mức chi tiêu ngay trên lịch tháng."),
    OnboardingSlide("02 · Quick Capture", "Chụp ảnh hoặc nói tiếng Việt", "Tự tách số tiền và phân loại khi ghi nhanh bằng giọng nói."),
    OnboardingSlide("03 · Offline-First", "Kiểm soát hóa đơn nhẹ nhàng", "Nhắc lịch định kỳ và lưu trữ Room an toàn khi ngoại tuyến.")
)

@Composable
fun OnboardingScreen(onFinish: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { SLIDES.size })
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Tally", fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = ForestPrimary)
            TextButton(onClick = onFinish) { Text("Bỏ qua") }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            val slide = SLIDES[page]
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 24.dp)) {
                Text(slide.eyebrow, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ForestPrimary)
                Text(slide.title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                Text(slide.body, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(SLIDES.size) { idx ->
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (pagerState.currentPage == idx) 24.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (pagerState.currentPage == idx) ForestPrimary else Color.LightGray)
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
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Text(if (pagerState.currentPage == SLIDES.lastIndex) "Bắt đầu ngay" else "Tiếp tục", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun LoginScreen(onAuthenticated: (name: String, email: String) -> Unit, onGuestMode: () -> Unit) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically)
    ) {
        Text("Chào mừng đến Tally", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        Text("Đăng nhập hoặc tiếp tục với dữ liệu mẫu offline.", fontSize = 13.sp)

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Mật khẩu") },
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = { onAuthenticated(email.substringBefore("@").ifBlank { "Minh Anh" }, email) },
            enabled = email.contains("@") && password.length >= 6,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Đăng nhập vào Tally", fontWeight = FontWeight.Bold)
        }
        OutlinedButton(
            onClick = onGuestMode,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Khám phá ngay với dữ liệu mẫu", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun GuidedTourDialog(step: Int, totalSteps: Int, title: String, description: String, onNext: () -> Unit, onSkip: () -> Unit) {
    AlertDialog(
        onDismissRequest = onSkip,
        title = { Text("Hướng dẫn ($step/$totalSteps) · $title", fontWeight = FontWeight.ExtraBold) },
        text = { Text(description) },
        dismissButton = { TextButton(onClick = onSkip) { Text("Bỏ qua") } },
        confirmButton = {
            Button(onClick = onNext) {
                Text(if (step == totalSteps) "Hoàn tất" else "Tiếp theo")
            }
        }
    )
}
