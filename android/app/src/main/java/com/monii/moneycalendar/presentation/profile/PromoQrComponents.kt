package com.monii.moneycalendar.presentation.profile

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Size
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.monii.moneycalendar.domain.model.PromoCodeInfo
import com.monii.moneycalendar.domain.model.VipConstants
import com.monii.moneycalendar.presentation.theme.AppThemeMode
import com.monii.moneycalendar.presentation.theme.currentMoniiPalette
import com.monii.moneycalendar.util.GiftCardFinish
import com.monii.moneycalendar.util.LocalAppLanguage
import com.monii.moneycalendar.util.QrCodeHelper
import com.monii.moneycalendar.util.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun PromoQrScannerDialog(
    themeMode: AppThemeMode,
    onDismiss: () -> Unit,
    onCodeDetected: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = currentMoniiPalette(themeMode)
    val scope = rememberCoroutineScope()

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var scanNotice by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    val handled = remember { AtomicBoolean(false) }
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { analysisExecutor.shutdown() }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPerm = granted
        if (!granted) {
            scanNotice = "Chưa có quyền camera. Bạn có thể chọn ảnh QR từ thư viện."
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scanNotice = null
        scope.launch {
            val raw = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }?.let { bmp ->
                        val res = QrCodeHelper.decodeQrFromBitmap(bmp)
                        bmp.recycle()
                        res
                    }
                }.getOrNull()
            }
            if (raw.isNullOrBlank()) {
                scanNotice = "Không tìm thấy mã QR trong ảnh này. Hãy chọn ảnh rõ nét hơn."
            } else {
                val code = VipConstants.extractPromoCodeFromQr(raw)
                if (code == null) {
                    scanNotice = "Mã QR không phải mã quà tặng Tally hợp lệ."
                } else if (handled.compareAndSet(false, true)) {
                    onCodeDetected(code)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPerm) {
            permLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .border(1.dp, palette.headerBorder, RoundedCornerShape(28.dp))
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(palette.primarySoftBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = palette.primarySoftText,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Quét QR mã quà tặng",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Đưa mã QR vào khung hoặc chọn ảnh",
                                fontSize = 10.5.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Đóng", modifier = Modifier.size(18.dp))
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF0F1713)),
                    contentAlignment = Alignment.Center
                ) {
                    if (hasCameraPerm) {
                        AndroidView(
                            modifier = Modifier.fillMaxSize(),
                            factory = { ctx ->
                                val previewView = PreviewView(ctx).apply {
                                    scaleType = PreviewView.ScaleType.FILL_CENTER
                                }
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener({
                                    val provider = runCatching { cameraProviderFuture.get() }.getOrNull()
                                        ?: return@addListener
                                    val preview = Preview.Builder().build().also {
                                        it.setSurfaceProvider(previewView.surfaceProvider)
                                    }
                                    val analysis = ImageAnalysis.Builder()
                                        .setTargetResolution(Size(960, 720))
                                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                        .build()
                                        .also { ia ->
                                            ia.setAnalyzer(analysisExecutor) { proxy ->
                                                try {
                                                    if (!handled.get()) {
                                                        val raw = QrCodeHelper.decodeQrFromImageProxy(proxy)
                                                        if (!raw.isNullOrBlank()) {
                                                            val code = VipConstants.extractPromoCodeFromQr(raw)
                                                            if (code != null && handled.compareAndSet(false, true)) {
                                                                mainExecutor.execute { onCodeDetected(code) }
                                                            } else if (code == null) {
                                                                mainExecutor.execute {
                                                                    scanNotice = "Mã QR không phải mã quà tặng Tally hợp lệ."
                                                                }
                                                            }
                                                        }
                                                    }
                                                } finally {
                                                    proxy.close()
                                                }
                                            }
                                        }
                                    runCatching {
                                        provider.unbindAll()
                                        cameraRef = provider.bindToLifecycle(
                                            lifecycleOwner,
                                            CameraSelector.DEFAULT_BACK_CAMERA,
                                            preview,
                                            analysis
                                        )
                                    }
                                }, mainExecutor)
                                previewView
                            }
                        )

                        // Scanning reticle frame
                        Box(
                            modifier = Modifier
                                .size(196.dp)
                                .border(2.5.dp, Color(0xFF8ED19C), RoundedCornerShape(18.dp))
                        )

                        // Torch toggle pill
                        IconButton(
                            onClick = {
                                val next = !torchEnabled
                                torchEnabled = next
                                runCatching { cameraRef?.cameraControl?.enableTorch(next) }
                            },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(10.dp)
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                        ) {
                            Icon(
                                imageVector = if (torchEnabled) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                                contentDescription = "Đèn pin",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    } else {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Cần quyền camera để quét mã QR trực tiếp, hoặc chọn ảnh mã QR từ thư viện.",
                                fontSize = 12.sp,
                                color = Color.White.copy(alpha = 0.85f),
                                textAlign = TextAlign.Center
                            )
                            TextButton(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) {
                                Text("Cấp quyền camera", color = Color(0xFF8ED19C), fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (!scanNotice.isNullOrBlank()) {
                    Text(
                        text = scanNotice ?: "",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (themeMode.isDark) Color(0xFFFCA5A5) else Color(0xFFB91C1C),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { galleryLauncher.launch("image/*") },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.primarySoftBg,
                            contentColor = palette.primarySoftText
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Chọn ảnh QR", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Text("Đóng", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun PromoQrDisplayDialog(
    promo: PromoCodeInfo,
    themeMode: AppThemeMode,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lang = LocalAppLanguage.current
    val isEn = lang.isEn
    var selectedFinish by remember {
        mutableStateOf(
            when {
                themeMode.isPink -> GiftCardFinish.ROSE
                themeMode.isDark -> GiftCardFinish.OBSIDIAN
                else -> GiftCardFinish.SILVER
            }
        )
    }
    var copied by remember { mutableStateOf(false) }

    val cardBitmap = remember(promo.code, promo.durationDays, promo.usedCount, promo.maxUses, promo.expiresAtMs, promo.note, selectedFinish, isEn) {
        QrCodeHelper.renderGiftCardBitmap(
            qrPayload = VipConstants.buildPromoQrPayload(promo.code),
            code = promo.code,
            durationDays = promo.durationDays,
            usedCount = promo.usedCount,
            maxUses = promo.maxUses,
            expiresAtMs = promo.expiresAtMs,
            note = promo.note,
            finish = selectedFinish,
            isEn = isEn
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Minimalist top bar: finish swatches + close button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GiftCardFinish.entries.forEach { finish ->
                        val active = selectedFinish == finish
                        Box(
                            modifier = Modifier
                                .size(if (active) 26.dp else 22.dp)
                                .clip(CircleShape)
                                .background(Color(finish.swatchColor))
                                .border(
                                    width = if (active) 2.5.dp else 1.dp,
                                    color = if (active) Color.White else Color.White.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                                .clickable { selectedFinish = finish }
                        )
                    }
                    Text(
                        text = if (isEn) selectedFinish.labelEn else selectedFinish.labelVi,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = tr("Đóng", "Close"),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Floating Apple-style Gift Card image (WYSIWYG with shared PNG)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(900f / 1320f)
                    .shadow(22.dp, RoundedCornerShape(24.dp), clip = false),
                contentAlignment = Alignment.Center
            ) {
                if (cardBitmap != null) {
                    Image(
                        bitmap = cardBitmap.asImageBitmap(),
                        contentDescription = tr("Thẻ quà tặng Tally VIP ${promo.code}", "Tally VIP Gift Card ${promo.code}"),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color.White,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = tr("Không tạo được thẻ quà tặng.", "Unable to render Gift Card."),
                                fontSize = 12.sp,
                                color = Color(0xFF475569)
                            )
                        }
                    }
                }
            }

            // Crisp floating action bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cb?.setPrimaryClip(ClipData.newPlainText("Tally VIP Code", promo.code))
                        copied = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White.copy(alpha = 0.18f),
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (copied) tr("Đã chép", "Copied") else tr("Chép mã", "Copy code"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
                Button(
                    onClick = {
                        if (cardBitmap != null) {
                            QrCodeHelper.shareQrBitmap(
                                context = context,
                                bitmap = cardBitmap,
                                code = promo.code,
                                durationDays = promo.durationDays,
                                isEn = isEn
                            )
                        }
                    },
                    enabled = cardBitmap != null,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF15201B)
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1.15f)
                        .height(46.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = tr("Chia sẻ thẻ", "Share card"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun PromoRedeemDialog(
    code: String,
    isCloudVerified: Boolean,
    isBusy: Boolean,
    successMessage: String?,
    errorMessage: String?,
    onConfirmRedeem: () -> Unit,
    onDismiss: () -> Unit
) {
    val lang = LocalAppLanguage.current
    val isEn = lang.isEn

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 26.dp)
                .border(1.dp, Color(0xFFE2E4DE).copy(alpha = 0.7f), RoundedCornerShape(28.dp))
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = tr("Đóng", "Close"),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 22.dp, vertical = 26.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (!successMessage.isNullOrBlank()) Color(0xFFDCFCE7) else Color(0xFFE7F1E8)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (!successMessage.isNullOrBlank()) Icons.Rounded.CheckCircle else Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = if (!successMessage.isNullOrBlank()) Color(0xFF15803D) else Color(0xFF1F4D37),
                            modifier = Modifier.size(30.dp)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isEn) "TALLY VIP GIFT CARD" else "THẺ QUÀ TẶNG TALLY VIP",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (!successMessage.isNullOrBlank()) {
                                tr("Quy đổi thành công", "Redeemed!")
                            } else {
                                tr("Quy đổi mã quà tặng", "Redeem Gift Card")
                            },
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .border(1.dp, Color(0xFFDCE0D9).copy(alpha = 0.8f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = code,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    val bodyText = when {
                        !successMessage.isNullOrBlank() -> successMessage
                        !errorMessage.isNullOrBlank() -> errorMessage
                        !isCloudVerified -> tr(
                            "Vui lòng đăng nhập & xác minh email để quy đổi mã quà tặng này.",
                            "Please sign in and verify your email to redeem this gift card."
                        )
                        else -> tr(
                            "Chạm Quy đổi bên dưới để kích hoạt VIP ngay cho tài khoản của bạn.",
                            "Tap Redeem below to activate VIP instantly on your account."
                        )
                    }
                    val bodyColor = when {
                        !successMessage.isNullOrBlank() -> Color(0xFF15803D)
                        !errorMessage.isNullOrBlank() -> Color(0xFFB91C1C)
                        !isCloudVerified -> Color(0xFFB45309)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Text(
                        text = bodyText,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        fontWeight = if (!successMessage.isNullOrBlank() || !errorMessage.isNullOrBlank()) FontWeight.SemiBold else FontWeight.Normal,
                        color = bodyColor,
                        textAlign = TextAlign.Center
                    )

                    if (!successMessage.isNullOrBlank()) {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF1F4D37),
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(tr("Xong", "Done"), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Button(
                                onClick = onConfirmRedeem,
                                enabled = !isBusy && isCloudVerified,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF1F4D37),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(
                                    text = if (isBusy) tr("Đang quy đổi...", "Redeeming...") else tr("Quy đổi", "Redeem"),
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            TextButton(onClick = onDismiss) {
                                Text(
                                    text = tr("Để sau", "Not now"),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
