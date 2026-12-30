package com.monii.moneycalendar.presentation.bills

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
    defaultDate: LocalDate,
    isDarkTheme: Boolean,
    viewModel: BillsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var filter by remember { mutableStateOf(BillFilter.ALL) }
    var showForm by remember { mutableStateOf(false) }

    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var dueDate by remember(defaultDate) { mutableStateOf(defaultDate) }
    var category by remember { mutableStateOf(TransactionCategory.HOUSING) }
    var recurring by remember { mutableStateOf(true) }

    val cardBorder = if (isDarkTheme) CardBorderDark else CardBorderLight
    val filteredBills = remember(state.bills, filter) {
        state.bills.filter {
            when (filter) {
                BillFilter.ALL -> true
                BillFilter.UNPAID -> !it.isPaid
                BillFilter.PAID -> it.isPaid
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 4.dp, bottom = 116.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Summary Gradient Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(Brush.linearGradient(listOf(ForestHeroStart, ForestDeep)))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "CẦN THANH TOÁN (${state.unpaidCount})",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = Color(0xFFCFE3D5)
                    )
                    Text(
                        text = formatVnd(state.totalUnpaidVnd),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = "Đã trả trong kỳ: ${formatVnd(state.totalPaidVnd)}",
                        fontSize = 11.sp,
                        color = Color(0xFFBBD2C3)
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White)
                        .clickable { showForm = !showForm }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = ForestDeep, modifier = Modifier.size(16.dp))
                    Text("Thêm", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = ForestDeep)
                }
            }
        }

        // Inline Add Bill Form
        if (showForm) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, if (isDarkTheme) Color(0xFF2B3A33) else Color(0xFFE2EAE3), RoundedCornerShape(22.dp))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Hóa đơn mới", fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Tên hóa đơn (VD: Tiền điện, Internet...)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                            label = { Text("Số tiền (VND)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.weight(1f).padding(top = 8.dp).height(54.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(onClick = { dueDate = dueDate.minusDays(1) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Text("${dueDate.dayOfMonth}/${dueDate.monthValue}", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                IconButton(onClick = { dueDate = dueDate.plusDays(1) }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            TransactionCategory.HOUSING,
                            TransactionCategory.ENTERTAINMENT,
                            TransactionCategory.HEALTH,
                            TransactionCategory.TRANSPORT,
                            TransactionCategory.OTHER
                        ).forEach { cat ->
                            val active = category == cat
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) ForestPrimary else if (isDarkTheme) Color(0xFF23302A) else Color(0xFFEEF3EE))
                                    .clickable { category = cat }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(cat.labelVi, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Checkbox(checked = recurring, onCheckedChange = { recurring = it })
                            Text("Hàng tháng", fontSize = 12.5.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { showForm = false }) { Text("Hủy") }
                            Button(
                                onClick = {
                                    val numeric = amountText.toLongOrNull() ?: 0L
                                    if (title.isNotBlank() && numeric > 0L) {
                                        viewModel.addBill(
                                            Bill(
                                                id = "bill-${UUID.randomUUID()}",
                                                title = title.trim(),
                                                amountVnd = numeric,
                                                dueDate = dueDate,
                                                category = category,
                                                recurringMonthly = recurring,
                                                isPaid = false,
                                                note = if (recurring) "Định kỳ hàng tháng" else "Thanh toán một lần"
                                            )
                                        )
                                        title = ""
                                        amountText = ""
                                        showForm = false
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ForestPrimary, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Lưu hóa đơn", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Segmented Filter Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(if (isDarkTheme) Color(0xFF1A2420) else Color(0xFFEBF1EB))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            BillFilter.entries.forEach { itemFilter ->
                val active = filter == itemFilter
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (active) (if (isDarkTheme) Color(0xFF293A32) else Color.White) else Color.Transparent)
                        .clickable { filter = itemFilter }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = itemFilter.label,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) (if (isDarkTheme) Color(0xFFE5F2EA) else Color(0xFF244032))
                        else (if (isDarkTheme) Color(0xFF8CA296) else Color(0xFF6A7D73))
                    )
                }
            }
        }

        // Bill Cards
        if (filteredBills.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(20.dp))
            ) {
                Text(
                    text = "Không có hóa đơn nào trong mục này.",
                    fontSize = 13.sp,
                    color = Color(0xFF73847B),
                    modifier = Modifier.padding(28.dp)
                )
            }
        } else {
            filteredBills.forEach { bill ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = if (bill.isPaid) 0.72f else 1f),
                    modifier = Modifier.fillMaxWidth().border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (bill.isPaid) Color(0xFF2E6245)
                                    else if (isDarkTheme) Color(0xFF24322B) else Color(0xFFF0F5F0)
                                )
                                .clickable { viewModel.togglePaid(bill, logAsTransaction = true) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = if (bill.isPaid) "Đánh dấu chưa trả" else "Đánh dấu đã trả",
                                tint = if (bill.isPaid) Color.White else if (isDarkTheme) Color(0xFF98AEA2) else Color(0xFF5C7366),
                                modifier = Modifier.size(17.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = bill.title,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                textDecoration = if (bill.isPaid) TextDecoration.LineThrough else TextDecoration.None,
                                color = if (bill.isPaid) (if (isDarkTheme) Color(0xFF869B90) else Color(0xFF6D7E75))
                                else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.DateRange, contentDescription = null, modifier = Modifier.size(12.dp), tint = if (isDarkTheme) Color(0xFF94AA9E) else Color(0xFF73847B))
                                Text(
                                    text = "${formatFullDate(bill.dueDate)} · ${bill.category.labelVi}",
                                    fontSize = 11.sp,
                                    color = if (isDarkTheme) Color(0xFF94AA9E) else Color(0xFF73847B),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (bill.recurringMonthly) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Định kỳ", modifier = Modifier.size(12.dp), tint = if (isDarkTheme) Color(0xFF94AA9E) else Color(0xFF73847B))
                                }
                            }
                        }

                        Text(
                            text = formatVnd(bill.amountVnd),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(onClick = { viewModel.deleteBill(bill.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Xóa", tint = Color(0xFF9AA8A0), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
