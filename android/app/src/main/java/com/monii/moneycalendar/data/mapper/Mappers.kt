package com.monii.moneycalendar.data.mapper

import com.monii.moneycalendar.data.local.BillEntity
import com.monii.moneycalendar.data.local.TransactionEntity
import com.monii.moneycalendar.data.remote.TransactionDto
import com.monii.moneycalendar.domain.model.Bill
import com.monii.moneycalendar.domain.model.Transaction
import com.monii.moneycalendar.domain.model.TransactionCategory
import com.monii.moneycalendar.domain.model.TransactionType
import java.time.LocalDate

fun TransactionEntity.toDomain(): Transaction = Transaction(
    id = id,
    title = title,
    amountVnd = amountVnd,
    type = runCatching { TransactionType.valueOf(type) }.getOrDefault(TransactionType.EXPENSE),
    category = runCatching { TransactionCategory.valueOf(category) }.getOrDefault(TransactionCategory.OTHER),
    date = runCatching { LocalDate.parse(dateIso) }.getOrDefault(LocalDate.of(2026, 12, 29)),
    note = note,
    photoUri = photoUri,
    isBillPayment = isBillPayment,
    isSynced = isSynced
)

fun Transaction.toEntity(synced: Boolean = isSynced): TransactionEntity = TransactionEntity(
    id = id,
    title = title,
    amountVnd = amountVnd,
    type = type.name,
    category = category.name,
    dateIso = date.toString(),
    note = note,
    photoUri = photoUri,
    isBillPayment = isBillPayment,
    isSynced = synced
)

fun TransactionEntity.toDto(): TransactionDto = TransactionDto(
    id = id,
    title = title,
    amountVnd = amountVnd,
    type = type,
    category = category,
    dateIso = dateIso,
    note = note,
    photoUri = photoUri,
    isBillPayment = isBillPayment
)

fun BillEntity.toDomain(): Bill = Bill(
    id = id,
    title = title,
    amountVnd = amountVnd,
    dueDate = runCatching { LocalDate.parse(dueDateIso) }.getOrDefault(LocalDate.of(2026, 12, 30)),
    category = runCatching { TransactionCategory.valueOf(category) }.getOrDefault(TransactionCategory.HOUSING),
    recurringMonthly = recurringMonthly,
    isPaid = isPaid,
    note = note
)

fun Bill.toEntity(): BillEntity = BillEntity(
    id = id,
    title = title,
    amountVnd = amountVnd,
    dueDateIso = dueDate.toString(),
    category = category.name,
    recurringMonthly = recurringMonthly,
    isPaid = isPaid,
    note = note
)
