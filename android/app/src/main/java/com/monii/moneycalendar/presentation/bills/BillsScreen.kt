package com.monii.moneycalendar.presentation.bills

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.presentation.theme.*
import com.monii.moneycalendar.util.categoryEmoji
import com.monii.moneycalendar.util.formatFullDate
import com.monii.moneycalendar.util.formatVnd
import java.time.LocalDate
import java.util.UUID

private enum class BillFilter(val label: String) {
    ALL("Tất cả"),
    UNPAID("Chưa trả"),
    PAID("Đã trả")
}

@Composable
fun BillsScreen(
    isDarkTheme: Boolean,
    hideAmounts: Boolean,
    viewModel: BillsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(BillFilter.ALL) }
    var showAddSheet by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<Bill?>(null) }

    val cardBorder = if (isDarkTheme) DarkCardBorder else LightCardBorder
    val expenseAccent = if (isDarkTheme) ExpenseRedDark else ExpenseRed
    val incomeAccent = if (isDarkTheme) IncomeGreenDark else IncomeGreen
    val amberAccent = if (isDarkTheme) AmberWarningDark else AmberWarning

    val filteredBills = remember(state.bills, filter) {
        when (filter) {
            BillFilter.ALL -> state.bills
            BillFilter.UNPAID -> state.bills.filter { !it.isPaid }
            BillFilter.PAID -> state.bills.filter { it.isPaid }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Hóa đơn & Định kỳ", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
                    Text("Quản lý lịch thanh toán hàng tháng", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = { showAddSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Thêm", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            if (isDarkTheme) listOf(Color(0xFF284838), Color(0xFF1A2F24))
                            else listOf(Color(0xFF355946), ForestHeroDark)
                        )
                    )
                    .padding(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("CẦN THANH TOÁN", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFD6EDE0), letterSpacing = 0.6.sp)
                        Text(formatVnd(state.totalUnpaidVnd, hideAmounts), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        Text("${state.unpaidCount} hóa đơn đang chờ", fontSize = 12.sp, color = Color.White.copy(alpha = 0.8f))
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text("ĐÃ TRẢ", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFFA7F3D0))
                            Text(formatVnd(state.totalPaidVnd, hideAmounts), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BillFilter.values().forEach { itemFilter ->
                    FilterChip(
                        selected = filter == itemFilter,
                        onClick = { filter = itemFilter },
                        label = { Text(itemFilter.label, fontWeight = FontWeight.Bold) }
                    )
                }
            }
        }

        if (filteredBills.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                        Text("Chưa có hóa đơn nào", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Thêm tiền nhà, điện, nước hoặc Internet để nhắc lịch đúng hạn.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { showAddSheet = true }, shape = RoundedCornerShape(14.dp)) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Thêm hóa đơn đầu tiên")
                        }
                    }
                }
            }
        } else {
            items(filteredBills, key = { it.id }) { bill ->
                BillCard(
                    bill = bill,
                    hideAmounts = hideAmounts,
                    cardBorder = cardBorder,
                    incomeColor = incomeAccent,
                    expenseColor = expenseAccent,
                    amberColor = amberAccent,
                    onTogglePaid = { viewModel.togglePaid(bill, logAsTransaction = true) },
                    onDelete = { deleteCandidate = bill }
                )
            }
        }
    }

    if (showAddSheet) {
        AddBillSheet(
            onDismiss = { showAddSheet = false },
            onSave = { bill ->
                viewModel.addBill(bill)
                showAddSheet = false
            }
        )
    }

    deleteCandidate?.let { bill ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Xóa hóa đơn?", fontWeight = FontWeight.Bold) },
            text = { Text("Bạn có chắc muốn xóa \"${bill.title}\"?") },
            dismissButton = { TextButton(onClick = { deleteCandidate = null }) { Text("Hủy") } },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteBill(bill.id)
                        deleteCandidate = null
                    }
                ) {
                    Text("Xóa", color = expenseAccent, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}

@Composable
private fun BillCard(
    bill: Bill,
    hideAmounts: Boolean,
    cardBorder: Color,
    incomeColor: Color,
    expenseColor: Color,
    amberColor: Color,
    onTogglePaid: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (bill.isPaid) incomeColor else MaterialTheme.colorScheme.surfaceVariant)
                    .border(2.dp, if (bill.isPaid) incomeColor else MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable(onClick = onTogglePaid),
                contentAlignment = Alignment.Center
            ) {
                if (bill.isPaid) {
                    Icon(Icons.Rounded.Check, contentDescription = "Đã trả", tint = Color.White, modifier = Modifier.size(16.dp))
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = "${categoryEmoji(bill.category)} ${bill.title}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (bill.isPaid) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Hạn: ${formatFullDate(bill.dueDate)}",
                        fontSize = 11.sp,
                        color = if (bill.isPaid) MaterialTheme.colorScheme.onSurfaceVariant else amberColor,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (bill.recurringMonthly) {
                        Text(
                            text = "· Hàng tháng",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (!bill.note.isNullOrBlank()) {
                    Text(bill.note, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatVnd(bill.amountVnd, hideAmounts),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (bill.isPaid) incomeColor else expenseColor
                )
                Text(
                    text = if (bill.isPaid) "Đã thanh toán" else "Chạm ô để trả",
                    fontSize = 10.sp,
                    color = if (bill.isPaid) incomeColor else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddBillSheet(
    onDismiss: () -> Unit,
    onSave: (Bill) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var dueDate by remember { mutableStateOf(LocalDate.of(2026, 12, 31)) }
    var category by remember { mutableStateOf(TransactionCategory.HOUSING) }
    var recurring by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Thêm hóa đơn mới", style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Tên hóa đơn") },
                placeholder = { Text("VD: Tiền điện, Internet, Tiền nhà") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                label = { Text("Số tiền (₫)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { dueDate = dueDate.minusDays(1) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Ngày trước")
                    }
                    Text("Hạn: ${formatFullDate(dueDate)}", style = MaterialTheme.typography.titleMedium)
                    IconButton(onClick = { dueDate = dueDate.plusDays(1) }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Ngày sau")
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    TransactionCategory.HOUSING,
                    TransactionCategory.HEALTH,
                    TransactionCategory.ENTERTAINMENT,
                    TransactionCategory.TRANSPORT,
                    TransactionCategory.OTHER
                ).forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text("${categoryEmoji(cat)} ${cat.labelVi}") }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Lặp lại hàng tháng", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Switch(checked = recurring, onCheckedChange = { recurring = it })
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Ghi chú (tùy chọn)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (!errorMsg.isNullOrBlank()) {
                Text(errorMsg ?: "", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
            }

            Button(
                onClick = {
                    val amount = amountText.toLongOrNull() ?: 0L
                    if (title.isBlank()) {
                        errorMsg = "Vui lòng nhập tên hóa đơn."
                        return@Button
                    }
                    if (amount <= 0L) {
                        errorMsg = "Vui lòng nhập số tiền hợp lệ."
                        return@Button
                    }
                    onSave(
                        Bill(
                            id = UUID.randomUUID().toString(),
                            title = title.trim(),
                            amountVnd = amount,
                            dueDate = dueDate,
                            category = category,
                            recurringMonthly = recurring,
                            isPaid = false,
                            note = note.trim().ifBlank { null }
                        )
                    )
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Text("Lưu hóa đơn", fontWeight = FontWeight.Bold)
            }
        }
    }
}
