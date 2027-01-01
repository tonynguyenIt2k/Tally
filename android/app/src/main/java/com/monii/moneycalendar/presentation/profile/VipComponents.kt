package com.monii.moneycalendar.presentation.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monii.moneycalendar.domain.model.BillingConfig
import com.monii.moneycalendar.domain.model.EntitlementStatus
import com.monii.moneycalendar.domain.model.PaymentOrderInfo
import com.monii.moneycalendar.domain.model.PromoCodeInfo
import com.monii.moneycalendar.domain.model.SubscriptionInfo
import com.monii.moneycalendar.domain.model.SubscriptionTier
import com.monii.moneycalendar.domain.model.VipConstants
import com.monii.moneycalendar.presentation.theme.AppThemeMode
import com.monii.moneycalendar.presentation.theme.currentMoniiPalette
import com.monii.moneycalendar.util.LocalAppLanguage
import com.monii.moneycalendar.util.formatVnd
import com.monii.moneycalendar.util.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.random.Random

private val VN_DATE_FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy")

private fun formatExpiryVi(ms: Long): String {
    if (ms <= 0L) return "—"
    return runCatching {
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).toLocalDate().format(VN_DATE_FMT)
    }.getOrDefault("—")
}

private fun generateRandomPromoCode(): String {
    val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    val suffix = buildString {
        repeat(6) { append(chars[Random.nextInt(chars.length)]) }
    }
    return "TALLY-$suffix"
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    cb?.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
fun SponsoredAdBannerCard(
    themeMode: AppThemeMode,
    onUpgradeClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = currentMoniiPalette(themeMode)
    val bg = when {
        themeMode.isDark -> Color(0xFF232018)
        themeMode.isPink -> Color(0xFFF6F1EE)
        else -> Color(0xFFFAF6F0)
    }
    val borderColor = when {
        themeMode.isDark -> Color(0xFF3A352A)
        else -> Color(0xFFE6DCD0)
    }
    val labelColor = if (themeMode.isDark) Color(0xFFD8BA7C) else Color(0xFF8C7448)
    val bodyColor = if (themeMode.isDark) Color(0xFFEFE6D2) else Color(0xFF3C3325)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = tr("QUẢNG CÁO", "SPONSORED"),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = labelColor
            )
            Text(
                text = tr(
                    "VIP 89k/tháng · 299k vĩnh viễn — tắt quảng cáo & tự ghi chuyển khoản.",
                    "VIP 89k/mo · 299k lifetime — remove ads & auto-log bank transfers."
                ),
                fontSize = 11.5.sp,
                lineHeight = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = bodyColor
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(palette.primary)
                .clickable(onClick = onUpgradeClick)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = tr("Nâng cấp", "Upgrade"),
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}

@Composable
fun VipAndPromoCard(
    subscription: SubscriptionInfo,
    billingConfig: BillingConfig?,
    myOrders: List<PaymentOrderInfo>,
    themeMode: AppThemeMode,
    isCloudVerified: Boolean,
    isAdmin: Boolean = false,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onCreateOrder: (SubscriptionTier) -> Unit,
    onCheckPaymentStatus: () -> Unit,
    onRedeemCode: (String) -> Unit
) {
    val context = LocalContext.current
    val palette = currentMoniiPalette(themeMode)
    val entitlement = VipConstants.evaluateEntitlement(subscription)
    var promoInput by remember { mutableStateOf("") }
    var selectedPlan by remember { mutableStateOf(SubscriptionTier.VIP_LIFETIME) }
    var copiedKey by remember { mutableStateOf<String?>(null) }
    var showQrScanner by remember { mutableStateOf(false) }
    var pendingScannedCode by remember { mutableStateOf<String?>(null) }

    if (showQrScanner) {
        PromoQrScannerDialog(
            themeMode = themeMode,
            onDismiss = { showQrScanner = false },
            onCodeDetected = { scannedCode ->
                showQrScanner = false
                promoInput = scannedCode
                pendingScannedCode = scannedCode
            }
        )
    }

    pendingScannedCode?.let { targetCode ->
        PromoRedeemDialog(
            code = targetCode,
            isCloudVerified = isCloudVerified,
            isBusy = isBusy,
            successMessage = statusMessage,
            errorMessage = errorMessage,
            onConfirmRedeem = {
                onRedeemCode(targetCode)
                promoInput = ""
            },
            onDismiss = { pendingScannedCode = null }
        )
    }

    val activePendingOrder = remember(myOrders) {
        myOrders.firstOrNull { it.status == "PENDING" }
    }

    val qrUrl = remember(billingConfig, activePendingOrder) {
        if (billingConfig?.isConfigured == true && activePendingOrder != null) {
            VipConstants.buildVietQrUrl(
                config = billingConfig,
                amountVnd = activePendingOrder.amountVnd,
                transferCode = activePendingOrder.transferCode
            )
        } else {
            null
        }
    }

    var qrBitmap by remember(qrUrl) { mutableStateOf<Bitmap?>(null) }
    var qrLoading by remember(qrUrl) { mutableStateOf(false) }

    LaunchedEffect(qrUrl) {
        if (qrUrl == null) {
            qrBitmap = null
            qrLoading = false
            return@LaunchedEffect
        }
        qrLoading = true
        qrBitmap = withContext(Dispatchers.IO) {
            runCatching {
                URL(qrUrl).openStream().use { stream -> BitmapFactory.decodeStream(stream) }
            }.getOrNull()
        }
        qrLoading = false
    }

    val (badgeBg, badgeFg, badgeText) = when {
        isAdmin -> Triple(
            if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFBF2DA),
            if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFF8E6212),
            tr("Quản lý · Trọn đời", "Admin · Lifetime")
        )
        entitlement.isLifetime -> Triple(
            if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFBF2DA),
            if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFF8E6212),
            tr("VIP · Vĩnh viễn", "VIP · Lifetime")
        )
        entitlement.status == EntitlementStatus.VIP -> Triple(
            if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFBF2DA),
            if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFF8E6212),
            "VIP · ${entitlement.daysLeft}d"
        )
        entitlement.status == EntitlementStatus.TRIAL -> Triple(
            palette.primarySoftBg,
            palette.primarySoftText,
            "${tr("Thử", "Trial")} · ${entitlement.daysLeft}d"
        )
        else -> Triple(
            palette.emptyCellBg,
            palette.emptyCellText,
            tr("Miễn phí", "Free")
        )
    }

    val subtitleText = when {
        isAdmin -> tr("Toàn quyền miễn phí vĩnh viễn · Không cần gia hạn", "Full free lifetime admin access · No renewal needed")
        entitlement.isLifetime -> tr("Đã kích hoạt trọn đời · Không cần gia hạn", "Lifetime active · No renewal needed")
        entitlement.status == EntitlementStatus.VIP -> tr("Hiệu lực đến ${formatExpiryVi(entitlement.expiresAtMs)}", "Active until ${formatExpiryVi(entitlement.expiresAtMs)}")
        entitlement.status == EntitlementStatus.TRIAL -> tr("Dùng thử free 3 ngày đến ${formatExpiryVi(entitlement.expiresAtMs)}", "3-day free trial until ${formatExpiryVi(entitlement.expiresAtMs)}")
        !subscription.trialEligible -> tr("Thiết bị đã dùng ưu đãi người mới — chọn gói hoặc nhập mã", "Device trial already used — pick a plan or promo code")
        else -> tr("Hết hạn dùng thử — chọn gói hoặc nhập mã", "Trial expired — pick a plan or enter a code")
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, palette.cardBorder, RoundedCornerShape(24.dp))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFBF2DA)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WorkspacePremium,
                        contentDescription = null,
                        tint = if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFFA2741E),
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = if (isAdmin) tr("Tài khoản Quản lý", "Admin Account") else "Tally VIP",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = subtitleText,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(badgeBg)
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = badgeText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = badgeFg,
                        maxLines = 1
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                VipBenefitRow(tr("Không quảng cáo trên toàn ứng dụng", "Ad-free across the entire app"), palette.primarySoftText)
                VipBenefitRow(tr("Tự động ghi chuyển khoản ngân hàng & ví điện tử", "Auto-log bank & e-wallet transfers"), palette.primarySoftText)
                VipBenefitRow(tr("Tự học người nhận & vị trí chi tiêu thông minh", "Smart merchant & location learning"), palette.primarySoftText)
                VipBenefitRow(
                    tr("Mỗi thiết bị được 1 tài khoản dùng thử free 3 ngày", "1 free 3-day new-user trial per device"),
                    if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFFA2741E)
                )
            }

            // 2-Plan VietQR Bank Transfer Checkout
            if (!isAdmin && !entitlement.isLifetime) {
                HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.7f))
                Text(
                    text = tr("Đăng ký & Chuyển khoản VietQR", "Subscribe via VietQR"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VipPlanOptionCard(
                        title = tr("1 tháng", "1 month"),
                        price = formatVnd(VipConstants.VIP_MONTHLY_PRICE_VND),
                        sub = tr("30 ngày VIP", "30 days VIP"),
                        selected = selectedPlan == SubscriptionTier.VIP_MONTHLY,
                        themeMode = themeMode,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedPlan = SubscriptionTier.VIP_MONTHLY }
                    )
                    VipPlanOptionCard(
                        title = tr("Vĩnh viễn", "Lifetime"),
                        price = formatVnd(VipConstants.VIP_LIFETIME_PRICE_VND),
                        sub = tr("Trọn đời · Tiết kiệm", "Forever · Best value"),
                        selected = selectedPlan == SubscriptionTier.VIP_LIFETIME,
                        themeMode = themeMode,
                        modifier = Modifier.weight(1f),
                        onClick = { selectedPlan = SubscriptionTier.VIP_LIFETIME }
                    )
                }

                if (billingConfig?.isConfigured != true) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(palette.subtleBg)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Quản lý chưa thiết lập tài khoản ngân hàng nhận tiền. Bạn vẫn có thể nhập mã khuyến mại VIP bên dưới.",
                            fontSize = 11.sp,
                            lineHeight = 15.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Button(
                        onClick = { onCreateOrder(selectedPlan) },
                        enabled = !isBusy && isCloudVerified,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        val priceLabel = if (selectedPlan == SubscriptionTier.VIP_LIFETIME) {
                            "Tạo mã QR · ${formatVnd(VipConstants.VIP_LIFETIME_PRICE_VND)}"
                        } else {
                            "Tạo mã QR · ${formatVnd(VipConstants.VIP_MONTHLY_PRICE_VND)}"
                        }
                        Text(if (isBusy) "Đang tạo đơn..." else priceLabel, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    // Active Pending Order + VietQR Preview
                    if (activePendingOrder != null) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(palette.subtleBg)
                                .border(1.dp, palette.cardBorder, RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Quét VietQR để tự động duyệt VIP",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = palette.primarySoftText
                            )
                            Box(
                                modifier = Modifier
                                    .size(184.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White)
                                    .border(1.dp, palette.cardBorder, RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    qrLoading -> CircularProgressIndicator(
                                        modifier = Modifier.size(26.dp),
                                        strokeWidth = 2.5.dp,
                                        color = palette.primary
                                    )
                                    qrBitmap != null -> Image(
                                        bitmap = qrBitmap!!.asImageBitmap(),
                                        contentDescription = "Mã VietQR chuyển khoản",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(6.dp)
                                    )
                                    else -> Text(
                                        text = "Không tải được ảnh QR.\nChuyển khoản thủ công bên dưới.",
                                        fontSize = 10.sp,
                                        color = Color(0xFF475569),
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }

                            BankCopyRow(
                                label = "Ngân hàng",
                                value = "${billingConfig.bankName} (${billingConfig.bankCode})",
                                copied = false,
                                copyable = false,
                                onCopy = {}
                            )
                            BankCopyRow(
                                label = "Số TK",
                                value = billingConfig.accountNumber,
                                copied = copiedKey == "stk",
                                copyable = true,
                                onCopy = {
                                    copyToClipboard(context, "Số tài khoản", billingConfig.accountNumber)
                                    copiedKey = "stk"
                                }
                            )
                            BankCopyRow(
                                label = "Chủ TK",
                                value = billingConfig.accountName,
                                copied = false,
                                copyable = false,
                                onCopy = {}
                            )
                            BankCopyRow(
                                label = "Số tiền",
                                value = formatVnd(activePendingOrder.amountVnd),
                                copied = copiedKey == "amount",
                                copyable = true,
                                onCopy = {
                                    copyToClipboard(context, "Số tiền", activePendingOrder.amountVnd.toString())
                                    copiedKey = "amount"
                                }
                            )
                            BankCopyRow(
                                label = "Nội dung CK",
                                value = activePendingOrder.transferCode,
                                copied = copiedKey == "code",
                                copyable = true,
                                onCopy = {
                                    copyToClipboard(context, "Nội dung chuyển khoản", activePendingOrder.transferCode)
                                    copiedKey = "code"
                                }
                            )

                            Text(
                                text = "Chuyển đúng số tiền và nội dung để hệ thống tự động gia hạn ngay khi nhận được thông báo ngân hàng.",
                                fontSize = 10.sp,
                                lineHeight = 14.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            OutlinedButton(
                                onClick = onCheckPaymentStatus,
                                enabled = !isBusy,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Kiểm tra trạng thái thanh toán", fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            if (!isAdmin && myOrders.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Lịch sử đơn của bạn",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    myOrders.take(4).forEach { ord ->
                        val (fg, label) = when (ord.status) {
                            "PAID" -> Color(0xFF15803D) to "Đã duyệt"
                            "REJECTED" -> Color(0xFFB91C1C) to "Từ chối"
                            else -> Color(0xFFB45309) to "Chờ CK"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.subtleBg)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${ord.transferCode} · ${if (ord.planTier == SubscriptionTier.VIP_LIFETIME) "Vĩnh viễn" else "1 tháng"} (${formatVnd(ord.amountVnd)})",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = label,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (themeMode.isDark && ord.status == "PAID") Color(0xFF86EFAC) else fg
                            )
                        }
                    }
                }
            }

            if (isAdmin) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (themeMode.isDark) Color(0xFF3A301A).copy(alpha = 0.7f) else Color(0xFFFBF2DA))
                        .border(
                            1.dp,
                            if (themeMode.isDark) Color(0xFF5C4B24) else Color(0xFFE6CFA0),
                            RoundedCornerShape(12.dp)
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = tr(
                            "Tài khoản quản trị được mở sẵn toàn bộ tính năng VIP không quảng cáo & tự ghi chuyển khoản — không cần gia hạn hay nhập mã kích hoạt.",
                            "Admin account has all VIP features unlocked permanently — no renewal or promo code needed."
                        ),
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFF8E6212)
                    )
                }
            } else {
                HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.7f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = promoInput,
                        onValueChange = { promoInput = it.uppercase().take(32) },
                        label = { Text(tr("Mã khuyến mại VIP", "VIP promo code")) },
                        placeholder = { Text("TALLY-XXXXXX") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalIconButton(
                        onClick = { showQrScanner = true },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = palette.primarySoftBg,
                            contentColor = palette.primarySoftText
                        ),
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = tr("Quét QR mã quà tặng", "Scan gift QR"),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Button(
                        onClick = {
                            val trimmed = promoInput.trim()
                            if (trimmed.isNotBlank()) {
                                onRedeemCode(trimmed)
                                promoInput = ""
                            }
                        },
                        enabled = !isBusy && isCloudVerified && promoInput.trim().length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text(if (isBusy) "..." else tr("Áp dụng", "Apply"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (!isCloudVerified) {
                    Text(
                        text = tr("Đăng nhập & xác minh email để chuyển khoản hoặc nhập mã VIP.", "Sign in & verify email to subscribe or redeem a code."),
                        fontSize = 10.5.sp,
                        color = if (themeMode.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                    )
                }
            }
            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (themeMode.isDark) Color(0xFF86EFAC) else Color(0xFF15803D)
                )
            }
            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (themeMode.isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C)
                )
            }
        }
    }
}

@Composable
private fun VipPlanOptionCard(
    title: String,
    price: String,
    sub: String,
    selected: Boolean,
    themeMode: AppThemeMode,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = currentMoniiPalette(themeMode)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) palette.primarySoftBg else palette.subtleBg)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.primary else palette.cardBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = title,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = if (selected) palette.primarySoftText else MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = price,
            fontSize = 13.5.sp,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = sub,
            fontSize = 10.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun BankCopyRow(
    label: String,
    value: String,
    copied: Boolean,
    copyable: Boolean,
    onCopy: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(value, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (copyable) {
                Icon(
                    imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = "Sao chép",
                    modifier = Modifier
                        .size(15.dp)
                        .clickable(onClick = onCopy)
                )
            }
        }
    }
}

@Composable
private fun VipBenefitRow(text: String, iconTint: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(15.dp)
        )
        Text(
            text = text,
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun AdminPromoManagerCard(
    promoCodes: List<PromoCodeInfo>,
    themeMode: AppThemeMode,
    isBusy: Boolean,
    onCreatePromoCode: (code: String, durationDays: Int, maxUses: Int, validDays: Int, note: String?) -> Unit,
    onToggleActive: (code: String, active: Boolean) -> Unit,
    onDeleteCode: (code: String) -> Unit
) {
    val context = LocalContext.current
    val palette = currentMoniiPalette(themeMode)
    var code by remember { mutableStateOf(generateRandomPromoCode()) }
    var durationDays by remember { mutableStateOf("365") }
    var maxUses by remember { mutableStateOf("1") }
    var validDays by remember { mutableStateOf("30") }
    var note by remember { mutableStateOf("") }
    var copiedCode by remember { mutableStateOf<String?>(null) }
    var qrDisplayPromo by remember { mutableStateOf<PromoCodeInfo?>(null) }

    qrDisplayPromo?.let { targetPromo ->
        PromoQrDisplayDialog(
            promo = targetPromo,
            themeMode = themeMode,
            onDismiss = { qrDisplayPromo = null }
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AdminPanelSettings,
                    contentDescription = null,
                    tint = palette.primarySoftText,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Quản lý · Cấp mã khuyến mại VIP",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.uppercase().take(32) },
                    label = { Text("Mã VIP") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    onClick = { code = generateRandomPromoCode() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.height(52.dp)
                ) {
                    Text("Ngẫu nhiên", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = durationDays,
                    onValueChange = { durationDays = it.filter { c -> c.isDigit() }.take(4) },
                    label = { Text("Ngày VIP") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = maxUses,
                    onValueChange = { maxUses = it.filter { c -> c.isDigit() }.take(5) },
                    label = { Text("Lượt") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = validDays,
                    onValueChange = { validDays = it.filter { c -> c.isDigit() }.take(3) },
                    label = { Text("Hạn mã") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("30 ngày" to "30", "90 ngày" to "90", "1 năm (89k)" to "365").forEach { (label, days) ->
                    val active = durationDays == days
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) palette.primary else palette.primarySoftBg)
                            .clickable { durationDays = days }
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = label,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (active) Color.White else palette.primarySoftText
                        )
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it.take(120) },
                label = { Text("Ghi chú (tùy chọn)") },
                placeholder = { Text("VD: Khách CK 89k") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    val dDays = (durationDays.toIntOrNull() ?: 365).coerceIn(1, 3650)
                    val mUses = (maxUses.toIntOrNull() ?: 1).coerceIn(1, 10000)
                    val vDays = (validDays.toIntOrNull() ?: 30).coerceIn(1, 365)
                    onCreatePromoCode(code, dDays, mUses, vDays, note.trim().takeIf { it.isNotBlank() })
                    code = generateRandomPromoCode()
                    note = ""
                },
                enabled = !isBusy && code.trim().length >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isBusy) "Đang tạo mã..." else "Cấp mã khuyến mại mới", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
            }

            HorizontalDivider(color = palette.cardBorder)
            Text(
                text = "Mã đã cấp (${promoCodes.size})",
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (promoCodes.isEmpty()) {
                Text(
                    text = "Chưa có mã khuyến mại nào.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    promoCodes.forEach { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.subtleBg)
                                .border(1.dp, palette.cardBorder.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.code,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (item.active) Color(0xFFDCFCE7) else Color(0xFFFEE2E2))
                                        .padding(horizontal = 8.dp, vertical = 2.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (item.active) tr("Bật", "Active") else tr("Khóa", "Off"),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.active) Color(0xFF166534) else Color(0xFF991B1B),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                            Text(
                                text = "+${item.durationDays}d · Dùng ${item.usedCount}/${item.maxUses} · Hạn ${formatExpiryVi(item.expiresAtMs)}",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!item.note.isNullOrBlank()) {
                                Text(
                                    text = item.note,
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.5f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.primarySoftBg)
                                            .clickable { qrDisplayPromo = item }
                                            .padding(horizontal = 9.dp, vertical = 5.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.QrCode2,
                                                contentDescription = "Hiện mã QR quà tặng",
                                                tint = palette.primarySoftText,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Text(
                                                text = tr("Thẻ quà", "Gift card"),
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = palette.primarySoftText,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .border(1.dp, palette.cardBorder, RoundedCornerShape(10.dp))
                                            .clickable {
                                                val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                cb?.setPrimaryClip(ClipData.newPlainText("Tally VIP Code", item.code))
                                                copiedCode = item.code
                                            }
                                            .padding(horizontal = 9.dp, vertical = 5.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (copiedCode == item.code) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                                contentDescription = "Sao chép mã",
                                                tint = if (copiedCode == item.code) Color(0xFF16A34A) else MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = if (copiedCode == item.code) "Đã chép" else "Chép",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surface)
                                            .border(1.dp, palette.cardBorder, RoundedCornerShape(10.dp))
                                            .clickable { onToggleActive(item.code, !item.active) }
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text(
                                            text = if (item.active) "Khóa" else "Mở",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (themeMode.isDark) Color(0xFF3B1D20) else Color(0xFFFEE2E2))
                                            .clickable { onDeleteCode(item.code) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Xóa mã",
                                            tint = if (themeMode.isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                                            modifier = Modifier.size(16.dp)
                                        )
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
