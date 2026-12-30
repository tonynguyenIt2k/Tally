package com.monii.moneycalendar.presentation.components

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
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
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.LocationExpenseResolver
import com.monii.moneycalendar.util.PhotoStorageManager
import com.monii.moneycalendar.util.TransactionLocationStore
import com.monii.moneycalendar.util.formatFullDate
import com.monii.moneycalendar.util.formatVnd
import com.monii.moneycalendar.util.parseVietnameseTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PreviewSheetContainer(
    title: String,
    subtitle: String? = null,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDarkTheme) Color(0xFF161F1B) else Color(0xFFFAFDF9),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 10.dp, bottom = 6.dp)
                    .width(40.dp)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(if (isDarkTheme) Color(0xFF3A4D43) else Color(0xFFC8D5C9))
            )
        }
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isDarkTheme) Color(0xFF23302A) else Color(0xFFEDF3ED))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Đóng", modifier = Modifier.size(16.dp))
                }
            }
            HorizontalDivider(color = if (isDarkTheme) Color(0xFF24322B) else Color(0xFFECF2EC))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content
            )
        }
    }
}

/**
 * Reusable horizontal swipe row for transactions:
 * - Swipe RIGHT to reveal / trigger "Sửa" (forest green)
 * - Swipe LEFT to reveal / trigger "Xóa" (crimson red)
 * - Tap the row directly to open Edit when closed, or snap shut when open.
 */
@Composable
fun SwipeableTransactionRow(
    keyId: String,
    isDarkTheme: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    cornerRadiusDp: Int = 18,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val revealPx = with(density) { 82.dp.toPx() }
    val snapThresholdPx = with(density) { 38.dp.toPx() }
    val quickEditThresholdPx = with(density) { 142.dp.toPx() }
    val quickDeleteThresholdPx = with(density) { 156.dp.toPx() }
    val maxDragPx = with(density) { 176.dp.toPx() }

    val offsetX = remember(keyId) { Animatable(0f) }
    val shape = RoundedCornerShape(cornerRadiusDp.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .clipToBounds()
    ) {
        // Background action layer — only draw active side so edges never bleed at rest
        if (offsetX.value > 1f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(ForestPrimary)
                    .clickable {
                        scope.launch {
                            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                            onEdit()
                        }
                    }
                    .padding(start = 20.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Chỉnh sửa",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Sửa",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
            }
        } else if (offsetX.value < -1f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFFC93D3D))
                    .clickable {
                        scope.launch {
                            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                            onDelete()
                        }
                    }
                    .padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Xóa",
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Xóa",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Foreground draggable content card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .draggable(
                    orientation = Orientation.Horizontal,
                    state = rememberDraggableState { delta ->
                        scope.launch {
                            val next = (offsetX.value + delta).coerceIn(-maxDragPx, maxDragPx)
                            offsetX.snapTo(next)
                        }
                    },
                    onDragStopped = {
                        val cur = offsetX.value
                        scope.launch {
                            when {
                                cur >= quickEditThresholdPx -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMedium))
                                    onEdit()
                                }
                                cur >= snapThresholdPx -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    offsetX.animateTo(revealPx, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                                cur <= -quickDeleteThresholdPx -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    offsetX.animateTo(-maxDragPx, spring(stiffness = Spring.StiffnessMedium))
                                    onDelete()
                                }
                                cur <= -snapThresholdPx -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    offsetX.animateTo(-revealPx, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                                else -> {
                                    offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                                }
                            }
                        }
                    }
                )
                .clickable {
                    scope.launch {
                        if (kotlin.math.abs(offsetX.value) > 6f) {
                            offsetX.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow))
                        } else {
                            onEdit()
                        }
                    }
                }
        ) {
            content()
        }
    }
}

@Composable
fun DayDetailSheet(
    date: LocalDate,
    transactions: List<Transaction>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onDeleteTx: (String) -> Unit,
    onAddForDay: (LocalDate) -> Unit,
    onEditTx: (Transaction) -> Unit = {}
) {
    val context = LocalContext.current
    val dayExpense = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amountVnd }
    val dayIncome = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amountVnd }
    val expenseColor = if (isDarkTheme) ExpenseRedDark else ExpenseRed
    val incomeColor = if (isDarkTheme) IncomeGreenDark else IncomeGreen
    val borderColor = if (isDarkTheme) Color(0xFF2A3932) else Color(0xFFECF2EC)
    val metaMap = remember(transactions) { TransactionLocationStore.getAllMeta(context) }

    PreviewSheetContainer(
        title = "Ngày ${date.dayOfMonth}/${date.monthValue}/${date.year}",
        subtitle = "Chi -${formatVnd(dayExpense)} · Thu +${formatVnd(dayIncome)}",
        isDarkTheme = isDarkTheme,
        onDismiss = onDismiss
    ) {
        if (transactions.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, borderColor, RoundedCornerShape(18.dp))
                    .padding(vertical = 28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Chưa có giao dịch nào trong ngày này.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Vuốt phải để sửa · Vuốt trái để xoá",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Chạm để chỉnh sửa",
                    fontSize = 10.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }

            transactions.forEach { tx ->
                val isExp = tx.type == TransactionType.EXPENSE
                val locMeta = metaMap[tx.id]
                val combinedAddress = buildList {
                    locMeta?.placeName?.takeIf { it.isNotBlank() }?.let { add(it) }
                    locMeta?.fullAddress?.takeIf { addr ->
                        addr.isNotBlank() && none { it.equals(addr, ignoreCase = true) || addr.contains(it, ignoreCase = true) }
                    }?.let { add(it) }
                }.joinToString(" · ").takeIf { it.isNotBlank() } ?: locMeta?.displayPlace
                val placeLabel = combinedAddress?.takeIf {
                    !it.equals(tx.note, ignoreCase = true) &&
                        !(tx.note?.contains(it, ignoreCase = true) == true)
                }

                SwipeableTransactionRow(
                    keyId = tx.id,
                    isDarkTheme = isDarkTheme,
                    onEdit = { onEditTx(tx) },
                    onDelete = { onDeleteTx(tx.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isDarkTheme) Color(0xFF1E2924) else Color.White)
                            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!tx.photoUri.isNullOrBlank()) {
                            MealPhotoArtwork(
                                photoUri = tx.photoUri,
                                contentDescription = tx.title,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(categorySoftBg(tx.category.name)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = tx.category.labelVi.take(2).uppercase(),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = categoryColor(tx.category.name)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                tx.title,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val metaText = buildList {
                                add(tx.category.labelVi)
                                if (!placeLabel.isNullOrBlank()) add(placeLabel)
                                else if (!tx.note.isNullOrBlank()) add(tx.note)
                            }.joinToString(" · ")
                            Text(
                                metaText,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${if (isExp) "-" else "+"}${formatVnd(tx.amountVnd)}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (isExp) expenseColor else incomeColor
                            )
                            if (locMeta?.latitude != null) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocationOn,
                                        contentDescription = null,
                                        tint = Color(0xFF5B6AE6),
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Text(
                                        text = locMeta.timeText ?: "GPS",
                                        fontSize = 9.5.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = { onAddForDay(date) },
            colors = ButtonDefaults.buttonColors(containerColor = ForestPrimary, contentColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Thêm giao dịch ngày ${date.dayOfMonth}", fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun AddTransactionSheet(
    defaultDate: LocalDate,
    openPhotoMode: Boolean,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSave: (Transaction) -> Unit,
    initialPhotoUri: String? = null,
    editingTransaction: Transaction? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isEditing = editingTransaction != null

    val initialPreset = remember(editingTransaction?.photoUri) {
        val uri = editingTransaction?.photoUri
        if (uri != null && uri.startsWith("preset:")) uri.removePrefix("preset:") else null
    }
    val initialRealPhoto = remember(initialPhotoUri, editingTransaction?.photoUri) {
        initialPhotoUri ?: editingTransaction?.photoUri?.takeIf { !it.startsWith("preset:") }
    }

    var type by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.type ?: TransactionType.EXPENSE)
    }
    var amountText by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.amountVnd?.toString().orEmpty())
    }
    var date by remember(editingTransaction?.id, defaultDate) {
        mutableStateOf(editingTransaction?.date ?: defaultDate)
    }
    var title by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.title.orEmpty())
    }
    var category by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.category ?: TransactionCategory.FOOD)
    }
    var note by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.note.orEmpty())
    }
    var selectedPreset by remember(editingTransaction?.id) { mutableStateOf(initialPreset) }
    var realPhotoUri by remember(initialPhotoUri, editingTransaction?.id) { mutableStateOf(initialRealPhoto) }
    var showLocketCam by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var existingMeta by remember(editingTransaction?.id) {
        mutableStateOf(editingTransaction?.let { TransactionLocationStore.getMeta(context, it.id) })
    }
    var isResolvingLocation by remember { mutableStateOf(false) }
    var locationHint by remember { mutableStateOf<String?>(null) }

    val locPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            scope.launch {
                isResolvingLocation = true
                locationHint = null
                val loc = withContext(Dispatchers.IO) {
                    TransactionLocationStore.getBestLocation(context, allowFreshRequest = true)
                }
                if (loc != null) {
                    val resolved = withContext(Dispatchers.IO) {
                        LocationExpenseResolver.resolveBlocking(context, loc.latitude, loc.longitude)
                    }
                    val label = listOfNotNull(
                        resolved.placeName?.takeIf { it.isNotBlank() },
                        resolved.exactAddress?.takeIf { addr ->
                            addr.isNotBlank() && (resolved.placeName.isNullOrBlank() || !addr.contains(resolved.placeName, ignoreCase = true))
                        }
                    ).joinToString(" · ").takeIf { it.isNotBlank() } ?: resolved.bestLabel
                    if (!label.isNullOrBlank()) {
                        locationHint = label
                        if (title.isBlank() && !resolved.placeName.isNullOrBlank()) {
                            title = resolved.placeName
                        }
                        if (resolved.isHighConfidenceVenue && resolved.inferredCategory != null) {
                            category = resolved.inferredCategory
                        }
                        if (note.isBlank() || note.startsWith("Chụp nhanh")) {
                            note = if (note.isBlank()) label else "$note · $label"
                        }
                        editingTransaction?.let { tx ->
                            val updatedMeta = withContext(Dispatchers.IO) {
                                TransactionLocationStore.captureAndSaveForTransaction(
                                    context = context,
                                    txId = tx.id,
                                    fallbackPlace = label,
                                    locationOverride = loc
                                )
                            }
                            existingMeta = updatedMeta
                        }
                    } else {
                        locationHint = "Đã lấy GPS (${String.format("%.4f, %.4f", loc.latitude, loc.longitude)})"
                    }
                } else {
                    locationHint = "Chưa lấy được GPS. Hãy bật Vị trí trên máy."
                }
                isResolvingLocation = false
            }
        } else {
            locationHint = "Chưa cấp quyền vị trí."
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    PhotoStorageManager.importFromGalleryUri(context, uri)
                }
                if (saved != null) {
                    realPhotoUri = saved
                    selectedPreset = null
                    errorMsg = null
                } else {
                    realPhotoUri = uri.toString()
                    selectedPreset = null
                }
            }
        }
    }

    if (showLocketCam) {
        LocketCamScreen(
            selectedDate = date,
            onDismiss = { showLocketCam = false },
            onPhotoSelected = { uri ->
                realPhotoUri = uri
                selectedPreset = null
                errorMsg = null
                showLocketCam = false
            }
        )
    }

    val categories = remember(type) {
        if (type == TransactionType.INCOME) {
            listOf(TransactionCategory.SALARY, TransactionCategory.BONUS, TransactionCategory.OTHER)
        } else {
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
    }

    PreviewSheetContainer(
        title = when {
            isEditing -> "Chỉnh sửa giao dịch"
            openPhotoMode -> "Chụp / Ghi nhanh có ảnh"
            else -> "Thêm giao dịch mới"
        },
        subtitle = "Ngày ${formatFullDate(date)}",
        isDarkTheme = isDarkTheme,
        onDismiss = onDismiss
    ) {
        // Expense / Income segmented toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (isDarkTheme) Color(0xFF222F29) else Color(0xFFEBF2EB))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            listOf(TransactionType.EXPENSE to "Chi tiêu", TransactionType.INCOME to "Thu nhập").forEach { (t, lbl) ->
                val active = type == t
                val activeColor = if (t == TransactionType.EXPENSE) {
                    if (isDarkTheme) ExpenseRedDark else ExpenseRed
                } else {
                    if (isDarkTheme) IncomeGreenDark else IncomeGreen
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) (if (isDarkTheme) Color(0xFF31423A) else Color.White) else Color.Transparent)
                        .clickable {
                            type = t
                            category = if (t == TransactionType.INCOME) TransactionCategory.SALARY else TransactionCategory.FOOD
                        }
                        .padding(vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(lbl, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = if (active) activeColor else Color(0xFF6A7C72))
                }
            }
        }

        // Amount & Date row
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                label = { Text("Số tiền (VD: 55000)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1.1f)
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .weight(0.9f)
                    .padding(top = 8.dp)
                    .height(54.dp)
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { date = date.minusDays(1) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Text("${date.dayOfMonth}/${date.monthValue}", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { date = date.plusDays(1) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Nội dung (VD: Bún bò Huế, Cà phê muối...)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Category pills
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            categories.forEach { cat ->
                val active = category == cat
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            if (active) ForestPrimary
                            else if (isDarkTheme) Color(0xFF23302A) else Color(0xFFEEF3EE)
                        )
                        .clickable { category = cat }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = cat.labelVi,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (active) Color.White else if (isDarkTheme) Color(0xFFAFC4B8) else Color(0xFF4C6055)
                    )
                }
            }
        }

        // Photo Attachment Card (Camera + Gallery + 5 Meal Presets!)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isDarkTheme) Color(0xFF1E2924) else Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (isDarkTheme) Color(0xFF2C3C34) else Color(0xFFE2EAE3), RoundedCornerShape(16.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Ảnh bữa ăn / hóa đơn", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Chụp ảnh",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable {
                                errorMsg = null
                                showLocketCam = true
                            }
                        )
                        Text(
                            text = "Thư viện",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.clickable { galleryLauncher.launch("image/*") }
                        )
                    }
                }

                if (realPhotoUri != null) {
                    Box(modifier = Modifier.size(76.dp)) {
                        MealPhotoArtwork(
                            photoUri = realPhotoUri,
                            contentDescription = "Ảnh đã chọn",
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.65f))
                                .clickable { realPhotoUri = null },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Xóa", tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MEAL_PHOTO_PRESETS.forEach { (presetId, label) ->
                            val active = selectedPreset == presetId
                            Box(
                                modifier = Modifier
                                    .size(50.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (active) 2.5.dp else 1.dp,
                                        color = if (active) ForestPrimary else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedPreset = if (active) null else presetId }
                            ) {
                                MealPhotoArtwork(
                                    photoUri = "preset:$presetId",
                                    contentDescription = label,
                                    modifier = Modifier.fillMaxSize().clip(CircleShape)
                                )
                                if (active) {
                                    Box(
                                        modifier = Modifier.fillMaxSize().background(ForestPrimary.copy(alpha = 0.45f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Smart GPS Location & Category Detection Pill
        val detectFromGps: () -> Unit = {
            if (!TransactionLocationStore.hasLocationPermission(context)) {
                locPermLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            } else {
                scope.launch {
                    isResolvingLocation = true
                    locationHint = null
                    val loc = withContext(Dispatchers.IO) {
                        val savedLat = existingMeta?.latitude
                        val savedLng = existingMeta?.longitude
                        if (savedLat != null && savedLng != null && isEditing) {
                            // Re-resolve using saved GPS coordinates first for accuracy!
                            android.location.Location("saved").apply {
                                latitude = savedLat
                                longitude = savedLng
                            }
                        } else {
                            TransactionLocationStore.getBestLocation(context, allowFreshRequest = true)
                        }
                    }
                    if (loc != null) {
                        val resolved = withContext(Dispatchers.IO) {
                            LocationExpenseResolver.resolveBlocking(context, loc.latitude, loc.longitude)
                        }
                        val label = listOfNotNull(
                            resolved.placeName?.takeIf { it.isNotBlank() },
                            resolved.exactAddress?.takeIf { addr ->
                                addr.isNotBlank() && (resolved.placeName.isNullOrBlank() || !addr.contains(resolved.placeName, ignoreCase = true))
                            }
                        ).joinToString(" · ").takeIf { it.isNotBlank() } ?: resolved.bestLabel
                        if (!label.isNullOrBlank()) {
                            locationHint = if (resolved.inferredCategory != null) {
                                "$label · ${resolved.inferredCategory.labelVi}"
                            } else label
                            if (title.isBlank() || title.equals("Khác", ignoreCase = true) ||
                                title.equals("Chuyển khoản khác", ignoreCase = true)
                            ) {
                                title = resolved.placeName ?: label
                            }
                            if (resolved.isHighConfidenceVenue && resolved.inferredCategory != null) {
                                category = resolved.inferredCategory
                            }
                            if (note.isBlank() || note.startsWith("Chụp nhanh") || note.startsWith("Tự ghi")) {
                                if (!note.contains(label, ignoreCase = true)) {
                                    note = if (note.isBlank()) label else "$note · $label"
                                }
                            }
                            editingTransaction?.let { tx ->
                                existingMeta = withContext(Dispatchers.IO) {
                                    TransactionLocationStore.captureAndSaveForTransaction(
                                        context = context,
                                        txId = tx.id,
                                        fallbackPlace = label,
                                        locationOverride = loc
                                    )
                                }
                            }
                        } else {
                            locationHint = "Đã lấy GPS nhưng chưa tìm thấy tên cửa hàng gần đây."
                        }
                    } else {
                        locationHint = "Chưa lấy được GPS. Hãy bật Vị trí trên máy."
                    }
                    isResolvingLocation = false
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isDarkTheme) Color(0xFF1D2A24) else Color(0xFFF2F7F3),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, if (isDarkTheme) Color(0xFF2B3D34) else Color(0xFFDCE8DF), RoundedCornerShape(14.dp))
                .clickable(enabled = !isResolvingLocation) { detectFromGps() }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = null,
                    tint = if (isDarkTheme) Color(0xFF8ED19C) else ForestPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = locationHint
                            ?: existingMeta?.fullAddress
                            ?: existingMeta?.displayPlace
                            ?: "Xác định địa điểm & danh mục từ GPS",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            isResolvingLocation -> "Đang tìm địa chỉ & quán quanh bạn..."
                            !existingMeta?.placeName.isNullOrBlank() &&
                                !existingMeta?.fullAddress.isNullOrBlank() &&
                                existingMeta?.placeName != existingMeta?.fullAddress ->
                                existingMeta?.placeName.orEmpty()
                            else -> "Chạm để tìm địa chỉ chi tiết & tự nhận diện quán gần nhất"
                        },
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isResolvingLocation) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = ForestPrimary
                    )
                } else {
                    Text(
                        text = "Gợi ý",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = ForestPrimary
                    )
                }
            }
        }

        OutlinedTextField(
            value = note,
            onValueChange = { note = it },
            label = { Text("Ghi chú thêm (không bắt buộc)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        if (!errorMsg.isNullOrBlank()) {
            Text(errorMsg ?: "", fontSize = 12.sp, color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
        }

        Button(
            onClick = {
                val amount = amountText.toLongOrNull() ?: 0L
                val finalTitle = title.trim().ifBlank { category.labelVi }
                if (amount <= 0L) {
                    errorMsg = "Vui lòng nhập số tiền hợp lệ."
                    return@Button
                }
                val photo = realPhotoUri ?: selectedPreset?.let { "preset:$it" }
                onSave(
                    Transaction(
                        id = editingTransaction?.id ?: UUID.randomUUID().toString(),
                        title = finalTitle,
                        amountVnd = amount,
                        type = type,
                        category = category,
                        date = date,
                        note = note.trim().ifBlank { null },
                        photoUri = photo,
                        isBillPayment = category == TransactionCategory.HOUSING || (editingTransaction?.isBillPayment == true)
                    )
                )
            },
            colors = ButtonDefaults.buttonColors(containerColor = ForestPrimary, contentColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(
                text = if (isEditing) "Cập nhật giao dịch" else "Lưu giao dịch",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun VoiceEntrySheet(
    defaultDate: LocalDate,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSave: (Transaction) -> Unit
) {
    val context = LocalContext.current
    var transcript by remember { mutableStateOf("Ăn trưa bún chả 45k") }
    var micNote by remember { mutableStateOf<String?>(null) }
    var micDenied by remember { mutableStateOf(false) }
    val parsed = remember(transcript) { parseVietnameseTransaction(transcript) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val best = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!best.isNullOrBlank()) {
                transcript = best
                micNote = null
            }
        }
    }

    val launchSpeechIntent: () -> Unit = {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Nói ví dụ: Cà phê muối 35k")
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            micNote = "Thiết bị chưa hỗ trợ ghi âm trực tiếp — hãy nhập hoặc chọn mẫu bên dưới."
        } catch (_: SecurityException) {
            micDenied = true
            micNote = "Chưa có quyền microphone — hãy cấp quyền trong Cài đặt."
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            micDenied = false
            micNote = null
            launchSpeechIntent()
        } else {
            micDenied = true
            micNote = "Bạn chưa cấp quyền microphone. Hãy cho phép quyền hoặc nhập câu bên dưới."
        }
    }

    val startVoice: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            micDenied = false
            launchSpeechIntent()
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    PreviewSheetContainer(
        title = "Ghi chép bằng giọng nói",
        subtitle = "Sẽ lưu vào ngày ${formatFullDate(defaultDate)}",
        isDarkTheme = isDarkTheme,
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(ForestPrimary)
                    .clickable(onClick = startVoice),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Bắt đầu ghi âm", tint = Color.White, modifier = Modifier.size(28.dp))
            }
            Text("Chạm micro để nói hoặc chỉnh sửa câu bên dưới", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!micNote.isNullOrBlank()) {
                Text(micNote ?: "", fontSize = 11.sp, color = if (isDarkTheme) AmberWarningDark else AmberWarning)
            }
            if (micDenied) {
                TextButton(
                    onClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        runCatching { context.startActivity(intent) }
                    }
                ) {
                    Text("Mở Cài đặt cấp quyền Micro", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        OutlinedTextField(
            value = transcript,
            onValueChange = { transcript = it },
            placeholder = { Text("Ví dụ: Cơm trưa 50k") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf("Cà phê muối 35k", "Đổ xăng 70 nghìn", "Thưởng dự án 2 triệu").forEach { ex ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (isDarkTheme) Color(0xFF23302A) else Color(0xFFEEF3EE))
                        .clickable { transcript = ex }
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text(ex, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (isDarkTheme) Color(0xFFB9D3C3) else Color(0xFF3C5647))
                }
            }
        }

        if (parsed != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDarkTheme) Color(0xFF22332A) else Color(0xFFEEF5EE))
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Nhận diện tự động · ${parsed.category.labelVi}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isDarkTheme) Color(0xFF9AC9AA) else Color(0xFF4B6B58)
                    )
                    Text(parsed.title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface)
                }
                Text(
                    text = "${if (parsed.type == TransactionType.EXPENSE) "-" else "+"}${formatVnd(parsed.amountVnd)}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (parsed.type == TransactionType.EXPENSE) (if (isDarkTheme) ExpenseRedDark else ExpenseRed)
                    else (if (isDarkTheme) IncomeGreenDark else IncomeGreen)
                )
            }
        } else {
            Text(
                text = "Hãy kèm số tiền (VD: 45k, 100 nghìn, 2 triệu).",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = {
                val p = parsed ?: return@Button
                onSave(
                    Transaction(
                        id = UUID.randomUUID().toString(),
                        title = p.title,
                        amountVnd = p.amountVnd,
                        type = p.type,
                        category = p.category,
                        date = defaultDate,
                        note = "Ghi nhanh bằng giọng nói"
                    )
                )
            },
            enabled = parsed != null,
            colors = ButtonDefaults.buttonColors(containerColor = ForestPrimary, contentColor = Color.White),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Xác nhận ghi giao dịch", fontSize = 14.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun PhotoGallerySheet(
    monthLabel: String,
    transactions: List<Transaction>,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSelectDate: (LocalDate) -> Unit
) {
    val photos = remember(transactions) { transactions.filter { !it.photoUri.isNullOrBlank() } }

    PreviewSheetContainer(
        title = "Thư viện ảnh (${photos.size})",
        subtitle = monthLabel,
        isDarkTheme = isDarkTheme,
        onDismiss = onDismiss
    ) {
        if (photos.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("Chưa có ảnh hóa đơn hay bữa ăn nào trong tháng này.", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            val rows = photos.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { tx ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(1.dp, if (isDarkTheme) Color(0xFF2C3C34) else Color(0xFFE6ECE6), RoundedCornerShape(18.dp))
                                    .clickable { onSelectDate(tx.date) }
                            ) {
                                MealPhotoArtwork(
                                    photoUri = tx.photoUri,
                                    contentDescription = tx.title,
                                    modifier = Modifier.fillMaxSize(),
                                    maxDecodePx = 720
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                                            )
                                        )
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.95f))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(formatVnd(tx.amountVnd), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF1F3A2A))
                                }
                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(10.dp)
                                ) {
                                    Text(tx.title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(formatFullDate(tx.date), fontSize = 10.sp, color = Color.White.copy(alpha = 0.85f))
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
