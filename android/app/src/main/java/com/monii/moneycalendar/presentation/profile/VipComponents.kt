package com.monii.moneycalendar.presentation.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monii.moneycalendar.domain.model.EntitlementStatus
import com.monii.moneycalendar.domain.model.PromoCodeInfo
import com.monii.moneycalendar.domain.model.SubscriptionInfo
import com.monii.moneycalendar.domain.model.VipConstants
import com.monii.moneycalendar.presentation.theme.AppThemeMode
import com.monii.moneycalendar.presentation.theme.currentMoniiPalette
import com.monii.moneycalendar.util.formatVnd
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
                text = "QUẢNG CÁO",
                fontSize = 9.5.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.8.sp,
                color = labelColor
            )
            Text(
                text = "Nâng cấp VIP ${formatVnd(VipConstants.VIP_YEARLY_PRICE_VND)}/năm để tắt quảng cáo & tự ghi chuyển khoản.",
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
                text = "VIP 89k",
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
    themeMode: AppThemeMode,
    isCloudVerified: Boolean,
    isBusy: Boolean,
    statusMessage: String?,
    errorMessage: String?,
    onRedeemCode: (String) -> Unit
) {
    val palette = currentMoniiPalette(themeMode)
    val entitlement = VipConstants.evaluateEntitlement(subscription)
    var promoInput by remember { mutableStateOf("") }

    val (badgeBg, badgeFg, badgeText) = when (entitlement.status) {
        EntitlementStatus.VIP -> Triple(
            if (themeMode.isDark) Color(0xFF3A301A) else Color(0xFFFBF2DA),
            if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFF8E6212),
            "VIP · ${entitlement.daysLeft}d"
        )
        EntitlementStatus.TRIAL -> Triple(
            palette.primarySoftBg,
            palette.primarySoftText,
            "Thử · ${entitlement.daysLeft}d"
        )
        EntitlementStatus.EXPIRED -> Triple(
            palette.emptyCellBg,
            palette.emptyCellText,
            "Miễn phí"
        )
    }

    val subtitleText = when (entitlement.status) {
        EntitlementStatus.VIP -> "Hiệu lực đến ${formatExpiryVi(entitlement.expiresAtMs)}"
        EntitlementStatus.TRIAL -> "Dùng thử free 3 ngày đến ${formatExpiryVi(entitlement.expiresAtMs)}"
        EntitlementStatus.EXPIRED -> "Hết hạn dùng thử — nâng cấp hoặc nhập mã"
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
                        text = "Tally VIP · 89.000 ₫ / năm",
                        fontSize = 13.5.sp,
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
                VipBenefitRow("Không quảng cáo trên toàn ứng dụng", palette.primarySoftText)
                VipBenefitRow("Tự động ghi chuyển khoản ngân hàng & ví điện tử", palette.primarySoftText)
                VipBenefitRow("Tự học người nhận & vị trí chi tiêu thông minh", palette.primarySoftText)
                VipBenefitRow(
                    "Tài khoản mới được dùng thử miễn phí 3 ngày",
                    if (themeMode.isDark) Color(0xFFF6D16C) else Color(0xFFA2741E)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(palette.subtleBg)
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "Gói năm chỉ 89.000 ₫/năm (~7.400 ₫/tháng). Liên hệ quản lý để nhận mã kích hoạt VIP và nhập ngay bên dưới.",
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = promoInput,
                    onValueChange = { promoInput = it.uppercase().take(32) },
                    label = { Text("Mã khuyến mại VIP") },
                    placeholder = { Text("TALLY-XXXXXX") },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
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
                    modifier = Modifier.height(52.dp)
                ) {
                    Text(if (isBusy) "..." else "Áp dụng", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            if (!isCloudVerified) {
                Text(
                    text = "Đăng nhập & xác minh email để nhập mã khuyến mại VIP.",
                    fontSize = 10.5.sp,
                    color = if (themeMode.isDark) Color(0xFFFCD34D) else Color(0xFFB45309)
                )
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(palette.subtleBg)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.code,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (item.active) "Bật" else "Khóa",
                                        fontSize = 9.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (item.active) Color(0xFF166534) else Color(0xFF991B1B),
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(if (item.active) Color(0xFFDCFCE7) else Color(0xFFFEE2E2))
                                            .padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                                Text(
                                    text = "+${item.durationDays}d · ${item.usedCount}/${item.maxUses} · Hạn ${formatExpiryVi(item.expiresAtMs)}",
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!item.note.isNullOrBlank()) {
                                    Text(
                                        text = item.note,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cb?.setPrimaryClip(ClipData.newPlainText("Tally VIP Code", item.code))
                                        copiedCode = item.code
                                    },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = if (copiedCode == item.code) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                                        contentDescription = "Sao chép mã",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                TextButton(
                                    onClick = { onToggleActive(item.code, !item.active) },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(if (item.active) "Khóa" else "Mở", fontSize = 10.5.sp, fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = { onDeleteCode(item.code) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Xóa mã",
                                        tint = Color(0xFFB91C1C),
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
