package com.monii.moneycalendar.presentation.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monii.moneycalendar.presentation.components.TallyIcon
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.AppUpdateChecker
import kotlinx.coroutines.launch

private data class OnboardingSlide(
    val key: String,
    val eyebrow: String,
    val title: String,
    val description: String
)

private val SLIDES = listOf(
    OnboardingSlide(
        key = "calendar",
        eyebrow = "01 · LỊCH TÀI CHÍNH TRỰC QUAN",
        title = "Nhìn rõ dòng tiền mỗi ngày",
        description = "Mọi khoản thu chi được tô màu nhiệt theo hạn mức trên lịch tháng, giúp bạn nhận ra ngay ngày chi nhiều mà không cần đọc bảng số phức tạp."
    ),
    OnboardingSlide(
        key = "capture",
        eyebrow = "02 · GHI CHÉP SIÊU TỐC",
        title = "Chụp ảnh hoặc nói tiếng Việt",
        description = "Lưu ảnh bữa ăn, hóa đơn trực tiếp lên từng ô ngày hoặc đọc câu tự nhiên như “Cơm trưa 45k” để tự tách số tiền và phân loại."
    ),
    OnboardingSlide(
        key = "control",
        eyebrow = "03 · BẢO MẬT VỚI FIREBASE",
        title = "Đồng bộ đám mây riêng tư",
        description = "Đăng nhập bằng Google hoặc Email/Mật khẩu. Dữ liệu được tách riêng theo tài khoản với Cloud Firestore và vẫn dùng mượt khi ngoại tuyến."
    )
)

@Composable
private fun SlideIllustration(key: String) {
    when (key) {
        "calendar" -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF2B4938), Color(0xFF1D3327))))
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Thg 12, 2026", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White.copy(alpha = 0.9f))
                    Text("+13.875.000 ₫", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF9EE0AC))
                }
                val demoDays = listOf(
                    listOf("1" to Color(0xFFC9DFC7) to "25k", "2" to Color(0xFFC9DFC7) to "50k", "3" to Color(0xFF8ED19C) to "50k", "4" to Color(0xFFFFE2C9) to "120k", "5" to Color(0xFFC9DFC7) to "30k", "6" to Color(0xFFFFD6DF) to "650k", "7" to Color(0xFFC9DFC7) to "45k"),
                    listOf("8" to Color(0xFFFFE2C9) to "160k", "9" to Color(0xFFC9DFC7) to "20k", "10" to Color(0xFFC9DFC7) to "58k", "11" to Color(0xFFC9DFC7) to "69k", "12" to Color(0xFFFFE2C9) to "125k", "13" to Color(0xFFC9DFC7) to "5k", "14" to Color(0xFFC9DFC7) to "89k")
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    demoDays.forEach { row ->
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            row.forEach { (dayBg, amt) ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(dayBg.second)
                                        .padding(3.dp)
                                ) {
                                    Text(
                                        text = amt,
                                        fontSize = 6.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF1D3528),
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.85f))
                                            .padding(horizontal = 2.dp)
                                    )
                                    Text(dayBg.first, fontSize = 7.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D3528), modifier = Modifier.align(Alignment.BottomStart))
                                }
                            }
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.DateRange, contentDescription = null, tint = Color(0xFF8ED19C), modifier = Modifier.size(14.dp))
                    Text("Phân ngưỡng màu tự động theo hạn mức cá nhân", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White.copy(alpha = 0.85f))
                }
            }
        }
        "capture" -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF355A45), Color(0xFF1F372B))))
                    .padding(18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.15f))
                            .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = Color(0xFF9CE0AA), modifier = Modifier.size(24.dp))
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("Ảnh hóa đơn · Ngày 15", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFCFE6D4))
                        Text("Cơm tấm · 56.000 ₫", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.White)
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text("Nhận diện giọng nói tiếng Việt", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4C735B))
                        Text("“Cà phê muối 35k” → -35.000 ₫", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1E3629))
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFF6D16C)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = Color(0xFF243B2E), modifier = Modifier.size(24.dp))
                    }
                }
            }
        }
        else -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF233B2E), Color(0xFF17281F))))
                    .padding(16.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple("Tiền thuê nhà", "Ngày 20 · 4.000.000 ₫", true),
                        Triple("Internet cáp quang", "Ngày 30 · 250.000 ₫", false),
                        Triple("Điện nước sinh hoạt", "Ngày 31 · 480.000 ₫", false)
                    ).forEach { (title, sub, paid) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White.copy(alpha = 0.1f))
                                .border(1.dp, Color.White.copy(alpha = 0.1f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = if (paid) Color(0xFF8ED19C) else Color.White.copy(alpha = 0.4f), modifier = Modifier.size(16.dp))
                                Text(title, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(sub.substringAfter(" · "), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = Color(0xFFF6D16C), modifier = Modifier.size(14.dp))
                    Text("Firebase Auth & Firestore · Bảo mật theo tài khoản", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFFC9E3CF))
                }
            }
        }
    }
}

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
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TallyIcon(modifier = Modifier.size(32.dp))
                Text("Tally", fontSize = 19.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onBackground)
            }
            TextButton(onClick = onFinish) {
                Text("Bỏ qua", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            val slide = SLIDES[page]
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center
            ) {
                SlideIllustration(key = slide.key)
                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = slide.eyebrow,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = slide.title,
                    fontSize = 26.sp,
                    lineHeight = 31.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = slide.description,
                    fontSize = 13.5.sp,
                    lineHeight = 21.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(SLIDES.size) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (active) 28.dp else 8.dp)
                            .clip(CircleShape)
                            .background(if (active) ForestPrimary else Color(0xFFCBD8CC))
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (pagerState.currentPage > 0) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .clickable { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Quay lại", tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Button(
                    onClick = {
                        if (pagerState.currentPage < SLIDES.lastIndex) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        } else onFinish()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ForestPrimary, contentColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f).height(48.dp)
                ) {
                    Text(if (pagerState.currentPage == SLIDES.lastIndex) "Bắt đầu ngay" else "Tiếp tục", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@Composable
private fun GoogleGIcon(modifier: Modifier = Modifier.size(18.dp)) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.21f
        val inset = stroke / 2f + size.minDimension * 0.04f
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)
        // Red top arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 105f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Yellow left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 145f,
            sweepAngle = 75f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Green bottom arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 40f,
            sweepAngle = 108f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Blue right arc
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -12f,
            sweepAngle = 55f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Butt)
        )
        // Blue crossbar
        val cy = size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, cy),
            end = Offset(size.width - inset + stroke * 0.1f, cy),
            strokeWidth = stroke,
            cap = StrokeCap.Butt
        )
    }
}

@Composable
fun LoginScreen(
    isDarkTheme: Boolean,
    busyAction: String?, // "GOOGLE" | "EMAIL" | "RESET" | null
    errorMessage: String?,
    noticeMessage: String?,
    onBackToIntro: () -> Unit,
    onClearMessages: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onEmailSignIn: (email: String, password: String) -> Unit,
    onEmailSignUp: (name: String, email: String, password: String, monthlyLimit: Long?) -> Unit,
    onPasswordReset: (email: String) -> Unit,
    onGuestMode: () -> Unit
) {
    var mode by remember { mutableStateOf("LOGIN") } // LOGIN or SIGNUP
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var budgetInput by remember { mutableStateOf("20000000") }
    var showPassword by remember { mutableStateOf(false) }
    var localError by remember { mutableStateOf<String?>(null) }

    val isBusy = busyAction != null
    val displayedError = localError ?: errorMessage

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.clickable(enabled = !isBusy, onClick = onBackToIntro)
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Giới thiệu",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text("Giới thiệu", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(15.dp))
                    Text("Firebase Auth", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                }
            }

            TallyIcon(modifier = Modifier.size(50.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (mode == "LOGIN") "Đăng nhập Tally" else "Tạo tài khoản Tally",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Đồng bộ lịch chi tiêu riêng tư qua Google hoặc Email.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Google Sign-In Button
            OutlinedButton(
                onClick = {
                    localError = null
                    onClearMessages()
                    onGoogleSignIn()
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (isDarkTheme) Color(0xFF1A2420) else Color.White,
                    contentColor = if (isDarkTheme) Color(0xFFE7F2EB) else Color(0xFF1D3127)
                ),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (isDarkTheme) Color(0xFF2D3E36) else Color(0xFFD4E0D5)
                ),
                modifier = Modifier.fillMaxWidth().height(46.dp)
            ) {
                if (busyAction == "GOOGLE") {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    GoogleGIcon(modifier = Modifier.size(18.dp))
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text("Tiếp tục với Google", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
            }

            // Divider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = if (isDarkTheme) Color(0xFF26342D) else Color(0xFFDCE5DC))
                Text("hoặc dùng email", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                HorizontalDivider(modifier = Modifier.weight(1f), color = if (isDarkTheme) Color(0xFF26342D) else Color(0xFFDCE5DC))
            }

            // Segmented Login / Signup Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDarkTheme) Color(0xFF1C2722) else Color(0xFFE8F0E8))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("LOGIN" to "Đăng nhập", "SIGNUP" to "Đăng ký").forEach { (key, label) ->
                    val active = mode == key
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) (if (isDarkTheme) Color(0xFF2A3B32) else Color.White) else Color.Transparent)
                            .clickable(enabled = !isBusy) {
                                mode = key
                                localError = null
                                onClearMessages()
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (mode == "SIGNUP") {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Họ tên hiển thị (VD: Minh Anh)") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Địa chỉ email") },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Mật khẩu (tối thiểu 6 ký tự)") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = null)
                        }
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (mode == "SIGNUP") {
                    OutlinedTextField(
                        value = budgetInput,
                        onValueChange = { budgetInput = it.filter { c -> c.isDigit() } },
                        label = { Text("Hạn mức chi tiêu tháng (VND)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Text(
                            text = if (busyAction == "RESET") "Đang gửi email..." else "Quên mật khẩu?",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable(enabled = !isBusy) {
                                localError = null
                                onClearMessages()
                                val trimmedEmail = email.trim()
                                if (!trimmedEmail.contains("@")) {
                                    localError = "Nhập email của bạn trước để nhận liên kết đặt lại mật khẩu."
                                    return@clickable
                                }
                                onPasswordReset(trimmedEmail)
                            }
                        )
                    }
                }

                if (!displayedError.isNullOrBlank()) {
                    val context = LocalContext.current
                    val clipboardManager = LocalClipboardManager.current
                    val isSha1Error = displayedError.contains("SHA-1", ignoreCase = true) ||
                        displayedError.contains("reauth", ignoreCase = true)
                    val appSha1 = remember(isSha1Error) {
                        if (isSha1Error) AppUpdateChecker.getAppSigningSha1(context) else null
                    }
                    var sha1Copied by remember(appSha1) { mutableStateOf(false) }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDarkTheme) Color(0xFF341E20) else Color(0xFFFDF2F2),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isDarkTheme) Color(0xFF5D3035) else Color(0xFFF8CFCF), RoundedCornerShape(12.dp))
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = displayedError,
                                fontSize = 11.5.sp,
                                lineHeight = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isDarkTheme) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                            )
                            if (!appSha1.isNullOrBlank()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isDarkTheme) Color(0xFF281719) else Color.White)
                                        .clickable {
                                            clipboardManager.setText(AnnotatedString(appSha1))
                                            sha1Copied = true
                                        }
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "SHA-1: $appSha1",
                                        fontSize = 9.5.sp,
                                        color = if (isDarkTheme) Color(0xFFFED7D7) else Color(0xFF7F1D1D),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f).padding(end = 6.dp)
                                    )
                                    Text(
                                        text = if (sha1Copied) "Đã chép" else "Chép",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ForestPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                if (!noticeMessage.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isDarkTheme) Color(0xFF1D3226) else Color(0xFFECF7EE),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isDarkTheme) Color(0xFF2E553D) else Color(0xFFC6E6CB), RoundedCornerShape(12.dp))
                    ) {
                        Text(
                            text = noticeMessage,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (isDarkTheme) Color(0xFFA9E3B5) else Color(0xFF235436),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        localError = null
                        onClearMessages()
                        val trimmedEmail = email.trim()
                        if (!trimmedEmail.contains("@")) {
                            localError = "Vui lòng nhập địa chỉ email hợp lệ."
                            return@Button
                        }
                        if (password.length < 6) {
                            localError = "Mật khẩu cần tối thiểu 6 ký tự."
                            return@Button
                        }
                        if (mode == "SIGNUP") {
                            val displayName = name.trim().ifBlank { trimmedEmail.substringBefore("@").ifBlank { "Minh Anh" } }
                            val limit = budgetInput.toLongOrNull()?.coerceAtLeast(100_000L)
                            onEmailSignUp(displayName, trimmedEmail, password, limit)
                        } else {
                            onEmailSignIn(trimmedEmail, password)
                        }
                    },
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = ForestPrimary, contentColor = Color.White),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    if (busyAction == "EMAIL") {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        if (mode == "LOGIN") "Đăng nhập bằng Email" else "Đăng ký & Gửi xác nhận",
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedButton(
            onClick = onGuestMode,
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Text("Khám phá ngay với dữ liệu mẫu (Offline)", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

data class TourStepInfo(
    val route: String,
    val title: String,
    val description: String,
    val tip: String,
    val topPlacement: Boolean
)

val TOUR_STEPS_LIST = listOf(
    TourStepInfo(
        route = "calendar",
        title = "Thẻ số dư & Hạn mức thông minh",
        description = "Chạm vào nhãn KHẢ DỤNG THÁNG hoặc biểu tượng ví để chuyển đổi nhanh giữa Số dư khả dụng, Hạn mức còn lại và Tiết kiệm tháng.",
        tip = "Thanh gợi ý phía dưới tự cảnh báo % ngân sách đã sử dụng.",
        topPlacement = false
    ),
    TourStepInfo(
        route = "calendar",
        title = "Lịch chi tiêu nhiệt màu",
        description = "Các ngày được tô màu tự động theo mức chi (<100k xanh, 100k–500k cam, >500k hồng). Chạm bất kỳ ngày nào để xem chi tiết hoặc thêm giao dịch.",
        tip = "Nút Ảnh ở góc phải mở nhanh toàn bộ ảnh bữa ăn/hóa đơn trong tháng.",
        topPlacement = true
    ),
    TourStepInfo(
        route = "calendar",
        title = "Ghi nhanh bằng Camera & Giọng nói",
        description = "Dùng 2 nút tròn ở góc phải dưới để tải ảnh hóa đơn hoặc đọc tiếng Việt tự nhiên như “Ăn sáng bánh mì 35k”.",
        tip = "Hệ thống tự tách số tiền, tiêu đề và chọn danh mục phù hợp.",
        topPlacement = true
    ),
    TourStepInfo(
        route = "bills",
        title = "Quản lý hóa đơn định kỳ",
        description = "Theo dõi tiền nhà, internet, điện nước sắp đến hạn. Đánh dấu đã trả để tự động ghi nhận khoản chi vào đúng ngày trên lịch.",
        tip = "Có thể lọc nhanh theo Chưa trả / Đã trả.",
        topPlacement = false
    ),
    TourStepInfo(
        route = "stats",
        title = "Thống kê & Cá nhân hóa",
        description = "Xem cơ cấu chi tiêu theo biểu đồ tròn, top ngày chi cao nhất và tùy chỉnh hạn mức / ngưỡng màu trong tab Cá nhân.",
        tip = "Bạn có thể mở lại hướng dẫn này bất cứ lúc nào trong tab Cá nhân.",
        topPlacement = false
    )
)

@Composable
fun GuidedTourOverlay(
    stepIndex: Int,
    isDarkTheme: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val step = TOUR_STEPS_LIST.getOrElse(stepIndex) { TOUR_STEPS_LIST[0] }
    val isFirst = stepIndex == 0
    val isLast = stepIndex == TOUR_STEPS_LIST.lastIndex
    val progress = (stepIndex + 1).toFloat() / TOUR_STEPS_LIST.size.toFloat()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0E1813).copy(alpha = 0.45f))
            .clickable(enabled = true, onClick = {})
            .padding(horizontal = 16.dp)
            .padding(top = if (step.topPlacement) 72.dp else 16.dp, bottom = if (step.topPlacement) 16.dp else 96.dp),
        contentAlignment = if (step.topPlacement) Alignment.TopCenter else Alignment.BottomCenter
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = if (isDarkTheme) Color(0xFF18221E) else Color.White,
            shadowElevation = 12.dp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (isDarkTheme) Color(0xFF2C3D35) else Color(0xFFE2EBE3), RoundedCornerShape(24.dp))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isDarkTheme) Color(0xFF274032) else Color(0xFFE5F0E5)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = when (stepIndex) {
                                    0 -> Icons.Rounded.AccountBalanceWallet
                                    1 -> Icons.Rounded.DateRange
                                    2 -> Icons.Rounded.CameraAlt
                                    3 -> Icons.Rounded.Description
                                    else -> Icons.Rounded.PieChart
                                },
                                contentDescription = null,
                                tint = if (isDarkTheme) Color(0xFF9EE0AC) else Color(0xFF285038),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = "Hướng dẫn ${stepIndex + 1} / ${TOUR_STEPS_LIST.size}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isDarkTheme) Color(0xFF9FD3AC) else Color(0xFF4D6E59)
                        )
                    }
                    IconButton(onClick = onClose, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", modifier = Modifier.size(16.dp))
                    }
                }

                // Thin progress track
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(if (isDarkTheme) Color(0xFF24322B) else Color(0xFFEDF3ED))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(if (isDarkTheme) Color(0xFF8ED19C) else Color(0xFF2E553E))
                    )
                }

                Text(step.title, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                Text(step.description, fontSize = 12.5.sp, lineHeight = 19.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Mẹo: ${step.tip}", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = if (isDarkTheme) Color(0xFF8ED19C) else Color(0xFF2E6245))

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onClose) {
                        Text("Bỏ qua", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!isFirst) {
                            OutlinedButton(onClick = onPrev, shape = RoundedCornerShape(12.dp)) {
                                Text("Trước", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Button(
                            onClick = if (isLast) onClose else onNext,
                            colors = ButtonDefaults.buttonColors(containerColor = ForestPrimary, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(if (isLast) "Hoàn tất" else "Tiếp theo", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}
