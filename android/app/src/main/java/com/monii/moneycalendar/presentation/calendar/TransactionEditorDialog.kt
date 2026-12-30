package com.monii.moneycalendar.presentation.calendar

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.util.categoryEmoji
import com.monii.moneycalendar.util.formatFullDate
import com.monii.moneycalendar.util.formatVnd
import com.monii.moneycalendar.util.parseVietnameseTransaction
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate
import java.util.UUID

enum class QuickAddMode {
    MANUAL,
    VOICE,
    CAMERA
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorSheet(
    initialDate: LocalDate,
    initialMode: QuickAddMode,
    onDismiss: () -> Unit,
    onSave: (Transaction) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var date by remember { mutableStateOf(initialDate) }
    var category by remember { mutableStateOf(TransactionCategory.FOOD) }
    var voiceInput by remember { mutableStateOf("") }
    var voiceHint by remember { mutableStateOf<String?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var savedPhotoUri by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val applyParsedText: (String) -> Unit = { spoken ->
        voiceInput = spoken
        val parsed = parseVietnameseTransaction(spoken)
        if (parsed != null) {
            title = parsed.title
            amountText = parsed.amountVnd.toString()
            type = parsed.type
            category = parsed.category
            voiceHint = "Đã nhận diện: ${parsed.title} · ${formatVnd(parsed.amountVnd)}"
            errorMessage = null
        } else {
            voiceHint = "Chưa tách được số tiền. Ví dụ: \"Cà phê 35k\""
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val best = matches?.firstOrNull()
            if (!best.isNullOrBlank()) {
                applyParsedText(best)
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            previewBitmap = bitmap
            savedPhotoUri = saveReceiptBitmap(context, bitmap)
            if (title.isBlank()) title = "Hóa đơn chụp nhanh"
            errorMessage = null
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            savedPhotoUri = uri.toString()
            if (title.isBlank()) title = "Ảnh hóa đơn"
        }
    }

    val launchVoice: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Nói ví dụ: Cà phê 35 nghìn")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            voiceHint = "Thiết bị chưa có nhận diện giọng nói. Bạn hãy nhập câu bên dưới."
        } catch (_: SecurityException) {
            voiceHint = "Chưa cấp quyền micro. Bạn hãy nhập câu bên dưới."
        }
    }

    val launchCamera: () -> Unit = {
        try {
            cameraLauncher.launch(null)
        } catch (_: ActivityNotFoundException) {
            errorMessage = "Không mở được camera. Bạn có thể chọn ảnh từ thư viện."
        } catch (_: SecurityException) {
            errorMessage = "Chưa cấp quyền camera. Bạn có thể chọn ảnh từ thư viện."
        }
    }

    LaunchedEffect(initialMode) {
        when (initialMode) {
            QuickAddMode.VOICE -> launchVoice()
            QuickAddMode.CAMERA -> launchCamera()
            QuickAddMode.MANUAL -> Unit
        }
    }

    val expenseCategories = remember {
        listOf(
            TransactionCategory.FOOD,
            TransactionCategory.DRINK,
            TransactionCategory.TRANSPORT,
            TransactionCategory.SHOPPING,
            TransactionCategory.HOUSING,
            TransactionCategory.ENTERTAINMENT,
            TransactionCategory.HEALTH,
            TransactionCategory.OTHER
        )
    }
    val incomeCategories = remember {
        listOf(
            TransactionCategory.SALARY,
            TransactionCategory.BONUS,
            TransactionCategory.OTHER
        )
    }
    val visibleCategories = if (type == TransactionType.EXPENSE) expenseCategories else incomeCategories

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when (initialMode) {
                        QuickAddMode.VOICE -> "Ghi nhanh bằng giọng nói"
                        QuickAddMode.CAMERA -> "Chụp hóa đơn & ghi chi"
                        QuickAddMode.MANUAL -> "Thêm giao dịch mới"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng")
                }
            }

            // Voice quick-parser panel
            if (initialMode == QuickAddMode.VOICE) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = voiceInput,
                            onValueChange = { voiceInput = it },
                            label = { Text("Nói hoặc nhập: VD \"Cà phê 35k\"") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(onClick = launchVoice) {
                                    Icon(Icons.Rounded.Mic, contentDescription = "Thu âm", tint = MaterialTheme.colorScheme.primary)
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { applyParsedText(voiceInput) },
                                enabled = voiceInput.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Phân tích câu")
                            }
                            OutlinedButton(
                                onClick = launchVoice,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Nói lại")
                            }
                        }
                        if (!voiceHint.isNullOrBlank()) {
                            Text(
                                text = voiceHint ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Camera / receipt preview panel
            if (initialMode == QuickAddMode.CAMERA || savedPhotoUri != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (previewBitmap != null) {
                            Image(
                                bitmap = previewBitmap!!.asImageBitmap(),
                                contentDescription = "Ảnh hóa đơn",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else if (savedPhotoUri != null) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Đã đính kèm ảnh hóa đơn", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = launchCamera,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Chụp ảnh")
                            }
                            OutlinedButton(
                                onClick = { galleryLauncher.launch("image/*") },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Thư viện")
                            }
                        }
                    }
                }
            }

            // Type segmented toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                TypeSegmentButton(
                    label = "Chi tiêu",
                    selected = type == TransactionType.EXPENSE,
                    activeColor = MaterialTheme.colorScheme.error,
                    onClick = {
                        type = TransactionType.EXPENSE
                        if (category == TransactionCategory.SALARY || category == TransactionCategory.BONUS) {
                            category = TransactionCategory.FOOD
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                TypeSegmentButton(
                    label = "Thu nhập",
                    selected = type == TransactionType.INCOME,
                    activeColor = MaterialTheme.colorScheme.primary,
                    onClick = {
                        type = TransactionType.INCOME
                        category = TransactionCategory.SALARY
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            // Amount input + quick chips
            OutlinedTextField(
                value = amountText,
                onValueChange = { input -> amountText = input.filter { it.isDigit() } },
                label = { Text("Số tiền (₫)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                supportingText = {
                    val parsed = amountText.toLongOrNull() ?: 0L
                    if (parsed > 0L) Text(formatVnd(parsed), fontWeight = FontWeight.Bold)
                }
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(35_000L to "35k", 50_000L to "50k", 100_000L to "100k", 200_000L to "200k", 500_000L to "500k", 1_000_000L to "1M").forEach { (amt, label) ->
                    AssistChip(
                        onClick = { amountText = amt.toString() },
                        label = { Text(label, fontWeight = FontWeight.Bold) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Nội dung giao dịch") },
                placeholder = { Text("VD: Phở bò, Tiền điện, Lương...") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            // Date selector row
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { date = date.minusDays(1) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Ngày trước")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(formatFullDate(date), style = MaterialTheme.typography.titleMedium)
                    }
                    IconButton(onClick = { date = date.plusDays(1) }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Ngày sau")
                    }
                }
            }

            // Category chips
            Text("Danh mục", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                visibleCategories.forEach { cat ->
                    val selected = category == cat
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (selected) 1.5.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { category = cat }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(categoryEmoji(cat), fontSize = 14.sp)
                            Text(
                                text = cat.labelVi,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Ghi chú (tùy chọn)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage ?: "",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    val finalTitle = title.trim().ifBlank { category.labelVi }
                    if (amount <= 0L) {
                        errorMessage = "Vui lòng nhập số tiền lớn hơn 0."
                        return@Button
                    }
                    onSave(
                        Transaction(
                            id = UUID.randomUUID().toString(),
                            title = finalTitle,
                            amountVnd = amount,
                            type = type,
                            category = category,
                            date = date,
                            note = note.trim().ifBlank { null },
                            photoUri = savedPhotoUri,
                            isBillPayment = category == TransactionCategory.HOUSING
                        )
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Lưu giao dịch", fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TypeSegmentButton(
    label: String,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

private fun saveReceiptBitmap(context: Context, bitmap: Bitmap): String? {
    return runCatching {
        val dir = File(context.filesDir, "receipts").apply { mkdirs() }
        val file = File(dir, "receipt_${System.currentTimeMillis()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
        }
        Uri.fromFile(file).toString()
    }.getOrNull()
}
