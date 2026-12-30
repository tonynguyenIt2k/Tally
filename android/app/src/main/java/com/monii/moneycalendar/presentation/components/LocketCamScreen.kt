package com.monii.moneycalendar.presentation.components

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.presentation.theme.ExpenseRedDark
import com.monii.moneycalendar.presentation.theme.ForestPrimary
import com.monii.moneycalendar.presentation.theme.IncomeGreenDark
import com.monii.moneycalendar.util.LocationExpenseResolver
import com.monii.moneycalendar.util.ResolvedLocationExpense
import com.monii.moneycalendar.util.TransactionLocationStore
import com.monii.moneycalendar.util.formatVnd
import com.monii.moneycalendar.util.parseVietnameseTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.UUID

/**
 * Full-screen Locket-inspired square camera using CameraX.
 *
 * - Supports runtime CAMERA permission requests & Settings fallback.
 * - Live 1:1 rounded viewfinder with Flash toggle, 1×/2× zoom, and Front/Rear switch.
 * - Instant square capture preview with optional Locket-style caption bar
 *   (e.g. "Cơm tấm 55k") when launched directly from the Calendar Camera FAB.
 */
@Composable
fun LocketCamScreen(
    selectedDate: LocalDate,
    onDismiss: () -> Unit,
    onPhotoSelected: (photoUri: String) -> Unit,
    onQuickSaveTransaction: ((Transaction) -> Unit)? = null
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission && !permissionRequestedOnce) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    var lensFacing by remember { mutableIntStateOf(CameraSelector.LENS_FACING_BACK) }
    var flashMode by remember { mutableIntStateOf(ImageCapture.FLASH_MODE_OFF) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var isCapturing by remember { mutableStateOf(false) }
    var showShutterFlash by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var capturedSavedUri by remember { mutableStateOf<String?>(null) }
    var captionText by remember { mutableStateOf("") }
    var nearbyVenue by remember { mutableStateOf<ResolvedLocationExpense?>(null) }

    // Silently resolve nearby venue while camera is open (when location permission is already granted)
    LaunchedEffect(Unit) {
        if (TransactionLocationStore.hasLocationPermission(context)) {
            val resolved = withContext(Dispatchers.IO) {
                val loc = TransactionLocationStore.getBestLocation(context, allowFreshRequest = true)
                    ?: return@withContext null
                LocationExpenseResolver.resolveBlocking(context, loc.latitude, loc.longitude)
            }
            if (resolved?.bestLabel != null) {
                nearbyVenue = resolved
            }
        }
    }

    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val bmp = loadSquareBitmapFromUri(context, uri)
            if (bmp != null) {
                capturedBitmap = bmp
                capturedSavedUri = null
                cameraError = null
            } else {
                cameraError = "Không đọc được ảnh từ thư viện."
            }
        }
    }

    LaunchedEffect(showShutterFlash) {
        if (showShutterFlash) {
            delay(130)
            showShutterFlash = false
        }
    }

    LaunchedEffect(zoomRatio, boundCamera) {
        runCatching { boundCamera?.cameraControl?.setZoomRatio(zoomRatio) }
    }

    // Bind CameraX whenever permission is granted and we are in live preview mode
    DisposableEffect(hasCameraPermission, lensFacing, flashMode, capturedBitmap == null) {
        if (!hasCameraPermission || capturedBitmap != null) {
            return@DisposableEffect onDispose { }
        }

        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)
        var providerRef: ProcessCameraProvider? = null

        cameraProviderFuture.addListener({
            runCatching {
                val cameraProvider = cameraProviderFuture.get()
                providerRef = cameraProvider
                cameraProvider.unbindAll()

                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setFlashMode(flashMode)
                    .build()

                val selector = CameraSelector.Builder()
                    .requireLensFacing(lensFacing)
                    .build()

                val actualSelector = if (cameraProvider.hasCamera(selector)) {
                    selector
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }

                val cam = cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    actualSelector,
                    preview,
                    capture
                )
                boundCamera = cam
                imageCapture = capture
                cameraError = null
                runCatching { cam.cameraControl.setZoomRatio(zoomRatio) }
            }.onFailure { err ->
                cameraError = "Không khởi động được camera: ${err.localizedMessage ?: "Thiết bị không hỗ trợ."}"
            }
        }, executor)

        onDispose {
            runCatching { providerRef?.unbindAll() }
            boundCamera = null
        }
    }

    val parsedCaption = remember(captionText) { parseVietnameseTransaction(captionText) }
    val shutterScale by animateFloatAsState(
        targetValue = if (isCapturing) 0.86f else 1f,
        label = "shutter_scale"
    )

    val persistCurrentPhoto: () -> String? = {
        capturedSavedUri ?: capturedBitmap?.let { bmp ->
            saveSquareReceiptBitmap(context, bmp).also { capturedSavedUri = it }
        }
    }

    val triggerCapture: () -> Unit = {
        val capture = imageCapture
        if (capture != null && !isCapturing) {
            isCapturing = true
            showShutterFlash = true
            capture.flashMode = flashMode
            capture.takePicture(
                ContextCompat.getMainExecutor(context),
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(imageProxy: ImageProxy) {
                        val bmp = runCatching {
                            imageProxyToSquareBitmap(
                                imageProxy = imageProxy,
                                mirrorHorizontally = (lensFacing == CameraSelector.LENS_FACING_FRONT)
                            )
                        }.getOrNull()
                        imageProxy.close()
                        isCapturing = false
                        if (bmp != null) {
                            capturedBitmap = bmp
                            capturedSavedUri = null
                            cameraError = null
                        } else {
                            cameraError = "Không xử lý được ảnh vừa chụp. Thử lại nhé."
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        isCapturing = false
                        cameraError = "Chụp ảnh thất bại: ${exception.message ?: "Thử lại sau."}"
                    }
                }
            )
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val dialogView = LocalView.current
        SideEffect {
            runCatching {
                val window = (dialogView.parent as? DialogWindowProvider)?.window
                if (window != null) {
                    WindowCompat.setDecorFitsSystemWindows(window, false)
                    val insetsCtrl = WindowCompat.getInsetsController(window, dialogView)
                    insetsCtrl.isAppearanceLightStatusBars = false
                    insetsCtrl.isAppearanceLightNavigationBars = false
                }
            }
        }

        // Guard against Dialog windows on HyperOS/Xiaomi reporting 0dp systemBar insets
        val statusTopInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val navBottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val safeTopPadding = maxOf(statusTopInset, 12.dp) + 8.dp
        val safeBottomPadding = maxOf(navBottomInset, 28.dp) + 12.dp

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0A100D))
                .imePadding()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .padding(top = safeTopPadding, bottom = safeBottomPadding),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Locket-style header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Flash toggle button
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(enabled = capturedBitmap == null) {
                                flashMode = when (flashMode) {
                                    ImageCapture.FLASH_MODE_OFF -> ImageCapture.FLASH_MODE_ON
                                    ImageCapture.FLASH_MODE_ON -> ImageCapture.FLASH_MODE_AUTO
                                    else -> ImageCapture.FLASH_MODE_OFF
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (flashMode) {
                                ImageCapture.FLASH_MODE_ON -> Icons.Rounded.FlashOn
                                ImageCapture.FLASH_MODE_AUTO -> Icons.Rounded.FlashAuto
                                else -> Icons.Rounded.FlashOff
                            },
                            contentDescription = "Đèn flash",
                            tint = if (flashMode == ImageCapture.FLASH_MODE_OFF) Color.White else Color(0xFFF6D16C),
                            modifier = Modifier.size(21.dp)
                        )
                    }

                    // Date / Tally Cam badge
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF8ED19C))
                        )
                        Text(
                            text = "Tally Cam · ${selectedDate.dayOfMonth}/${selectedDate.monthValue}",
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    // Close button
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Đóng camera",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                // Center iconic Locket 1:1 rounded square frame
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(42.dp))
                            .background(Color(0xFF16211B))
                            .border(
                                width = 2.dp,
                                color = if (capturedBitmap != null) Color(0xFFF6D16C).copy(alpha = 0.65f)
                                else Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(42.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        val previewBitmap = capturedBitmap
                        when {
                            previewBitmap != null -> {
                                Image(
                                    bitmap = previewBitmap.asImageBitmap(),
                                    contentDescription = "Ảnh vừa chụp",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Bottom gradient + Locket-style caption pill when quick-save mode is active
                                if (onQuickSaveTransaction != null) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .align(Alignment.BottomCenter)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                                )
                                            )
                                            .padding(horizontal = 16.dp, vertical = 14.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(CircleShape)
                                                .background(Color.Black.copy(alpha = 0.56f))
                                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                                .padding(horizontal = 16.dp, vertical = 11.dp)
                                        ) {
                                            if (captionText.isEmpty()) {
                                                Text(
                                                    text = "Thêm chú thích (VD: Cơm tấm 55k)...",
                                                    color = Color.White.copy(alpha = 0.65f),
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            BasicTextField(
                                                value = captionText,
                                                onValueChange = { captionText = it },
                                                singleLine = true,
                                                cursorBrush = SolidColor(Color(0xFFF6D16C)),
                                                textStyle = TextStyle(
                                                    color = Color.White,
                                                    fontSize = 13.5.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                    }
                                }
                            }

                            hasCameraPermission -> {
                                AndroidView(
                                    factory = { previewView },
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Zoom pill (1x / 2x)
                                Row(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(bottom = 14.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.45f))
                                        .padding(horizontal = 4.dp, vertical = 3.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    listOf(1f to "1×", 2f to "2×").forEach { (ratio, label) ->
                                        val active = zoomRatio == ratio
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(if (active) Color(0xFFF6D16C) else Color.Transparent)
                                                .clickable { zoomRatio = ratio }
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Text(
                                                text = label,
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (active) Color(0xFF1A251E) else Color.White
                                            )
                                        }
                                    }
                                }

                                // Shutter white flash feedback
                                if (showShutterFlash) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color.White.copy(alpha = 0.85f))
                                    )
                                }
                            }

                            else -> {
                                // Clean permission prompt inside the square frame
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF23382C)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            Icons.Rounded.CameraAlt,
                                            contentDescription = null,
                                            tint = Color(0xFF9EE0AC),
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Text(
                                        text = "Cho phép truy cập Camera",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color.White,
                                        textAlign = TextAlign.Center
                                    )
                                    Text(
                                        text = "Chụp nhanh bữa ăn & hóa đơn để gắn thẳng vào lịch chi tiêu.",
                                        fontSize = 12.5.sp,
                                        color = Color(0xFFB5C7BC),
                                        textAlign = TextAlign.Center
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFFF6D16C),
                                                contentColor = Color(0xFF19241D)
                                            ),
                                            shape = CircleShape
                                        ) {
                                            Text("Cấp quyền", fontWeight = FontWeight.ExtraBold, fontSize = 12.5.sp)
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                                    data = Uri.fromParts("package", context.packageName, null)
                                                }
                                                runCatching { context.startActivity(intent) }
                                            },
                                            shape = CircleShape
                                        ) {
                                            Text("Cài đặt", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Live parsed preview chip under captured square photo
                    if (capturedBitmap != null && onQuickSaveTransaction != null) {
                        if (parsedCaption != null) {
                            val smartCategory = if (parsedCaption.category == TransactionCategory.OTHER &&
                                nearbyVenue?.isHighConfidenceVenue == true
                            ) {
                                nearbyVenue?.inferredCategory ?: parsedCaption.category
                            } else parsedCaption.category
                            val smartTitle = if (parsedCaption.title.equals("Khác", ignoreCase = true) &&
                                !nearbyVenue?.placeName.isNullOrBlank()
                            ) {
                                nearbyVenue?.placeName ?: parsedCaption.title
                            } else parsedCaption.title

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(Color(0xFF1E3226))
                                        .border(1.dp, Color(0xFF3A624A), CircleShape)
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${smartCategory.labelVi} · $smartTitle",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFE5F4E9)
                                    )
                                    Text(
                                        text = "${if (parsedCaption.type == TransactionType.EXPENSE) "-" else "+"}${formatVnd(parsedCaption.amountVnd)}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (parsedCaption.type == TransactionType.EXPENSE) ExpenseRedDark else IncomeGreenDark
                                    )
                                }
                                nearbyVenue?.bestLabel?.let { place ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocationOn,
                                            contentDescription = null,
                                            tint = Color(0xFFF6D16C),
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = place,
                                            fontSize = 11.sp,
                                            color = Color(0xFFBFD4C7),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Gõ kèm số tiền (VD: Phở bò 50k) để lưu thẳng lên lịch, hoặc bấm Dùng ảnh.",
                                    fontSize = 11.5.sp,
                                    color = Color(0xFF9EB5A7),
                                    textAlign = TextAlign.Center
                                )
                                nearbyVenue?.bestLabel?.let { place ->
                                    Text(
                                        text = "Vị trí hiện tại: $place",
                                        fontSize = 10.5.sp,
                                        color = Color(0xFFF6D16C)
                                    )
                                }
                            }
                        }
                    } else if (!cameraError.isNullOrBlank()) {
                        Text(
                            text = cameraError ?: "",
                            fontSize = 12.sp,
                            color = Color(0xFFFCA5A5),
                            textAlign = TextAlign.Center
                        )
                    } else {
                        Text(
                            text = if (capturedBitmap != null) "Ảnh đã sẵn sàng để lưu lên lịch"
                            else "Chụp nhanh · Lưu thẳng vào ô ngày",
                            fontSize = 12.sp,
                            color = Color(0xFF9CB2A5)
                        )
                    }
                    }
                }

                // Bottom Locket-style controls
                if (capturedBitmap == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Gallery picker
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.13f))
                                .clickable { galleryLauncher.launch("image/*") },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.PhotoLibrary,
                                contentDescription = "Chọn từ thư viện",
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // Iconic Locket Shutter Button (amber-gold ring + crisp white inner circle)
                        Box(
                            modifier = Modifier
                                .size(80.dp)
                                .graphicsLayer {
                                    scaleX = shutterScale
                                    scaleY = shutterScale
                                }
                                .clip(CircleShape)
                                .border(4.5.dp, Color(0xFFF6D16C), CircleShape)
                                .padding(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (hasCameraPermission) Color.White else Color.White.copy(alpha = 0.35f)
                                )
                                .clickable {
                                    if (hasCameraPermission) triggerCapture()
                                    else permissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                        )

                        // Flip camera (Front / Rear)
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.13f))
                                .clickable(enabled = hasCameraPermission) {
                                    lensFacing = if (lensFacing == CameraSelector.LENS_FACING_BACK) {
                                        CameraSelector.LENS_FACING_FRONT
                                    } else {
                                        CameraSelector.LENS_FACING_BACK
                                    }
                                    zoomRatio = 1f
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Cameraswitch,
                                contentDescription = "Đổi camera trước sau",
                                tint = Color.White,
                                modifier = Modifier.size(25.dp)
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Retake
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f))
                                .clickable {
                                    capturedBitmap = null
                                    capturedSavedUri = null
                                    cameraError = null
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Chụp lại",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        // Primary Confirm / Save Button
                        Button(
                            onClick = {
                                val saved = persistCurrentPhoto()
                                if (saved == null) {
                                    cameraError = "Không lưu được ảnh vào bộ nhớ máy."
                                } else if (onQuickSaveTransaction != null && parsedCaption != null) {
                                    val venue = nearbyVenue
                                    val useVenueCategory = parsedCaption.type == TransactionType.EXPENSE &&
                                        parsedCaption.category == TransactionCategory.OTHER &&
                                        venue?.isHighConfidenceVenue == true
                                    val finalCategory = if (useVenueCategory) {
                                        venue?.inferredCategory ?: parsedCaption.category
                                    } else parsedCaption.category
                                    val finalTitle = if (parsedCaption.title.equals("Khác", ignoreCase = true) &&
                                        !venue?.placeName.isNullOrBlank()
                                    ) {
                                        venue?.placeName ?: parsedCaption.title
                                    } else if (parsedCaption.title.equals("Khác", ignoreCase = true) && useVenueCategory) {
                                        finalCategory.labelVi
                                    } else parsedCaption.title
                                    val finalNote = if (!venue?.bestLabel.isNullOrBlank()) {
                                        "Chụp nhanh Tally Cam · ${venue?.bestLabel}"
                                    } else "Chụp nhanh Tally Cam"
                                    onQuickSaveTransaction(
                                        Transaction(
                                            id = UUID.randomUUID().toString(),
                                            title = finalTitle.take(60),
                                            amountVnd = parsedCaption.amountVnd,
                                            type = parsedCaption.type,
                                            category = finalCategory,
                                            date = selectedDate,
                                            note = finalNote,
                                            photoUri = saved
                                        )
                                    )
                                } else {
                                    onPhotoSelected(saved)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (onQuickSaveTransaction != null && parsedCaption != null)
                                    Color(0xFFF6D16C) else ForestPrimary,
                                contentColor = if (onQuickSaveTransaction != null && parsedCaption != null)
                                    Color(0xFF1A251E) else Color.White
                            ),
                            shape = CircleShape,
                            modifier = Modifier.height(54.dp).widthIn(min = 160.dp)
                        ) {
                            Icon(
                                if (onQuickSaveTransaction != null && parsedCaption != null)
                                    Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (onQuickSaveTransaction != null && parsedCaption != null)
                                    "Lưu lên lịch" else "Dùng ảnh này",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }

                        // Open full form with photo attached (when in quick-save mode)
                        if (onQuickSaveTransaction != null) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable {
                                        val saved = persistCurrentPhoto()
                                        if (saved != null) onPhotoSelected(saved)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    Icons.Rounded.Edit,
                                    contentDescription = "Mở form đầy đủ",
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.size(54.dp))
                        }
                    }
                }
            }
        }
    }
}

private fun imageProxyToSquareBitmap(imageProxy: ImageProxy, mirrorHorizontally: Boolean): Bitmap {
    val raw = runCatching {
        val plane = imageProxy.planes.firstOrNull()
        if (plane != null) {
            val buffer = plane.buffer
            val bytes = ByteArray(buffer.remaining())
            buffer.rewind()
            buffer.get(bytes)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } else {
            null
        }
    }.getOrNull() ?: imageProxy.toBitmap()

    val rotation = imageProxy.imageInfo.rotationDegrees.toFloat()
    val matrix = Matrix().apply {
        if (rotation != 0f) postRotate(rotation)
        if (mirrorHorizontally) postScale(-1f, 1f)
    }
    val oriented = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    return cropCenterSquareAndScale(oriented, targetSize = 1080)
}

private fun loadSquareBitmapFromUri(context: Context, uri: Uri): Bitmap? = runCatching {
    context.contentResolver.openInputStream(uri)?.use { stream ->
        val decoded = BitmapFactory.decodeStream(stream) ?: return@runCatching null
        cropCenterSquareAndScale(decoded, targetSize = 1080)
    }
}.getOrNull()

private fun cropCenterSquareAndScale(src: Bitmap, targetSize: Int): Bitmap {
    val size = minOf(src.width, src.height)
    val x = (src.width - size) / 2
    val y = (src.height - size) / 2
    val squared = Bitmap.createBitmap(src, x, y, size, size)
    return if (size > targetSize) {
        Bitmap.createScaledBitmap(squared, targetSize, targetSize, true)
    } else {
        squared
    }
}

private fun saveSquareReceiptBitmap(context: Context, bitmap: Bitmap): String? = runCatching {
    val dir = File(context.filesDir, "receipts").apply { mkdirs() }
    val file = File(dir, "locket_${System.currentTimeMillis()}.jpg")
    FileOutputStream(file).use { out ->
        bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out)
    }
    Uri.fromFile(file).toString()
}.getOrNull()
