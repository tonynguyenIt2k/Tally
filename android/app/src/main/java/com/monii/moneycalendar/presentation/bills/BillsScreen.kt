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
import com.monii.moneycalendar.util.AppLanguage
import com.monii.moneycalendar.util.LocalAppLanguage
import com.monii.moneycalendar.util.displayLabel
import com.monii.moneycalendar.util.formatFullDateByLang
import com.monii.moneycalendar.util.formatVnd
import com.monii.moneycalendar.util.tr
import java.time.LocalDate
import java.util.UUID

private enum class BillFilter(val labelVi: String, val labelEn: String) {
    ALL("Tất cả", "All"),
    UNPAID("Chưa trả", "Unpaid"),
    PAID("Đã trả", "Paid");

    fun label(lang: AppLanguage): String = if (lang.isEn) labelEn else labelVi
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

    val palette = currentMoniiPalette()
    val cardBorder = palette.cardBorder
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
                .background(Brush.linearGradient(listOf(palette.heroStart, palette.heroDeep)))
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "${tr("CẦN THANH TOÁN", "TO PAY")} (${state.unpaidCount})",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp,
                        color = palette.heroSubText
                    )
                    Text(
                        text = formatVnd(state.totalUnpaidVnd),
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Text(
                        text = "${tr("Đã trả trong kỳ", "Paid this cycle")}: ${formatVnd(state.totalPaidVnd)}",
                        fontSize = 11.sp,
                        color = palette.heroSubText.copy(alpha = 0.88f)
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
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.heroDeep, modifier = Modifier.size(16.dp))
                    Text(tr("Thêm", "Add"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = palette.heroDeep)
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
                    Text(tr("Hóa đơn mới", "New bill"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text(tr("Tên hóa đơn (VD: Tiền điện, Internet...)", "Bill name (e.g. Electric, Internet...)")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = amountText,
                            onValueChange = { amountText = it.filter { c -> c.isDigit() } },
                            label = { Text(tr("Số tiền (VND)", "Amount (VND)")) },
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
                                    .background(if (active) palette.primary else palette.subtleBg)
                                    .clickable { category = cat }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(cat.displayLabel(LocalAppLanguage.current), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant)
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
                            Text(tr("Hàng tháng", "Monthly"), fontSize = 12.5.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { showForm = false }) { Text(tr("Hủy", "Cancel")) }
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
                                colors = ButtonDefaults.buttonColors(containerColor = palette.primary, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(tr("Lưu hóa đơn", "Save bill"), fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                .background(palette.emptyCellBg)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val lang = LocalAppLanguage.current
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
                        text = itemFilter.label(lang),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) palette.headerTitle else palette.navInactiveFg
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
                    text = tr("Không có hóa đơn nào trong mục này.", "No bills in this filter."),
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
                                    if (bill.isPaid) palette.primary
                                    else palette.subtleBg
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
                                val billLang = LocalAppLanguage.current
                                Text(
                                    text = "${formatFullDateByLang(bill.dueDate, billLang)} · ${bill.category.displayLabel(billLang)}",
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
